pi = math.pi
CATS = []
def cat(name): CATS.append((name, []))
def add(*parts):
    CATS[-1][1].append([p if isinstance(p, tuple) else ('+', p) for p in parts])
def cut(*ps): return ('-', many(*ps))
def area(p): return sum(p[i - 1][0] * p[i][1] - p[i][0] * p[i - 1][1] for i in range(len(p)))
def cw(p): return p if area(p) > 0 else p[::-1]
def poly(pts): return [cw(list(pts))]
def many(*g): return [r for x in g for r in x]
def P(s): return poly([tuple(map(float, q.split(','))) for q in s.split()])
def pts(s): return [tuple(map(float, q.split(','))) for q in s.split()]
def pol(x, y, r, a): return (x + r * math.cos(math.radians(a)), y + r * math.sin(math.radians(a)))
def ell(x, y, rx, ry=None, n=36):
    ry = rx if ry is None else ry
    return poly([(x + rx * math.cos(2 * pi * i / n), y + ry * math.sin(2 * pi * i / n)) for i in range(n)])
def dot(x, y, r): return ell(x, y, r, r, 12)
def rect(x, y, w, h): return poly([(x, y), (x + w, y), (x + w, y + h), (x, y + h)])
def rr(x, y, w, h, r, k=6):
    r = min(r, w / 2, h / 2)
    return poly([pol(cx, cy, r, a + 90 * i / k) for cx, cy, a in ((x + w - r, y + r, -90), (x + w - r, y + h - r, 0), (x + r, y + h - r, 90), (x + r, y + r, 180)) for i in range(k + 1)])
def reg(n, x=50, y=50, R=50, start=-90): return poly([pol(x, y, R, start + 360 * i / n) for i in range(n)])
def star(n, R=50, r=20, x=50, y=50, start=-90): return poly([pol(x, y, R if i % 2 == 0 else r, start + 180 * i / n) for i in range(2 * n)])
def arc(x, y, R, a, b, n=28, ry=None):
    ry = R if ry is None else ry
    return [(x + R * math.cos(math.radians(a + (b - a) * i / n)), y + ry * math.sin(math.radians(a + (b - a) * i / n))) for i in range(n + 1)]
def sector(x, y, R, r, a, b, n=24): return poly(arc(x, y, R, a, b, n) + (arc(x, y, r, b, a, n) if r > 0 else [(x, y)]))
def donut(x, y, R, r, ry=None, n=40):
    ry = R if ry is None else ry
    return [ell(x, y, R, ry, n)[0], ell(x, y, r, ry - (R - r), n)[0][::-1]]
def frame(outer, inner): return [outer[0], inner[0][::-1]]
def S(p, w, closed=False, round_=True):
    """A thick line: one quad per step and round joints, all turning the same way."""
    p = list(p) + ([p[0]] if closed else [])
    out = []
    for i in range(len(p) - 1):
        (x0, y0), (x1, y1) = p[i], p[i + 1]
        dx, dy = x1 - x0, y1 - y0; n = math.hypot(dx, dy)
        if n < 1e-6: continue
        wa = w(i / (len(p) - 1)) if callable(w) else w
        wb = w((i + 1) / (len(p) - 1)) if callable(w) else w
        out += poly([(x0 - dy / n * wa / 2, y0 + dx / n * wa / 2), (x1 - dy / n * wb / 2, y1 + dx / n * wb / 2),
                     (x1 + dy / n * wb / 2, y1 - dx / n * wb / 2), (x0 + dy / n * wa / 2, y0 - dx / n * wa / 2)])
    if round_:
        for i in range(len(p)):
            wa = w(i / (len(p) - 1)) if callable(w) else w
            if wa > .4: out += ell(p[i][0], p[i][1], wa / 2, wa / 2, 8)
    return out
def R(p, w):
    """A smooth thick stroke as one outline (for long curves)."""
    A, B = [], []
    for i, (x, y) in enumerate(p):
        a, b = p[max(0, i - 1)], p[min(len(p) - 1, i + 1)]
        dx, dy = b[0] - a[0], b[1] - a[1]; n = math.hypot(dx, dy) or 1
        k = (w(i / (len(p) - 1)) if callable(w) else w) / 2
        A.append((x - dy / n * k, y + dx / n * k)); B.append((x + dy / n * k, y - dx / n * k))
    return [A + B[::-1]] if area(A + B[::-1]) > 0 else [(A + B[::-1])[::-1]]
def sm(p, closed=False, k=8):
    """A smooth curve through the points."""
    n = len(p); out = []
    for i in range(n if closed else n - 1):
        a, b, c, d = (p[(i + j) % n] if closed else p[min(n - 1, max(0, i + j))] for j in (-1, 0, 1, 2))
        for s in range(k):
            t = s / k
            out.append(tuple(.5 * (2 * b[m] + (c[m] - a[m]) * t + (2 * a[m] - 5 * b[m] + 4 * c[m] - d[m]) * t * t + (3 * b[m] - a[m] - 3 * c[m] + d[m]) * t ** 3) for m in (0, 1)))
    if not closed: out.append(p[-1])
    return out
def B(s, k=8): return poly(sm(pts(s), True, k))
def fn(f, x0, x1, n=60): return [(x0 + (x1 - x0) * i / n, f(x0 + (x1 - x0) * i / n)) for i in range(n + 1)]
def turn(p, deg, x=50, y=50):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [[(x + (a - x) * c - (b - y) * s, y + (a - x) * s + (b - y) * c) for a, b in r] for r in p]
def spin(p, n, x=50, y=50, start=0): return many(*[turn(p, start + 360 * i / n, x, y) for i in range(n)])
def flipx(p, x=50): return [cw([(2 * x - a, b) for a, b in r]) for r in p]
def flipy(p, y=50): return [cw([(a, 2 * y - b) for a, b in r]) for r in p]
def both(p, x=50): return many(p, flipx(p, x))
def move(p, dx, dy): return [[(a + dx, b + dy) for a, b in r] for r in p]
def scale(p, k, x=50, y=50, ky=None):
    ky = k if ky is None else ky
    return [[(x + (a - x) * k, y + (b - y) * ky) for a, b in r] for r in p]
def leaf(x, y, L, W, deg):
    p = [(x + L * t, y - W * math.sin(pi * t)) for t in [i / 10 for i in range(11)]]
    p += [(x + L * t, y + W * math.sin(pi * t)) for t in [i / 10 for i in range(9, 0, -1)]]
    return turn(poly(p), deg, x, y)
def drop(x, y, r, h):
    """A drop with its point h above the centre of its round end."""
    a = math.degrees(math.acos(r / h))
    return poly([(x, y - h)] + [pol(x, y, r, t) for t in [-90 + a + (360 - 2 * a) * i / 30 for i in range(31)]])
def heart(x=50, y=50, s=50):
    return poly([(x + s * 16 * math.sin(t) ** 3 / 16, y - s * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)) / 16) for t in [2 * pi * i / 60 for i in range(60)]])
def wavy(n, base, amp, m=240, x=50, y=50, start=-90):
    return poly([pol(x, y, base + amp * math.cos(math.radians(n * (360 * i / m))), start + 360 * i / m) for i in range(m)])
def petals(n, x=50, y=50, rad=30, r=18, core=20): return many(*[dot(*pol(x, y, rad, -90 + 360 * i / n), r) for i in range(n)], ell(x, y, core))
def cloud(x=0, y=0, k=1): return move(scale(many(ell(30, 62, 20, 18), ell(52, 45, 24, 24), ell(74, 58, 18, 17), rr(10, 58, 82, 24, 12)), k), x, y)
def wave(y, amp, per, x0=0, x1=100, ph=0, n=70): return fn(lambda x: y + amp * math.sin(2 * pi * x / per + ph), x0, x1, n)
def zig(y, amp, step, x0=0, x1=100):
    n = int(round((x1 - x0) / step))
    return [(x0 + i * step, y + (amp if i % 2 else -amp)) for i in range(n + 1)]
