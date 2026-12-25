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
I["play"] = [L("M15,10L38,24L15,38Z")]
I["link"] = [L("M21,27L27,21M20,17L26,11Q31,7 37,11Q41,17 37,22L31,28M28,31L22,37Q17,41 11,37Q7,31 11,26L17,20")]
I["mail"] = [B(7,11,34,26,6), L("M10,15L24,26L38,15")]
I["send"] = [L("M7,22L41,8L31,40L23,29ZM23,29L41,8")]
I["contact"] = [B(7,10,34,28,6), O(17,21,4), L("M11,31Q17,25 23,31M29,19H35M29,27H35")]
I["pin"] = [O(24,24,11), D(24,24,4), L("M24,6V13M24,35V42M6,24H13M35,24H42")]
I["phone"] = [L("M14,8L20,9L23,18L18,21Q21,28 27,31L31,26L40,29L40,35Q39,40 33,40Q19,38 10,21Q7,12 14,8Z")]
I["wifi"] = [L("M7,18Q24,4 41,18M13,26Q24,17 35,26M19,33Q24,29 29,33"), D(24,39,3)]
I["info"] = [O(24,24,16), L("M24,22V33"), D(24,16,2.5)]
I["grid"] = [B(8,8,32,32,7), L("M19,8V40M29,8V40M8,19H40M8,29H40")]
I["canvases"] = [B(8,15,25,25,6), L("M15,15V13Q15,8 20,8H35Q40,8 40,13V28Q40,33 35,33H33"), L("M9,35L17,28L23,33L27,30L32,34"), D(25,23)]
I["layers"] = [L("M24,7L41,16L24,25L7,16Z"), L("M7,24L24,33L41,24M7,32L24,41L41,32")]
I["palette"] = [L("M8,11Q8,8 11,8H19Q22,8 22,11V33A7,7 0 0 1 8,33Z"), L("M22,18L30,11L38,20L20,37M31,28H40V40H15"), D(15,33)]
I["text"] = [L("M11,15V9H37V15M24,9V39M17,39H31")]
I["shapes"] = [L("M24,6L33,21H15Z"), B(7,27,15,15,4), O(33.5,34.5,7.5)]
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

I["replace"] = [B(8,8,32,32,7), L("M16,21H31L26,16M32,28H17L22,33")]
I["select"] = [L("M10,16V10H16M22,10H26M32,10H38V16M38,22V26M10,22V26M10,32V38H16M22,38H26M32,32L40,40M32,38V32H38")]
I["scissors"] = [O(13,14,5), O(13,34,5), L("M17,17L40,34M17,31L40,14")]
I["enhance"] = [L("M9,39L29,19M26,16L32,22M36,8V14M33,11H39M15,9V15M12,12H18M38,27V33M35,30H41")]
I["bg_ai"] = [B(8,8,32,32,7), O(24,20,5), L("M14,40C14,28 34,28 34,40")]
I["watermark"] = [B(8,8,32,32,7), L("M14,30L19,18L24,30L29,18L34,30")]
I["trace"] = [L("M10,38C10,14 38,34 38,10"), B(6,34,8,8,2), B(34,6,8,8,2)]
I["face"] = [O(24,24,16), D(18,20), D(30,20), L("M17,29Q24,35 31,29")]
I["liquify"] = [L("M8,16Q16,8 24,16T40,16M8,26Q16,18 24,26T40,26M8,36Q16,28 24,36T40,36")]
I["resize"] = [B(8,8,32,32,7), L("M18,30L30,18M22,18H30V26M18,22V30H26")]
I["blur"] = [O(24,24,6), L("M24,8V11M24,37V40M8,24H11M37,24H40M13,13L15,15M33,33L35,35M35,13L33,15M15,33L13,35")]
I["depth"] = [L("M24,7C31,16 37,22 37,29A13,12 0 0 1 11,29C11,22 17,16 24,7ZM24,9V40")]
I["dodge"] = [O(24,24,9), L("M24,6V9M24,39V42M6,24H9M39,24H42M11,11L13,13M35,35L37,37M37,11L35,13M13,35L11,37")]
I["effect"] = [L("M9,39L27,21M34,8L36,14L42,16L36,18L34,24L32,18L26,16L32,14Z")]
I["drop"] = [L("M31,9L39,17M35,13L14,34L8,40L11,31L29,13")]
I["heal"] = [L("M13,27L27,13Q31,9 35,13Q39,17 35,21L21,35Q17,39 13,35Q9,31 13,27ZM19,21L27,29"), D(24,24)]
I["position"] = [O(24,24,11), D(24,24,3), L("M24,6V13M24,35V42M6,24H13M35,24H42")]
I["align"] = [L("M8,8V40M14,15H38M14,24H30M14,33H34")]
I["size"] = [B(8,19,21,21,5), L("M31,8H40V17M40,8L30,18")]
I["texture"] = [B(8,8,32,32,7), L("M9,22L22,9M9,36L36,9M19,39L39,19M32,39L39,32")]
I["tint"] = [O(24,17,9), O(17,30,9), O(31,30,9)]
I["filter"] = [L("M8,9H40L29,23V38L19,33V23Z")]
I["stroke"] = [B(8,8,32,32,9), B(16,16,16,16,4)]
I["mask"] = [O(24,24,16), L("M17,39L39,17M11,33L33,11M27,39L39,27")]
I["erasecolor"] = [L("M8,9H36L26,22V37L18,32V22ZM32,30L42,40M42,30L32,40")]
I["inner"] = [O(24,24,16), L("M16,30A10,10 0 0 1 30,15")]
I["bevel"] = [L("M8,8H40V40H8ZM16,16H32V32H16ZM8,8L16,16M40,8L32,16M8,40L16,32M40,40L32,32")]
I["blend"] = [O(19,24,12), O(29,24,12)]
I["perspective"] = [L("M14,11H34L41,37H7ZM24,11V37M10,24H38")]
I["bezier"] = [L("M9,34C9,8 39,8 39,34M10,14H38"), B(6,34,7,7,2), B(35,34,7,7,2), D(10,14,3), D(38,14,3)]
I["arrow"] = [L("M8,24H39M28,13L39,24L28,35")]
I["merge"] = [L("M10,8V16Q10,22 17,24T24,32V40M38,8V16Q38,22 31,24T24,32M17,33L24,40L31,33")]
I["read"] = [L("M8,17V11Q8,8 11,8H17M31,8H37Q40,8 40,11V17M40,31V37Q40,40 37,40H31M17,40H11Q8,40 8,37V31M16,18H32M16,24H32M16,30H26")]
I["table"] = [B(8,8,32,32,6), L("M8,19H40M8,29H40M24,19V40")]
I["video"] = [B(8,11,32,26,6), L("M20,18L31,24L20,30Z")]

I["close"] = [L("M15,15L33,33M33,15L15,33")]
I["check"] = [L("M11,25L20,34L37,15")]
I["minus"] = [L("M13,24H35")]
I["plus"] = [L("M13,24H35M24,13V35")]
I["more"] = [D(13,24,3), D(24,24,3), D(35,24,3)]
I["drag"] = [D(18,14,2.6), D(30,14,2.6), D(18,24,2.6), D(30,24,2.6), D(18,34,2.6), D(30,34,2.6)]
I["eye"] = [L("M6,24Q14,12 24,12T42,24Q34,36 24,36T6,24Z"), O(24,24,5)]
I["eyeoff"] = [L("M6,24Q14,12 24,12T42,24Q34,36 24,36T6,24ZM9,39L39,9")]
I["lock"] = [B(11,21,26,19,6), L("M17,21V16Q17,9 24,9T31,16V21")]
I["reset"] = [L("M36,17A14,14 0 0 0 12,19M12,31A14,14 0 0 0 36,29M36,9V17H28M12,39V31H20")]
I["lazy"] = [O(32,16,8), L("M28,20L13,35"), D(12,36,4), D(32,16,3)]
I["arc"] = [L("M11,38C11,22 22,12 37,11"), D(11,38,4), D(37,11,4), D(19,19,3)]
I["fill"] = [L("M21,8L38,25L23,39L8,24L25,10M9,24H36"), D(40,37,3.5)]
I["gradient"] = [O(20,21,12), L("M30,16A11,11 0 1 1 17,33")]
I["sliders"] = [L("M8,16H40M8,32H40"), F(circ(19,16,5)+circ(30,32,5))]
I["guides"] = [B(6,17,36,14,4), L("M14,17V24M21,17V22M28,17V24M35,17V22")]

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
