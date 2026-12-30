/*
 * Checks decoder.c without Android: check <packets> prints a checksum per picture (or of the sound), check <packets> <ppm> also paints picture 20 with OpenGL
 * and writes it. DUMP=<file> writes all planes or the sound, to compare two processors; DAMAGE=<n> breaks n bytes per packet. The packets come from packets.py. For ARM it is built statically without the screen and run with qemu (see README.md).
 */
#include "decoder.c"
#include <stdio.h>
#include "libavutil/adler32.h"

static int32_t number(FILE *f) {
    int32_t v = 0;
    return fread(&v, 4, 1, f) == 1 ? v : -1;
}

static FILE *dump;

static uint32_t sum(const AVFrame *f) {
    const AVPixFmtDescriptor *p = av_pix_fmt_desc_get(f->format);
    uint32_t a = 1;
    for (int i = 0; i < p->nb_components; i++) {
        const int w = i ? AV_CEIL_RSHIFT(f->width, p->log2_chroma_w) : f->width, h = i ? AV_CEIL_RSHIFT(f->height, p->log2_chroma_h) : f->height;
        for (int y = 0; y < h; y++) {
            const uint8_t *line = f->data[i] + (ptrdiff_t) y * f->linesize[i];
            const int bytes = w * (p->comp[0].depth > 8 ? 2 : 1);
            a = av_adler32_update(a, line, bytes);
            if (dump) fwrite(line, 1, bytes, dump);
        }
    }
    return a;
}

#ifndef NO_SCREEN
static void picture(Decoder *d, const AVFrame *f, const char *name) {
    const int w = f->width, h = f->height;
    const EGLint size[] = { EGL_WIDTH, w, EGL_HEIGHT, h, EGL_NONE };
    if (!openContext(d)) { printf("no OpenGL\n"); return; }
    d->surface = eglCreatePbufferSurface(d->display, d->config, size);
    if (!eglMakeCurrent(d->display, d->surface, d->surface, d->context) || !openProgram(d, isHdr(f))) { printf("no screen\n"); return; }
    printf("painted: %d\n", paint(d, f, w, h));
    uint8_t *b = malloc((size_t) w * h * 4);
    glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, b);
    FILE *o = fopen(name, "wb");
    fprintf(o, "P6 %d %d 255\n", w, h);
    for (int y = h - 1; y >= 0; y--) for (int x = 0; x < w; x++) fwrite(b + ((size_t) y * w + x) * 4, 1, 3, o);
    fclose(o);
    free(b);
    closeScreen(d);
}
#endif

int main(int n, char **v) {
    FILE *f = fopen(v[1], "rb");
    const int damage = getenv("DAMAGE") ? atoi(getenv("DAMAGE")) : 0;
    const int kind = number(f), a = number(f), b = number(f), align = number(f), rate = number(f), extra = number(f);
    uint8_t *e = malloc(extra + 1);
    if (fread(e, 1, extra, f) != (size_t) extra) return 1;
    Decoder *d = openDecoder(kind, e, extra, getenv("THREADS") ? atoi(getenv("THREADS")) : 1, a, b, align, rate);
    if (!d) { printf("not opened\n"); return 1; }
    if (getenv("LIGHT")) { d->light = atoi(getenv("LIGHT")); if (d->light > 2) d->av->skip_frame = AVDISCARD_NONREF; }
    uint8_t *data = malloc(8 << 20);
    int size, pictures = 0, bad = 0;
    long bytes = 0;
    uint32_t all = 1;
    srand(1);
    if (getenv("DUMP")) dump = fopen(getenv("DUMP"), "wb");
    while ((size = number(f)) >= 0) {
        const int32_t pts = number(f);
        if (fread(data, 1, size, f) != (size_t) size) break;
        for (int i = 0; size && i < damage; i++) data[rand() % size] = (uint8_t) rand();
        if (d->sound) {
            if (decodeSound(d, data, size) < 0) bad++;
            bytes += d->pcmSize;
            if (dump) fwrite(d->pcm, 1, d->pcmSize, dump);
            all = av_adler32_update(all, d->pcm, d->pcmSize);
            continue;
        }
        if (sendPiece(d, data, size, pts) < 0) bad++;
        AVFrame *p = NULL;
        while (receivePicture(d, &p) == OK) {
            if (!damage) printf("%d %08x\n", (int) p->pts, sum(p));
#ifndef NO_SCREEN
            if (n > 2 && pictures == 20) picture(d, p, v[2]);
#endif
            pictures++;
            av_frame_free(&p);
        }
    }
    (void) n;
    printf("end: %d pictures, %d bad pieces, %ld bytes of sound %08x\n", pictures, bad, bytes, all);
    if (dump) fclose(dump);
    closeDecoder(d);
    return 0;
}
