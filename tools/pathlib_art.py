"""Small path builders shared by shapes.py and stickers.py. Only M L C Q Z are produced."""
import math
K = .5522847498

def f(v):
    return ('%.3f' % v).rstrip('0').rstrip('.').replace('-0', '-0') or '0'

def pt(*v):
    return ' '.join(f(a) for a in v)

def poly(*p, close=True):
    s = 'M' + pt(*p[0]) + ''.join('L' + pt(*q) for q in p[1:])
    return s + ('Z' if close else '')

def ellipse(cx, cy, rx, ry=None):
    ry = rx if ry is None else ry
    a, b = rx * K, ry * K
    return ('M' + pt(cx + rx, cy) + 'C' + pt(cx + rx, cy + b, cx + a, cy + ry, cx, cy + ry)
            + 'C' + pt(cx - a, cy + ry, cx - rx, cy + b, cx - rx, cy)
            + 'C' + pt(cx - rx, cy - b, cx - a, cy - ry, cx, cy - ry)
            + 'C' + pt(cx + a, cy - ry, cx + rx, cy - b, cx + rx, cy) + 'Z')

def rrect(x, y, w, h, r):
    r = min(r, w / 2, h / 2)
    k = r * (1 - K)
    X, Y = x + w, y + h
    return ('M' + pt(x + r, y) + 'L' + pt(X - r, y) + 'C' + pt(X - k, y, X, y + k, X, y + r)
            + 'L' + pt(X, Y - r) + 'C' + pt(X, Y - k, X - k, Y, X - r, Y)
            + 'L' + pt(x + r, Y) + 'C' + pt(x + k, Y, x, Y - k, x, Y - r)
            + 'L' + pt(x, y + r) + 'C' + pt(x, y + k, x + k, y, x + r, y) + 'Z')

def star(cx, cy, n, R, r, start=-90):
    out = []
    for i in range(n * 2):
        a = math.radians(start + 180 * i / n)
        q = R if i % 2 == 0 else r
        out.append((cx + q * math.cos(a), cy + q * math.sin(a)))
    return poly(*out)

def heart(cx, cy, w, h):
    x, y = w / 2, h / 2
    return ('M' + pt(cx, cy + y) + 'C' + pt(cx - x * 1.6, cy - y * .1, cx - x * .7, cy - y * 1.5, cx, cy - y * .45)
            + 'C' + pt(cx + x * .7, cy - y * 1.5, cx + x * 1.6, cy - y * .1, cx, cy + y) + 'Z')

def arc(cx, cy, r, a0, a1, move=True):
    """Circular arc as cubics, angles in degrees."""
    n = max(1, int(math.ceil(abs(a1 - a0) / 90)))
    step = math.radians((a1 - a0) / n)
    k = 4 / 3 * math.tan(step / 4)
    a = math.radians(a0)
    s = ('M' if move else 'L') + pt(cx + r * math.cos(a), cy + r * math.sin(a))
    for _ in range(n):
        b = a + step
        s += 'C' + pt(cx + r * (math.cos(a) - k * math.sin(a)), cy + r * (math.sin(a) + k * math.cos(a)),
                      cx + r * (math.cos(b) + k * math.sin(b)), cy + r * (math.sin(b) - k * math.cos(b)),
                      cx + r * math.cos(b), cy + r * math.sin(b))
        a = b
    return s

def java_string(s):
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'
