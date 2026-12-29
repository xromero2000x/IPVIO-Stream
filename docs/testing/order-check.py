"""Decodes the samples written by OrderLab.kt.txt with libavcodec (PyAV). Usage: order-check.py FILE.bin ...
The time of a sample goes with it through the decoder. Good = every picture leaves the decoder later than the one before, without gaps."""
import os, struct, sys, av
for name in sys.argv[1:]:
    b = open(name, "rb").read(); p = 0; v = []
    while p + 24 <= len(b):
        i, t, us, fl, n = struct.unpack(">iiqii", b[p:p + 24]); p += 24
        if t == 2 and len(v) < 150: v.append((us, fl, b[p:p + n]))
        p += n
    low = name.lower()
    c = av.CodecContext.create(next((c for k, c in (("h264", "h264"), ("base", "h264"), ("wma", "h264"), ("div3", "msmpeg4v3"), ("mjpg", "mjpeg"), ("mjpeg", "mjpeg")) if k in low), "mpeg4"), "r")
    if c.name == "msmpeg4v3": c.width, c.height = 640, 352
    x = name.rsplit(".", 2)[0] + ".csd"
    if os.path.exists(x) and os.path.getsize(x): c.extradata = open(x, "rb").read()
    out = []; bad = 0
    for us, fl, d in v:
        k = av.Packet(d); k.pts = us; k.dts = us
        try: out += [(f.pts, f.pict_type) for f in c.decode(k)]
        except Exception: bad += 1
    try: out += [(f.pts, f.pict_type) for f in c.decode(None)]
    except Exception: pass
    ts = [a for a, _ in out]; g = [y - x for x, y in zip(ts, ts[1:])]
    print(f"{name.split('/')[-1]:44} samples {len(v)} pictures {len(ts)} bad {bad} first key {bool(v and v[0][1] & 1)} keys {sum(f & 1 for _, f, _ in v)} from {ts[0]/1e6 if ts else 0:.3f} steps ms {sorted({round(x/1000) for x in g})} back {sum(x <= 0 for x in g)}")
