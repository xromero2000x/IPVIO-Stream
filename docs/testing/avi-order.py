# Laboratory for docs/audit/formats-remaining-2026-12-29.md, not part of the app. Needs PyAV; run in a folder with the four AVI files named below, made with ffmpeg:
# testsrc2 at 25 pictures a second, 12 s, "-c:v mpeg4 -vtag XVID" with -bf 0, 1 and 2, and "-c:v libx264 -vtag H264 -bf 2".
# what the picture part of the player shows of an AVI when the times follow the order in the file: rule of Media3 1.11.1 (more than 30 ms late = dropped,
# unless nothing was shown for 100 ms). The decoder is taken as infinitely fast.
import av,sys
av.logging.set_level(av.logging.PANIC)
def sim(name,fix=False):
    c=av.open(name); v=c.streams.video[0]; cc=v.codec_context; cc.thread_type='NONE'; out=[]; i=0
    for p in c.demux(v):
        if p.size==0: fr=cc.decode(None)
        else: p.pts=p.dts=i; i+=1; fr=cc.decode(p)
        out+= [(f.pts,f.pict_type) for f in fr]
    if fix: out=[(k,t) for k,(_,t) in enumerate(out)]
    n=len(out); clock=0.0; last=-1e9; shown=[]; 
    for pts,t in out:
        ms=pts*40
        if ms>=clock: clock=ms
        elif clock-ms>30 and clock-last<=100: continue
        last=clock; shown.append(clock)
    gaps=[b-a for a,b in zip(shown,shown[1:])]
    return n,len(shown),max(gaps),len(shown)/n*25
for f in ('avi_xvid_nob','avi_xvid_b1','avi_xvid_b2','avi_h264_b2'):
    a=sim(f+'.avi'); b=sim(f+'.avi',True); print('%-14s of %d pictures shown today %d (%.1f a second, longest pause %d ms), in the right order %d'%(f,a[0],a[1],a[3],a[2],b[1]))

# second part: the right place of each picture can be told from its kind alone, before anything is decoded
def times(types):
    "display number of each picture from its kind alone: a B picture is shown one place earlier, any other waits for the B pictures behind it"
    r=[]
    for n,t in enumerate(types):
        k=0
        if t!='B':
            while n+1+k<len(types) and types[n+1+k]=='B': k+=1
        r.append(n-1 if t=='B' else n+k)
    return r
for f in ('avi_xvid_nob','avi_xvid_b1','avi_xvid_b2'):
    c=av.open(f+'.avi'); v=c.streams.video[0]; v.codec_context.thread_type='NONE'; types=[]; out=[]; i=0
    for p in c.demux(v):
        if p.size==0: fr=v.codec_context.decode(None)
        else:
            b=bytes(p); q=b.find(b'\0\0\1\xb6'); types.append('IPBS'[b[q+4]>>6]); p.pts=p.dts=i; i+=1; fr=v.codec_context.decode(p)
        out+=[x.pts for x in fr]
    want=[0]*len(out)
    for shown,n in enumerate(out): want[n]=shown
    got=times(types); print(f,len(types),'pictures, wrong times:',sum(a!=b for a,b in zip(want,got)))
