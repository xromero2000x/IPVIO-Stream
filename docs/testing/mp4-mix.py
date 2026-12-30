# rearranges the chunks of an MP4: blocks of SEC seconds of video, then the audio of the same time
import sys,struct
src,dst,sec=sys.argv[1],sys.argv[2],float(sys.argv[3])
d=bytearray(open(src,'rb').read())
def boxes(a,b):
    while a<b:
        n,t=struct.unpack('>I4s',d[a:a+8]); h=8
        if n==1: n=struct.unpack('>Q',d[a+8:a+16])[0]; h=16
        yield t.decode('latin1'),a+h,a+n; a+=n
def find(a,b,*p):
    for t,x,y in boxes(a,b):
        if t==p[0]: 
            if len(p)==1: return x,y
            return find(x,y,*p[1:])
moov=find(0,len(d),'moov'); mdat=find(0,len(d),'mdat')
chunks=[]
for t,x,y in boxes(*moov):
    if t!='trak': continue
    st=find(x,y,'mdia','minf','stbl'); hd=find(x,y,'mdia','hdlr'); kind=bytes(d[hd[0]+8:hd[0]+12])
    mh=find(x,y,'mdia','mdhd')[0]; ts=struct.unpack('>I',d[mh+12:mh+16])[0]
    sz=find(*st,'stsz')[0]; u,n=struct.unpack('>II',d[sz+4:sz+12]); sizes=[u]*n if u else list(struct.unpack('>%dI'%n,d[sz+12:sz+12+4*n]))
    tt=find(*st,'stts')[0]; k=struct.unpack('>I',d[tt+4:tt+8])[0]; dur=[]
    for i in range(k): c,v=struct.unpack('>II',d[tt+8+8*i:tt+16+8*i]); dur+=[v]*c
    sc=find(*st,'stsc')[0]; k=struct.unpack('>I',d[sc+4:sc+8])[0]; rows=[struct.unpack('>III',d[sc+8+12*i:sc+20+12*i]) for i in range(k)]
    co=find(*st,'stco')[0]; m=struct.unpack('>I',d[co+4:co+8])[0]; offs=struct.unpack('>%dI'%m,d[co+8:co+8+4*m])
    s=0; tm=0; r=0
    for i in range(m):
        while r+1<len(rows) and rows[r+1][0]<=i+1: r+=1
        q=rows[r][1]; ln=sum(sizes[s:s+q]); chunks.append((int(tm/ts/sec),0 if kind==b'vide' else 1,tm/ts,offs[i],ln,co+8+4*i)); tm+=sum(dur[s:s+q]); s+=q
chunks.sort(key=lambda c:c[:3]); out=bytearray(); base=mdat[0]
for c in chunks: d[c[5]:c[5]+4]=struct.pack('>I',base+len(out)); out+=bytes(d[c[3]:c[3]+c[4]])
rest=len(d); d[mdat[0]:mdat[0]+len(out)]=out; open(dst,'wb').write(d); print(len(chunks),'chunks')
