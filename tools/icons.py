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

plus = [F(rr(8, 8, 32, 32, 11), H), L("M24,14V34M14,24H34")]
I = {}
I["add"] = plus
I["export"] = [F(rr(13, 8, 22, 22, 7), H), F("M8,29C8,24 11,23 14,23C19,23 19,28 24,28S29,23 34,23C37,23 40,24 40,29V33C40,39 37,40 31,40H17C11,40 8,39 8,33Z"),
               L("M24,5V17M19.5,13L24,17.5L28.5,13"), ("w", "M20,34H28", S, 2.6)]
I["menu"] = [F(rr(8, 8, 32, 32, 11), H), L("M15,17H33M15,24H33M15,31H33")]
I["quote"] = [F("M9,24H17C20,24 23,26 23,30V34C23,38 20,39 17,39H14C11,39 9,37 9,34Z"), L("M10.5,27V21C10.5,15 13,12 17,10"),
              F("M27,24H35C38,24 41,26 41,30V34C41,38 38,39 35,39H32C29,39 27,37 27,34Z", H), L("M28.5,27V21C28.5,15 31,12 35,10", 3, H)]
I["undo"] = [F(rr(8, 18, 25, 25, 9), H), L("M28,10C35,9 40,14 40,22M32,6.5L27.5,10.2L32,14.5", 3.2)]
I["redo"] = [F(rr(15, 18, 25, 25, 9), H), L("M20,10C13,9 8,14 8,22M16,6.5L20.5,10.2L16,14.5", 3.2)]
I["zoom"] = [F(circ(21, 21, 14), H), L("M21,16.5V25.500M16.5,21H25.5"), F(circ(36, 36, 3.3))]
I["grid"] = [F(rr(8, 8, 32, 32, 11), H), L("M19,8V40M29,8V40M8,19H40M8,29H40")]
I["canvases"] = [F("M20,7H33C39,7 41,9 41,15V27C41,32 39,34 35,34V19C35,14 33,13 28,13H14C14,9 16,7 20,7Z", H),
                 L(rr(8, 15, 25, 25, 7)), F(circ(15.5, 22.5, 2.5)), F("M12,35L19,28L23,32L25,30L30,35Z")]
I["layers"] = [F("M21,7.5Q24,6 27,7.5L38,13Q41,15 38,17L27,22.500Q24,24 21,22.500L10,17Q7,15 10,13Z"),
               L("M9,23Q9,25 11,26L22,31Q24,32 26,31L37,26Q39,25 39,23", 3, H), L("M9,31Q9,33 11,34L22,39Q24,40 26,39L37,34Q39,33 39,31", 3, H)]
I["palette"] = [F("M24,34L37,34C40,34 41,36 41,37V37C41,39 40,41 37,41H17Z", H), F("M22,19L29,12Q32,10 34,12L38,16Q40,19 38,21L22,37Z", .55),
                F("M7,11Q7,7 11,7H18Q22,7 22,11V33C22,44 7,44 7,33ZM14.500,31a3,3 0 1,0 0.1,0z")]
I["text"] = [F(rr(8, 8, 32, 32, 11), H), L("M15,19V16H33V19M24,16V33M20,33H28")]
I["shapes"] = [F(circ(31, 31, 10.5), H), F("M14,9Q17,5 20,9L29,24Q31,29 26,29H8Q3,29 5,24Z")]
I["image"] = [F(rr(8, 8, 32, 32, 11), H), F(circ(18, 18, 4)), F("M9,35L18,29Q21,27 23,29Q25,31 28,28L33,24Q36,22 40,26V30C40,38 36,40 30,40H18C13,40 10,39 9,35Z")]
I["magic"] = [F("M20,10Q23,7 25,10L27,14L33,11Q37,10 36,14L35,20L40,23Q43,26 39,28L32,29L30,37Q28,41 25,38L21,33L13,35Q9,35 10,31L14,25L9,18Q8,14 12,14L18,15Z"),
              L("M35,35L40,40", 3, H)]
I["qr"] = [L(rr(8, 8, 13, 13, 4)), L(rr(27, 8, 13, 13, 4)), L(rr(8, 27, 13, 13, 4)), F("M12.500,12.500h4v4h-4zM31.500,12.500h4v4h-4zM12.500,31.500h4v4h-4z"),
           F("M26,26h5v5h-5zM36,26h5v5h-5zM31,31h5v5h-5zM26,36h5v5h-5zM36,36h5v5h-5z", H)]
I["trash"] = [F("M12,16H36L34,36Q33,41 28,41H20Q15,41 14,36Z", H), L("M8,13H40M19,8H29M20,23V33M28,23V33")]
I["copy"] = [F(rr(8, 8, 24, 24, 8), H), L(rr(17, 17, 23, 23, 8))]
I["paste"] = [F(rr(10, 11, 28, 30, 8), H), F(rr(17, 7, 14, 8, 3)), L("M18,25H30M18,32H26")]
I["edit"] = [F("M10,31L29,12Q32,10 34,12L36,14Q38,17 36,19L17,38L8,40Z"), L("M20,41H40", 3, H)]
I["shadow"] = [F(circ(28, 28, 13), H), F(circ(20, 20, 13))]
I["opacity"] = [F(rr(8, 8, 32, 32, 11), H), F("M24,12C30,20 34,24 34,29A10,10 0 0 1 14,29C14,24 18,20 24,12Z")]
I["rotate"] = [F(rr(15, 15, 18, 18, 6), H), L("M10,20C13,11 20,8 26,8.500C33,9 38,14 40,20M40,11V20H31")]
I["front"] = [F(rr(8, 8, 22, 22, 7), H), F(rr(18, 18, 22, 22, 7))]
I["back"] = [F(rr(18, 18, 22, 22, 7), H), F(rr(8, 8, 22, 22, 7))]
I["crop"] = [F(rr(15, 15, 18, 18, 5), H), L("M15,7V29Q15,33 19,33H41M7,15H29Q33,15 33,19V41")]
I["warp"] = [F("M9,10Q24,17 39,10Q33,24 39,38Q24,31 9,38Q15,24 9,10Z", H), F(circ(9, 10, 3.5)+circ(39, 10, 3.5)+circ(9, 38, 3.5)+circ(39, 38, 3.5))]
I["cube"] = [F("M24,7L39,15L24,23L9,15Z"), F("M9,18L22,25V41L9,34Z", H), F("M39,18L26,25V41L39,34Z", .65)]
I["draw"] = [F("M30,9Q35,6 39,10Q42,14 38,18L22,32L16,26Z", H), F("M14,29L20,35Q18,42 7,41Q11,37 10,33Q11,29 14,29Z")]
I["erase"] = [F("M9,27L25,10Q28,8 31,10L40,19Q42,22 40,25L26,39H17L9,31Q7,29 9,27Z", H), F("M9,27L17,19L32,34L26,39H17L9,31Q7,29 9,27Z"), L("M26,40H40", 3, H)]
I["sticker"] = [F("M24,8A16,16 0 1 0 40,24L24,24Z", H), F("M24,8L40,24Q24,24 24,8Z"), L("M16,29Q21,35 28,31")]
I["save"] = [F("M13,9H35Q39,9 39,13V40L24,32L9,40V13Q9,9 13,9Z", H), L("M17,18H31")]
I["share"] = [L("M15,24L33,13M15,24L33,35", 3, H), F(circ(14, 24, 6)+circ(34, 12, 6)+circ(34, 36, 6))]
I["folder"] = [F("M8,14Q8,9 13,9H19L24,14H35Q40,14 40,19V20H8Z", H), F("M8,21H40V33Q40,39 34,39H14Q8,39 8,33Z")]
I["left"] = [L("M38,24H11M21,13L10,24L21,35", 3.5)]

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
