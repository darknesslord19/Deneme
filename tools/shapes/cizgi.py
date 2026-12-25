# ---------------- Çizgiler
cat('Çizgiler')
def hl(x0, x1, w, y=50): return rect(x0, y - w / 2, x1 - x0, w)
def tip(x, d=1, L_=12, w=6, y=50): return P('%f,%f %f,%f %f,%f' % (x, y, x - d * L_, y - w / 2, x - d * L_, y + w / 2))
def dashes(seq, w=2.2): return many(*[hl(a, b, w) for a, b in seq])
# 1
add(dashes([(i * 21, i * 21 + 14) for i in range(5)])); add(dashes([s for i in range(4) for s in ((i * 27, i * 27 + 14), (i * 27 + 19, i * 27 + 22))] )); add(dashes([(i * 10.4, i * 10.4 + 5) for i in range(10)]))
add(many(hl(0, 90, 2.2), tip(100, 1, 16, 7))); add(many(hl(0, 90, 1.2), tip(100, 1, 14, 5))); add(many(hl(10, 90, 2), tip(0, -1, 16, 7), tip(100, 1, 16, 7)))
# 2
add(many(hl(8, 92, 1.2), P('0,50 14,47 9,50 14,53'), P('100,50 86,47 91,50 86,53')))
add(dashes([(i * 14, i * 14 + 7) for i in range(6)]), tip(100, 1, 11, 6)); add(dashes([(14 + i * 14, 21 + i * 14) for i in range(5)]), tip(0, -1, 11, 6), tip(100, 1, 11, 6))
add(many(hl(6, 94, 1.6), tip(0, -1, 9, 5), tip(100, 1, 9, 5))); add(many(hl(10, 90, 2.2), hl(0, 11, 4), hl(89, 100, 4))); add(hl(0, 100, 2, 46), hl(0, 100, 2, 54))
# 3
add(hl(0, 100, 12, 41), hl(0, 100, 12, 59)); add(S([(0, 50), (28, 49.4), (64, 49.4), (100, 50)], 2.2, False, False)); add(R(sm(pts('0,58 34,54 66,48 100,40'), k=10), lambda t: .6 + 3.6 * math.sin(pi * t)))
add(R(sm(pts('0,56 30,46 62,43 100,48'), k=10), lambda t: .6 + 3.8 * math.sin(pi * t)))
add(*[R(sm(pts(s), k=14), lambda t: 9 * (1 - t) + .8) for s in ('10,100 20,44 46,14 86,2', '40,100 46,66 66,40 96,32')])
add(S([(36, 2), (68, 98)], 1.4), S([(2, 64), (98, 36)], 1.4))
# 4
add(S([p for i in range(161) for t in [i / 160] for p in [(t * 100 + 7 * math.sin(t * 8 * pi), 50 + 7 * (math.cos(t * 8 * pi) - 1))]], 1.6), hl(0, 100, 1.4))
add(S(sm(pts('0,60 20,46 42,44 48,54 34,62 26,52 44,40 66,44 60,56 46,52 62,42 80,44 100,38'), k=10), 1.3))
add(R(sm(pts('0,54 40,49 100,47'), k=14), lambda t: 3.6 * (1 - t) + .6)); add(R(sm(pts('0,48 40,44 100,44'), k=14), lambda t: 3.2 * (1 - t) + .5), R(sm(pts('8,56 50,52 96,53'), k=14), lambda t: 2.6 * (1 - t) + .4))
add(S(zig(50, 1.6, 2.5), 1)); add(R(sm(pts('2,98 18,54 44,26 98,4'), k=16), lambda t: 3 * (1 - t) + .6))

# ---------------- Desenler
cat('Desenler')
def lines_(n, w, a=0, b=100): return many(*[rect(a, a + (b - a - w) * i / (n - 1), b - a, w) for i in range(n)])
def mesh_(n, m, w): return [many(*[rect((100 - w) * i / n, 0, w, 100) for i in range(n + 1)]), many(*[rect(0, (100 - w) * j / m, 100, w) for j in range(m + 1)])]
def grd(cols, rows, f): return many(*[f(100 * (i + .5) / cols, 100 * (j + .5) / rows, 100 / cols, i, j) for i in range(cols) for j in range(rows)])
# 1
add(*mesh_(9, 9, 1.2)); add(*mesh_(13, 13, .9)); add(*mesh_(4, 4, .8))
add(*[S([(x, 0), (x, 100)], 7) for x in (20, 50, 80)], *[S([(0, y), (100, y)], 7) for y in (20, 50, 80)])
add(*[many(*[rect(i * 19.6, j * 19.6 + k * 5, 1.2, 3) for i in range(6) for j in range(5) for k in range(4)], *[rect(i * 19.6 + k * 5, j * 19.6, 3, 1.2) for i in range(5) for j in range(6) for k in range(4)])])
add(grd(6, 8, lambda x, y, s, i, j: ell(x, y * .99, 3.6, 3.6, 10)))
# 2
add(grd(4, 4, lambda x, y, s, i, j: dot(x, y, 8))); add(grd(11, 11, lambda x, y, s, i, j: ell(x, y, 2, 2, 8))); add(grd(5, 6, lambda x, y, s, i, j: reg(4, x, y, 5)))
add(grd(6, 6, lambda x, y, s, i, j: rect(x - s / 2, y - s / 2, s, s) if (i + j) % 2 == 0 else []))
add(many(*[rect(26 + 8 * i, 8 * j, 8, 8) for i in range(6) for j in range(12) if (i + j) % 2 == 0]))
add(grd(3, 3, lambda x, y, s, i, j: many(rect(x - 10, y - 3.5, 20, 7), rect(x - 3.5, y - 10, 7, 20))))
# 3
def cross_(x, y, angles, r, w): return many(*[S([pol(x, y, r, a), pol(x, y, r, a + 180)], w) for a in angles])
add(grd(4, 4, lambda x, y, s, i, j: cross_(x, y, (45, 135), 8, 2))); add(grd(4, 4, lambda x, y, s, i, j: cross_(x, y, (90, 30, 150), 9, 1.5)))
def diag_(step, w, both_=False):
    out = []
    for c in range(step, 200, step):
        out += S([(max(0, c - 100), min(100, c)), (min(100, c), max(0, c - 100))], w, False, False)
        if both_: out += S([(max(0, c - 100), 100 - min(100, c)), (min(100, c), 100 - max(0, c - 100))], w, False, False)
    return out
add(diag_(14, 1.4)); add(diag_(14, 1.1, True)); add(*[many(*[rect(x, 0, 1.6, 100) for x in range(0, 101, 14)])])
add(many(*[rect(i * 7.1, 50 - h - 12 * math.sin(i * .9), 1.3, 2 * h) for i, h in enumerate([20, 46, 38, 44, 30, 48, 24, 40, 34, 28, 44, 36, 46, 30, 42])]))
# 4
add(*[S(wave(y, 7, 40), 2.2) for y in (12, 38, 62, 88)]); add(*[S(wave(y, 3.5, 25), 1.6) for y in (6, 24, 42, 58, 76, 94)])
add(*[S([(x + 4 * math.sin(t / 100 * 6 * pi), t) for t in range(0, 101, 2)], 1.4) for x in range(6, 100, 13)])
add(*[R([(x + 5 * math.sin(t / 100 * 5 * pi) + (50 - t) * .25, t) for t in range(0, 101, 2)], 7) for x in (10, 30, 50, 70, 90)])
add(*[R(wave(y, 7, 66), 16) for y in (18, 50, 82)]); add(*[S(zig(y, 7, 14.3), 2.2) for y in (12, 38, 62, 88)])
# 5
add(*[S(zig(y, 4, 9.1), 1.4) for y in (6, 28, 50, 72, 94)])
def rough(seed, ys, w, amp):
    out = []
    for k, y in enumerate(ys):
        r = random.Random(seed + k)
        out += S(sm([(x, y + r.uniform(-amp, amp)) for x in range(0, 101, 12)] , False, 6), w)
    return out
add(rough(3, range(8, 96, 17), 1.3, 9)); add(rough(20, range(6, 98, 12), 1.1, 4))
def qc(cx, cy, r, q, w): return S(arc(cx, cy, r, q * 90, q * 90 + 90, 8), w, False, False)
def truchet(seed, n, w):
    r = random.Random(seed); s = 100 / n; out = []
    for i in range(n):
        for j in range(n):
            x, y = i * s, j * s
            if r.random() < .5: out += qc(x, y, s / 2, 0, w) + qc(x + s, y + s, s / 2, 2, w)
            else: out += qc(x + s, y, s / 2, 1, w) + qc(x, y + s, s / 2, 3, w)
    return out
add(truchet(7, 5, 7)); add(truchet(11, 7, 1.8)); add(R(sm(pts('90,6 24,8 14,22 30,32 72,34 86,46 72,58 28,58 14,72 24,86 88,90'), k=10), 13))
# 6
add(*[S(arc(x + (10 if j % 2 else 0), 16 + j * 17, 10, 180, 360, 10), 1.4) for j in range(6) for x in range(10, 91, 20)])
add(grd(4, 4, lambda x, y, s, i, j: reg(3, x, y, 13, -90 if (i + j) % 2 == 0 else 90)))
add(many(*[B(s, 6) for s in ('12,2 26,8 28,24 4,24', '56,6 70,4 68,20 56,18', '86,22 98,26 96,40 84,36', '36,34 54,36 58,52 44,68 34,50', '80,52 96,56 92,70 78,68', '8,62 18,68 16,78 4,72', '60,76 76,74 78,88 66,96', '36,84 46,86 44,96 34,94')], *[dot(x, y, 2.6) for x, y in ((40, 8), (6, 44), (72, 40), (24, 92), (90, 90), (26, 40))]))
def tld(x, y, a=0, k=1): return turn(S(sm([(x - 11 * k, y + 3 * k), (x - 4 * k, y - 4 * k), (x + 4 * k, y + 4 * k), (x + 11 * k, y - 3 * k)], False, 8), 4.5 * k), a, x, y)
add(many(*[tld(x, y) for x, y in ((20, 22), (72, 18), (30, 50), (82, 52), (18, 80), (66, 82))]))
add(many(donut(30, 26, 16, 8), tld(72, 22, 35), tld(36, 58, 5, 1.6), tld(74, 76, 40, 1.4)))
add(*[S([pol(x, y, 1 + i * .28, i * 17) for i in range(36)], 1.4) for x, y in ((18, 20), (76, 12), (48, 54), (90, 48), (16, 80), (68, 84))])
# 7
def conf(seed):
    r = random.Random(seed); out = []
    for i in range(3):
        for j in range(4):
            x, y = 14 + 36 * i + r.uniform(-7, 7), 10 + 26 * j + r.uniform(-6, 6)
            out += dot(x, y, 4) if (i + j) % 3 == 0 else turn(rr(x - 9, y - 2.4, 18, 4.8, 2.4), r.uniform(0, 180), x, y)
    return out
add(conf(5))
add(*[S([(x + 7 * math.sin(t / 100 * 3 * pi), t) for t in range(0, 101, 2)], 2.2) for x in (48, 62)], many(*[spark(x, y, r) for x, y, r in ((12, 12, 9), (20, 56, 7), (88, 34, 6), (90, 74, 9))], dot(18, 84, 2.5), dot(80, 8, 3)))
add(R(sm(pts('90,10 14,6 44,26 80,40 56,52 18,72 30,92 90,88'), k=12), 14))
