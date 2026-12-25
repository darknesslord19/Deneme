cat('Tasarımcı')
def ring(r, w): return donut(50, 50, r, r - w)
def rays(n, r0, r1, frac=.5): return many(*[sector(50, 50, r1, r0, i * 360 / n, i * 360 / n + 360 / n * frac, 3) for i in range(n)])
def blades(n, r0, gap=14):
    return cut(*[S([pol(50, 50, r0, 360 * i / n), pol(50, 50, (r0 + 56) / 2, 360 * i / n + gap * 1.6), pol(50, 50, 56, 360 * i / n + gap * 3.4)], 2.4) for i in range(n)])
def check(n, rings, r0=4):
    out = []
    for k in range(rings):
        a, b = r0 + (50 - r0) * (k / rings) ** .9, r0 + (50 - r0) * ((k + 1) / rings) ** .9
        for i in range(n):
            if (i + k) % 2 == 0: out += sector(50, 50, b, a, 360 * i / n, 360 * (i + 1) / n, 3)
    return out
def fl(n, rad, r, core, hole=0):
    return [many(*[dot(*pol(50, 50, rad, -90 + 360 * i / n), r) for i in range(n)], ell(50, 50, core))] + ([cut(dot(50, 50, hole))] if hole else [])
def petal(n, L=50, W=11, start=-90): return many(*[leaf(50, 50, L, W, start + 360 * i / n) for i in range(n)])
# row 1-2
add(P('0,6 48,40 100,44 56,58 30,100 34,54')); add(poly([pol(50, 50, [52, 16, 46, 18, 50, 14, 54, 20, 44, 16, 50, 18, 48, 15][i], -96 + i * 360 / 14) for i in range(14)]))
add(many(ell(50, 50, 17), *[S(sm([pol(50, 50, 22, a), pol(50, 50, 33, a + 14), pol(50, 50, 41, a - 4), pol(50, 50, 52, a + 10)], k=6), lambda t: 8 * (1 - t) + 1.5) for a in range(0, 360, 30)]), cut(dot(50, 50, 11)), dot(50, 50, 8))
add(star(10, 52, 24)); add(star(10, 52, 30), cut(reg(10, R=16, start=-72)))
add(ell(50, 50, 50), cut(ring(44, 2), star(4, 34, 10)), star(4, 22, 5, start=-45), cut(dot(50, 50, 5)))
add(ring(50, 5), ring(28, 3), dot(50, 50, 7)); add(ell(50, 50, 50), blades(9, 4)); add(ell(50, 50, 50), cut(dot(50, 50, 13)), blades(8, 13)); add(ell(50, 50, 50), cut(dot(50, 50, 22)), blades(7, 22))
add(many(*[poly([pol(50, 50, 16, a), pol(50, 50, 52, a + 40), pol(50, 50, 50, a + 54), pol(50, 50, 16, a + 12)]) for a in range(0, 360, 22)])); add(wavy(30, 49, 2.5, 180), cut(donut(50, 50, 40, 38.5)))
add(ring(50, 11), S([(20, 80), (80, 20)], 10, round_=False))
add(ell(50, 50, 50), cut(R(pts('38,0 38,48') + arc(52, 48, 14, 180, 90) + pts('100,62'), 6), R(pts('58,0 58,46') + arc(66, 46, 8, 180, 90) + pts('100,54'), 6)))
add(ell(50, 50, 50), cut(S([(50, 50), (4, 24)], 8), S([(50, 50), (96, 24)], 8), S([(50, 50), (50, 104)], 8)))
add(ell(50, 50, 50), cut(S(sm(pts('10,10 50,44 90,10'), k=8), 9), S(sm(pts('10,90 50,56 90,90'), k=8), 9)), dot(50, 50, 8))
add(ring(50, 6), many(*[poly(sm([pol(50, 50, 9, a), pol(50, 50, 28, a + 4), pol(50, 50, 40, a + 34)], k=8) + sm([pol(50, 50, 40, a + 34), pol(50, 50, 30, a + 50), pol(50, 50, 9, a + 44)], k=8)) for a in range(0, 360, 51)]), ring(12, 5))
add(ring(50, 2), rays(40, 6, 46), dot(50, 50, 5))
add(ring(50, 1.6), ring(34, 1.6), ring(17, 1.6)); add(ring(50, 5), ring(36, 5), dot(50, 50, 12)); add(ring(50, 8), ring(36, 4), ring(24, 4), ring(13, 3), dot(50, 50, 4))
add(ring(50, 12), ring(33, 4), ring(24, 4), ring(15, 3), dot(50, 50, 6)); add(ring(26, 7), dot(50, 50, 9), *[S([(x, 72), (x, y)], 3.5) for x, y in ((38, 88), (50, 96), (62, 108))], *[dot(x, y, 5) for x, y in ((38, 90), (50, 98), (62, 110))])
add(rays(20, 5, 50))
# row 5
add(dot(50, 26, 23), dot(24, 60, 23), dot(76, 60, 23), P('46,50 54,50 56,80 66,100 34,100 44,80')); add(ring(50, 10), ring(29, 9), dot(50, 50, 9))
add(donut(50, 62, 34, 28), drop(50, 50, 24, 50), cut(donut(50, 62, 24, 20)), drop(50, 66, 13, 28))
add(star(4, 17, 6), many(*[turn(P('50,0 58,20 50,14 42,20'), a) for a in (0, 90, 180, 270)], *[turn(P('50,16 56,32 50,28 44,32'), a) for a in (45, 135, 225, 315)]))
add(many(*[leaf(*pol(50, 50, 24, a), 26, 7, a) for a in range(0, 360, 30)], *[leaf(*pol(50, 50, 6, a + 15), 22, 6, a + 15) for a in range(0, 360, 30)], *[dot(*pol(50, 50, 40, a + 15), 4) for a in range(0, 360, 30)]))
add(many(*[reg(4, x, y, 17) for x, y in ((50, 17), (17, 50), (50, 50), (83, 50), (50, 83))]))
# row 6
add(S(sm(pts('2,62 14,48 26,56 20,66 14,58 30,50 42,62 36,68 34,60 44,48 50,34 56,48 66,60 64,68 58,62 70,50 86,58 80,66 74,56 86,48 98,62'), k=6), 3.5), S([(14, 72), (86, 72)], 3), drop(50, 36, 6, 16))
add(dot(12, 50, 11), many(*[S(sm(pts(s), k=8), lambda t: 3 + 9 * t) for s in ('18,50 50,42 74,16', '18,50 56,48 92,30', '18,50 60,50 100,50', '18,50 56,52 92,70', '18,50 50,58 74,84')]))
add(frame(rect(0, 0, 100, 100), rect(4, 4, 92, 92)), many(*[turn(leaf(50, 50, 64, 15, 0), a) for a in (45, 135, 225, 315)]), cut(*[turn(leaf(56, 50, 48, 7, 0), a) for a in (45, 135, 225, 315)]), *[reg(4, *pol(50, 50, 38, a), 11) for a in (0, 90, 180, 270)], cut(*[reg(4, *pol(50, 50, 38, a), 6) for a in (0, 90, 180, 270)]))
add(petal(8, 50, 12), cut(petal(8, 28, 4, -67.5)), dot(50, 50, 9), cut(dot(50, 50, 4)))
add(many(*[dot(*pol(50, 50, 34, a), 15) for a in range(0, 360, 60)], *[S([(50, 50), pol(50, 50, 32, a)], 9) for a in range(0, 360, 60)], ell(50, 50, 17)), cut(dot(50, 50, 8)))
add(reg(4, R=52), rect(13, 13, 74, 74), cut(check(16, 4)))
add(reg(4, R=52), rect(13, 13, 74, 74), cut(many(*[poly([pol(50, 50, r, a + r * 3), pol(50, 50, r + 9, a + r * 3 + 27), pol(50, 50, r + 9, a + r * 3 + 50), pol(50, 50, r, a + r * 3 + 23)]) for r in (4, 14, 24) for a in range(0, 360, 45)])))
add(*fl(8, 34, 15, 30), cut(*[S([(50, 50), pol(50, 50, 52, a - 67.5)], 3) for a in range(0, 360, 45)]))
add(*fl(14, 40, 9.5, 40), cut(petal(14, 36, 4.5), dot(50, 50, 6)))
add(check(36, 7, 5)); add(many(check(44, 6, 9), ell(50, 50, 6))); add(wavy(10, 46, 4), cut(petal(10, 40, 7), dot(50, 50, 5)), dot(50, 50, 3))
# row 8
add(many(*[reg(6, *pol(50, 50, 39, a), 13) for a in range(0, 360, 36)], reg(12, R=30)), cut(*[reg(6, *pol(50, 50, 23, a), 6) for a in range(0, 360, 36)], *[reg(6, *pol(50, 50, 11, a + 18), 3) for a in range(0, 360, 45)]))
add(many(*[reg(4, *pol(50, 50, 38, a), 12, a) for a in range(0, 360, 36)])); add(star(14, 52, 38), cut(star(14, 34, 25, start=-77)))
add(many(*[turn(P('50,0 60,14 50,36 40,14'), a) for a in (0, 90, 180, 270)], *[turn(P('50,12 60,28 50,42 40,28'), a) for a in (45, 135, 225, 315)]))
add(many(*[turn(P('58,42 100,20 88,40 100,50 66,48'), a) for a in (0, 90, 180, 270)], *[turn(P('58,58 80,100 60,88 50,100 52,66'), a) for a in (0, 90, 180, 270)], *[leaf(50, 50, 46, 9, a) for a in (0, 90, 180, 270)]), cut(dot(50, 50, 8)), dot(50, 50, 4))
add(P('50,0 66,50 50,100 34,50'))
# row 9 onwards: flowers
add(*fl(12, 37, 11, 36, 17)); add(petal(6, 52, 17), cut(petal(6, 36, 7)), dot(50, 50, 6))
add(many(*[dot(*pol(50, 50, 26, a), 24) for a in range(-90, 270, 72)]), cut(*[S([(50, 50), pol(50, 50, 52, a)], 3) for a in range(-54, 300, 72)], star(8, 22, 4)))
add(donut(50, 24, 22, 14), donut(76, 45, 22, 14), donut(66, 74, 22, 14), donut(34, 74, 22, 14), donut(24, 45, 22, 14), donut(50, 52, 22, 13))
add(many(*[turn(poly(sm(pts('50,46 66,28 50,0 46,26 34,30'), True, 6)), a) for a in range(0, 360, 72)], ell(50, 50, 14)), cut(dot(50, 50, 7)))
add(many(*[turn(poly(sm(pts('50,50 26,14 38,2 50,12 62,2 74,14'), True, 5)), a) for a in range(0, 360, 72)]), cut(dot(50, 50, 3), *[S([(50, 50), pol(50, 50, 30, a)], 2) for a in range(-54, 300, 72)]))
# row 10
add(petal(12, 52, 8), ell(50, 50, 12)); add(*fl(12, 39, 11.5, 38)); add(many(*[turn(drop(50, 14, 10, 34) and flipy(drop(50, 14, 10, 34), 14), a) for a in range(0, 360, 36)]), dot(50, 50, 13), cut(dot(50, 50, 4)))
add(*[sector(30, 50, r, max(0, r - 7), -90, 90) for r in (16, 29, 42, 56)])
add(many(*[turn(P('50,46 58,30 46,18 60,0 66,16 62,32 70,42 56,52'), a) for a in (0, 90, 180, 270)], ell(50, 50, 12)), cut(dot(50, 50, 5)))
add(poly(sm(pts('50,0 70,26 96,50 92,70 74,78 56,68'), k=6) + pts('58,86 68,100 32,100 42,86 44,68') + sm(pts('44,68 26,78 8,70 4,50 30,26 50,0'), k=6)))
# row 11
def stamp(f): return [frame(rect(12, 0, 76, 100), rect(16, 4, 68, 92)) if f else rect(12, 0, 76, 100), cut(*[dot(12 + 76 * i / 9, y, 3.4) for i in range(10) for y in (0, 100)], *[dot(x, 100 * i / 12, 3.4) for i in range(13) for x in (12, 88)])]
add(*stamp(False)); add(*stamp(True)); add(star(5, 52, 24), cut(star(5, 24, 11)))
add(many(*[P('%f,%f %f,%f 50,52' % (pol(50, 52, 52, a) + pol(50, 52, 21, a + 36))) for a in range(-90, 270, 72)]), frame(star(5, 52, 21, 50, 52), star(5, 46, 17, 50, 52)))
add(star(4, 52, 18)); add(many(star(4, 30, 3, 50, 56), star(4, 16, 3, 50, 56, -45), P('58,0 54,52 46,60')))
# row 12
add(star(5, 52, 27), cut(star(5, 28, 13)))
add(many(*[star(5, r, r * .42, x, y) for x, y, r in ((24, 22, 12), (62, 14, 16), (90, 36, 11), (18, 58, 15), (52, 48, 13), (80, 70, 14), (48, 84, 17))]))
add(many(star(8, 52, 10), ell(50, 50, 15)), cut(donut(50, 50, 19, 15)))
add(rect(0, 30, 100, 40), cut(*[P('%d,70 %d,30 %d,30 %d,70' % (x, x + 24, x + 36, x + 12)) for x in (-4, 22)], *[P('%d,30 %d,70 %d,70 %d,30' % (x, x + 24, x + 36, x + 12)) for x in (44, 70)]))
add(frame(rect(0, 0, 100, 100), rect(2, 2, 96, 96)), *[S([(max(0, c - 100) + 1, min(100, c) - 1), (min(100, c) - 1, max(0, c - 100) + 1)], 5, round_=False) for c in range(20, 200, 20)])
add(many(*[dot(t, t, 6.5) for t in range(4, 100, 13)], *[dot(100 - t, t, 6.5) for t in range(4, 100, 13)]))
# row 13
add(many(*[reg(4, x, y, 17) for x in (17, 50, 83) for y in (17, 50, 83)]))
add(*[S(pts(s), 6, round_=False) for s in ('0,30 48,30 48,70 16,70 16,48 32,48', '0,88 64,88 64,30 100,30', '100,48 82,48 82,70 100,70', '64,88 100,88')])
add(*[S([(x, 0), (x, 100)], 1.6) for x in (0, 33, 66, 100)], *[S([(0, y), (100, y)], 1.6) for y in (0, 33, 66, 100)])
add(*[R(wave(y, 6, 34), 6) for y in (32, 50, 68)])
add(many(*[dot(*pol(50, 50, 40, a), 11) for a in range(0, 360, 30)], ell(50, 50, 40)), cut(check(20, 4, 6)))
add(star(12, 52, 40), cut(donut(50, 50, 34, 31), *[S([pol(50, 50, 30, a), pol(50, 50, 8, a + 70)], 2) for a in range(0, 360, 24)], *[S([pol(50, 50, 30, a), pol(50, 50, 8, a - 70)], 2) for a in range(0, 360, 24)]))
