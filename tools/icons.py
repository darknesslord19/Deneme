#!/usr/bin/env python3
"""Icon source: writes res/drawable/ic_*.xml (and SVG previews when a folder is given). Grid 48x48."""
import os, sys, math
S, H = 1.0, .42          # solid / soft alpha
def rr(x, y, w, h, r):
    return (f"M{x+r},{y}H{x+w-r}C{x+w-r*.3},{y} {x+w},{y+r*.3} {x+w},{y+r}V{y+h-r}"
            f"C{x+w},{y+h-r*.3} {x+w-r*.3},{y+h} {x+w-r},{y+h}H{x+r}C{x+r*.3},{y+h} {x},{y+h-r*.3} {x},{y+h-r}"
            f"V{y+r}C{x},{y+r*.3} {x+r*.3},{y} {x+r},{y}Z")
def circ(x, y, r):
    return f"M{x-r},{y}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0z"
def F(d, a=S): return ("f", d, a, 0)
def L(d, w=3, a=S): return ("s", d, a, w)

def O(x, y, r): return L(circ(x, y, r))
def B(x, y, w, h, r): return L(rr(x, y, w, h, r))
def D(x, y, r=2): return F(circ(x, y, r))   # small dot
I = {}
I["add"] = [B(8,8,32,32,9), L("M24,16V32M16,24H32")]
I["export"] = [L("M24,7V30M15,22L24,31L33,22M9,32V37Q9,41 13,41H35Q39,41 39,37V32")]
I["menu"] = [L("M9,14H39M9,24H39M9,34H39")]
I["quote"] = [L(rr(9,24,12,13,4)+"M9,28V22Q9,13 18,11"), L(rr(27,24,12,13,4)+"M27,28V22Q27,13 36,11")]
I["undo"] = [L("M17,10L9,18L17,26M9,18H29C36,18 40,23 40,29C40,35 36,39 29,39H20")]
I["redo"] = [L("M31,10L39,18L31,26M39,18H19C12,18 8,23 8,29C8,35 12,39 19,39H28")]
I["zoom"] = [O(21,21,13), L("M31,31L41,41M21,15V27M15,21H27")]
I["grid"] = [B(8,8,32,32,7), L("M19,8V40M29,8V40M8,19H40M8,29H40")]
I["canvases"] = [B(8,15,25,25,6), L("M15,15V13Q15,8 20,8H35Q40,8 40,13V28Q40,33 35,33H33"), L("M9,35L17,28L23,33L27,30L32,34"), D(25,23)]
I["layers"] = [L("M24,7L41,16L24,25L7,16Z"), L("M7,24L24,33L41,24M7,32L24,41L41,32")]
I["palette"] = [L("M8,11Q8,8 11,8H19Q22,8 22,11V33A7,7 0 0 1 8,33Z"), L("M22,18L30,11L38,20L20,37M31,28H40V40H15"), D(15,33)]
I["text"] = [L("M11,15V9H37V15M24,9V39M17,39H31")]
I["shapes"] = [L("M15,8L26,27H4Z"), O(32,32,10)]
I["image"] = [B(8,8,32,32,7), O(18,18,3.5), L("M10,37L27,22L39,33")]
I["magic"] = [L("M22,7L26,17L37,18L29,25L32,36L22,30L12,36L15,25L7,18L18,17Z"), L("M34,34L41,41")]
I["qr"] = [B(8,8,12,12,3), B(28,8,12,12,3), B(8,28,12,12,3), L("M28,28H32V32M40,28V34H36V40H28V36M40,40H40.1")]
I["trash"] = [L("M9,13H39M19,8H29M13,13L15,37Q15,41 19,41H29Q33,41 33,37L35,13M20,21V33M28,21V33")]
I["copy"] = [B(17,17,23,23,6), L("M31,17V14Q31,8 25,8H14Q8,8 8,14V25Q8,31 14,31H17")]
I["paste"] = [L("M17,11H14Q10,11 10,15V37Q10,41 14,41H34Q38,41 38,37V15Q38,11 34,11H31"), B(17,7,14,8,3), L("M17,24H31M17,32H26")]
I["edit"] = [L("M9,39L11,30L31,10Q34,7 37,10L38,11Q41,14 38,17L18,37ZM28,13L35,20")]
I["shadow"] = [O(20,20,13), L("M33,17A13,13 0 1 1 17,33")]
I["opacity"] = [L("M24,7C31,16 37,22 37,29A13,12 0 0 1 11,29C11,22 17,16 24,7Z")]
I["rotate"] = [L("M39,24A15,15 0 1 1 34,13M36,6V15H27")]
I["front"] = [L("M9,41H39M24,33V9M14,19L24,9L34,19")]
I["back"] = [L("M9,7H39M24,15V39M14,29L24,39L34,29")]
I["crop"] = [L("M15,7V29Q15,33 19,33H41M7,15H29Q33,15 33,19V41")]
I["warp"] = [L("M10,10Q24,17 38,10Q32,24 38,38Q24,31 10,38Q16,24 10,10Z"), D(10,10,3.5), D(38,10,3.5), D(10,38,3.5), D(38,38,3.5)]
I["cube"] = [L("M24,7L39,15V33L24,41L9,33V15ZM9,15L24,23L39,15M24,23V41")]
I["draw"] = [L("M16,26L33,9Q36,6 39,9Q42,12 39,15L22,32M16,26L22,32M16,28Q10,28 10,34Q10,38 7,40Q19,43 20,34")]
I["erase"] = [L("M9,27L26,10Q28,8 30,10L40,20Q42,22 40,24L25,39H17L9,31Q7,29 9,27ZM18,18L32,32M25,39H41")]
I["sticker"] = [L("M24,8A16,16 0 1 0 40,24L24,8Q22,24 40,24"), L("M16,30Q20,34 26,32")]
I["save"] = [L("M11,13Q11,8 16,8H32Q37,8 37,13V40L24,32L11,40Z")]
I["share"] = [O(13,24,5), O(35,12,5), O(35,36,5), L("M17.5,21.5L30.5,14.5M17.5,26.5L30.5,33.5")]
I["folder"] = [L("M8,14Q8,9 13,9H19L24,15H35Q40,15 40,20V34Q40,39 35,39H13Q8,39 8,34Z")]
I["left"] = [L("M39,24H10M21,13L10,24L21,35")]

HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="48" android:viewportHeight="48">\n'
here = os.path.dirname(os.path.abspath(__file__))
for name, parts in I.items():
    xml, svg = HEAD, '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 48 48" width="330" height="330" style="background:#e7e9e0">'
    for kind, d, a, w in parts:
        if kind == "f":
            xml += f'  <path android:fillColor="#1D2119" android:fillAlpha="{a}" android:fillType="evenOdd" android:pathData="{d}"/>\n'
            svg += f'<path fill="#1d2119" fill-opacity="{a}" fill-rule="evenodd" d="{d}"/>'
        else:
            color = "#A9AEA2" if kind == "w" else "#1D2119"
            xml += f'  <path android:strokeColor="{color}" android:strokeAlpha="{a}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{d}"/>\n'
            svg += f'<path fill="none" stroke="{color}" stroke-opacity="{a}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" d="{d}"/>'
    open(f"{here}/../app/src/main/res/drawable/ic_{name}.xml", "w").write(xml + "</vector>\n")
    if len(sys.argv) > 1: open(f"{sys.argv[1]}/{name}.svg", "w").write(svg + "</svg>")
