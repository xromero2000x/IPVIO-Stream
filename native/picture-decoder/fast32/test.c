/*
 * T-697, T-699: every fast function against the plain one of FFmpeg, with random values, all block sizes, all positions and odd places in memory.
 * Built statically for armeabi-v7a and arm64-v8a like check.c and run with qemu (README.md). Prints one line; anything but "0 differences" is a fault.
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "libavutil/cpu.h"
#include "libavcodec/h264chroma.h"
#include "libavcodec/h264dsp.h"
#include "libavcodec/h264qpel.h"
#include "libavcodec/hevc/dsp.h"

enum { ROW = 256, ROWS = 120, SIZE = ROW * ROWS };
static uint8_t __attribute__((aligned(64))) in[SIZE + 64], a[SIZE + 64], b[SIZE + 64];
static int16_t __attribute__((aligned(64))) other[MAX_PB_SIZE * 72], ta[MAX_PB_SIZE * 72], tb[MAX_PB_SIZE * 72];
static long calls, wrong;

static void fill(int depth, int kind) {
    for (int i = 0; i < SIZE; i++) {
        const int top = (1 << depth) - 1, v = kind == 0 ? rand() & top : kind == 1 ? (rand() & 1 ? top : 0) : (top / 2 + (rand() & 7)) & top;
        if (depth == 8) in[i] = v; else if (i < SIZE / 2) ((uint16_t *) in)[i] = v;
    }
    for (int i = 0; i < MAX_PB_SIZE * 72; i++) other[i] = kind == 1 ? (rand() & 1 ? 22000 : -10000) : rand() % 32000 - 10000;
}
static void begin(void) { memcpy(a, in, sizeof a); memcpy(b, in, sizeof b); }
static void end(const char *what, int w, int x, int y) {
    calls++;
    if (memcmp(a, b, sizeof a)) { if (wrong++ < 10) printf("%s different: width %d, position %d %d\n", what, w, x, y); }
}

static void hevc(int depth) {
    HEVCDSPContext c, f;
    av_force_cpu_flags(0); ff_hevc_dsp_init(&c, depth);
    av_force_cpu_flags(-1); ff_hevc_dsp_init(&f, depth);
    static const int widths[] = { 2, 4, 6, 8, 12, 16, 24, 32, 48, 64 };
    const int px = depth > 8 ? 2 : 1;
    for (int luma = 0; luma < 2; luma++) for (int i = luma ? 1 : 0; i < 10; i++) {
        const int w = widths[i];
        if (luma && w == 6) continue;
        for (int mx = 0; mx < (luma ? 4 : 8); mx++) for (int my = 0; my < (luma ? 4 : 8); my++) {
            /* blocks of the brightness are a multiple of 4 high, those of the colours of 2 */
            const int idx = i, h = luma ? 4 + 4 * (rand() % 16) : 2 + 2 * (rand() % 16);
            const uint8_t *s = in + 10 * ROW + (16 + rand() % 24) * px;
            const int to = 20 * ROW + (2 * (rand() % 20)) * px;
#define PICK(t, k) (luma ? c.put_hevc_qpel##t[idx][!!my][!!mx] == k.put_hevc_qpel##t[idx][!!my][!!mx] : c.put_hevc_epel##t[idx][!!my][!!mx] == k.put_hevc_epel##t[idx][!!my][!!mx])
            if (!PICK(, f)) {
                memset(ta, 1, sizeof ta); memset(tb, 1, sizeof tb);
                (luma ? c.put_hevc_qpel : c.put_hevc_epel)[idx][!!my][!!mx](ta, s, ROW, h, mx, my, w);
                (luma ? f.put_hevc_qpel : f.put_hevc_epel)[idx][!!my][!!mx](tb, s, ROW, h, mx, my, w);
                calls++;
                for (int y = 0; y < h; y++) if (memcmp(ta + y * MAX_PB_SIZE, tb + y * MAX_PB_SIZE, 2 * w)) { if (wrong++ < 10) printf("put %d bit luma %d width %d at %d %d\n", depth, luma, w, mx, my); break; }
            }
            if (!PICK(_uni, f)) {
                begin();
                (luma ? c.put_hevc_qpel_uni : c.put_hevc_epel_uni)[idx][!!my][!!mx](a + to, ROW, s, ROW, h, mx, my, w);
                (luma ? f.put_hevc_qpel_uni : f.put_hevc_epel_uni)[idx][!!my][!!mx](b + to, ROW, s, ROW, h, mx, my, w);
                end(depth == 8 ? "hevc 8 uni" : "hevc 10 uni", w, mx, my);
            }
            if (!PICK(_bi, f)) {
                begin();
                (luma ? c.put_hevc_qpel_bi : c.put_hevc_epel_bi)[idx][!!my][!!mx](a + to, ROW, s, ROW, other, h, mx, my, w);
                (luma ? f.put_hevc_qpel_bi : f.put_hevc_epel_bi)[idx][!!my][!!mx](b + to, ROW, s, ROW, other, h, mx, my, w);
                end(depth == 8 ? "hevc 8 bi" : "hevc 10 bi", w, mx, my);
            }
        }
    }
}

/* The transforms as the standard writes them; the ones of FFmpeg contain the fast part at build time */
static void turn4(int32_t *v, int s) {
    const int a = v[0] + v[2 * s], b = v[0] - v[2 * s], c = (v[s] >> 1) - v[3 * s], d = v[s] + (v[3 * s] >> 1);
    v[0] = a + d; v[s] = b + c; v[2 * s] = b - c; v[3 * s] = a - d;
}
static void turn8(int32_t *v, int s) {
#define I(k) v[(k) * s]
    const int a0 = I(0) + I(4), a2 = I(0) - I(4), a4 = (I(2) >> 1) - I(6), a6 = (I(6) >> 1) + I(2), b0 = a0 + a6, b2 = a2 + a4, b4 = a2 - a4, b6 = a0 - a6;
    const int a1 = I(5) - I(3) - I(7) - (I(7) >> 1), a3 = I(1) + I(7) - I(3) - (I(3) >> 1), a5 = I(7) - I(1) + I(5) + (I(5) >> 1), a7 = I(3) + I(5) + I(1) + (I(1) >> 1);
    const int b1 = (a7 >> 2) + a1, b3 = a3 + (a5 >> 2), b5 = (a3 >> 2) - a5, b7 = a7 - (a1 >> 2);
    I(0) = b0 + b7; I(7) = b0 - b7; I(1) = b2 + b5; I(6) = b2 - b5; I(2) = b4 + b3; I(5) = b4 - b3; I(3) = b6 + b1; I(4) = b6 - b1;
}
static void transform(const H264DSPContext *f, int n, int to) {
    static int32_t __attribute__((aligned(16))) one[64], two[64];
    const int kind = rand() % 3;
    begin();
    for (int i = 0; i < n * n; i++) one[i] = two[i] = kind == 0 ? rand() % 65536 - 32768 : rand() % (kind == 1 ? 9 : 3) ? 0 : rand() % 4096 - 2048;
    (n == 4 ? f->idct_add : f->idct8_add)(b + to, (int16_t *) two, ROW);
    one[0] += 32;
    for (int i = 0; i < n; i++) n == 4 ? turn4(one + i, 4) : turn8(one + i, 8);
    for (int i = 0; i < n; i++) n == 4 ? turn4(one + n * i, 1) : turn8(one + n * i, 1);
    /* the rows of the coefficients are the columns of the picture */
    for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
        uint16_t *o = (uint16_t *) (a + to + y * ROW) + x; const int v = *o + (one[x * n + y] >> 6);
        *o = v < 0 ? 0 : v > 1023 ? 1023 : v;
    }
    for (int i = 0; i < n * n; i++) if (two[i]) { wrong++; break; }
    end("h264 transform", n, kind, 0);
}

static void h264(void) {
    H264QpelContext c, f; H264ChromaContext cc, cf; H264DSPContext dc, df;
    av_force_cpu_flags(0); ff_h264qpel_init(&c, 10); ff_h264chroma_init(&cc, 10); ff_h264dsp_init(&dc, 10, 1);
    av_force_cpu_flags(-1); ff_h264qpel_init(&f, 10); ff_h264chroma_init(&cf, 10); ff_h264dsp_init(&df, 10, 1);
    const uint8_t *s = in + 10 * ROW + 2 * (8 + rand() % 24);
    const int to = 40 * ROW + 16 * (1 + rand() % 4);
    /* the plain functions of the qpel table contain the fast part at build time: compared with a sum written out here */
    for (int avg = 0; avg < 2; avg++) for (int size = 0; size < 2; size++) for (int p = 0; p < 16; p++) {
        const int w = 16 >> size, x = p & 3, y = p >> 2;
        begin();
        (avg ? f.avg_h264_qpel_pixels_tab : f.put_h264_qpel_pixels_tab)[size][p](b + to, s, ROW);
        for (int j = 0; j < w; j++) for (int i = 0; i < w; i++) {
#define P(X, Y) (((const uint16_t *) (s + (ptrdiff_t) (j + (Y)) * ROW))[i + (X)])
#define SIX(g) (g(-2) - 5 * g(-1) + 20 * g(0) + 20 * g(1) - 5 * g(2) + g(3))
#define CLIP(v) ((v) < 0 ? 0 : (v) > 1023 ? 1023 : (v))
            int across[7], full, hx, vx, mid = 0, r;
            for (int k = -2; k < 4; k++) {
#define G(X) P(X, k)
                across[k + 2] = SIX(G);
            }
#define M(K) across[(K) + 2]
            mid = CLIP((SIX(M) + 512) >> 10);
            full = P(0, 0);
#define H0(X) P(X, 0)
#define H1(X) P(X, 1)
#define V0(Y) P(0, Y)
#define V1(Y) P(1, Y)
            hx = y == 3 ? SIX(H1) : SIX(H0); hx = CLIP((hx + 16) >> 5);
            vx = x == 3 ? SIX(V1) : SIX(V0); vx = CLIP((vx + 16) >> 5);
            if (!x && !y) r = full;
            else if (!y) r = x == 2 ? hx : (hx + P(x == 3, 0) + 1) >> 1;
            else if (!x) r = y == 2 ? vx : (vx + P(0, y == 3) + 1) >> 1;
            else if (x == 2 && y == 2) r = mid;
            else if (x == 2) r = (mid + hx + 1) >> 1;
            else if (y == 2) r = (mid + vx + 1) >> 1;
            else r = (hx + vx + 1) >> 1;
            uint16_t *o = (uint16_t *) (a + to + j * ROW) + i;
            *o = avg ? (*o + r + 1) >> 1 : r;
        }
        end(avg ? "h264 avg" : "h264 put", w, x, y);
    }
    for (int x = 0; x < 8; x++) for (int y = 0; y < 8; y++) for (int avg = 0; avg < 2; avg++) {
        const int h = 4 << (rand() % 3);
        begin();
        (avg ? cc.avg_h264_chroma_pixels_tab : cc.put_h264_chroma_pixels_tab)[0](a + to, s, ROW, h, x, y);
        (avg ? cf.avg_h264_chroma_pixels_tab : cf.put_h264_chroma_pixels_tab)[0](b + to, s, ROW, h, x, y);
        end("h264 color", 8, x, y);
        begin();
        (avg ? cc.avg_h264_chroma_pixels_tab : cc.put_h264_chroma_pixels_tab)[1](a + to, s, ROW, h, x, y);
        (avg ? cf.avg_h264_chroma_pixels_tab : cf.put_h264_chroma_pixels_tab)[1](b + to, s, ROW, h, x, y);
        end("h264 color", 4, x, y);
    }
    for (int n = 0; n < 60; n++) {
        const int alpha = rand() % 256, beta = rand() % 19;
        int8_t tc[4]; for (int i = 0; i < 4; i++) tc[i] = rand() % 27 - 1;
        begin(); dc.v_loop_filter_luma(a + to, ROW, alpha, beta, tc); df.v_loop_filter_luma(b + to, ROW, alpha, beta, tc); end("h264 edge lying", 16, alpha, beta);
        begin(); dc.h_loop_filter_luma(a + to, ROW, alpha, beta, tc); df.h_loop_filter_luma(b + to, ROW, alpha, beta, tc); end("h264 edge standing", 16, alpha, beta);
        for (int i = 0; i < 4; i++) tc[i]++;   /* as the decoder does for the colours: 0 = no smoothing, never less */
        begin(); dc.v_loop_filter_chroma(a + to, ROW, alpha, beta, tc); df.v_loop_filter_chroma(b + to, ROW, alpha, beta, tc); end("h264 color edge lying", 8, alpha, beta);
        begin(); dc.h_loop_filter_chroma(a + to, ROW, alpha, beta, tc); df.h_loop_filter_chroma(b + to, ROW, alpha, beta, tc); end("h264 color edge standing", 8, alpha, beta);
        transform(&df, 4, to); transform(&df, 8, to);
    }
}

int main(void) {
    srand(7);
    for (int n = 0; n < 40; n++) { fill(8, n % 3); hevc(8); fill(10, n % 3); hevc(10); h264(); }
    printf("%ld comparisons, %ld differences\n", calls, wrong);
    return wrong != 0;
}
