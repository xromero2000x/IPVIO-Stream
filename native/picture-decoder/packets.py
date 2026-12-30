"""Writes the packets of a film for check.c: packets.py <film> <kind as in decoder.c> <out>. Needs PyAV."""
import struct
import sys

import av

kind = int(sys.argv[2])
film = av.open(sys.argv[1])
stream = film.streams.audio[0] if 9 <= kind <= 11 else film.streams.video[0]
codec = stream.codec_context
extra = b"" if kind == 12 else codec.extradata or b""  # HEVC: the packets carry it
a, b = (codec.channels, codec.sample_rate) if 9 <= kind <= 11 else (codec.width, codec.height)
align = struct.unpack("<H", open(sys.argv[1], "rb").read(8192).split(b"auds")[1].split(b"strf")[1][16:18])[0] if 9 <= kind <= 11 else 0
# As the player gives them: start marks instead of lengths
marks = av.bitstream.BitStreamFilterContext({8: "h264_mp4toannexb", 12: "hevc_mp4toannexb"}[kind], stream) if kind in (8, 12) else None
with open(sys.argv[3], "wb") as out:
    out.write(struct.pack("<6i", kind, a, b, align, codec.bit_rate or 0, len(extra)) + extra)
    n = 0
    for p in film.demux(stream):
        if not p.size:
            continue
        for q in marks.filter(p) if marks else [p]:
            out.write(struct.pack("<2i", q.size, n) + bytes(q))
            n += 1
