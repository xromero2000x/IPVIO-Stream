/*
 * T-692: the decoder inside the app for pictures (and the sound that belongs to them) that a TV often cannot decode: XviD/DivX, DivX 3, WMV and H.264 with
 * 10 bit; WMA. T-696: also HEVC, VP9, MPEG-2 and H.264, for a TV without a decoder or with one that fails. FFmpeg decodes, OpenGL ES puts the picture on the screen. Called by AppCodec.kt, built by build.sh. GPL-3.0 like the app.
 *
 * OpenGL and not a locked window: closing the EGL surface gives the screen back to the next decoder through public calls only, and the TV's graphics chip
 * does the colours and the scaling.
 */
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#ifdef __ANDROID__
#include <android/log.h>
#include <android/native_window_jni.h>
#define LOG(...) __android_log_print(ANDROID_LOG_WARN, "AppCodec", __VA_ARGS__)
#else
#include <stdio.h>
#define LOG(...) (fprintf(stderr, __VA_ARGS__), fputc('\n', stderr))
#endif
#include "libavcodec/avcodec.h"
#include "libavutil/imgutils.h"
#include "libavutil/pixdesc.h"

enum { OK = 0, NOTHING = 1, BAD_DATA = -1, FAILED = -2 };
/** Largest picture: what the file says about itself is not trusted. */
#define MAX_PIXELS (1920LL * 1200)
#define MAX_PCM (8 * 1024 * 1024)

static const enum AVCodecID CODECS[] = {
    AV_CODEC_ID_MPEG4, AV_CODEC_ID_MSMPEG4V1, AV_CODEC_ID_MSMPEG4V2, AV_CODEC_ID_MSMPEG4V3, AV_CODEC_ID_WMV1, AV_CODEC_ID_WMV2, AV_CODEC_ID_WMV3,
    AV_CODEC_ID_VC1, AV_CODEC_ID_H264, AV_CODEC_ID_WMAV1, AV_CODEC_ID_WMAV2, AV_CODEC_ID_WMAPRO,
    AV_CODEC_ID_HEVC, AV_CODEC_ID_VP9, AV_CODEC_ID_MPEG2VIDEO };

typedef struct Decoder {
    AVCodecContext *av;
    AVPacket *packet;
    AVFrame *held;                 /* came out while the next piece was waiting to go in */
    int light, turn;               /* what is left out (T-697, T-700); whether the last free picture was */
    /* sound */
    AVFrame *sound;
    uint8_t *pcm;
    int pcmSize, pcmRoom;
    /* screen, only used by the thread that draws */
    EGLDisplay display;
    EGLContext context;
    EGLSurface surface;
    EGLConfig config;
    jobject target;                /* the Surface the EGL surface belongs to */
    GLuint program, texture[3];
    int width[3], height[3];
    int hdr;                       /* the program is the one for HDR */
    GLint matrix, offset, line, wave;
    uint8_t *plane;
    size_t planeRoom;
} Decoder;

/* ---- decoding ---- */

static void closeDecoder(Decoder *d) {
    if (!d) return;
    avcodec_free_context(&d->av);
    av_packet_free(&d->packet);
    av_frame_free(&d->held);
    av_frame_free(&d->sound);
    free(d->pcm);
    free(d->plane);
    free(d);
}

static Decoder *openDecoder(int kind, const uint8_t *extra, int extraSize, int threads, int a, int b, int blockAlign, int bitRate) {
    if (kind < 0 || kind >= (int) (sizeof(CODECS) / sizeof(CODECS[0]))) return NULL;
    const AVCodec *codec = avcodec_find_decoder(CODECS[kind]);
    Decoder *d = codec ? calloc(1, sizeof(Decoder)) : NULL;
    if (!d) return NULL;
    d->av = avcodec_alloc_context3(codec);
    d->packet = av_packet_alloc();
    d->display = EGL_NO_DISPLAY; d->context = EGL_NO_CONTEXT; d->surface = EGL_NO_SURFACE;
    if (!d->av || !d->packet) goto fail;
    if (extraSize > 0) {
        if (!(d->av->extradata = av_mallocz(extraSize + AV_INPUT_BUFFER_PADDING_SIZE))) goto fail;
        memcpy(d->av->extradata, extra, extraSize);
        d->av->extradata_size = extraSize;
    }
    if (codec->type == AVMEDIA_TYPE_VIDEO) {
        d->av->width = d->av->coded_width = a;
        d->av->height = d->av->coded_height = b;
        d->av->max_pixels = MAX_PIXELS;
        d->av->thread_count = threads;
        if (CODECS[kind] == AV_CODEC_ID_WMV3) d->av->codec_tag = MKTAG('W', 'M', 'V', '3');
    } else {
        if (a < 1 || a > 8 || b < 1) goto fail;
        av_channel_layout_default(&d->av->ch_layout, a);
        d->av->sample_rate = b;
        d->av->block_align = blockAlign;
        d->av->bit_rate = bitRate;
        d->av->thread_count = 1;
        if (!(d->sound = av_frame_alloc())) goto fail;
    }
    int r = avcodec_open2(d->av, codec, NULL);
    if (r < 0) { LOG("open %s: %s", codec->name, av_err2str(r)); goto fail; }
    return d;
fail:
    closeDecoder(d);
    return NULL;
}

/** T-700: whether no other picture needs the one in this piece. 0 also when that cannot be read from the first bytes (VP9). */
static int isFree(const AVCodecContext *av, const uint8_t *p, int size) {
    for (int i = 0; i + 5 < size; i++) {
        if (p[i] || p[i + 1] || p[i + 2] != 1) continue;
        const uint8_t b = p[i + 3];
        switch (av->codec_id) {
            case AV_CODEC_ID_H264: if ((b & 31) == 1 || (b & 31) == 5) return !(b & 96); break;
            case AV_CODEC_ID_HEVC: { const int t = b >> 1 & 63; if (t < 32) return t < 16 && !(t & 1); break; }
            case AV_CODEC_ID_MPEG2VIDEO: if (!b) return (p[i + 5] >> 3 & 7) == 3; break;
            default: return 0;
        }
        i += 2;
    }
    return 0;
}

/** [data] has AV_INPUT_BUFFER_PADDING_SIZE bytes of room behind [size]. */
static int sendPiece(Decoder *d, uint8_t *data, int size, int64_t pts) {
    memset(data + size, 0, AV_INPUT_BUFFER_PADDING_SIZE);
    d->packet->data = data;
    d->packet->size = size;
    d->packet->pts = pts;
    d->packet->dts = AV_NOPTS_VALUE;
    if (d->light == 2) {   /* every second one of the pictures that nothing else needs */
        const int leave = isFree(d->av, data, size) && (d->turn = !d->turn);
        d->av->skip_frame = leave ? AVDISCARD_NONREF : AVDISCARD_DEFAULT;
    }
    int r = avcodec_send_packet(d->av, d->packet);
    if (r == AVERROR(EAGAIN)) {
        AVFrame *f = av_frame_alloc();
        if (!f) return FAILED;
        if (avcodec_receive_frame(d->av, f) == 0) { av_frame_free(&d->held); d->held = f; } else av_frame_free(&f);
        r = avcodec_send_packet(d->av, d->packet);
    }
    d->packet->data = NULL;
    d->packet->size = 0;
    return r == 0 ? OK : r == AVERROR(ENOMEM) ? FAILED : BAD_DATA;
}

static int receivePicture(Decoder *d, AVFrame **out) {
    AVFrame *f = d->held;
    d->held = NULL;
    if (!f) {
        if (!(f = av_frame_alloc())) return FAILED;
        int r = avcodec_receive_frame(d->av, f);
        if (r < 0) { av_frame_free(&f); return r == AVERROR(EAGAIN) || r == AVERROR_EOF ? NOTHING : r == AVERROR(ENOMEM) ? FAILED : BAD_DATA; }
    }
    *out = f;
    return OK;
}

/* ---- sound: everything in one piece becomes 16 bit, the channels one after the other ---- */

static int16_t loud(float v) { v *= 32768.f; return v >= 32767.f ? 32767 : v <= -32768.f ? -32768 : (int16_t) v; }

static int decodeSound(Decoder *d, uint8_t *data, int size) {
    d->pcmSize = 0;
    int r = sendPiece(d, data, size, AV_NOPTS_VALUE);
    if (r != OK) return r;
    AVFrame *f = d->sound;
    while (avcodec_receive_frame(d->av, f) == 0) {
        const int ch = f->ch_layout.nb_channels, n = f->nb_samples, bytes = n * ch * 2;
        if (ch < 1 || ch > 8 || bytes < 0 || bytes > MAX_PCM - d->pcmSize) { av_frame_unref(f); return BAD_DATA; }
        if (d->pcmSize + bytes > d->pcmRoom) {
            uint8_t *more = realloc(d->pcm, d->pcmSize + bytes + 65536);
            if (!more) { av_frame_unref(f); return FAILED; }
            d->pcm = more; d->pcmRoom = d->pcmSize + bytes + 65536;
        }
        int16_t *o = (int16_t *) (d->pcm + d->pcmSize);
        for (int c = 0; c < ch; c++) for (int i = 0; i < n; i++) {
            int16_t v;
            switch (f->format) {
                case AV_SAMPLE_FMT_FLTP: v = loud(((const float *) f->extended_data[c])[i]); break;
                case AV_SAMPLE_FMT_FLT: v = loud(((const float *) f->data[0])[i * ch + c]); break;
                case AV_SAMPLE_FMT_S16P: v = ((const int16_t *) f->extended_data[c])[i]; break;
                case AV_SAMPLE_FMT_S16: v = ((const int16_t *) f->data[0])[i * ch + c]; break;
                default: v = 0;
            }
            o[i * ch + c] = v;
        }
        d->pcmSize += bytes;
        av_frame_unref(f);
    }
    return OK;
}

/* ---- screen ---- */

/*
 * n = half a line of an interlaced picture, else 0: two lines are mixed, so moving edges have no comb.
 * The three places are worked out here and not in the fragment shader: older GPUs (Mali-400 and Mali-450) calculate there with 16 bit, which moves
 * places in a Full HD picture by up to half a column and makes it softer. A place that goes to the texture as it is keeps its full precision (T-708).
 */
static const char *VERTEX =
    "attribute vec2 p; uniform vec2 n; varying vec2 t, above, below;"
    "void main() { gl_Position = vec4(p, 0.0, 1.0); t = vec2(p.x * 0.5 + 0.5, 0.5 - p.y * 0.5); above = t - n; below = t + n; }";
#define FRAGMENT_HEAD \
    "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n" \
    "varying vec2 t, above, below; uniform sampler2D y, u, v; uniform mat3 m; uniform vec3 o; uniform float w;" \
    "vec3 color() { return m * (vec3((texture2D(y, above).r + texture2D(y, below).r) * 0.5, texture2D(u, t).r, texture2D(v, t).r) - o); }"
static const char *FRAGMENT = FRAGMENT_HEAD "void main() { gl_FragColor = vec4(color(), 1.0); }";
/* HDR on a normal screen: PQ (w = 1) or HLG (w = 0) to light, 1.0 = 203 nits, the brightest part pressed together, BT.2020 to BT.709 */
static const char *FRAGMENT_HDR = FRAGMENT_HEAD
    "vec3 pq(vec3 e) { vec3 p = pow(e, vec3(1.0 / 78.84375)); return pow(max(p - 0.8359375, 0.0) / (18.8515625 - 18.6875 * p), vec3(1.0 / 0.1593017578125)) * (10000.0 / 203.0); }"
    "vec3 hlg(vec3 e) { vec3 l = mix(e * e / 3.0, (exp((e - 0.55991073) / 0.17883277) + 0.28466892) / 12.0, step(0.5, e));"
    " return l * pow(max(dot(l, vec3(0.2627, 0.6780, 0.0593)), 0.0001), 0.2) * (1000.0 / 203.0); }"
    "void main() { vec3 e = clamp(color(), 0.0, 1.0); vec3 c = w > 0.5 ? pq(e) : hlg(e);"
    " float b = max(max(c.r, c.g), max(c.b, 0.0001));"
    " float s = b < 0.6 ? b : 0.6 + 0.4 * (1.0 - exp((0.6 - b) / 1.2));"
    " c *= s / b;"
    " c = mat3(1.6605, -0.1246, -0.0182, -0.5876, 1.1329, -0.1006, -0.0728, -0.0083, 1.1187) * c;"
    " gl_FragColor = vec4(pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)), 1.0); }";

static void leaveScreen(Decoder *d) {
    if (d->surface == EGL_NO_SURFACE) return;
    eglMakeCurrent(d->display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
    eglDestroySurface(d->display, d->surface);
    d->surface = EGL_NO_SURFACE;
}

static void closeScreen(Decoder *d) {
    leaveScreen(d);
    if (d->context != EGL_NO_CONTEXT) { eglDestroyContext(d->display, d->context); eglReleaseThread(); }
    d->context = EGL_NO_CONTEXT;
    d->program = 0;
}

static int openContext(Decoder *d) {
    if (d->context != EGL_NO_CONTEXT) return 1;
#ifdef __ANDROID__
    const EGLint kind = EGL_WINDOW_BIT;
#else
    const EGLint kind = EGL_PBUFFER_BIT;
#endif
    const EGLint want[] = { EGL_SURFACE_TYPE, kind, EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_NONE };
    const EGLint two[] = { EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE };
    EGLint n = 0;
    d->display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (d->display == EGL_NO_DISPLAY || !eglInitialize(d->display, NULL, NULL) || !eglBindAPI(EGL_OPENGL_ES_API) ||
        !eglChooseConfig(d->display, want, &d->config, 1, &n) || n < 1) return 0;
    d->context = eglCreateContext(d->display, d->config, EGL_NO_CONTEXT, two);
    return d->context != EGL_NO_CONTEXT;
}

static GLuint shader(GLenum kind, const char *text) {
    GLuint s = glCreateShader(kind);
    GLint ok = 0;
    glShaderSource(s, 1, &text, NULL);
    glCompileShader(s);
    glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
    return ok ? s : 0;
}

/** Once per context and kind of colours, with a surface in place. */
static int openProgram(Decoder *d, int hdr) {
    if (d->program && d->hdr == hdr) return 1;
    if (d->program) { glDeleteTextures(3, d->texture); glDeleteProgram(d->program); d->program = 0; }
    GLuint v = shader(GL_VERTEX_SHADER, VERTEX), f = shader(GL_FRAGMENT_SHADER, hdr ? FRAGMENT_HDR : FRAGMENT), p = glCreateProgram();
    GLint ok = 0;
    if (!v || !f) return 0;
    glAttachShader(p, v); glAttachShader(p, f);
    glBindAttribLocation(p, 0, "p");
    glLinkProgram(p);
    glGetProgramiv(p, GL_LINK_STATUS, &ok);
    if (!ok) return 0;
    glUseProgram(p);
    glUniform1i(glGetUniformLocation(p, "y"), 0);
    glUniform1i(glGetUniformLocation(p, "u"), 1);
    glUniform1i(glGetUniformLocation(p, "v"), 2);
    d->matrix = glGetUniformLocation(p, "m");
    d->offset = glGetUniformLocation(p, "o");
    d->line = glGetUniformLocation(p, "n");
    d->wave = glGetUniformLocation(p, "w");
    d->hdr = hdr;
    glGenTextures(3, d->texture);
    memset(d->width, 0, sizeof(d->width));
    d->program = p;
    return 1;
}

static int isHdr(const AVFrame *f) { return f->color_trc == AVCOL_TRC_SMPTE2084 || f->color_trc == AVCOL_TRC_ARIB_STD_B67; }

/** One plane as bytes without gaps; more than 8 bit are rounded. NULL = no memory. */
static const uint8_t *pack(Decoder *d, const AVFrame *f, int i, int w, int h, int depth) {
    const size_t need = (size_t) w * h;
    if (need > d->planeRoom) {
        uint8_t *more = realloc(d->plane, need);
        if (!more) return NULL;
        d->plane = more; d->planeRoom = need;
    }
    if (!f->data[i]) { memset(d->plane, 128, need); return d->plane; }   /* a film without colour */
    for (int y = 0; y < h; y++) {
        const uint8_t *from = f->data[i] + (ptrdiff_t) y * f->linesize[i];
        uint8_t *to = d->plane + (size_t) y * w;
        if (depth == 8) { memcpy(to, from, w); continue; }
        const uint16_t *deep = (const uint16_t *) from;
        const int shift = depth - 8, half = 1 << (shift - 1);
        for (int x = 0; x < w; x++) { int s = (deep[x] + half) >> shift; to[x] = s > 255 ? 255 : (uint8_t) s; }
    }
    return d->plane;
}

/** The picture into the surface that is in place. */
static int paint(Decoder *d, const AVFrame *f, int viewWidth, int viewHeight) {
    const AVPixFmtDescriptor *p = av_pix_fmt_desc_get(f->format);
    if (!p || (p->flags & (AV_PIX_FMT_FLAG_RGB | AV_PIX_FMT_FLAG_PAL | AV_PIX_FMT_FLAG_HWACCEL | AV_PIX_FMT_FLAG_BE)) ||
        (p->nb_components != 1 && p->nb_components != 3) || (p->nb_components == 3 && !(p->flags & AV_PIX_FMT_FLAG_PLANAR)) ||
        p->comp[0].depth < 8 || p->comp[0].depth > 14 || p->comp[0].shift) return FAILED;
    const int depth = p->comp[0].depth;
    glUseProgram(d->program);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    for (int i = 0; i < 3; i++) {
        const int gray = i > 0 && p->nb_components == 1;
        const int w = gray ? 2 : i ? AV_CEIL_RSHIFT(f->width, p->log2_chroma_w) : f->width;
        const int h = gray ? 2 : i ? AV_CEIL_RSHIFT(f->height, p->log2_chroma_h) : f->height;
        const uint8_t *bytes = pack(d, f, i, w, h, depth);
        if (!bytes) return FAILED;
        glActiveTexture(GL_TEXTURE0 + i);
        glBindTexture(GL_TEXTURE_2D, d->texture[i]);
        if (w == d->width[i] && h == d->height[i]) glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_LUMINANCE, GL_UNSIGNED_BYTE, bytes);
        else {
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_LUMINANCE, w, h, 0, GL_LUMINANCE, GL_UNSIGNED_BYTE, bytes);
            d->width[i] = w; d->height[i] = h;
        }
    }
    /* Old films rarely say which colours they use: HD ones are BT.709, small ones BT.601 */
    const int hd = f->colorspace == AVCOL_SPC_BT709 || (f->colorspace == AVCOL_SPC_UNSPECIFIED && f->height > 576);
    const int full = f->color_range == AVCOL_RANGE_JPEG;
    const int wide = isHdr(f) || f->colorspace == AVCOL_SPC_BT2020_NCL || f->colorspace == AVCOL_SPC_BT2020_CL;
    const float kr = wide ? .2627f : hd ? .2126f : .299f, kb = wide ? .0593f : hd ? .0722f : .114f, kg = 1 - kr - kb;
    const float l = full ? 1.f : 255.f / 219, c = full ? 1.f : 255.f / 224;
    const float m[9] = { l, l, l, 0, -2 * c * kb * (1 - kb) / kg, 2 * c * (1 - kb), 2 * c * (1 - kr), -2 * c * kr * (1 - kr) / kg, 0 };
    glUniformMatrix3fv(d->matrix, 1, GL_FALSE, m);
    glUniform3f(d->offset, full ? 0.f : 16 / 255.f, 128 / 255.f, 128 / 255.f);
    glUniform2f(d->line, 0.f, f->flags & AV_FRAME_FLAG_INTERLACED ? .5f / f->height : 0.f);
    glUniform1f(d->wave, f->color_trc == AVCOL_TRC_SMPTE2084 ? 1.f : 0.f);
    static const GLfloat ALL[] = { -1, -1, 1, -1, -1, 1, 1, 1 };
    glViewport(0, 0, viewWidth, viewHeight);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 0, ALL);
    glEnableVertexAttribArray(0);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    return glGetError() == GL_NO_ERROR ? OK : FAILED;
}

#ifdef __ANDROID__
/** NOTHING = the screen has just gone or is not free yet, which is no error of the decoder. The caller counts them. */
static int draw(JNIEnv *env, Decoder *d, const AVFrame *f, jobject target) {
    if (d->target && !(*env)->IsSameObject(env, d->target, target)) { leaveScreen(d); (*env)->DeleteGlobalRef(env, d->target); d->target = NULL; }
    if (!openContext(d)) { LOG("no OpenGL: 0x%x", eglGetError()); return FAILED; }
    if (d->surface == EGL_NO_SURFACE) {
        ANativeWindow *w = ANativeWindow_fromSurface(env, target);
        if (!w) return NOTHING;
        d->surface = eglCreateWindowSurface(d->display, d->config, w, NULL);   /* holds the window itself */
        ANativeWindow_release(w);
        if (d->surface == EGL_NO_SURFACE) { LOG("no surface: 0x%x", eglGetError()); return NOTHING; }   /* another decoder may still hold it */
        if (!d->target) d->target = (*env)->NewGlobalRef(env, target);
    }
    if (!eglMakeCurrent(d->display, d->surface, d->surface, d->context)) {
        const EGLint e = eglGetError();
        leaveScreen(d);
        if (e == EGL_BAD_SURFACE || e == EGL_BAD_NATIVE_WINDOW) return NOTHING;
        closeScreen(d);
        LOG("not current: 0x%x", e);
        return FAILED;
    }
    if (!openProgram(d, isHdr(f))) { LOG("no program"); return FAILED; }
    EGLint w = 0, h = 0;
    eglQuerySurface(d->display, d->surface, EGL_WIDTH, &w);
    eglQuerySurface(d->display, d->surface, EGL_HEIGHT, &h);
    int r = paint(d, f, w, h);
    if (r != OK) { LOG("not painted, format %d", f->format); return r; }
    if (eglSwapBuffers(d->display, d->surface)) return OK;
    const EGLint e = eglGetError();
    leaveScreen(d);
    if (e == EGL_CONTEXT_LOST) closeScreen(d);   /* made anew with the next picture */
    return NOTHING;
}
static void forgetScreen(JNIEnv *env, Decoder *d) { leaveScreen(d); if (d->target) (*env)->DeleteGlobalRef(env, d->target); d->target = NULL; }
#else
static int draw(JNIEnv *env, Decoder *d, const AVFrame *f, jobject target) { (void) env; (void) d; (void) target; return f->width > 0 ? OK : FAILED; }
static void forgetScreen(JNIEnv *env, Decoder *d) { (void) env; leaveScreen(d); }
#endif

/* ---- com.ipvio.stream.AppCodec ---- */

#define CALL(type, name) JNIEXPORT type JNICALL Java_com_ipvio_stream_AppCodec_##name
#define D(p) ((Decoder *) (intptr_t) (p))

static uint8_t *room(JNIEnv *env, jobject buffer, jint size) {
    uint8_t *b = (*env)->GetDirectBufferAddress(env, buffer);
    return b && size >= 0 && (*env)->GetDirectBufferCapacity(env, buffer) >= (jlong) size + AV_INPUT_BUFFER_PADDING_SIZE ? b : NULL;
}

CALL(jstring, version)(JNIEnv *env, jobject self) { (void) self; return (*env)->NewStringUTF(env, av_version_info()); }

CALL(jlong, open)(JNIEnv *env, jobject self, jint kind, jbyteArray extra, jint threads, jint a, jint b, jint blockAlign, jint bitRate) {
    (void) self;
    jsize n = extra ? (*env)->GetArrayLength(env, extra) : 0;
    jbyte *bytes = n ? (*env)->GetByteArrayElements(env, extra, NULL) : NULL;
    Decoder *d = openDecoder(kind, (const uint8_t *) bytes, bytes ? n : 0, threads, a, b, blockAlign, bitRate);
    if (bytes) (*env)->ReleaseByteArrayElements(env, extra, bytes, JNI_ABORT);
    return (jlong) (intptr_t) d;
}

CALL(jint, send)(JNIEnv *env, jobject self, jlong p, jobject data, jint size, jlong pts) {
    (void) self;
    uint8_t *b = room(env, data, size);
    return b ? sendPiece(D(p), b, size, pts) : FAILED;
}

/** [out]: picture, time, width, height, pixel width and height (0 = not said). */
CALL(jint, receive)(JNIEnv *env, jobject self, jlong p, jlongArray out) {
    (void) self;
    AVFrame *f = NULL;
    int r = receivePicture(D(p), &f);
    if (r != OK) return r;
    const jlong v[6] = { (jlong) (intptr_t) f, f->pts, f->width, f->height, f->sample_aspect_ratio.num, f->sample_aspect_ratio.den };
    (*env)->SetLongArrayRegion(env, out, 0, 6, v);
    return OK;
}

CALL(jint, draw)(JNIEnv *env, jobject self, jlong p, jlong frame, jobject surface) { (void) self; return draw(env, D(p), (const AVFrame *) (intptr_t) frame, surface); }
CALL(void, leaveScreen)(JNIEnv *env, jobject self, jlong p) { (void) self; forgetScreen(env, D(p)); }
CALL(void, free)(JNIEnv *env, jobject self, jlong frame) { (void) env; (void) self; AVFrame *f = (AVFrame *) (intptr_t) frame; av_frame_free(&f); }
CALL(void, flush)(JNIEnv *env, jobject self, jlong p) { (void) env; (void) self; av_frame_free(&D(p)->held); avcodec_flush_buffers(D(p)->av); }
/** 0 = everything; 1 = no smoothing on pictures that no other picture needs; 2 = every second one of these is left out; 3 = all of them: about half the work. */
CALL(void, light)(JNIEnv *env, jobject self, jlong p, jint level) {
    (void) env; (void) self;
    D(p)->av->skip_loop_filter = level > 0 ? AVDISCARD_NONREF : AVDISCARD_DEFAULT;
    D(p)->av->skip_frame = level > 2 ? AVDISCARD_NONREF : AVDISCARD_DEFAULT;
    D(p)->light = level;
}
CALL(void, close)(JNIEnv *env, jobject self, jlong p) { (void) self; forgetScreen(env, D(p)); closeScreen(D(p)); closeDecoder(D(p)); }

/** Bytes of sound in this piece, or an error; [takeSound] fetches them. [out]: channels, rate. */
CALL(jint, sound)(JNIEnv *env, jobject self, jlong p, jobject data, jint size, jintArray out) {
    (void) self;
    uint8_t *b = room(env, data, size);
    int r = b ? decodeSound(D(p), b, size) : FAILED;
    if (r != OK) return r;
    const jint v[2] = { D(p)->av->ch_layout.nb_channels, D(p)->av->sample_rate };
    (*env)->SetIntArrayRegion(env, out, 0, 2, v);
    return D(p)->pcmSize;
}
CALL(void, takeSound)(JNIEnv *env, jobject self, jlong p, jobject to) {
    (void) self;
    uint8_t *b = (*env)->GetDirectBufferAddress(env, to);
    if (b && (*env)->GetDirectBufferCapacity(env, to) >= D(p)->pcmSize) memcpy(b, D(p)->pcm, D(p)->pcmSize);
}
