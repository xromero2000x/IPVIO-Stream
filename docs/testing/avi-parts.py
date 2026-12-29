"""An AVI in several small parts, as programs write it over 1 GB. mkparts.py IN.avi OUT.avi SECONDS_PER_PART"""
import sys,struct,re
b=open(sys.argv[1],'rb').read(); sec=float(sys.argv[3]); U=lambda x:struct.pack('<I',x)
mv=b.index(b'movi',b.index(b'LIST',12+8+struct.unpack('<I',b[16:20])[0]))-8
end=mv+8+struct.unpack('<I',b[mv+4:mv+8])[0]; p=mv+12; ch=[]
while p+8<=end:
    i,n=b[p:p+4],struct.unpack('<I',b[p+4:p+8])[0]
    if i==b'LIST': p+=12; continue
    if re.match(rb'\d\d(dc|wb)',i): ch.append((i,b[p+8:p+8+n]))
    p+=8+n+(n&1)
idx={}; o=b.index(b'idx1',end)+8
keys=[]; 
for k in range(struct.unpack('<I',b[o-4:o])[0]//16):
    i,f,_,_=struct.unpack('<4sIII',b[o+k*16:o+k*16+16]); keys.append(bool(f&16)) if re.match(rb'\d\d(dc|wb)',i) else None
strls=[]; h=12+12
hd=b[24:12+8+struct.unpack('<I',b[16:20])[0]]
q=0; avih=None
while q<len(hd):
    i,n=hd[q:q+4],struct.unpack('<I',hd[q+4:q+8])[0]
    if i==b'avih': avih=hd[q:q+8+n]
    if i==b'LIST' and hd[q+8:q+12]==b'strl':
        r=q+12; body=b''
        while r<q+8+n:
            j,m=hd[r:r+4],struct.unpack('<I',hd[r+4:r+8])[0]
            if j in(b'strh',b'strf'): body+=hd[r:r+8+m+(m&1)]
            if j==b'strh': sc,ra=struct.unpack('<II',hd[r+28:r+36]); ss=struct.unpack('<I',hd[r+52:r+56])[0]
            r+=8+m+(m&1)
        strls.append((body,sc,ra,ss))
    q+=8+n+(n&1)
parts=[[]]; vn=0; sc,ra=strls[0][1:3]
for c,k in zip(ch,keys):
    if c[0][2:]==b'dc':
        if vn*sc/ra>=sec*len(parts): parts.append([])
        vn+=1
    parts[-1].append((c,k))
N=len(parts); hl=lambda ent: b'LIST'+U(4+len(avih)+sum(len(s[0])+20+24+16*N for s in strls))+b'hdrl'+avih+b''.join(b'LIST'+U(4+len(s[0])+32+16*N)+b'strl'+s[0]+b'indx'+U(24+16*N)+struct.pack('<HBBI4sIII',4,0,0,N,b'%02d'%i+(b'dc' if i==0 else b'wb'),0,0,0)+b''.join(struct.pack('<QII',*e) for e in ent[i]) for i,s in enumerate(strls))
ent=[[(0,0,0)]*N for _ in strls]
for turn in (0,1):
    ent2=[[] for _ in strls]; pos=0; res=b''
    for pi,pt in enumerate(parts):
        start=len(res); pre=(b'RIFF\0\0\0\0AVI '+hl(ent)) if pi==0 else b'RIFF\0\0\0\0AVIX'
        mvp=start+len(pre); d=bytearray(pre+b'LIST\0\0\0\0movi'); ix=[[] for _ in strls]; old=b''
        for (i,x),k in pt:
            s=int(i[:2]); ix[s].append((len(d)+start+8,len(x)|(0 if k else 1<<31))); old+=struct.pack('<4sIII',i,16 if k else 0,len(d)+start-mvp-8,len(x))
            d+=i+U(len(x))+x+b'\0'*(len(x)&1)
        for s,l in enumerate(ix):
            blk=b'ix%02d'%s+U(24+8*len(l))+struct.pack('<HBBI4sQI',2,0,1,len(l),b'%02d'%s+(b'dc' if s==0 else b'wb'),mvp,0)+b''.join(struct.pack('<II',a-mvp,z) for a,z in l)
            st=strls[s]; tick=sum(z&0x7fffffff for _,z in l)//st[3] if st[3] else len(l)
            ent2[s].append((len(d)+start,len(blk),tick)); d+=blk
        struct.pack_into('<I',d,len(pre)+4,len(d)-len(pre)-8)
        if pi==0: d+=b'idx1'+U(len(old))+old
        struct.pack_into('<I',d,4,len(d)-8); res+=d
    ent=ent2
open(sys.argv[2],'wb').write(res); print(sys.argv[2],N,'parts',len(res))
