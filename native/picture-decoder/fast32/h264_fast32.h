/*
 * H.264 with 10 bit in NEON, 32 and 64 bit: motion compensation, the smoothing of the edges of blocks and the transforms.
 * T-697, T-699, for the FFmpeg in this folder; build.sh puts it into libavcodec/arm and libavcodec/aarch64. Results are equal to the plain code of FFmpeg to the last bit (README.md).
 *
 * This file is free software; you can redistribute it and/or modify it under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation; either version 2.1 of the License, or (at your option) any later version. It comes without any warranty.
 */
#ifndef AVCODEC_ARM_H264_FAST32_H
#define AVCODEC_ARM_H264_FAST32_H
#include <arm_neon.h>
#include <string.h>
#include "libavutil/attributes.h"

/* e c a b d f = six values in a row; the result lies between a and b */
static av_always_inline uint16x8_t n6(uint16x8_t e, uint16x8_t c, uint16x8_t a, uint16x8_t b, uint16x8_t d, uint16x8_t f) {
    uint16x8_t p = vaddq_u16(vmlaq_n_u16(vaddq_u16(e, f), vaddq_u16(a, b), 20), vdupq_n_u16(16));
    return vminq_u16(vshrq_n_u16(vqsubq_u16(p, vmulq_n_u16(vaddq_u16(c, d), 5)), 5), vdupq_n_u16(1023)); }
static av_always_inline void nst(uint16_t *d, uint16x8_t v, int avg) { vst1q_u16(d, avg ? vrhaddq_u16(v, vld1q_u16(d)) : v); }
static av_unused void n8h(uint8_t *d, const uint8_t *s, int ds, int ss, int avg) {
    for (int y = 0; y < 8; y++, d += ds, s += ss) { const uint16_t *p = (const uint16_t *) s; uint16x8_t l = vld1q_u16(p - 2), h = vld1q_u16(p + 3);
        h = vextq_u16(h, h, 3);   /* nothing behind p[10] is read */
        nst((uint16_t *) d, n6(l, vextq_u16(l, h, 1), vextq_u16(l, h, 2), vextq_u16(l, h, 3), vextq_u16(l, h, 4), vextq_u16(l, h, 5)), avg); } }
static av_unused void n8v(uint8_t *d, const uint8_t *s, int ds, int ss, int avg) {
#define R(i) vld1q_u16((const uint16_t *) (s + (i) * ss))
    uint16x8_t a = R(-2), b = R(-1), c = R(0), e = R(1), f = R(2);
    for (int y = 0; y < 8; y++, d += ds) { uint16x8_t g = R(y + 3); nst((uint16_t *) d, n6(a, b, c, e, f, g), avg); a = b; b = c; c = e; e = f; f = g; } }
static av_unused void n8hv(uint8_t *d, const uint8_t *s, int ds, int ss, int avg) {
    int16x8_t t[13]; const int16x8_t pad = vdupq_n_s16(-10230);
    s -= 2 * ss;
    for (int y = 0; y < 13; y++, s += ss) { const int16_t *p = (const int16_t *) s; int16x8_t l = vld1q_s16(p - 2), h = vld1q_s16(p + 3); h = vextq_s16(h, h, 3);
        t[y] = vaddq_s16(vmlsq_n_s16(vmlaq_n_s16(vaddq_s16(l, vextq_s16(l, h, 5)), vaddq_s16(vextq_s16(l, h, 2), vextq_s16(l, h, 3)), 20), vaddq_s16(vextq_s16(l, h, 1), vextq_s16(l, h, 4)), 5), pad); }
    for (int y = 0; y < 8; y++, d += ds) { const int32x4_t k = vdupq_n_s32(32 * 10230 + 512);
#define H(g) vshrq_n_s32(vaddq_s32(vmlsq_n_s32(vmlaq_n_s32(vaddl_s16(g(t[y]), g(t[y+5])), vaddl_s16(g(t[y+2]), g(t[y+3])), 20), vaddl_s16(g(t[y+1]), g(t[y+4])), 5), k), 10)
        nst((uint16_t *) d, vminq_u16(vcombine_u16(vqmovun_s32(H(vget_low_s16)), vqmovun_s32(H(vget_high_s16))), vdupq_n_u16(1023)), avg); } }
/* Colour, eight wide. As in FFmpeg the next row and the next column are read only when they count */
static av_always_inline void nc8(uint8_t *d, const uint8_t *s, ptrdiff_t st, int h, int x, int y, int avg) {
    const int A = (8 - x) * (8 - y), B = x * (8 - y), C = (8 - x) * y, D = x * y;
#define Q(p) vld1q_u16((const uint16_t *) (p))
    if (D) for (; h > 0; h--, d += st, s += st)
        nst((uint16_t *) d, vrshrq_n_u16(vmlaq_n_u16(vmlaq_n_u16(vmlaq_n_u16(vmulq_n_u16(Q(s), A), Q(s + 2), B), Q(s + st), C), Q(s + st + 2), D), 6), avg);
    else if (B + C) for (const ptrdiff_t step = C ? st : 2; h > 0; h--, d += st, s += st)
        nst((uint16_t *) d, vrshrq_n_u16(vmlaq_n_u16(vmulq_n_u16(Q(s), A), Q(s + step), B + C), 6), avg);
    else for (; h > 0; h--, d += st, s += st) nst((uint16_t *) d, Q(s), avg);
}
static av_unused void ff_put_chroma8_10_fast32(uint8_t *d, const uint8_t *s, ptrdiff_t st, int h, int x, int y) { nc8(d, s, st, h, x, y, 0); }
static av_unused void ff_avg_chroma8_10_fast32(uint8_t *d, const uint8_t *s, ptrdiff_t st, int h, int x, int y) { nc8(d, s, st, h, x, y, 1); }

/* Eight rows become eight columns */
static av_always_inline void tr(int16x8_t *r) {
    int16x8x2_t a = vtrnq_s16(r[0], r[1]), b = vtrnq_s16(r[2], r[3]), c = vtrnq_s16(r[4], r[5]), d = vtrnq_s16(r[6], r[7]);
#define W(o, u, v) int32x4x2_t o = vtrnq_s32(vreinterpretq_s32_s16(u), vreinterpretq_s32_s16(v));
    W(e, a.val[0], b.val[0]) W(f, a.val[1], b.val[1]) W(g, c.val[0], d.val[0]) W(h, c.val[1], d.val[1])
#define X(i, u, v, z) r[i] = vreinterpretq_s16_s32(vcombine_s32(vget_##z##_s32(u), vget_##z##_s32(v)));
    X(0, e.val[0], g.val[0], low) X(1, f.val[0], h.val[0], low) X(2, e.val[1], g.val[1], low) X(3, f.val[1], h.val[1], low)
    X(4, e.val[0], g.val[0], high) X(5, f.val[0], h.val[0], high) X(6, e.val[1], g.val[1], high) X(7, f.val[1], h.val[1], high) }

/* Smooths an edge of 16 values; across = the edge stands upright */
static av_always_inline void nlf(uint8_t *px, ptrdiff_t st, int alpha, int beta, const int8_t *tc0, int across) {
    for (int k = 0; k < 2; k++) {
        if (tc0[2*k] < 0 && tc0[2*k+1] < 0) continue;
        uint8_t *p = across ? px + 8 * k * st - 8 : px + 16 * k - 4 * st; int16x8_t r[8];
        for (int i = 0; i < 8; i++) r[i] = vld1q_s16((int16_t *) (p + i * st));
        if (across) tr(r);
        const int16x8_t p2 = r[1], p1 = r[2], p0 = r[3], q0 = r[4], q1 = r[5], q2 = r[6], be = vdupq_n_s16(beta * 4);
        const int16x8_t t0 = vcombine_s16(vdup_n_s16(tc0[2*k] * 4), vdup_n_s16(tc0[2*k+1] * 4));
        uint16x8_t m = vandq_u16(vandq_u16(vcltq_s16(vabdq_s16(p0, q0), vdupq_n_s16(alpha * 4)), vcgeq_s16(t0, vdupq_n_s16(0))), vandq_u16(vcltq_s16(vabdq_s16(p1, p0), be), vcltq_s16(vabdq_s16(q1, q0), be)));
        const uint16x8_t mp = vandq_u16(m, vcltq_s16(vabdq_s16(p2, p0), be)), mq = vandq_u16(m, vcltq_s16(vabdq_s16(q2, q0), be));
        const int16x8_t av = vrhaddq_s16(p0, q0), nt = vnegq_s16(t0), tc = vsubq_s16(vsubq_s16(t0, vreinterpretq_s16_u16(mp)), vreinterpretq_s16_u16(mq));
        r[2] = vaddq_s16(p1, vandq_s16(vreinterpretq_s16_u16(mp), vminq_s16(vmaxq_s16(vsubq_s16(vhaddq_s16(p2, av), p1), nt), t0)));
        r[5] = vaddq_s16(q1, vandq_s16(vreinterpretq_s16_u16(mq), vminq_s16(vmaxq_s16(vsubq_s16(vhaddq_s16(q2, av), q1), nt), t0)));
        int16x8_t de = vrshrq_n_s16(vaddq_s16(vshlq_n_s16(vsubq_s16(q0, p0), 2), vsubq_s16(p1, q1)), 3);
        de = vandq_s16(vminq_s16(vmaxq_s16(de, vnegq_s16(tc)), tc), vreinterpretq_s16_u16(m));
        r[3] = vminq_s16(vmaxq_s16(vaddq_s16(p0, de), vdupq_n_s16(0)), vdupq_n_s16(1023)); r[4] = vminq_s16(vmaxq_s16(vsubq_s16(q0, de), vdupq_n_s16(0)), vdupq_n_s16(1023));
        if (across) { tr(r); for (int i = 0; i < 8; i++) vst1q_s16((int16_t *) (p + i * st), r[i]); }
        else for (int i = 2; i < 6; i++) vst1q_s16((int16_t *) (p + i * st), r[i]);
    } }
static av_unused void ff_v_luma_10_fast32(uint8_t *px, ptrdiff_t st, int alpha, int beta, int8_t *tc0) { nlf(px, st, alpha, beta, tc0, 0); }
static av_unused void ff_h_luma_10_fast32(uint8_t *px, ptrdiff_t st, int alpha, int beta, int8_t *tc0) { nlf(px, st, alpha, beta, tc0, 1); }

/* T-699. Edge of the colours, 4:2:0: 8 values, two for each strength */
static av_always_inline void nlc(uint8_t *px, ptrdiff_t st, int alpha, int beta, const int8_t *tc0, int across) {
    int16_t tb[8]; int any = 0;
    for (int i = 0; i < 4; i++) { const int t = tc0[i] > 0 ? (tc0[i] - 1) * 4 + 1 : 0; tb[2*i] = tb[2*i+1] = t; any |= t; }
    if (!any) return;
    const int16x8_t tc = vld1q_s16(tb); int16x8_t p1, p0, q0, q1;
    if (!across) { p1 = vld1q_s16((int16_t *) (px - 2 * st)); p0 = vld1q_s16((int16_t *) (px - st)); q0 = vld1q_s16((int16_t *) px); q1 = vld1q_s16((int16_t *) (px + st)); }
    else { int16x8_t r[4]; for (int i = 0; i < 4; i++) r[i] = vcombine_s16(vld1_s16((int16_t *) (px + i * st) - 2), vld1_s16((int16_t *) (px + (i + 4) * st) - 2));
        int16x8x2_t a = vtrnq_s16(r[0], r[1]), b = vtrnq_s16(r[2], r[3]);
        int32x4x2_t c = vtrnq_s32(vreinterpretq_s32_s16(a.val[0]), vreinterpretq_s32_s16(b.val[0])), d = vtrnq_s32(vreinterpretq_s32_s16(a.val[1]), vreinterpretq_s32_s16(b.val[1]));
        p1 = vreinterpretq_s16_s32(c.val[0]); p0 = vreinterpretq_s16_s32(d.val[0]); q0 = vreinterpretq_s16_s32(c.val[1]); q1 = vreinterpretq_s16_s32(d.val[1]); }
    const int16x8_t be = vdupq_n_s16(beta * 4), top = vdupq_n_s16(1023), z = vdupq_n_s16(0);
    const uint16x8_t m = vandq_u16(vandq_u16(vcltq_s16(vabdq_s16(p0, q0), vdupq_n_s16(alpha * 4)), vcgtq_s16(tc, z)), vandq_u16(vcltq_s16(vabdq_s16(p1, p0), be), vcltq_s16(vabdq_s16(q1, q0), be)));
    int16x8_t de = vrshrq_n_s16(vaddq_s16(vshlq_n_s16(vsubq_s16(q0, p0), 2), vsubq_s16(p1, q1)), 3);
    de = vandq_s16(vminq_s16(vmaxq_s16(de, vnegq_s16(tc)), tc), vreinterpretq_s16_u16(m));
    p0 = vminq_s16(vmaxq_s16(vaddq_s16(p0, de), z), top); q0 = vminq_s16(vmaxq_s16(vsubq_s16(q0, de), z), top);
    if (!across) { vst1q_s16((int16_t *) (px - st), p0); vst1q_s16((int16_t *) px, q0); }
    else { int16x8x2_t a = vzipq_s16(p0, q0);
        for (int k = 0; k < 2; k++) { uint32x4_t v = vreinterpretq_u32_s16(a.val[k]); uint8_t *o = px - 2 + 4 * k * st; uint32_t w[4]; vst1q_u32(w, v); for (int i = 0; i < 4; i++) memcpy(o + i * st, w + i, 4); } } }
static av_unused void ff_v_chroma_10_fast(uint8_t *px, ptrdiff_t st, int a, int b, int8_t *tc) { nlc(px, st, a, b, tc, 0); }
static av_unused void ff_h_chroma_10_fast(uint8_t *px, ptrdiff_t st, int a, int b, int8_t *tc) { nlc(px, st, a, b, tc, 1); }
/* The transforms: exactly the plain ones of h264idct_template.c, 32 bit values */
#define ADD vaddq_s32
#define SUB vsubq_s32
#define SH vshrq_n_s32
static av_always_inline void t4(int32x4_t *r) { int32x4x2_t a = vtrnq_s32(r[0], r[1]), b = vtrnq_s32(r[2], r[3]);
    r[0] = vcombine_s32(vget_low_s32(a.val[0]), vget_low_s32(b.val[0])); r[1] = vcombine_s32(vget_low_s32(a.val[1]), vget_low_s32(b.val[1]));
    r[2] = vcombine_s32(vget_high_s32(a.val[0]), vget_high_s32(b.val[0])); r[3] = vcombine_s32(vget_high_s32(a.val[1]), vget_high_s32(b.val[1])); }
static av_always_inline void i4(int32x4_t *r) { const int32x4_t a = ADD(r[0], r[2]), b = SUB(r[0], r[2]), c = SUB(SH(r[1], 1), r[3]), d = ADD(r[1], SH(r[3], 1)); r[0] = ADD(a, d); r[1] = ADD(b, c); r[2] = SUB(b, c); r[3] = SUB(a, d); }
static av_unused void n_idct4(uint8_t *dst, int16_t *blk, int st) { int32_t *b = (int32_t *) blk; int32x4_t r[4]; b[0] += 32; for (int i = 0; i < 4; i++) r[i] = vld1q_s32(b + 4 * i);
    i4(r); t4(r); i4(r);
    for (int i = 0; i < 4; i++, dst += st) { const int32x4_t v = vaddw_s16(SH(r[i], 6), vld1_s16((int16_t *) dst)); vst1_u16((uint16_t *) dst, vmin_u16(vqmovun_s32(v), vdup_n_u16(1023))); }
    memset(b, 0, 64); }
static av_always_inline void i8(int32x4_t *b, int s) {   /* b[k * s] = row k */
#define B(k) b[(k) * s]
    const int32x4_t a0 = ADD(B(0), B(4)), a2 = SUB(B(0), B(4)), a4 = SUB(SH(B(2), 1), B(6)), a6 = ADD(SH(B(6), 1), B(2));
    const int32x4_t b0 = ADD(a0, a6), b2 = ADD(a2, a4), b4 = SUB(a2, a4), b6 = SUB(a0, a6);
    const int32x4_t a1 = SUB(SUB(SUB(B(5), B(3)), B(7)), SH(B(7), 1)), a3 = SUB(SUB(ADD(B(1), B(7)), B(3)), SH(B(3), 1));
    const int32x4_t a5 = ADD(ADD(SUB(B(7), B(1)), B(5)), SH(B(5), 1)), a7 = ADD(ADD(ADD(B(3), B(5)), B(1)), SH(B(1), 1));
    const int32x4_t b1 = ADD(SH(a7, 2), a1), b3 = ADD(a3, SH(a5, 2)), b5 = SUB(SH(a3, 2), a5), b7 = SUB(a7, SH(a1, 2));
    B(0) = ADD(b0, b7); B(7) = SUB(b0, b7); B(1) = ADD(b2, b5); B(6) = SUB(b2, b5); B(2) = ADD(b4, b3); B(5) = SUB(b4, b3); B(3) = ADD(b6, b1); B(4) = SUB(b6, b1);
#undef B
}
static av_unused void n_idct8(uint8_t *dst, int16_t *blk, int st) { int32_t *c = (int32_t *) blk; int32x4_t r[16]; c[0] += 32; for (int i = 0; i < 16; i++) r[i] = vld1q_s32(c + 4 * i);
    i8(r, 2); i8(r + 1, 2);
    int32x4_t q[4][4]; for (int i = 0; i < 4; i++) { q[0][i] = r[2*i]; q[1][i] = r[2*i+1]; q[2][i] = r[8+2*i]; q[3][i] = r[9+2*i]; } t4(q[0]); t4(q[1]); t4(q[2]); t4(q[3]);
    for (int i = 0; i < 4; i++) { r[2*i] = q[0][i]; r[2*i+1] = q[2][i]; r[8+2*i] = q[1][i]; r[9+2*i] = q[3][i]; }
    i8(r, 2); i8(r + 1, 2);
    for (int i = 0; i < 8; i++, dst += st) { const int16x8_t o = vld1q_s16((int16_t *) dst); vst1q_u16((uint16_t *) dst, vminq_u16(vcombine_u16(vqmovun_s32(vaddw_s16(SH(r[2*i], 6), vget_low_s16(o))), vqmovun_s32(vaddw_s16(SH(r[2*i+1], 6), vget_high_s16(o)))), vdupq_n_u16(1023))); }
    memset(c, 0, 256); }
#undef ADD
#undef SUB
#undef SH
/* Colour, four wide */
static av_always_inline void nc4(uint8_t *d, const uint8_t *s, ptrdiff_t st, int h, int x, int y, int avg) {
    const int A = (8 - x) * (8 - y), B = x * (8 - y), C = (8 - x) * y, D = x * y;
#define Q4(p) vld1_u16((const uint16_t *) (p))
#define O4(v) { uint16x4_t o = v; vst1_u16((uint16_t *) d, avg ? vrhadd_u16(o, Q4(d)) : o); }
    if (D) for (; h > 0; h--, d += st, s += st) O4(vrshr_n_u16(vmla_n_u16(vmla_n_u16(vmla_n_u16(vmul_n_u16(Q4(s), A), Q4(s + 2), B), Q4(s + st), C), Q4(s + st + 2), D), 6))
    else if (B + C) for (const ptrdiff_t e = C ? st : 2; h > 0; h--, d += st, s += st) O4(vrshr_n_u16(vmla_n_u16(vmul_n_u16(Q4(s), A), Q4(s + e), B + C), 6))
    else for (; h > 0; h--, d += st, s += st) O4(Q4(s)) }
static av_unused void ff_put_chroma4_10_fast(uint8_t *d, const uint8_t *s, ptrdiff_t st, int h, int x, int y) { nc4(d, s, st, h, x, y, 0); }
static av_unused void ff_avg_chroma4_10_fast(uint8_t *d, const uint8_t *s, ptrdiff_t st, int h, int x, int y) { nc4(d, s, st, h, x, y, 1); }
#endif
