# film of 110 min; 1 s steps; line(t) = share of the bitrate; cap = seconds of film the store holds
import random
D=110*60
def play(line,cap,start,refill,keep):
    a=0.0;got=0.0;p=0;wait=True;need=start;st=[];w=0;first=0;t=0;load=True
    while p<D and t<6*3600:
        if not keep:
            if a>=cap: load=False
            elif a<cap/2: load=True
        if load and got<D:
            n=min(line(t),cap-a if a<cap else 0,D-got); a+=max(0,n); got+=max(0,n)
        t+=1
        if wait:
            w+=1
            if a>=min(need,cap)-1e-6 or got>=D-1e-6:
                if first==0: first=w
                else: st.append(w)
                wait=False;w=0
        else:
            if a>=1-1e-6 or got>=D-1e-6: a-=1;p+=1
            else: wait=True;need=refill
    return first,len(st),sum(st)/max(1,len(st)),(sum(st))
random.seed(4)
def drops(hi,lo,every,ln):
    marks=[];x=0
    while x<6*3600: x+=random.expovariate(1/every); n=random.uniform(.5,1.5)*ln; marks.append((x,x+n)); x+=n
    s=set(); [s.update(range(int(a),int(b))) for a,b in marks]
    return lambda t: lo if t in s else hi
L=[('3x steady',lambda t:3.0),('3x, gaps of 60 s every 5 min',drops(3,0,300,60)),('2x, 60 s at 30% every 4 min',drops(2,.3,240,60)),('1.3x, 90 s at 50% every 5 min',drops(1.3,.5,300,90)),('95%',lambda t:.95),('85%',lambda t:.85),('75%',lambda t:.75)]
S=[('today, 2 GB TV',40,1.25,10,False),('continuous, memory 40 s, start 15',40,15,20,True),('disk 600 MB, start 15, refill 30',600,15,30,True),('disk 600 MB, start 30, refill 60',600,30,60,True),('disk 600 MB, start 60, refill 120',600,60,120,True)]
for n,l in L:
    print(n)
    for s in S:
        f,k,m,tot=play(l,*s[1:]); print('   %-36s start %4d s  stops %3d  mean %3.0f s  total %4.1f min'%(s[0],f,k,m,tot/60))
