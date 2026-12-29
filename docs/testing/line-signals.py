# Compares four ways to notice a slow line over 30 days. A model with assumed numbers, not a measurement.
# 3 hours a day from 19:00: two hours of channels (20 min each), then a film. Versions: Full HD 8, HD 4, SD 2 Mbit/s (varying).
import random, multiprocessing as mp
RATE=[8.0,4.0,2.0]
LINES={'ADSL 3':lambda d,t,r:3,'ADSL 6':lambda d,t,r:6,'ADSL 12':lambda d,t,r:12,'fibre':lambda d,t,r:100,
 'fibre, provider slow on 1 evening of 5':lambda d,t,r:5 if d%5==4 and t<7200 else 100,
 'fibre, short Wi-Fi gaps':lambda d,t,r:0 if (t+d*97)%1700<9 else 60,
 'ADSL 10, half when shared':lambda d,t,r:5 if (t//2700+d)%2 else 10,
 'ADSL 6, fibre from day 15':lambda d,t,r:6 if d<15 else 100}
# lines that were not used to choose the rule
CHECK={'ADSL 4.5':lambda d,t,r:4.5,'VDSL 9':lambda d,t,r:9,'VDSL 9, gaps of 3 to 20 s':lambda d,t,r:0 if (t*7919+d)%2300<3+(t//2300*5)%18 and (t%2300)<20 else 9,
 'mobile 2 to 14, changes every 5 min':lambda d,t,r:random.Random(d*1000+t//300).choice([2,4,7,10,14]),
 'fibre, slow from 20:30 to 21:30':lambda d,t,r:6 if 5400<=t<9000 else 80,'fibre, provider sends 12 at most':lambda d,t,r:12,
 'fibre, one gap of 40 s an evening':lambda d,t,r:0 if 3000<=t-d*60<3040 else 80,'ADSL 7, Wi-Fi gaps':lambda d,t,r:0 if (t+d*31)%900<6 else 7}
LINES.update(CHECK)
def run(a):
    line,policy=a; rnd=random.Random(7); f=LINES[line]
    seen=None
    cap=0; until=-1; back=1; tried=None; ncut=0; stall=0; low=0; total=0; changes=0
    last=[]  # results of the last measurements, for the fixed thresholds
    for d in range(30):
        if policy=='playlist':   # once a day; the server may be slow to make the list
            v=min(f(d,0,rnd),60)*rnd.choice([1,1,.6,.3,.1]); cap=2 if v<3 else 1 if v<10 else 0
        if policy=='app':   # LineLogic.daily
            if tried is not None and tried<d: tried=None; back=1
            if cap and d>=until: cap-=1; until=d+back; tried=d; changes+=1
        if policy in('stalls','reserve','trend','empty') and cap and d>=until: cap-=1; until=d+back; changes+=1; tried=d
        if policy in('trend','empty') and tried is not None and d>tried: back=1; tried=None   # the better version held for an evening
        t=0
        while t<10800:
            film=t>=7200; n=1200 if not film else 3600; ver=cap; buf=0.0; play=False; hist=[]; cuts=[]; armed=False; ran=False; got=0.0; act=0; ok=True; full=False
            fac=rnd.choice([.8,1,1.2]); ph=rnd.random()*60
            for s in range(n):
                br=RATE[ver]*fac*(1.25 if ((s+ph)%60)<20 else .875); c=f(d,t+s,rnd)
                room=60 if film else 5+ (3 if s<3 else 0)
                if film:
                    if buf>=room: full=True
                    if full and buf<30: full=False
                    inn=0 if full else c/br
                else: inn=min(c/br,1.0) if s>=3 else min(c/br,3.0)
                buf+=inn; loading=not(film and full)
                if play:
                    buf-=1
                    if buf<0: buf=0; play=False; ncut+=1; cuts+=[s] if policy=='stalls' else []
                else:
                    if s>3: stall+=1
                    if buf>=(1.5 if s<10 else 5): play=True
                # truth: the best version the line carries now
                fit=next((i for i,r in enumerate(RATE) if r*fac*1.05<=c),2) if c>0 else ver
                if ver>fit: low+=1
                total+=1
                if policy=='speed' and loading and s>3:
                    got+=inn*br; act+=1
                    if act==60: last=(last+[got/60])[-3:]; got=0; act=0
                    if len(last)==3 and act==0:
                        m=sorted(last)[1]; nc=2 if m<3 else 1 if m<10 else 0
                        if nc!=cap: cap=nc; changes+=1; last=[]
                if policy=='stalls':
                    cuts=[x for x in cuts if s-x<120]
                    if len(cuts)>=3 and ver<2:
                        ver+=1; cuts=[]; changes+=1
                        if ver>cap: back=min(back*2,8) if until>=0 and d<=until+1 else 1; cap=ver; until=d+back
                if policy=='reserve' and loading and s>3:
                    hist.append(inn); hist=hist[-20:] if not film else hist[-20:]
                    if len(hist)==20:
                        r=sum(hist)/20
                        gap=sum(1 for x in hist if x<.05)   # nothing at all: a gap, not a slow line
                        if r<.93 and gap<4 and buf<12 and ver<2:
                            ver+=1; hist=[]; changes+=1
                            if ver>cap: back=min(back*2,8) if until>=0 and d<=until+1 else 1; cap=ver; until=d+back
                        elif film and r>2.6 and cap and ver==cap and s%60==0: cap-=1; changes+=1; hist=[]; back=1
                if policy=='trend' and loading and s>3:
                    hist.append(inn); hist=hist[-30:]
                    if len(hist)==30:
                        th=[sum(hist[i:i+10])/10 for i in (0,10,20)]
                        if max(th)<.96 and sum(hist)/30<.93 and ver<2:   # too little in every part of the time: slow; a gap hits one part
                            ver+=1; hist=[]; changes+=1
                            if ver>cap:
                                back=min(back*2,8) if tried==d else 1; tried=None; cap=ver; until=d+back
                        elif film and cap and ver==cap and min(th)>2.6: cap-=1; changes+=1; hist=[]; back=1   # the next title takes the better version
                if policy=='empty' and s>3:
                    if loading: hist.append(inn); hist=hist[-30:]
                    if play and buf>=2.5: armed=True
                    if armed and (buf<1.5 or not play):   # the reserve runs out: one event, until it was filled again
                        armed=False
                        gap=min(hist[-10:],default=1)<.05   # nothing at all arrived: a gap, says nothing about the speed
                        th=[sum(hist[i:i+10])/10 for i in (0,10,20)] if len(hist)==30 else [1]
                        if not gap: cuts=[x for x in cuts if s-x<600]+[s]
                        if not gap and ver<2 and (max(th)<.96 or len(cuts)>=3):
                            ver+=1; cuts=[]; hist=[]; changes+=1
                            if ver>cap: back=min(back*2,8) if tried==d else 1; tried=None; cap=ver; until=d+back
                    if film and cap and ver==cap and len(hist)==30 and min(sum(hist[i:i+10])/10 for i in (0,10,20))>2.6: cap-=1; changes+=1; hist=[]; back=1
                if policy=='app' and s>3:   # ReserveWatch and LineLogic.tooSlow / plenty; versions 0, 1, 2 = Full HD, HD, SD
                    if loading: hist.append(inn); hist=hist[-60:]
                    th=[sum(hist[-10:])/10,sum(hist[-20:-10])/10,sum(hist[-30:-20])/10] if len(hist)>=30 else [sum(hist[-10:])/10,sum(hist[-20:-10])/10] if len(hist)>=20 else []
                    stopped=ran and not play; ran=play
                    lowr=stopped or (armed and buf<1.5)
                    if play and buf>=2.5: armed=True
                    v=''
                    if lowr and loading:
                        counts=armed or stopped; armed=False; run_=mx=0
                        for x in hist[-10:]: run_=run_+1 if x<.05 else 0; mx=max(mx,run_)
                        if len(th)>=(2 if stopped else 3) and all(.05<x<.95 for x in th): v='steady'; cuts=[]; hist=[]
                        elif counts and mx<3 and not(cuts and s-cuts[-1]<10):
                            cuts=[x for x in cuts if s-x<=600]+[s]
                            if len(cuts)>=3: v='again'; cuts=[]
                    elif len(th)==3 and min(th)>2.6:
                        hist=[]
                        if film and cap and ver<=cap: cap-=1; back=1; seen=None; changes+=1
                    if v and ver<2:
                        ver+=1; changes+=1; hist=[]; armed=False; ran=False; key=(d,t)
                        if ver>cap:
                            if tried==d: back=min(back*2,8); cap=ver; until=d+back; tried=None
                            else:
                                fresh=seen and d-seen[0]<=1; o=seen
                                if not(fresh and (ver<=o[1] if o[2]==key else ver<o[1])): seen=(d,ver,key)
                                if fresh and o[2]!=key and min(ver,o[1])>cap: cap=min(ver,o[1]); until=d+1; back=1; tried=None
            t+=n
    h=total/3600; return line,policy,stall/60/h,100*low/total,changes,ncut/h
def lines():
    g=random.Random(2026); out={}
    for i in range(40):
        a=round(2*(60**g.random()),1); kind=g.choice(['steady','steady','evening','gaps','shared']); b=g.uniform(.3,.8); h=g.randrange(9000); n=g.randrange(600,4000); k=g.randrange(3,30)
        out[f'{i:02} {a} {kind}']={'steady':lambda d,t,r,a=a:a,'evening':lambda d,t,r,a=a,b=b,h=h:a*b if h<=t<h+3600 else a,'gaps':lambda d,t,r,a=a,n=n,k=k:0 if (t+d*131)%n<k else a,
            'shared':lambda d,t,r,a=a,b=b,n=n:a*b if (t//n+d)%3==0 else a}[kind]
    return out
RAND=lines(); LINES.update(RAND)
if __name__=='__main__':
    P=['none','speed','playlist','stalls','reserve','trend','empty','app']
    names=list(LINES)
    with mp.Pool(4) as p: R=p.map(run,[(l,q) for l in names for q in P],4)
    D={(x[0],x[1]):x for x in R}
    print('app: waiting min/h | cuts/h | too low % | changes')
    for l in names:
        if l not in RAND: x=D[l,'app']; print(f'{l:42}{x[2]:.1f} | {x[5]:.1f} | {x[3]:.0f} | {x[4]}')
    for name,part in (('named lines',[l for l in names if l not in RAND]),('40 random lines',list(RAND))):
        for q in P: r=[D[l,q] for l in part]; print(f'{name:16}{q:9} waiting {sum(x[2] for x in r)/len(r):.2f} | cuts {sum(x[5] for x in r)/len(r):.1f} | worst {max(x[5] for x in r):.0f} | too low {sum(x[3] for x in r)/len(r):.0f} % | changes {sum(x[4] for x in r)/len(r):.0f}')
