"""Writes ShapeLibrary.java: the categorised shape library. Pieces are polygons;
   each '+' piece is joined, each '-' piece cut out. `python3 tools/shapelib.py preview.svg` draws them all."""
import math, random, sys
pi = math.pi
CATS = []

def cat(name):
    CATS.append((name, []))

def add(*parts):
    parts = [p if isinstance(p, tuple) and p[0] in ('+', '-') else ('+', p) for p in parts]
    CATS[-1][1].append(parts)

def cut(p): return ('-', p)

def area(p): return sum(p[i][0] * p[(i + 1) % len(p)][1] - p[(i + 1) % len(p)][0] * p[i][1] for i in range(len(p)))
def cw(p): return p if area(p) > 0 else p[::-1]
def poly(*pts): return [cw(list(pts))]
def many(*groups): return [r for g in groups for r in g]        # pieces that do not overlap, as one part
def ell(x, y, rx, ry=None, n=48):
    ry = rx if ry is None else ry
    return poly(*[(x + rx * math.cos(2 * pi * i / n), y + ry * math.sin(2 * pi * i / n)) for i in range(n)])
def rect(x, y, w, h): return poly((x, y), (x + w, y), (x + w, y + h), (x, y + h))
def rr(x, y, w, h, r):
    r = min(r, w / 2, h / 2); pts = []
    for cx, cy, a in ((x + w - r, y + r, -90), (x + w - r, y + h - r, 0), (x + r, y + h - r, 90), (x + r, y + r, 180)):
        pts += [(cx + r * math.cos(math.radians(a + 90 * i / 8)), cy + r * math.sin(math.radians(a + 90 * i / 8))) for i in range(9)]
    return poly(*pts)
def reg(n, R, start=-90, x=0, y=0):
    return poly(*[(x + R * math.cos(math.radians(start + 360 * i / n)), y + R * math.sin(math.radians(start + 360 * i / n))) for i in range(n)])
def star(n, R, r, start=-90, x=0, y=0):
    return poly(*[(x + (R if i % 2 == 0 else r) * math.cos(math.radians(start + 180 * i / n)),
                   y + (R if i % 2 == 0 else r) * math.sin(math.radians(start + 180 * i / n))) for i in range(2 * n)])
def polar(f, n=180):
    return poly(*[(f(2 * pi * i / n) * math.cos(2 * pi * i / n - pi / 2), f(2 * pi * i / n) * math.sin(2 * pi * i / n - pi / 2)) for i in range(n)])
def line(pts, w):
    """A thick open line as one outline."""
    L, R = [], []
    for i, (x, y) in enumerate(pts):
        a, b = pts[max(0, i - 1)], pts[min(len(pts) - 1, i + 1)]
        dx, dy = b[0] - a[0], b[1] - a[1]; n = math.hypot(dx, dy) or 1
        k = w(i / (len(pts) - 1)) if callable(w) else w
        L.append((x - dy / n * k / 2, y + dx / n * k / 2)); R.append((x + dy / n * k / 2, y - dx / n * k / 2))
    return poly(*(L + R[::-1]))
def arc(x, y, R, a, b, n=40):
    return [(x + R * math.cos(math.radians(a + (b - a) * i / n)), y + R * math.sin(math.radians(a + (b - a) * i / n))) for i in range(n + 1)]
def sector(x, y, R, r, a, b):
    return poly(*(arc(x, y, R, a, b) + (arc(x, y, r, b, a) if r > 0 else [(x, y)])))
def fn(f, x0, x1, n=80): return [(x0 + (x1 - x0) * i / n, f(x0 + (x1 - x0) * i / n)) for i in range(n + 1)]
def turn(p, deg, x=0, y=0):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [[(x + (a - x) * c - (b - y) * s, y + (a - x) * s + (b - y) * c) for a, b in r] for r in p]
def flip(p, sx=-1, sy=1): return [cw([(a * sx, b * sy) for a, b in r]) for r in p]
def move(p, dx, dy): return [[(a + dx, b + dy) for a, b in r] for r in p]
def leaf(x, y, L, W, deg):
    pts = [(x + L * t, y - W * math.sin(pi * t)) for t in [i / 14 for i in range(15)]]
    pts += [(x + L * t, y + W * math.sin(pi * t)) for t in [i / 14 for i in range(13, 0, -1)]]
    return turn(poly(*pts), deg, x, y)

# ---------------- Temel
cat('Temel')
for n in (3, 4, 5, 6, 7, 8, 9, 10, 12): add(reg(n, 1, -90))
for r in (.15, .35, .6): add(rr(-1, -1, 2, 2, r))
add(rr(-1, -.5, 2, 1, .5)); add(rect(-1, -.6, 2, 1.2))
add(sector(0, 0, 1, 0, 180, 360)); add(sector(0, 0, 1, 0, 180, 270)); add(sector(0, 0, 1, 0, -60, 240))
add(ell(0, 0, 1), cut(ell(0, 0, .55))); add(rect(-1, -1, 2, 2), cut(rect(-.62, -.62, 1.24, 1.24)))
add(poly((-1, -1), (-.3, -1), (-.3, .3), (1, .3), (1, 1), (-1, 1)))
add(poly((-.35, -1), (.35, -1), (.35, -.35), (1, -.35), (1, .35), (.35, .35), (.35, 1), (-.35, 1), (-.35, .35), (-1, .35), (-1, -.35), (-.35, -.35)))
add(poly((-.6, -.8), (1, -.8), (.6, .8), (-1, .8))); add(poly((-.55, -.8), (.55, -.8), (1, .8), (-1, .8)))
add(rect(-1, -1, 2, 2), cut(sector(1, 1, 2, 0, 180, 270)))
add(rr(-1, -1, 2, 2, 1), rect(-1, 0, 1, 1))
# ---------------- Yıldızlar
cat('Yıldız')
for n, r in ((4, .22), (4, .42), (5, .4), (5, .58), (6, .45), (6, .7), (7, .5), (8, .4), (8, .72), (10, .6), (12, .5), (12, .82), (16, .72), (20, .86), (24, .9), (32, .8)):
    add(star(n, 1, r))
add(star(4, 1, .14)); add(star(4, .72, .1, -90, -.25, .2), star(4, .36, .05, -90, .62, -.6))
add(star(5, 1, .5), cut(star(5, .6, .3)))
add(polar(lambda a: .86 + .14 * math.cos(12 * a))); add(polar(lambda a: .9 + .1 * math.cos(24 * a), 240))
add(polar(lambda a: .72 + .28 * abs(math.cos(4 * a))))
add(star(8, 1, .2), cut(ell(0, 0, .16)))
add(many(*[sector(0, 0, 1, .42, i * 30, i * 30 + 14) for i in range(12)]), ell(0, 0, .3))
# ---------------- Oklar
cat('Oklar')
A = poly((-1, -.3), (.2, -.3), (.2, -.75), (1, 0), (.2, .75), (.2, .3), (-1, .3))
add(A); add(flip(A)); add(turn(A, -90)); add(turn(A, 90)); add(turn(A, -45))
add(poly((-1, 0), (-.3, -.7), (-.3, -.28), (.3, -.28), (.3, -.7), (1, 0), (.3, .7), (.3, .28), (-.3, .28), (-.3, .7)))
C = poly((-.5, -.8), (.1, -.8), (.8, 0), (.1, .8), (-.5, .8), (.2, 0))
add(C); add(many(move(C, -.5, 0), move(C, .35, 0))); add(many(move(C, -.8, 0), C, move(C, .8, 0)))
add(poly((-1, -.55), (.35, -.55), (1, 0), (.35, .55), (-1, .55)))
add(poly((-1, -.55), (.35, -.55), (1, 0), (.35, .55), (-1, .55), (-.55, 0)))
add(line(arc(0, .2, .8, 180, 330), .22), poly((.98, .1), (.3, -.02), (.82, -.62)))
add(line(arc(0, 0, .75, 20, 320), .22), poly((.82, -.72), (.95, -.02), (.28, -.28)))
add(line([(-.8, .8), (-.8, -.2), (.3, -.2)], .26), poly((.25, -.65), (.95, -.2), (.25, .25)))
add(line([(-.9, .6), (.55, -.55)], lambda t: .04 + .24 * t), poly((.9, -.85), (.75, -.15), (.15, -.85)))
add(rect(-1, -.12, 1.5, .24), poly((.3, -.55), (1, 0), (.3, .55), (.55, 0)))
add(line([(-1, 0), (.7, 0)], .14), line([(.35, -.45), (.85, 0), (.35, .45)], .16))
add(many(*[rect(-1 + i * .4, -.16, .26, .32) for i in range(3)], poly((.2, -.55), (1, 0), (.2, .55))))
add(line(fn(lambda x: .25 * math.sin(3.6 * x), -1, .55), .16), poly((.45, -.5), (1, -.05), (.4, .3)))
add(ell(0, 0, 1), cut(move(flip(A, .55, .55), 0, 0) if False else [cw([(a * .6, b * .6) for a, b in A[0]])]))
add(poly((0, -1), (.8, -.1), (.35, -.1), (.35, 1), (-.35, 1), (-.35, -.1), (-.8, -.1)))
add(poly((-1, -1), (.2, -1), (-.2, -.6), (1, .6), (.6, 1), (-.6, -.2), (-1, .2)))
# ---------------- Afiş
cat('Afiş')
add(poly((-1, -.28), (1, -.28), (.82, 0), (1, .28), (-1, .28), (-.82, 0)))
add(poly((-1, -.28), (1, -.28), (1, .28), (-1, .28), (-.8, 0)))
add(poly((-1, -.3), (.8, -.3), (1, 0), (.8, .3), (-1, .3)))
add(poly((-1, 0), (-.82, -.28), (.82, -.28), (1, 0), (.82, .28), (-.82, .28)))
add(poly((-.85, -.28), (1, -.28), (.85, .28), (-1, .28)))
add(rect(-.7, -.32, 1.4, .5), many(poly((-1, -.12), (-.73, -.12), (-.73, .38), (-1, .38), (-.86, .13)), poly((1, -.12), (.73, -.12), (.73, .38), (1, .38), (.86, .13))))
add(line(fn(lambda x: -.22 * math.cos(x * pi / 2), -1, 1), .34))
add(line(fn(lambda x: .12 * math.sin(x * pi), -1, 1), .4))
add(line(fn(lambda x: .28 * x * x - .1, -1, 1), .34))
add(rr(-1, -.3, 2, .6, .3)); add(rr(-1, -.34, 2, .68, .08), cut(rr(-.93, -.27, 1.86, .54, .05)))
add(poly((-1, -.3), (1, -.3), (1, .14), (.14, .14), (0, .34), (-.14, .14), (-1, .14)))
add(poly((-.55, -1), (.55, -1), (.55, 1), (0, .6), (-.55, 1)))
add(poly((-.55, -1), (.55, -1), (.55, .5), (0, 1), (-.55, .5)))
add(polar(lambda a: .9 + .1 * math.cos(16 * a)), rect(-1, -.24, 2, .48))
add(rect(-1, -.26, 2, .52), cut(ell(-1, 0, .16)), cut(ell(1, 0, .16)))
add(poly((-1, -.2), (-.85, -.32), (.85, -.32), (1, -.2), (1, .2), (.85, .32), (-.85, .32), (-1, .2)))
add(many(rect(-1, -.34, 2, .06), rect(-1, -.22, 2, .44), rect(-1, .28, 2, .06)))
# ---------------- Logo
cat('Logo')
add(reg(6, 1), cut(reg(6, .78)), reg(4, .45))
add(ell(0, 0, 1), cut(ell(0, 0, .8)), reg(3, .62, -90, 0, .08))
add(many(reg(3, .55, -90, 0, -.42), reg(3, .55, -90, -.48, .42), reg(3, .55, -90, .48, .42)))
add(ell(-.34, 0, .66), cut(ell(-.34, 0, .46))) ; add(line(arc(-.38, 0, .55, 0, 360, 72), .17), line(arc(.38, 0, .55, 0, 360, 72), .17))
add(ell(0, 0, .42), line(turn([[(math.cos(2 * pi * i / 72), .38 * math.sin(2 * pi * i / 72)) for i in range(73)]], -30)[0], .11))
add(many(*[sector(0, 0, 1, .18, i * 90 + 4, i * 90 + 86) for i in range(4)]))
add(many(*[turn(leaf(.12, 0, .88, .26, 0), i * 60, 0, 0) for i in range(6)]))
add(*[turn(ell(.45, 0, .5), i * 120 - 90) for i in range(3)], cut(ell(0, 0, .22)))
add(rr(-1, -1, 2, 2, .5), cut(line(arc(0, 0, .5, 40, 320), .24)))
add(rr(-1, -1, 2, 2, .5), cut(poly((-.35, -.55), (.6, 0), (-.35, .55))))
add(poly((0, -1), (1, -.65), (.82, .45), (0, 1), (-.82, .45), (-1, -.65)), cut(star(5, .5, .22)))
add(many(poly((-1, .8), (-.35, -.8), (.02, .1), (-.3, .8)), poly((.02, -.25), (.33, -.8), (1, .8), (.45, .8))))
add(many(rr(-1, .1, .5, .9, .12), rr(-.25, -.45, .5, 1.45, .12), rr(.5, -1, .5, 2, .12)))
add(many(poly((0, -1), (.48, -.5), (0, 0), (-.48, -.5)), poly((.52, -.46), (1, .04), (.52, .54), (.04, .04)), poly((-.52, -.46), (-.04, .04), (-.52, .54), (-1, .04)), poly((0, .08), (.48, .58), (0, 1), (-.48, .58))))
add(line([(t * math.cos(t * 4 * pi), t * math.sin(t * 4 * pi)) for t in [i / 160 for i in range(12, 161)]], .14))
add(reg(8, 1, -67.5), cut(reg(8, .84, -67.5)), reg(8, .66, -67.5))
add(many(ell(0, -.55, .4), sector(0, .9, .95, 0, 200, 340)))
# ---------------- Tasarımcı
cat('Tasarımcı')
add(many(*[sector(-1, 1, k, k - .32, 270, 360) for k in (.5, 1.2, 1.9)]))
add(many(sector(-.5, -.5, .48, 0, 0, 180), sector(.5, -.5, .48, 0, 90, 270), sector(-.5, .5, .48, 0, 270, 450), sector(.5, .5, .48, 0, 180, 360)))
add(many(sector(-1, -1, .96, 0, 0, 90), sector(1, -1, .96, 0, 90, 180), sector(1, 1, .96, 0, 180, 270), sector(-1, 1, .96, 0, 270, 360)))
add(many(sector(0, -.04, .96, 0, 180, 360), sector(0, .04, .96, 0, 0, 180)), cut(ell(0, 0, .3)))
add(many(*[sector(0, 1 - i * .66, .96, 0, 180, 360) for i in range(3)]) if False else many(*[sector(0, -.4 + i * .66, .62, 0, 180, 360) for i in range(3)]))
add(many(poly((-1, -1), (0, -1), (-1, 0)), poly((1, -1), (1, 0), (0, -1)), poly((1, 1), (0, 1), (1, 0)), poly((-1, 1), (-1, 0), (0, 1))), reg(4, .62))
add(ell(0, 0, 1), cut(rect(-1, -.62, 2, .1)), cut(rect(-1, -.2, 2, .16)), cut(rect(-1, .24, 2, .22)), cut(rect(-1, .68, 2, .14)))
add(many(*[rect(-1 + i * .42, -1 + i * .2, .3, 2 - i * .4) for i in range(5)]))
add(*[turn(rect(-.7, -.7, 1.4, 1.4), a) for a in (0, 30, 60)], cut(ell(0, 0, .42)))
add(line(arc(0, 0, .9, -40, 220), .18), ell(0, 0, .5))
add(many(*[sector(0, 0, k, k - .12, 135, 315) for k in (1, .74, .48)]), many(*[sector(0, 0, k, k - .12, -45, 135) for k in (.87, .61, .35)]))
add(poly((-1, -1), (1, -1), (-1, 1)), cut(ell(-.45, -.45, .28)))
add(many(*[leaf(0, 0, 1, .28, a) for a in (0, 90, 180, 270)]))
add(many(*[leaf(0, 0, 1, .2, a) for a in range(0, 360, 45)]))
add(rr(-1, -1, .94, .94, .47), ell(.53, -.53, .47), ell(-.53, .53, .47), rr(.06, .06, .94, .94, .2))
add(many(*[ell(math.cos(i * pi / 4) * .8, math.sin(i * pi / 4) * .8, .1 + .012 * i) for i in range(8)]))
add(many(poly((-1, -.2), (-.2, -1), (-.2, -.2)), poly((.2, -1), (1, -.2), (.2, -.2)), poly((1, .2), (.2, 1), (.2, .2)), poly((-.2, 1), (-1, .2), (-.2, .2))))
add(sector(0, .5, 1, .62, 180, 360), ell(0, .38, .26))
# ---------------- Simgeler
cat('Simgeler')
add(poly((0, -1), (1, -.1), (.72, -.1), (.72, 1), (-.72, 1), (-.72, -.1), (-1, -.1)), cut(rect(-.2, .35, .4, .65)))
add(ell(0, -.45, .48), sector(0, 1, .88, 0, 180, 360))
add(rr(-1, -.7, 2, 1.4, .15), cut(line([(-.95, -.6), (0, .12), (.95, -.6)], .14)))
add(line(arc(.55, -.55, 1.2, 100, 170), .34), turn(rr(.02, .43, .7, .44, .16), -12, .34, .65), turn(rr(-.98, -.56, .7, .44, .16), -78, -.63, -.34))
add(poly(*(arc(0, -.3, .7, 150, 390) + [(0, 1)])), cut(ell(0, -.3, .27)))
add(ell(0, 0, 1), cut(poly((-.28, -.48), (.55, 0), (-.28, .48))))
add(ell(0, 0, 1), cut(rect(-.36, -.45, .24, .9)), cut(rect(.12, -.45, .24, .9)))
add(rr(-.75, -.15, 1.5, 1.15, .18), line([(-.45, -.1)] + arc(0, -.5, .45, 180, 360) + [(.45, -.1)], .2), cut(ell(0, .38, .16)))
add(sector(0, -.2, .62, 0, 180, 360), poly((-.62, -.22), (.62, -.22), (.62, .3), (.9, .62), (-.9, .62), (-.62, .3)), ell(0, .78, .2), ell(0, -.85, .13))
add(line([(-1, -.8), (-.62, -.8), (-.32, .35), (.7, .35)], .16), poly((-.55, -.55), (1, -.55), (.74, .12), (-.37, .12)), ell(-.25, .75, .17), ell(.6, .75, .17))
add(rr(-1, -.55, 2, 1.4, .18), poly((-.45, -.5), (-.28, -.85), (.28, -.85), (.45, -.5)), cut(ell(0, .15, .45)), ell(0, .15, .26))
add(ell(0, 0, 1), cut(line([(-.5, .02), (-.14, .38), (.52, -.34)], .22)))
add(ell(0, 0, 1), cut(rect(-.11, -.55, .22, 1.1)), cut(rect(-.55, -.11, 1.1, .22)))
add(ell(-.45, .65, .34, .27), rect(-.24, -.8, .14, 1.45), poly((-.24, -.8), (.75, -1), (.75, -.62), (-.1, -.42)), rect(.61, -.9, .14, 1.3), ell(.4, .42, .34, .27))
add(line(arc(-.2, -.2, .62, 0, 360, 72), .22), line([(.24, .24), (.85, .85)], .28))
add(ell(0, 0, .46), many(*[turn(rr(.62, -.09, .38, .18, .09), a) for a in range(0, 360, 45)]))
add(ell(0, 0, 1), cut(ell(.42, -.3, .82)))
add(ell(-.45, .15, .45), ell(.08, -.15, .58), ell(.55, .18, .42), rr(-.9, .18, 1.87, .42, .21))
add(many(*[sector(0, .7, k, k - .24, 225, 315) for k in (1.6, 1.12, .66)], ell(0, .7, .17)))
add(rect(-.95, -.5, 1.9, .4), rect(-.8, .0, 1.6, 1), line(arc(-.28, -.66, .24, 0, 360), .12), line(arc(.28, -.66, .24, 0, 360), .12), cut(rect(-.09, -.5, .18, 1.5)))
add(poly((-.6, -.9), (.6, -.9), (.55, -.15), (.2, .25), (-.2, .25), (-.55, -.15)), line(arc(-.58, -.55, .3, 90, 270), .13), line(arc(.58, -.55, .3, -90, 90), .13), rect(-.1, .2, .2, .5), rect(-.5, .7, 1, .25))
add(poly((-1, -.6), (-.5, -.05), (0, -.9), (.5, -.05), (1, -.6), (.75, .6), (-.75, .6)), rect(-.75, .7, 1.5, .22))
add(rect(-.8, -1, .14, 2), poly((-.66, -.92), (.85, -.92), (.5, -.45), (.85, .02), (-.66, .02)))
add(rr(-.9, -.75, 1.8, 1.7, .16), cut(rect(-.72, -.3, 1.44, 1.07)), many(*[rect(-.58 + i * .46, -.14 + j * .42, .26, .24) for i in range(3) for j in range(2)]), many(rect(-.52, -1, .16, .4), rect(.36, -1, .16, .4)))
# ---------------- Süsleme
cat('Süsleme')
add(many(rect(-1, -.025, .78, .05), rect(.22, -.025, .78, .05), reg(4, .15)))
add(many(rect(-1, -.02, .74, .04), rect(.26, -.02, .74, .04), reg(4, .12), ell(-.19, 0, .04), ell(.19, 0, .04)))
add(many(rect(-1, -.025, .66, .05), rect(.34, -.025, .66, .05), star(5, .26, .11)))
def curl(sign): return [(sign * (.08 + .92 * t), .22 * math.sin(t * 2 * pi) * (1 - t)) for t in [i / 40 for i in range(41)]]
add(line(curl(1), lambda t: .09 * (1 - t) + .01), line(curl(-1), lambda t: .09 * (1 - t) + .01), reg(4, .1))
def scroll(t): a = t * 3.2 * pi; r = .34 * (1 - t * .75); return (.62 + r * math.cos(a + pi / 2), -.34 + r * math.sin(a + pi / 2))
half = [(-.02 + .64 * t, 0) for t in [i / 20 for i in range(20)]] + [scroll(i / 60) for i in range(61)]
add(line(half, .06), line([(-a, b) for a, b in half], .06), ell(0, 0, .09))
add(line([(-1, 1), (-1, -1), (1, -1)], .1), line([(-.78, .5), (-.78, -.78), (.5, -.78)], .06), reg(4, .14, -90, -.5, -.5))
add(many(*[leaf(-1, 1, 1.5 - abs(a + 45) / 90, .14, a) for a in (-90, -68, -45, -22, 0)]))
add(many(*[sector(0, .3, 1, .4, a, a + 6) for a in range(180, 360, 12)]))
add(many(*[leaf(0, .5, 1 if a % 30 else .8, .1, a) for a in range(195, 346, 25)], sector(0, .66, .2, 0, 180, 360)))
add(many(*[ell(-1 + i * .2, 0, .045 + .05 * math.sin(pi * i / 10)) for i in range(11)]))
add(line(arc(0, 0, .95, 0, 360, 72), .05), many(*[ell(.78 * math.cos(i * pi / 8), .78 * math.sin(i * pi / 8), .07) for i in range(16)]))
add(many(*[turn(ell(.55, 0, .42, .2), a) for a in range(0, 360, 45)]), cut(ell(0, 0, .26)), ell(0, 0, .16))
add(line(fn(lambda x: .12 * math.sin(x * 4 * pi), -1, -.2), .05), line(fn(lambda x: -.12 * math.sin(x * 4 * pi), .2, 1), .05), star(4, .18, .04))
add(many(line(arc(-.5, 0, .5, 180, 360), .07), line(arc(.5, 0, .5, 0, 180), .07)))
# ---------------- Lekeler
cat('Leke')
def blob(seed, bumps, amp):
    rnd = random.Random(seed)
    waves = [(k, rnd.uniform(-1, 1) * amp / (1 + .25 * (k - 2)), rnd.uniform(0, 2 * pi)) for k in range(2, bumps + 1)]
    return polar(lambda a: 1 + sum(h * math.cos(k * a + p) for k, h, p in waves), 120)
for s in range(1, 9): add(blob(s, 4, .16))
for s in range(20, 28): add(blob(s, 6, .14))
for s in range(40, 44):
    rnd = random.Random(s)
    add(blob(s, 8, .1), *[ell(1.28 * math.cos(a), 1.28 * math.sin(a), rnd.uniform(.05, .14)) for a in [rnd.uniform(0, 2 * pi) for _ in range(3)]])
for s in range(60, 64):
    rnd = random.Random(s)
    add(polar(lambda a, p=rnd.uniform(0, 6), n=rnd.randint(7, 11): .72 + .34 * max(0, math.sin(n * a + p)) ** 6 + .05 * math.sin(3 * a + p), 240))
# ---------------- Dalgalar
cat('Dalga')
def sea(f, h=.35):
    return poly(*(fn(f, -1, 1) + [(1, h), (-1, h)]))
for k, a in ((1, .18), (1.5, .14), (2, .12), (3, .09)):
    add(sea(lambda x: a * math.sin(x * pi * k) - .1))
add(sea(lambda x: -.3 * math.cos(x * pi / 2))); add(sea(lambda x: .22 * x + .1 * math.sin(x * 2 * pi)))
add(sea(lambda x: -.16 * abs(math.sin(x * pi * 3))))
add(sea(lambda x: -.2 * (1 - abs(((x * 3) % 2) - 1))))
for k in (1, 2, 3):
    add(line(fn(lambda x: .16 * math.sin(x * pi * k), -1, 1), .12))
    add(line(fn(lambda x: .14 * math.sin(x * pi * k) - .2, -1, 1), .1), line(fn(lambda x: .14 * math.sin(x * pi * k) + .2, -1, 1), .1))
add(poly(*(fn(lambda x: -.18 + .12 * math.sin(x * pi * 1.5), -1, 1) + fn(lambda x: .18 + .12 * math.sin(x * pi * 1.5 + 1.4), -1, 1)[::-1])))
add(poly(*(fn(lambda x: -.1 - .12 * math.cos(x * pi), -1, 1) + fn(lambda x: .1 + .12 * math.cos(x * pi), -1, 1)[::-1])))
# ---------------- Çelenk
cat('Çelenk')
def wreath(n, size, wide, a0=100, a1=250, berries=False, stem=True, outer=True, inner=True):
    left = []
    for i in range(n):
        a = a0 + (a1 - a0) * i / (n - 1); x, y = .82 * math.cos(math.radians(a)), .82 * math.sin(math.radians(a))
        k = size * (1 - .35 * i / n)
        if outer: left += leaf(x, y, k, wide * k, a + 90 + 38)
        if inner: left += leaf(x, y, k * .85, wide * k, a + 90 - 38)
        if berries: left += ell(x * .84, y * .84, .035)
    parts = [left, flip(left)]
    if stem:
        s = line(arc(0, 0, .82, a0 - 6, a1), .035); parts += [s, flip(s)]
    return parts
add(*wreath(8, .34, .26)); add(*wreath(11, .26, .28)); add(*wreath(7, .4, .2)); add(*wreath(9, .3, .34))
add(*wreath(9, .3, .24, inner=False)); add(*wreath(9, .3, .24, outer=False)); add(*wreath(8, .3, .26, berries=True))
add(*wreath(13, .24, .2, 95, 268)); add(*wreath(6, .36, .3, 100, 200))
add(*wreath(8, .32, .26), star(5, .22, .09, -90, 0, -.82))
add(*wreath(8, .32, .26), star(5, .4, .17, -90, 0, -.05))
add(*wreath(12, .2, .5, 100, 262))
# ---------------- Çizgiler
cat('Çizgi')
add(rect(-1, -.03, 2, .06)); add(rr(-1, -.08, 2, .16, .08))
add(many(*[rect(-1 + i * .25, -.05, .16, .1) for i in range(8)]))
add(many(*[ell(-.95 + i * .19, 0, .05) for i in range(11)]))
add(many(*[rect(-1 + i * .42, -.05, .24, .1) for i in range(5)], *[ell(-.67 + i * .42, 0, .045) for i in range(4)]))
add(many(rect(-1, -.12, 2, .06), rect(-1, .06, 2, .06))); add(many(rect(-1, -.14, 2, .1), rect(-1, .04, 2, .04)))
add(line([(-1 + i * .2, .14 if i % 2 else -.14) for i in range(11)], .07))
add(line(fn(lambda x: .08 * math.sin(x * pi * 8), -1, 1, 200), .06))
add(poly((-1, 0), (0, -.07), (1, 0), (0, .07)))
add(line(fn(lambda x: -.2 * math.cos(x * pi / 2), -1, 1), lambda t: .01 + .13 * math.sin(pi * t)))
add(rect(-.88, -.03, 1.76, .06), ell(-.9, 0, .1), ell(.9, 0, .1))
add(rect(-.85, -.03, 1.7, .06), reg(4, .13, -90, -.87, 0), reg(4, .13, -90, .87, 0))
add(many(*[poly((-1 + i * .25, -.12), (-.9 + i * .25, -.12), (-.98 + i * .25, .12), (-1.08 + i * .25, .12)) for i in range(9)]))
add(line([(-1, .1), (-.35, .1), (-.2, -.22), (0, .28), (.2, -.12), (.32, .1), (1, .1)], .055))
add(line([(t * 2 - 1 + .13 * math.sin(t * 16 * pi), .13 * math.cos(t * 16 * pi)) for t in [i / 300 for i in range(301)]], .035))
# ---------------- Desenler
cat('Desen')
def grid(n, f): return many(*[f(-1 + (i + .5) * 2 / n, -1 + (j + .5) * 2 / n, 2 / n, i, j) for i in range(n) for j in range(n)])
add(grid(5, lambda x, y, s, i, j: ell(x, y, s * .22, n=16)))
add(grid(8, lambda x, y, s, i, j: ell(x, y, s * .22, n=12)))
add(grid(6, lambda x, y, s, i, j: ell(x, y, s * (.06 + .06 * (i + j) / 2), n=12) if i + j < 8 else ell(x, y, s * .45, n=12)))
add(grid(6, lambda x, y, s, i, j: rect(x - s / 2, y - s / 2, s, s) if (i + j) % 2 == 0 else []))
add(grid(5, lambda x, y, s, i, j: many(rect(x - s * .3, y - s * .07, s * .6, s * .14), rect(x - s * .07, y - s * .3, s * .14, s * .23), rect(x - s * .07, y + s * .07, s * .14, s * .23))))
add(grid(5, lambda x, y, s, i, j: reg(3, s * .36, -90 if (i + j) % 2 == 0 else 90, x, y)))
add(grid(5, lambda x, y, s, i, j: reg(4, s * .38, -90, x, y)))
add(grid(5, lambda x, y, s, i, j: star(5, s * .4, s * .17, -90, x, y)))
add(grid(5, lambda x, y, s, i, j: sector(x, y + s * .2, s * .46, s * .28, 180, 360)))
add(grid(4, lambda x, y, s, i, j: turn(sector(x - s / 2, y - s / 2, s * .94, 0, 0, 90), 90 * ((i + j * 2) % 4), x, y)))
add(many(*[rect(-1 + i * .25, -1, .11, 2) for i in range(8)]))
add(many(*[rect(-1, -1 + i * .25, 2, .11) for i in range(8)]))
def diag(c, w):  # stripe of the square where c <= x + y <= c + w
    pts = [(-1, -1), (1, -1), (1, 1), (-1, 1)]
    for sign, lim in ((1, c), (-1, -(c + w))):
        out = []
        for i in range(len(pts)):
            a, b = pts[i], pts[(i + 1) % len(pts)]
            da, db = sign * (a[0] + a[1]) - lim, sign * (b[0] + b[1]) - lim
            if da >= 0: out.append(a)
            if (da >= 0) != (db >= 0): t = da / (da - db); out.append((a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t))
        pts = out
    return poly(*pts) if len(pts) > 2 else []
add(many(*[diag(-1.9 + i * .5, .24) for i in range(8)]))
add(many(*[line(fn(lambda x, k=k: -.8 + k * .4 + .08 * math.sin(x * pi * 4), -1, 1), .09) for k in range(5)]))
add(many(*[line([(-1 + i * .25, -.75 + k * .5 + (.1 if i % 2 else -.1)) for i in range(9)], .1) for k in range(4)]))
add(many(*[sector(0, 0, 1, 0, a, a + 10) for a in range(0, 360, 20)]))
add(line(arc(0, 0, .95, 0, 360, 72), .09), line(arc(0, 0, .68, 0, 360, 72), .09), line(arc(0, 0, .41, 0, 360, 60), .09), ell(0, 0, .14))
add(many(*[ell(.11 * math.sqrt(i) * math.cos(i * 2.39996), .11 * math.sqrt(i) * math.sin(i * 2.39996), .02 + .006 * math.sqrt(i), n=12) for i in range(1, 76)]))

# ---------------- output
def box(parts):
    xs = [a for _, p in parts for r in p for a, _ in r]; ys = [b for _, p in parts for r in p for _, b in r]
    return min(xs), min(ys), max(xs), max(ys)

def num(v): return ('%.3f' % v).rstrip('0').rstrip('.').replace('-0.', '-.') if abs(v) >= .0005 else '0'

def shapes():
    n = 0
    for name, items in CATS:
        out = []
        for parts in items:
            parts = [(o, [r for r in p if len(r) > 2]) for o, p in parts]
            parts = [(o, p) for o, p in parts if p]
            x0, y0, x1, y1 = box(parts)
            sx, sy = 2 / (x1 - x0), 2 / (y1 - y0)
            d = []
            for o, p in parts:
                s = ''
                for r in p:
                    q = [((a - x0) * sx - 1, (b - y0) * sy - 1) for a, b in r]
                    s += 'M' + 'L'.join('%s %s' % (num(a), num(b)) for a, b in q) + 'Z'
                d.append(o + s)
            out.append(('lib%03d' % n, (y1 - y0) / (x1 - x0), d)); n += 1
        yield name, out

def main():
    data = list(shapes())
    java = ['package app.darknes.designlab;', '', '/** Generated by tools/shapelib.py. {key, height:width, parts...}; + joins, - cuts out. */',
            'final class ShapeLibrary {', '    static final String[] CATEGORIES = {%s};' % ', '.join('"%s"' % c for c, _ in data), '',
            '    static final String[][][] ALL = {%s};' % ', '.join('c%d()' % i for i in range(len(data)))]
    for i, (c, items) in enumerate(data):
        java += ['', '    private static String[][] c%d() {' % i, '        return new String[][]{']
        java += ['            {"%s", "%.3f", %s},' % (k, a, ', '.join('"%s"' % p for p in d)) for k, a, d in items]
        java += ['        };', '    }']
    java.append('}')
    open('app/src/main/java/app/darknes/designlab/ShapeLibrary.java', 'w').write('\n'.join(java) + '\n')
    print({c: len(v) for c, v in data}, sum(len(v) for _, v in data))
    if len(sys.argv) > 1:
        cols, y, svg = 10, 0, []
        for c, items in data:
            svg.append('<text x="4" y="%d" font-size="20">%s</text>' % (y + 20, c)); y += 28
            for i, (k, a, d) in enumerate(items):
                cx, cy = (i % cols) * 100 + 50, y + (i // cols) * 100 + 50
                w, h = 40, max(8, 40 * min(1, a))
                mid = 'm' + k
                body = lambda p, col: '<path transform="translate(%f %f) scale(%f %f)" fill="%s" d="%s"/>' % (cx, cy, w, h, col, p)
                svg.append(''.join(body(p[1:], '#356' if p[0] == '+' else '#fff') for p in d))
            y += ((len(items) - 1) // cols + 1) * 100
        open(sys.argv[1], 'w').write('<svg xmlns="http://www.w3.org/2000/svg" width="1000" height="%d"><rect width="1000" height="%d" fill="#fff"/>%s</svg>' % (y, y, ''.join(svg)))
main()
