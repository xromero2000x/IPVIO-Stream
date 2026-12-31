# How large the reserve has to be: the model of movie-ahead.py, 40 random evenings per line, start 15 s, refill 30 s.
import os, random, statistics
src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'movie-ahead.py')).read().split('random.seed(4)')[0]
exec(src)
def drops(hi, lo, every, ln):
    s = set(); x = 0
    while x < 3 * 3600:
        x += random.expovariate(1 / every); n = random.uniform(.5, 1.5) * ln; s.update(range(int(x), int(x + n))); x += n
    return lambda t: lo if t in s else hi
LINES = [('3x, 5 min dead now and then', 3, 0, 1800, 300), ('2x, 10 min at 40 % every half hour', 2, .4, 1800, 600),
         ('1.5x, 20 min at 50 % once an hour', 1.5, .5, 3600, 1200), ('1.3x, 10 min at 50 % every half hour', 1.3, .5, 1800, 600), ('3x, 20 min at 30 % once an hour', 3, .3, 3600, 1200)]
CAPS = [40, 600, 1200, 2100, 3600]
print('%-40s' % 'share of evenings without a stop / min stopped', *('%10d s' % c for c in CAPS))
for n, hi, lo, ev, ln in LINES:
    out = []
    for c in CAPS:
        random.seed(7); r = [play(drops(min(hi, 4), lo, ev, ln), c, 15, 30, True) for _ in range(40)]
        out.append('%4d%% %4.1f' % (100 * sum(x[1] == 0 for x in r) / len(r), statistics.mean(x[3] for x in r) / 60))
    print('%-46s' % n, *('%12s' % o for o in out))
