"""Puts the fast code for 32 bit ARM into the FFmpeg sources: apply.py <ffmpeg>. Stops when the sources are not as expected (another version)."""
import os
import shutil
import sys

here, av = os.path.dirname(os.path.abspath(__file__)), os.path.join(sys.argv[1], "libavcodec")
for name in ("hevc_mc_fast32.c", "h264_fast32.h"):
    shutil.copy(os.path.join(here, name), os.path.join(av, "arm", name))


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
change("arm/h264chroma_init_arm.c",
       ("av_cold void ff_h264chroma_init_arm(", '#include "h264_fast32.h"\nav_cold void ff_h264chroma_init_arm('),
       ("    if (have_neon(cpu_flags) && !high_bit_depth) {", "    if (have_neon(cpu_flags) && bit_depth == 10) {\n        c->put_h264_chroma_pixels_tab[0] = ff_put_chroma8_10_fast32;\n"
        "        c->avg_h264_chroma_pixels_tab[0] = ff_avg_chroma8_10_fast32;\n    }\n    if (have_neon(cpu_flags) && !high_bit_depth) {"))
change("arm/h264dsp_init_arm.c",
       ("static av_cold void h264dsp_init_neon(", '#include "h264_fast32.h"\nstatic av_cold void h264dsp_init_neon('),
       ("    if (bit_depth == 8) {", "    if (bit_depth == 10) {\n        c->v_loop_filter_luma = ff_v_luma_10_fast32;\n        c->h_loop_filter_luma = ff_h_luma_10_fast32;\n    }\n    if (bit_depth == 8) {"))
A = "uint8_t *_dst, const uint8_t *restrict _src, int dstStride, int srcStride"
B = "uint8_t *_dst, pixeltmp *tmp, const uint8_t *restrict _src, int dstStride, int tmpStride, int srcStride"
heads = [("h", A), ("v", A), ("hv", B)]
change("h264qpel_template.c", *[(t, t + "    if (FAST32 && BIT_DEPTH == 10) { n8%s(_dst, _src, dstStride, srcStride, #OPNAME[0] == 'a'); return; }\\\n" % n) for n, t in
                                ((n, "static void FUNC(OPNAME ## h264_qpel8_%s_lowpass)(%s)\\\n{\\\n" % (n, a)) for n, a in heads)])
path = os.path.join(av, "h264qpel.c")
text = open(path).read()
at = text.index("#define BIT_DEPTH")
open(path, "w").write(text[:at] + """#if ARCH_ARM && HAVE_NEON
#include "arm/h264_fast32.h"
#define FAST32 1
#else
#define FAST32 0
#define n8h(d, s, ds, ss, avg)
#define n8v(d, s, ds, ss, avg)
#define n8hv(d, s, ds, ss, avg)
#endif
""" + text[at:])
