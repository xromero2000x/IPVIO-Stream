/*
 * HEVC motion compensation in NEON: 10 bit, and what FFmpeg lacks for 8 bit (the colour planes and the mean of unmoved blocks).
 * T-697, for the FFmpeg in this folder; build.sh puts it into libavcodec/arm. Results are equal to the plain code of FFmpeg to the last bit (README.md).
 *
 * This file is free software; you can redistribute it and/or modify it under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation; either version 2.1 of the License, or (at your option) any later version. It comes without any warranty.
 */
#include <arm_neon.h>
#include <string.h>
#include "libavcodec/hevc/dsp.h"
#include "libavutil/attributes.h"
#define TS MAX_PB_SIZE

static av_always_inline int16x8_t ld(const uint8_t *s, int hb) { return hb ? vld1q_s16((const int16_t *) s) : vreinterpretq_s16_u16(vmovl_u8(vld1_u8(s))); }
/* Eight results: the sum of the taps from a on, st bytes apart, >> sh. hb = 16 bit per value; bytes need no shift here */
static av_always_inline int16x8_t fir(const uint8_t *a, ptrdiff_t st, const int16_t *f, int taps, int hb, int sh) {
    int16x8_t v = ld(a, hb);
    if (!hb) { int16x8_t r = vmulq_n_s16(v, f[0]); for (int i = 1; i < taps; i++) r = vmlaq_n_s16(r, ld(a + i * st, 0), f[i]); return r; }
    int32x4_t l = vmull_n_s16(vget_low_s16(v), f[0]), h = vmull_n_s16(vget_high_s16(v), f[0]);
    for (int i = 1; i < taps; i++) { v = ld(a + i * st, 1); l = vmlal_n_s16(l, vget_low_s16(v), f[i]); h = vmlal_n_s16(h, vget_high_s16(v), f[i]); }
    return sh == 2 ? vcombine_s16(vshrn_n_s32(l, 2), vshrn_n_s32(h, 2)) : vcombine_s16(vshrn_n_s32(l, 6), vshrn_n_s32(h, 6));
}
/* memcpy, because a part of 2 or 4 values can begin anywhere: a store of 32 bits would demand an aligned place and end the app */
static av_always_inline void st16(int16_t *d, int16x8_t v, int n) {
    if (n >= 8) { vst1q_s16(d, v); return; }
    int16x4_t p = vget_low_s16(v);
    if (n >= 4) { vst1_s16(d, p); d += 4; n -= 4; p = vget_high_s16(v); }
    if (n >= 2) { const uint32_t two = vget_lane_u32(vreinterpret_u32_s16(p), 0); memcpy(d, &two, 4); }
}
static av_always_inline void st8(uint8_t *d, uint8x8_t v, int n) {
    if (n >= 8) { vst1_u8(d, v); return; }
    if (n >= 4) { const uint32_t four = vget_lane_u32(vreinterpret_u32_u8(v), 0); memcpy(d, &four, 4); d += 4; n -= 4; v = vext_u8(v, v, 4); }
    if (n >= 2) { const uint16_t two = vget_lane_u16(vreinterpret_u16_u8(v), 0); memcpy(d, &two, 2); }
}
/* mode 0 = for later (14 bit), 1 = one source, 2 = the mean of two. Never more than n values are written */
static av_always_inline void out(uint8_t *d, int16x8_t v, const int16_t *s2, int n, int mode, int hb) {
    if (mode == 0) { st16((int16_t *) d, v, n); return; }
    if (hb) {
        const int16x8_t top = vdupq_n_s16(1023), z = vdupq_n_s16(0);
        v = mode == 1 ? vrshrq_n_s16(v, 4) : vcombine_s16(vrshrn_n_s32(vaddl_s16(vget_low_s16(v), vld1_s16(s2)), 5), vrshrn_n_s32(vaddl_s16(vget_high_s16(v), vld1_s16(s2 + 4)), 5));
        st16((int16_t *) d, vminq_s16(vmaxq_s16(v, z), top), n);
    } else st8(d, mode == 1 ? vqrshrun_n_s16(v, 6) : vqrshrun_n_s16(vqaddq_s16(v, vld1q_s16(s2)), 7), n);
}
/* kind 0 = whole steps, 1 = across, 2 = down, 3 = both */
static av_always_inline void mc(uint8_t *dst, ptrdiff_t ds, const uint8_t *src, ptrdiff_t ss, const int16_t *s2, int height, int mx, int my, int width, int taps, int kind, int mode, int hb) {
    int16_t fx[8], fy[8], tmp[(64 + 7) * 64 + 8];
    const int b = taps / 2 - 1, px = 1 + hb, od = mode ? px : 2;
    for (int i = 0; i < taps; i++) { fx[i] = taps == 8 ? ff_hevc_qpel_filters[mx][i] : ff_hevc_epel_filters[mx][i]; fy[i] = taps == 8 ? ff_hevc_qpel_filters[my][i] : ff_hevc_epel_filters[my][i]; }
    for (int x = 0; x < width; x += 8) {
        const uint8_t *s = src + x * px; uint8_t *d = dst + x * od; const int16_t *q = s2 + x; const int n = width - x;
        if (kind == 3) {
            int16_t *t = tmp; s -= b * ss;
            for (int y = 0; y < height + taps - 1; y++, s += ss, t += 8) vst1q_s16(t, fir(s - b * px, px, fx, taps, hb, 2));
            t = tmp;
            for (int y = 0; y < height; y++, t += 8, d += ds, q += TS) out(d, fir((uint8_t *) t, 16, fy, taps, 1, 6), q, n, mode, hb);
        } else for (int y = 0; y < height; y++, s += ss, d += ds, q += TS)
            out(d, kind == 0 ? vshlq_s16(ld(s, hb), vdupq_n_s16(hb ? 4 : 6)) : kind == 1 ? fir(s - b * px, px, fx, taps, hb, 2) : fir(s - b * ss, ss, fy, taps, hb, 2), q, n, mode, hb);
    }
}
/* One function per kind, so the compiler leaves out what it does not need */
#define F(name, taps, kind, hb) \
static void name##_put(int16_t *d, const uint8_t *s, ptrdiff_t ss, int h, intptr_t mx, intptr_t my, int w) { mc((uint8_t *) d, 2 * TS, s, ss, NULL, h, mx, my, w, taps, kind, 0, hb); } \
static void name##_uni(uint8_t *d, ptrdiff_t ds, const uint8_t *s, ptrdiff_t ss, int h, intptr_t mx, intptr_t my, int w) { mc(d, ds, s, ss, NULL, h, mx, my, w, taps, kind, 1, hb); } \
static void name##_bi(uint8_t *d, ptrdiff_t ds, const uint8_t *s, ptrdiff_t ss, const int16_t *s2, int h, intptr_t mx, intptr_t my, int w) { mc(d, ds, s, ss, s2, h, mx, my, w, taps, kind, 2, hb); }
F(q0, 8, 0, 1) F(q1, 8, 1, 1) F(q2, 8, 2, 1) F(q3, 8, 3, 1) F(e1, 4, 1, 1) F(e2, 4, 2, 1) F(e3, 4, 3, 1)
F(p0, 4, 0, 0) F(p1, 4, 1, 0) F(p2, 4, 2, 0) F(p3, 4, 3, 0)
#define SET(t, my, mx, f) c->put_hevc_##t[i][my][mx] = f##_put; c->put_hevc_##t##_bi[i][my][mx] = f##_bi; c->put_hevc_##t##_uni[i][my][mx] = f##_uni;
void ff_hevc_mc_fast32_init(HEVCDSPContext *c, int depth);
void ff_hevc_mc_fast32_init(HEVCDSPContext *c, int depth) {
    for (int i = 0; i < 10; i++) {
        if (depth == 10) { SET(qpel,0,0,q0) SET(qpel,0,1,q1) SET(qpel,1,0,q2) SET(qpel,1,1,q3) SET(epel,0,0,q0) SET(epel,0,1,e1) SET(epel,1,0,e2) SET(epel,1,1,e3) }
        if (depth == 8) { SET(epel,0,0,p0) SET(epel,0,1,p1) SET(epel,1,0,p2) SET(epel,1,1,p3) c->put_hevc_qpel_bi[i][0][0] = p0_bi; }
    }
}
