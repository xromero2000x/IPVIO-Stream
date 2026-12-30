"""Puts the fast code for ARM into the FFmpeg sources: apply.py <ffmpeg>. HEVC: 32 bit only; H.264 with 10 bit: 32 and 64 bit (T-699). Stops when the sources are not as expected (another version)."""
import os
import shutil
import sys

here, av = os.path.dirname(os.path.abspath(__file__)), os.path.join(sys.argv[1], "libavcodec")
for name in ("hevc_mc_fast32.c", "h264_fast32.h"):
    shutil.copy(os.path.join(here, name), os.path.join(av, "arm", name))
shutil.copy(os.path.join(here, "h264_fast32.h"), os.path.join(av, "aarch64", "h264_fast32.h"))


def change(name, *pairs):
    path = os.path.join(av, name)
    text = open(path).read()
    for old, new in pairs:
        if text.count(old) != 1:
            sys.exit("%s is not as expected: %r" % (name, old[:60]))
        text = text.replace(old, new)
    open(path, "w").write(text)


change("arm/Makefile", ("arm/hevcdsp_init_neon.o       \\\n", "arm/hevcdsp_init_neon.o arm/hevc_mc_fast32.o \\\n"))
change("arm/hevcdsp_init_neon.c",
       ("av_cold void ff_hevc_dsp_init_neon(", "void ff_hevc_mc_fast32_init(HEVCDSPContext *c, int depth);\nav_cold void ff_hevc_dsp_init_neon("),
       ("        c->idct[3] = ff_hevc_idct_32x32_10_neon;\n    }\n", "        c->idct[3] = ff_hevc_idct_32x32_10_neon;\n    }\n    ff_hevc_mc_fast32_init(c, bit_depth);\n"))
INCLUDE = '#include "h264_fast32.h"\n'
COLOR = """    if (have_neon(cpu_flags) && bit_depth == 10) {
        c->put_h264_chroma_pixels_tab[0] = ff_put_chroma8_10_fast32;
        c->avg_h264_chroma_pixels_tab[0] = ff_avg_chroma8_10_fast32;
        c->put_h264_chroma_pixels_tab[1] = ff_put_chroma4_10_fast;
        c->avg_h264_chroma_pixels_tab[1] = ff_avg_chroma4_10_fast;
    }
"""
EDGES = """        c->v_loop_filter_luma = ff_v_luma_10_fast32;
        c->h_loop_filter_luma = ff_h_luma_10_fast32;
"""
for arch, heads in (("arm", "av_cold void ff_h264chroma_init_arm("), ("aarch64", "av_cold void ff_h264chroma_init_aarch64(")):
    old = "    if (have_neon(cpu_flags) && !high_bit_depth) {"
    change("%s/h264chroma_init_%s.c" % (arch, arch), (heads, INCLUDE + heads), (old, COLOR + old))
change("arm/h264dsp_init_arm.c",
       ("static av_cold void h264dsp_init_neon(", INCLUDE + "static av_cold void h264dsp_init_neon("),
       ("    if (bit_depth == 8) {", "    if (bit_depth == 10) {\n" + EDGES + "        c->v_loop_filter_chroma = ff_v_chroma_10_fast;\n"
        "        if (chroma_format_idc <= 1)\n            c->h_loop_filter_chroma = ff_h_chroma_10_fast;\n    }\n    if (bit_depth == 8) {"))
# 64 bit has the edges of the colours already
change("aarch64/h264dsp_init_aarch64.c",
       ("av_cold void ff_h264dsp_init_aarch64(", INCLUDE + "av_cold void ff_h264dsp_init_aarch64("),
       ("bit_depth == 10) {\n", "bit_depth == 10) {\n" + EDGES))
START = "    int i;\n    pixel *dst = (pixel*)_dst;\n    dctcoef *block = (dctcoef*)_block;\n"
SHIFT = "    stride >>= sizeof(pixel)-1;\n\n"
change("h264idct_template.c", *[(START + SHIFT + first, START + "    if (FAST32 && BIT_DEPTH == 10) { %s(_dst, _block, stride); return; }\n" % fast + SHIFT + first)
                                for first, fast in (("    block[0] += 1 << 5;", "n_idct4"), ("    block[0] += 32;", "n_idct8"))])
A = "uint8_t *_dst, const uint8_t *restrict _src, int dstStride, int srcStride"
B = "uint8_t *_dst, pixeltmp *tmp, const uint8_t *restrict _src, int dstStride, int tmpStride, int srcStride"
heads = [("h", A), ("v", A), ("hv", B)]
change("h264qpel_template.c", *[(t, t + "    if (FAST32 && BIT_DEPTH == 10) { n8%s(_dst, _src, dstStride, srcStride, #OPNAME[0] == 'a'); return; }\\\n" % n) for n, t in
                                ((n, "static void FUNC(OPNAME ## h264_qpel8_%s_lowpass)(%s)\\\n{\\\n" % (n, a)) for n, a in heads)])
CHOICE = """#if ARCH_ARM && HAVE_NEON
#include "arm/h264_fast32.h"
#define FAST32 1
#elif ARCH_AARCH64 && HAVE_NEON
#include "aarch64/h264_fast32.h"
#define FAST32 1
#else
#define FAST32 0
%s#endif
"""
for name, plain in (("h264qpel.c", ("n8h(d, s, ds, ss, avg)", "n8v(d, s, ds, ss, avg)", "n8hv(d, s, ds, ss, avg)")), ("h264idct.c", ("n_idct4(d, b, st)", "n_idct8(d, b, st)"))):
    path = os.path.join(av, name)
    text = open(path).read()
    at = text.index("#define BIT_DEPTH")
    open(path, "w").write(text[:at] + '#include "config.h"\n' + CHOICE % "".join("#define %s\n" % p for p in plain) + text[at:])
