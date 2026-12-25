"""Writes ShapeData.java (the shape library, in a -1..1 box). `python3 tools/shapes.py preview.svg` also draws them."""
import math, sys
from pathlib_art import *

U, D = '+', '-'
S = []          # (name, [(op, path), ...]) in the order of the sheet

def add(name, *parts):
    S.append((name, [p if isinstance(p, tuple) else (U, p) for p in parts]))

def arrow_head(x, y, dx, dy, s):
    return poly((x + dx * s, y + dy * s), (x - dy * s * .7, y + dx * s * .7), (x + dy * s * .7, y - dx * s * .7))

def band(points, width):
    """A thick open line as one outline."""
    left, right = [], []
    for i, (x, y) in enumerate(points):
        a, b = points[max(0, i - 1)], points[min(len(points) - 1, i + 1)]
        dx, dy = b[0] - a[0], b[1] - a[1]
        n = math.hypot(dx, dy) or 1
        left.append((x - dy / n * width / 2, y + dx / n * width / 2))
        right.append((x + dy / n * width / 2, y - dx / n * width / 2))
    return poly(*(left + right[::-1]))

def regular(n, R, start, cx=0, cy=0):
    return poly(*[(cx + R * math.cos(math.radians(start + 360 * i / n)), cy + R * math.sin(math.radians(start + 360 * i / n))) for i in range(n)])

add('square', rrect(-1, -1, 2, 2, 0))
add('circle', ellipse(0, 0, 1))
add('dome', arc(0, .5, 1, 180, 360) + 'Z')
add('line_arrow', rrect(-1, -.08, 1.6, .16, 0), poly((.45, -.28), (1, 0), (.45, .28)))
add('triangle', poly((0, -1), (1, 1), (-1, 1)))
add('right', poly((-1, -1), (1, 1), (-1, 1)))

add('star', star(0, 0, 5, 1, .45))
add('heart', heart(0, 0, 2, 2))
add('lightning', poly((-1, -.75), (-.25, -1), (.12, -.4), (-.12, -.32), (.5, .2), (.26, .28), (1, 1), (-.3, .42), (-.04, .3), (-.66, -.12), (-.38, -.24)))
add('diamond', poly((0, -1), (1, 0), (0, 1), (-1, 0)))
add('pentagon', regular(5, 1, -90))
add('hexagon', poly((-.5, -1), (.5, -1), (1, 0), (.5, 1), (-.5, 1), (-1, 0)))

add('speech', poly((-1, -.85), (1, -.85), (1, .55), (-.2, .55), (-.75, 1), (-.62, .55), (-1, .55)))
add('speech_round', ellipse(.02, -.1, .98, .82), poly((-.75, .4), (-.95, .95), (-.25, .68)))
add('thought', ellipse(-.02, -.3, .98, .68), ellipse(.4, .64, .2), ellipse(.78, .9, .1))
add('double_arrow', rrect(-.6, -.08, 1.2, .16, 0), poly((-.5, -.28), (-1, 0), (-.5, .28)), poly((.5, -.28), (1, 0), (.5, .28)))
add('down_arrow', rrect(-.09, -1, .18, 1.6, 0), poly((-.3, .45), (0, 1), (.3, .45)))
add('octagon', regular(8, 1, 22.5))

add('xmark', band([(-.85, -.85), (.85, .85)], .28), band([(.85, -.85), (-.85, .85)], .28))
add('pointer', poly((-1, -.34), (.6, -.34), (1, 0), (.6, .34), (-1, .34)))
add('pointer_round', 'M-.66 -.34L.6 -.34L1 0L.6 .34L-.66 .34C-1.11 .34 -1.11 -.34 -.66 -.34Z')
add('drop', 'M0 -1L1 -1L1 0C1 .552 .552 1 0 1C-.552 1 -1 .552 -1 0C-1 -.552 -.552 -1 0 -1Z')
add('cross', poly((-.33, -1), (.33, -1), (.33, -.33), (1, -.33), (1, .33), (.33, .33), (.33, 1), (-.33, 1), (-.33, .33), (-1, .33), (-1, -.33), (-.33, -.33)))
add('chevron', poly((-.9, -1), (.25, -1), (1, 0), (.25, 1), (-.9, 1), (-.15, 0)))

add('ring', ellipse(0, 0, 1), (D, ellipse(0, 0, .55)))
add('frame', rrect(-1, -1, 2, 2, 0), (D, rrect(-.64, -.64, 1.28, 1.28, 0)))
add('half', arc(0, .5, 1, 180, 360) + 'Z')
add('quarter', 'M-1 1L-1 -1' + arc(-1, 1, 2, -90, 0, False) + 'Z')
add('pacman', 'M0 0' + arc(0, 0, 1, 40, 320, False) + 'Z')
add('crescent', ellipse(-.05, 0, .95, 1), (D, ellipse(.42, -.02, .76, .82)))

teeth = [poly(*[(math.cos(a + d) * r, math.sin(a + d) * r) for d, r in ((-.2, .66), (-.13, 1), (.13, 1), (.2, .66))])
         for a in [i * math.pi / 4 for i in range(8)]]
add('gear', ellipse(0, 0, .74), *teeth, (D, ellipse(0, 0, .34)))
add('flower', ellipse(0, 0, .6), *[ellipse(.6 * math.cos(math.radians(a)), .6 * math.sin(math.radians(a)), .4) for a in range(0, 360, 60)])
add('cloud', rrect(-1, -.05, 2, .7, .35), ellipse(-.22, -.08, .48), ellipse(.34, .06, .36))
add('burst', star(0, 0, 16, 1, .72))
add('scallop', ellipse(0, 0, .82), *[ellipse(.8 * math.cos(math.radians(a)), .8 * math.sin(math.radians(a)), .2) for a in range(0, 360, 30)])
add('star6', star(0, 0, 6, 1, .55))

add('star8', star(0, 0, 8, 1, .52))
add('parallelogram', poly((-.55, -.72), (1, -.72), (.55, .72), (-1, .72)))
add('trapezoid', poly((-.58, -.72), (.58, -.72), (1, .72), (-1, .72)))
add('check', poly((-1, .02), (-.66, -.32), (-.3, .04), (.68, -.94), (1, -.6), (-.3, .72)))
add('shield', 'M0 -1L.85 -.72L.85 .08C.85 .56 .46 .86 0 1C-.46 .86 -.85 .56 -.85 .08L-.85 -.72Z')
add('wave', band([(x / 20, .2 * math.sin(x / 20 * math.pi * 2.5)) for x in range(-20, 21)], .3))

add('band', poly((-1, -.3), (1, -.3), (.82, 0), (1, .3), (-1, .3), (-.82, 0)))
add('arch', 'M-.75 1L-.75 -.25' + arc(0, -.25, .75, 180, 360, False) + 'L.75 1Z')
add('bookmark', poly((-.5, -1), (.5, -1), (.5, 1), (0, .55), (-.5, 1)))
add('leaf', 'M-1 1C-1 -.1 -.1 -1 1 -1C1 .1 .1 1 -1 1Z')
add('blob', 'M-.3 -.82C-.12 -1 .12 -1 .3 -.82C.5 -.66 .66 -.5 .82 -.3C1 -.12 1 .12 .82 .3C.66 .5 .5 .66 .3 .82C.12 1 -.12 1 -.3 .82C-.5 .66 -.66 .5 -.82 .3C-1 .12 -1 -.12 -.82 -.3C-.66 -.5 -.5 -.66 -.3 -.82Z')
add('tag', poly((-1, -.5), (.45, -.5), (1, 0), (.45, .5), (-1, .5)), (D, ellipse(-.68, 0, .13)))

add('crosshair', ellipse(0, 0, .82), (D, ellipse(0, 0, .62)), rrect(-.08, -1, .16, .52, 0), rrect(-.08, .48, .16, .52, 0),
    rrect(-1, -.08, .52, .16, 0), rrect(.48, -.08, .52, .16, 0), ellipse(0, 0, .11))
add('hex_frame', poly((-.5, -.9), (.5, -.9), (1, 0), (.5, .9), (-.5, .9), (-1, 0)), (D, poly((-.3, -.54), (.3, -.54), (.6, 0), (.3, .54), (-.3, .54), (-.6, 0))))
add('slash', poly((.05, -1), (.35, -1), (-.05, 1), (-.35, 1)))
add('cut_bar', poly((-1, -.45), (.72, -.45), (1, -.2), (1, .45), (-.72, .45), (-1, .2)))
add('slant_bar', poly((-.68, -.28), (1, -.28), (.68, .28), (-1, .28)))

with open('app/src/main/java/app/darknes/designlab/ShapeData.java', 'w') as out:
    out.write('package app.darknes.designlab;\n\n/** Generated by tools/shapes.py. Parts start with + (join) or - (cut out). */\nfinal class ShapeData {\n    static final String[][] ALL = {\n')
    for name, parts in S:
        out.write('        {' + ', '.join([java_string(name)] + [java_string(op + p) for op, p in parts]) + '},\n')
    out.write('    };\n}\n')

if len(sys.argv) > 1:
    svg = ['<svg xmlns="http://www.w3.org/2000/svg" width="720" height="%d"><rect width="100%%" height="100%%" fill="#f4f6ee"/>' % (120 * ((len(S) + 5) // 6))]
    for i, (name, parts) in enumerate(S):
        holes = ''.join('<path d="%s" fill="black"/>' % p for op, p in parts if op == D)
        mask = '<mask id="m%d" maskUnits="userSpaceOnUse" x="-2" y="-2" width="4" height="4"><rect x="-2" y="-2" width="4" height="4" fill="white"/>%s</mask>' % (i, holes)
        solid = ''.join('<path d="%s"/>' % p for op, p in parts if op == U)
        svg.append('%s<g transform="translate(%d %d) scale(42)" fill="#3f6b3a"><g mask="url(#m%d)">%s</g></g>' % (mask, i % 6 * 120 + 60, i // 6 * 120 + 60, i, solid))
    open(sys.argv[1], 'w').write(''.join(svg) + '</svg>')
print(len(S), 'shapes')
