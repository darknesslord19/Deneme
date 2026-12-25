"""Writes StickerArt.java: illustrated stickers in a 100x100 box. `python3 tools/stickers.py preview.svg` draws them."""
import math, sys
from pathlib_art import *

ALL = []        # (group, [ops])

def F(path, c1, c2=None):
    return 'F %s %s|%s' % (c1, c2 or c1, path)

def L(path, color, width):
    return 'L %s %s|%s' % (color, width, path)

def add(group, *ops):
    out = []
    for o in ops:
        out += o if isinstance(o, list) else [o]
    ALL.append((group, out))

INK = 'FF2A2233'
WHITE = 'FFFFFFFF'

def shine(cx, cy, rx, ry, a='B0FFFFFF'):
    return F(ellipse(cx, cy, rx, ry), a, '30FFFFFF')

def eye(x, y, r=4.2):
    return [F(ellipse(x, y, r, r * 1.18), INK), F(ellipse(x + r * .35, y - r * .45, r * .36), WHITE), F(ellipse(x - r * .3, y + r * .5, r * .18), WHITE)]

def happy(x, y, w=5):
    return L('M%s Q%s %s' % (pt(x - w, y + 2), pt(x, y - 6), pt(x + w, y + 2)), INK, 3)

def blush(x, y):
    return F(ellipse(x, y, 6, 3.6), '90FF5C8A')

def smile(cx, cy, w=8):
    return L('M%sQ%s %s' % (pt(cx - w, cy), pt(cx, cy + w), pt(cx + w, cy)), INK, 3)

def mouth_open(cx, cy, w=9):
    return [F('M%sQ%s %sZ' % (pt(cx - w, cy), pt(cx, cy + w * 2), pt(cx + w, cy)), 'FF6B2436'),
            F(ellipse(cx, cy + w * .72, w * .45, w * .25), 'FFFF7C93')]

def face(cx, cy, gap=13, open_=False):
    return eye(cx - gap, cy) + eye(cx + gap, cy) + [blush(cx - gap - 6, cy + 9), blush(cx + gap + 6, cy + 9)] + (mouth_open(cx, cy + 7, 6) if open_ else [smile(cx, cy + 8, 6)])

def sparkle(x, y, r, c='FFFFD23F'):
    k = r * .22
    return F('M%sQ%s %sQ%s %sQ%s %sQ%s %sZ' % (pt(x, y - r), pt(x + k, y - k), pt(x + r, y), pt(x + k, y + k), pt(x, y + r),
                                               pt(x - k, y + k), pt(x - r, y), pt(x - k, y - k), pt(x, y - r)), c)

SEV, KUT, YIL, DOG, YEM = 1, 2, 3, 4, 5

# ---- cute ----
add(SEV, F(heart(50, 52, 84, 76), 'FFFF6B8B', 'FFD6114A'), shine(31, 34, 10, 7), face(50, 48, 14))
add(SEV, F(star(50, 53, 5, 46, 24), 'FFFFE259', 'FFFF9F1C'), shine(37, 40, 6, 4), face(50, 52, 9, True))
add(SEV, F(ellipse(50, 52, 40), 'FFFFE066', 'FFFFB000'), shine(34, 30, 12, 8), happy(36, 46, 7), happy(64, 46, 7),
    blush(26, 58), blush(74, 58), mouth_open(50, 58, 13))
add(SEV, F(ellipse(50, 52, 40), 'FFFFE066', 'FFFFB000'), shine(34, 30, 12, 8), F(heart(36, 46, 20, 18), 'FFFF3D6E', 'FFC9003F'),
    F(heart(64, 46, 20, 18), 'FFFF3D6E', 'FFC9003F'), mouth_open(50, 63, 11))
add(SEV, F(ellipse(50, 52, 40), 'FFFFE066', 'FFFFB000'), shine(36, 24, 12, 6), F(rrect(18, 37, 29, 18, 8), 'FF3B3B55', 'FF0E0E18'),
    F(rrect(53, 37, 29, 18, 8), 'FF3B3B55', 'FF0E0E18'), L('M46 43Q50 40 54 43', INK, 3.5), L('M23 41L29 41', 'AAFFFFFF', 2.5),
    L('M58 41L64 41', 'AAFFFFFF', 2.5), smile(50, 66, 12))
# cat
add(SEV, F(poly((14, 48), (18, 8), (46, 26)), 'FFFFB347', 'FFF08030'), F(poly((86, 48), (82, 8), (54, 26)), 'FFFFB347', 'FFF08030'),
    F(poly((21, 34), (22, 17), (37, 27)), 'FFFF8FA8'), F(poly((79, 34), (78, 17), (63, 27)), 'FFFF8FA8'),
    F(ellipse(50, 57, 40, 35), 'FFFFC06A', 'FFF5913C'), F(ellipse(50, 70, 20, 15), 'FFFFF4E4'), eye(34, 52, 5), eye(66, 52, 5),
    F(poly((45, 62), (55, 62), (50, 68)), 'FFE8597A'), L('M50 68Q45 76 40 70M50 68Q55 76 60 70', INK, 2.5),
    L('M8 58L26 62M8 70L26 69M92 58L74 62M92 70L74 69', 'FF9A5A28', 2), L('M50 24L50 36M40 26L43 35M60 26L57 35', 'FFD9731F', 4))
# panda
add(SEV, F(ellipse(22, 24, 15), 'FF3A3A48', 'FF15151C'), F(ellipse(78, 24, 15), 'FF3A3A48', 'FF15151C'),
    F(ellipse(50, 55, 40, 37), 'FFFFFFFF', 'FFDCE3EC'), F(ellipse(33, 52, 11, 13), 'FF2B2B36'), F(ellipse(67, 52, 11, 13), 'FF2B2B36'),
    eye(35, 51, 5), eye(65, 51, 5), F(ellipse(50, 65, 7, 5), INK), L('M50 69Q45 78 40 73M50 69Q55 78 60 73', INK, 2.5), blush(22, 68), blush(78, 68))
# dog
add(SEV, F('M26 20C4 16 0 58 14 66C26 72 32 40 36 28Z', 'FF9C5B2E', 'FF6E3B18'), F('M74 20C96 16 100 58 86 66C74 72 68 40 64 28Z', 'FF9C5B2E', 'FF6E3B18'),
    F(ellipse(50, 54, 34, 37), 'FFF2C58F', 'FFD89A5B'), F(ellipse(50, 69, 22, 18), 'FFFFF1DC'), eye(37, 47, 5), eye(63, 47, 5),
    F(ellipse(50, 61, 8, 6), INK), L('M50 66L50 74M50 74Q44 79 39 74M50 74Q56 79 61 74', INK, 2.5),
    F('M45 77Q50 94 56 77Z', 'FFFF6F8F', 'FFD93A63'))
# frog
add(SEV, F(ellipse(28, 28, 17), 'FF8EE04E', 'FF4DB52E'), F(ellipse(72, 28, 17), 'FF8EE04E', 'FF4DB52E'),
    F(ellipse(50, 60, 43, 32), 'FF8EE04E', 'FF3E9E28'), F(ellipse(28, 28, 11), WHITE), F(ellipse(72, 28, 11), WHITE),
    eye(29, 29, 6), eye(71, 29, 6), L('M27 62Q50 82 73 62', INK, 3.5), blush(19, 62), blush(81, 62))
# rocket
add(SEV, F('M36 70L20 86L40 82Z', 'FFFF5C5C', 'FFC3222E'), F('M64 70L80 86L60 82Z', 'FFFF5C5C', 'FFC3222E'),
    F('M42 80Q50 112 58 80Z', 'FFFFD23F', 'FFFF5E1C'), F('M50 4C68 18 72 44 64 82L36 82C28 44 32 18 50 4Z', 'FFF7FAFF', 'FFB9C6DA'),
    F('M50 4C58 10 63 17 66 26L34 26C37 17 42 10 50 4Z', 'FFFF6464', 'FFD32F3D'), F(ellipse(50, 45, 11), 'FF39465C'),
    F(ellipse(50, 45, 7.5), 'FF8FE3FF', 'FF1E90D6'), shine(47, 42, 2.5, 2), sparkle(16, 24, 9), sparkle(86, 40, 6))
# ghost
add(SEV, F('M16 92L16 46C16 -2 84 -2 84 46L84 92L72 82L61 92L50 82L39 92L28 82Z', 'FFFFFFFF', 'FFCBD6F4'), eye(38, 42, 6), eye(62, 42, 6),
    blush(28, 56), blush(72, 56), mouth_open(50, 57, 8))

# ---- celebration ----
add(KUT, F(rrect(14, 42, 72, 50, 6), 'FFFF5F8A', 'FFC81E55'), F(rrect(9, 30, 82, 18, 5), 'FFFF80A4', 'FFE23A70'),
    F(rrect(43, 30, 14, 62, 0), 'FFFFE259', 'FFFFAA00'), F('M50 30C30 2 8 14 22 28C30 34 42 32 50 30Z', 'FFFFE259', 'FFFFAA00'),
    F('M50 30C70 2 92 14 78 28C70 34 58 32 50 30Z', 'FFFFE259', 'FFFFAA00'), F(ellipse(50, 29, 8, 7), 'FFFFC107', 'FFFF8F00'), L('M19 52L19 74', '80FFFFFF', 4))
add(KUT, L('M50 66Q42 78 52 84Q58 90 50 98', 'FF8A8A99', 2), F(ellipse(50, 36, 30, 34), 'FFFF6B6B', 'FFC1121F'),
    F(poly((50, 68), (44, 77), (56, 77)), 'FFC1121F'), shine(38, 22, 7, 11))
add(KUT, L('M28 62Q22 76 34 96M52 60Q58 78 46 96M74 56Q68 76 76 94', 'FF8A8A99', 1.6),
    F(ellipse(28, 40, 19, 23), 'FF5AD1FF', 'FF1565C0'), F(ellipse(74, 36, 18, 22), 'FFFFE066', 'FFFF9800'),
    F(ellipse(51, 32, 21, 26), 'FFC77DFF', 'FF6A1BB1'), shine(43, 20, 5, 8), shine(22, 30, 4, 7), shine(68, 27, 4, 7))
add(KUT, F(rrect(14, 54, 72, 34, 6), 'FFFFC2D9', 'FFF0679E'), F(rrect(24, 36, 52, 22, 5), 'FFFFF1C9', 'FFF5C76B'),
    F('M14 62C14 50 86 50 86 62C86 70 78 68 76 64C72 76 64 74 62 64C58 70 50 70 46 64C42 78 32 74 32 64C28 70 14 72 14 62Z', 'FFFFFFFF', 'FFF2E9F6'),
    F(rrect(36, 20, 5, 17, 2), 'FF5AD1FF'), F(rrect(59, 20, 5, 17, 2), 'FF7CF29B'), F(rrect(47.5, 16, 5, 21, 2), 'FFFF6B6B'),
    [F('M%sC%s %s %sC%s %s %sZ' % (pt(x, y), pt(x + 7, y + 7), pt(x + 3, y + 13), pt(x, y + 13), pt(x - 3, y + 13), pt(x - 7, y + 7), pt(x, y)), 'FFFFE259', 'FFFF7A00') for x, y in ((38.5, 6), (50, 2), (61.5, 6))],
    F(rrect(8, 86, 84, 8, 4), 'FFB9C6DA', 'FF8796AE'))
add(KUT, L('M26 22C4 20 6 50 34 52M74 22C96 20 94 50 66 52', 'FFF2A900', 7),
    F('M24 10L76 10L72 40C70 56 60 64 50 64C40 64 30 56 28 40Z', 'FFFFE57A', 'FFF29F05'), F(rrect(44, 62, 12, 18, 2), 'FFF2B820', 'FFC98600'),
    F(rrect(30, 78, 40, 9, 3), 'FFFFD54A', 'FFE09A00'), F(rrect(24, 85, 52, 11, 3), 'FF7A4A2A', 'FF4A2A14'), F(star(50, 32, 5, 13, 6), WHITE), shine(33, 24, 4, 10))
add(KUT, F(poly((10, 40), (26, 16), (74, 16), (90, 40), (50, 92)), 'FF8FF0FF', 'FF1479D9'), F(poly((26, 16), (38, 40), (10, 40)), 'FFC9F7FF', 'FF5CC8F2'),
    F(poly((26, 16), (50, 16), (38, 40)), 'FF6AD5F5'), F(poly((50, 16), (62, 40), (38, 40)), 'FFE0FBFF', 'FF9BE7FA'),
    F(poly((74, 16), (90, 40), (62, 40)), 'FF4FB7EE'), F(poly((38, 40), (62, 40), (50, 92)), 'FF62D0F7', 'FF2A93E0'), sparkle(84, 14, 11), sparkle(14, 70, 7))
add(KUT, F(poly((10, 80), (6, 24), (30, 48), (50, 14), (70, 48), (94, 24), (90, 80)), 'FFFFE259', 'FFF59F00'), F(rrect(10, 74, 80, 16, 4), 'FFFFC83D', 'FFD98C00'),
    F(ellipse(6, 24, 6), 'FFFF5C8A'), F(ellipse(50, 14, 7), 'FF5AD1FF'), F(ellipse(94, 24, 6), 'FF7CF29B'),
    F(ellipse(50, 82, 6), 'FFE8283C'), F(ellipse(28, 82, 4.5), 'FF3D7BFF'), F(ellipse(72, 82, 4.5), 'FF3D7BFF'), shine(24, 62, 4, 9))
add(KUT, F(poly((8, 94), (30, 34), (68, 72)), 'FFB565F5', 'FF5B2BB5'), L('M20 62L42 84M26 46L58 78', 'FFFFD23F', 5),
    F(ellipse(49, 53, 25, 10), 'FF4A1F8F'), L('M50 44Q46 22 58 8', 'FFFF5C8A', 5), L('M60 50Q78 30 94 34', 'FF2EC4B6', 5),
    L('M66 62Q82 58 92 70', 'FFFF9F1C', 5), sparkle(78, 16, 10), sparkle(36, 16, 6, 'FF5AD1FF'), F(ellipse(78, 50, 4), 'FFFF5C8A'),
    F(ellipse(92, 56, 3), 'FF5AD1FF'), F(ellipse(66, 28, 3.5), 'FF7CF29B'), F(rrect(84, 8, 7, 7, 1), 'FFC77DFF'))
add(KUT, F('M32 98C8 74 14 46 34 38C30 22 46 16 46 2C68 14 66 30 62 38C70 36 74 28 74 22C92 42 92 78 68 98Z', 'FFFF8A00', 'FFE5262B'),
    F('M40 98C26 80 34 64 48 52C46 66 60 62 58 48C76 66 74 86 60 98Z', 'FFFFE259', 'FFFFA000'), eye(42, 80, 3.6), eye(58, 80, 3.6), smile(50, 87, 5))

# ---- new year ----
add(YIL, F(poly((50, 8), (72, 34), (62, 34), (82, 58), (70, 58), (92, 84), (8, 84), (30, 58), (18, 58), (38, 34), (28, 34)), 'FF3CCB6B', 'FF0B6B3A'),
    F(rrect(43, 82, 14, 14, 2), 'FF9C5B2E', 'FF6E3B18'), L('M36 42Q52 52 66 44M28 66Q52 80 74 66', 'FFFFD23F', 3),
    F(ellipse(40, 57, 4.5), 'FFFF5C6A'), F(ellipse(62, 62, 4.5), 'FF5AD1FF'), F(ellipse(50, 34, 4), 'FFC77DFF'), F(ellipse(30, 76, 4.5), 'FFFFE259'), F(ellipse(70, 77, 4.5), 'FFFF5C6A'), F(star(50, 11, 5, 11, 5), 'FFFFE259', 'FFFFAA00'))
add(YIL, L('M26 30L18 14L8 12M18 14L20 4M74 30L82 14L92 12M82 14L80 4', 'FF8A5A33', 6),
    F(ellipse(16, 42, 12, 7), 'FFB57A4A', 'FF8A5630'), F(ellipse(84, 42, 12, 7), 'FFB57A4A', 'FF8A5630'),
    F(ellipse(50, 56, 32, 36), 'FFC48A58', 'FF9A6238'), F(ellipse(50, 74, 21, 17), 'FFF6DDBE'), eye(37, 50, 5.5), eye(63, 50, 5.5),
    F(ellipse(50, 70, 10, 8.5), 'FFFF5252', 'FFC1121F'), shine(46.5, 67, 3, 2.2), L('M42 83Q50 89 58 83', INK, 2.5), blush(27, 66), blush(73, 66))
add(YIL, F(ellipse(50, 70, 32, 27), 'FFFFFFFF', 'FFD3E0F2'), F(ellipse(50, 36, 24), 'FFFFFFFF', 'FFDFE9F7'), eye(41, 32, 3.8), eye(59, 32, 3.8),
    F('M49 38L74 43L49 46Z', 'FFFF9F1C', 'FFF26B00'), L('M38 48Q50 57 62 48', INK, 2.2), F(rrect(29, 52, 42, 10, 5), 'FFFF4D5E', 'FFC1121F'),
    F(rrect(58, 56, 11, 24, 4), 'FFFF4D5E', 'FFC1121F'), F(rrect(31, 12, 38, 6, 3), 'FF33334A'), F(rrect(37, 2, 26, 13, 3), 'FF45455E', 'FF23233A'),
    F(ellipse(50, 72, 3.2), INK), F(ellipse(50, 83, 3.2), INK))
add(YIL, F('M12 74C20 40 40 10 70 14C86 16 92 30 90 46C82 32 74 30 68 36C74 46 78 60 80 74Z', 'FFFF4D5E', 'FFB30F22'),
    F(rrect(8, 70, 78, 20, 10), 'FFFFFFFF', 'FFDCE3EF'), F(ellipse(89, 50, 10), 'FFFFFFFF', 'FFDCE3EF'), L('M30 62C36 44 46 30 58 24', '60FFFFFF', 5))
add(YIL, F(rrect(40, 8, 20, 14, 3), 'FFFFD54A', 'FFC98600'), L('M50 8C42 -2 58 -2 50 8', 'FFC98600', 2.5), F(ellipse(50, 57, 37), 'FFFF5C6A', 'FFA50E20'),
    L('M14 50Q50 66 86 50', 'FFFFE259', 6), L('M18 72Q50 86 82 72', 'FF7CF29B', 4), sparkle(50, 42, 10, WHITE), shine(32, 36, 7, 10))
add(YIL, [L('M50 6L50 94M12 28L88 72M12 72L88 28', 'FF35A8F0', 7), L('M38 12L50 22L62 12M38 88L50 78L62 88M12 42L26 36L24 20M88 58L74 64L76 80M12 58L26 64L24 80M88 42L74 36L76 20', 'FF35A8F0', 5), F(ellipse(50, 50, 9), 'FFBFE9FF', 'FF6CC6FF')])
add(YIL, L('M62 8C30 6 34 34 34 46', 'FFE8283C', 15), L('M62 8C78 9 82 22 78 30', 'FFE8283C', 15), L('M34 46L34 92', 'FFE8283C', 15),
    L('M36 24L47 33M27 44L41 52M27 62L41 70M27 80L41 88M50 2L54 16M71 8L64 20', WHITE, 6), F('M46 54C62 38 82 44 70 60C86 56 86 76 70 70C76 84 56 86 56 70C40 80 34 62 46 54Z', 'FF3CCB6B', 'FF0B6B3A'),
    F(ellipse(56, 64, 5), 'FFFF5C6A', 'FFC1121F'), F(ellipse(66, 62, 4.5), 'FFFF5C6A', 'FFC1121F'))

# ---- nature ----
add(DOG, [F(ellipse(50 + 28 * math.cos(math.radians(a)), 50 + 28 * math.sin(math.radians(a)), 18), 'FFFF9EC4', 'FFF2508F') for a in range(-90, 270, 72)],
    F(ellipse(50, 50, 19), 'FFFFE259', 'FFFFAA00'), face(50, 48, 7))
add(DOG, [F(poly((50 + 48 * math.cos(math.radians(a)), 50 + 48 * math.sin(math.radians(a))), (50 + 30 * math.cos(math.radians(a - 16)), 50 + 30 * math.sin(math.radians(a - 16))), (50 + 30 * math.cos(math.radians(a + 16)), 50 + 30 * math.sin(math.radians(a + 16)))), 'FFFFB11B', 'FFFF7A00') for a in range(0, 360, 36)],
    F(ellipse(50, 50, 29), 'FFFFE259', 'FFFFAE00'), happy(39, 46, 5), happy(61, 46, 5), blush(32, 55), blush(68, 55), mouth_open(50, 55, 8))
add(DOG, F('M62 6C32 8 10 28 10 54C10 78 30 94 54 94C72 94 86 84 92 70C58 82 38 62 40 40C42 24 50 12 62 6Z', 'FFFFF0A0', 'FFFFB82E'),
    happy(27, 54, 5), blush(30, 66), smile(40, 70, 5), sparkle(72, 24, 11), sparkle(90, 46, 6), sparkle(60, 44, 5))
add(DOG, [L('M%sC%s %s %s' % (pt(50 - r, 72), pt(50 - r, 72 - r * 1.33), pt(50 + r, 72 - r * 1.33), pt(50 + r, 72)), c, 7.5)
          for r, c in ((42, 'FFFF4D5E'), (35, 'FFFF9F1C'), (28, 'FFFFE259'), (21, 'FF4CD97B'), (14, 'FF35A8F0'), (7, 'FF9B5DE5'))],
    [F(ellipse(x, y, r), WHITE, 'FFDCEBFF') for x, y, r in ((14, 76, 11), (27, 74, 13), (73, 74, 13), (86, 76, 11))])
add(DOG, [F(ellipse(x, y, r), 'FFFFFFFF', 'FFBFD9FF') for x, y, r in ((27, 58, 19), (50, 43, 26), (74, 57, 19))],
    F(rrect(10, 56, 82, 24, 12), 'FFE3EFFF', 'FFBFD9FF'), face(50, 55, 12))
add(DOG, F(rrect(44, 14, 12, 70, 6), 'FF4CC46A', 'FF1E7A40'), L('M46 52L24 52L24 30', 'FF33A352', 11), L('M54 62L77 62L77 40', 'FF33A352', 11),
    F(rrect(38, 14, 24, 66, 12), 'FF62D97C', 'FF22884A'), eye(45, 36, 3.5), eye(56, 36, 3.5), smile(50.5, 44, 4), F(ellipse(56, 14, 7), 'FFFF7AA8', 'FFE8367A'),
    F(poly((26, 76), (74, 76), (67, 97), (33, 97)), 'FFE88A52', 'FFB5542A'), F(rrect(22, 72, 56, 9, 3), 'FFF5A36E', 'FFD2713F'))
add(DOG, F('M14 86C6 40 36 8 90 10C92 62 62 94 14 86Z', 'FF8EE04E', 'FF1F8A46'), L('M14 86Q44 60 72 30', 'FF146B34', 3.5),
    L('M32 70L30 50M46 56L46 34M60 42L62 24M32 70L52 72M46 56L68 58M60 42L78 40', 'B0146B34', 2.2), shine(38, 34, 7, 12, '70FFFFFF'))
add(DOG, F(ellipse(50, 50, 9, 24), 'FF4A3A5C', 'FF241A30'), F('M46 40C20 4 0 20 10 40C16 54 34 52 46 48Z', 'FFFFA13D', 'FFF2508F'),
    F('M54 40C80 4 100 20 90 40C84 54 66 52 54 48Z', 'FFFFA13D', 'FFF2508F'), F('M46 52C24 50 14 68 24 80C36 90 46 70 48 58Z', 'FF9B5DE5', 'FF5B2BB5'),
    F('M54 52C76 50 86 68 76 80C64 90 54 70 52 58Z', 'FF9B5DE5', 'FF5B2BB5'), F(ellipse(24, 30, 6), 'C0FFFFFF'), F(ellipse(76, 30, 6), 'C0FFFFFF'),
    L('M48 28Q40 12 32 12M52 28Q60 12 68 12', INK, 2.5), eye(45, 36, 2.6), eye(55, 36, 2.6))

# ---- food ----
add(YEM, F('M22 38L78 38L72 90C71 96 29 96 28 90Z', 'FFFF7A66', 'FFD83A2E'), L('M76 48C96 46 94 74 73 74', 'FFD83A2E', 8),
    F(ellipse(50, 38, 28, 8), 'FF7A4524', 'FF4A2410'), L('M38 26C30 18 46 14 38 4M54 26C46 18 62 14 54 4M70 26C62 18 76 16 70 8', 'FFB9C6DA', 4), face(50, 62, 11))
add(YEM, F('M22 46L78 46L52 96C51 98 49 98 48 96Z', 'FFF2B866', 'FFC9802E'), L('M32 58L60 82M44 50L68 68M68 58L40 82M56 50L32 68', 'B0A8651C', 2),
    F(ellipse(50, 38, 30, 22), 'FFFF8FB8', 'FFF04F8A'), F(ellipse(50, 22, 21, 17), 'FFFFF0C2', 'FFF7C873'), F(ellipse(50, 8, 7), 'FFFF4D5E', 'FFB30F22'),
    F('M20 44C24 58 32 56 34 48C40 62 48 56 50 50C56 62 64 56 66 48C70 58 78 56 80 44Z', 'FFF76C9E'), eye(40, 36, 3.5), eye(60, 36, 3.5), smile(50, 42, 5))
add(YEM, F(ellipse(50, 52, 43), 'FFF2B866', 'FFC98232'), F('M50 14C74 14 90 30 88 50C88 58 80 56 78 62C76 72 68 68 62 76C54 86 46 72 38 78C28 82 28 68 20 66C10 60 12 50 12 46C16 26 30 14 50 14Z', 'FFFF8FC0', 'FFE8488A'),
    F(ellipse(50, 50, 14), 'FFC98232', 'FFF2B866'), L('M28 34L34 30M46 22L53 23M68 28L72 34M76 46L77 53M24 50L28 56M62 66L68 62M38 66L42 70M60 30L58 36', WHITE, 4),
    L('M34 46L38 40M68 44L62 46', 'FF5AD1FF', 4), shine(30, 28, 7, 5))
add(YEM, F('M50 6C68 6 70 26 78 42C90 62 84 94 50 94C16 94 10 62 22 42C30 26 32 6 50 6Z', 'FF6FAE3A', 'FF2F6B1E'),
    F('M50 13C63 13 64 30 72 45C82 62 76 86 50 86C24 86 18 62 28 45C36 30 37 13 50 13Z', 'FFF4F7B0', 'FFC5DE5C'),
    F(ellipse(50, 66, 16), 'FFA8652E', 'FF6E3B14'), shine(44, 60, 4, 5), eye(40, 36, 4), eye(60, 36, 4), smile(50, 43, 5), blush(31, 45), blush(69, 45))
add(YEM, F('M8 24C36 8 64 8 92 24L54 94C52 97 48 97 46 94Z', 'FFFFD666', 'FFFFAE1F'), F('M8 24C36 8 64 8 92 24L86 35C62 22 38 22 14 35Z', 'FFF2A455', 'FFC96E22'),
    F(ellipse(36, 44, 9), 'FFE8483C', 'FFB31F17'), F(ellipse(62, 40, 9), 'FFE8483C', 'FFB31F17'), F(ellipse(50, 66, 8), 'FFE8483C', 'FFB31F17'),
    F(ellipse(52, 30, 3.5), 'FF4C9A2A'), F(ellipse(36, 61, 3.5), 'FF4C9A2A'), F(ellipse(62, 58, 3), 'FF4C9A2A'))
add(YEM, F('M50 26C66 14 92 22 90 52C88 78 70 98 58 92C52 89 48 89 42 92C30 98 12 78 10 52C8 22 34 14 50 26Z', 'FFFF5C5C', 'FFB80F22'),
    L('M50 27C50 16 52 10 58 5', 'FF7A4524', 4.5), F('M55 18C62 2 80 4 84 10C78 22 64 24 55 18Z', 'FF7CD94E', 'FF2F8A2A'), shine(27, 42, 6, 11), face(50, 54, 13))
add(YEM, F('M8 30L92 30C92 70 72 94 50 94C28 94 8 70 8 30Z', 'FF2FA84F', 'FF14672F'), F('M16 30L84 30C84 62 68 84 50 84C32 84 16 62 16 30Z', 'FFF4FFE0'),
    F('M22 30L78 30C78 58 66 76 50 76C34 76 22 58 22 30Z', 'FFFF5C6A', 'FFE02240'),
    [F(ellipse(x, y, 2.6, 4), INK) for x, y in ((36, 42), (50, 38), (64, 42), (42, 58), (58, 58))])
add(YEM, F(rrect(22, 34, 56, 62, 10), 'FFE9F7FF', 'FFBFE3F7'), F('M24 48L76 48L72 90C72 95 28 95 28 90Z', 'FFD9A066', 'FF8A4B22'),
    F(rrect(17, 26, 66, 13, 6), 'FF6B4A8F', 'FF3E2660'), L('M56 26L68 3', 'FFFF5C8A', 6),
    [F(ellipse(x, y, 4.5), 'FF2A1A14') for x, y in ((34, 84), (45, 87), (56, 83), (66, 86), (40, 76), (61, 74))], face(50, 61, 10))


# ---- the + menu's tabs: blob faces, cats, bears, nature, objects, and the flat decorations ----
def add_blob(c1, c2, *features):
    add(20, F('M50 8C76 8 92 30 92 54C92 80 74 92 50 92C26 92 8 80 8 54C8 30 24 8 50 8Z', c1, c2), shine(32, 24, 11, 7), *features)

def dot_eyes(y=50): return eye(36, y, 4.6) + eye(64, y, 4.6)
def cheeks(y=62): return [blush(25, y), blush(75, y)]
def arcs(y=50): return [happy(36, y, 7), happy(64, y, 7)]
def cross(x, y): return L('M%s L%s M%s L%s' % (pt(x - 4, y - 4), pt(x + 4, y + 4), pt(x + 4, y - 4), pt(x - 4, y + 4)), INK, 3)
def hearts(y=49): return [F(heart(36, y, 17, 15), 'FFFF3D6E', 'FFC9003F'), F(heart(64, y, 17, 15), 'FFFF3D6E', 'FFC9003F')]
def shades(): return [F(rrect(20, 42, 26, 16, 7), 'FF3B3B55', 'FF0E0E18'), F(rrect(54, 42, 26, 16, 7), 'FF3B3B55', 'FF0E0E18'), L('M45 48Q50 45 55 48', INK, 3.5)]
def wink(): return eye(36, 50, 4.6) + [L('M58 50L70 50', INK, 3.5)]
def squint(): return [L('M30 45L40 50L30 55M70 45L60 50L70 55', INK, 3.5)]
def zzz(): return L('M72 20L82 20L72 30L82 30M84 6L92 6L84 14L92 14', 'FF3457C9', 3)
def wavy(y=66): return L('M42 %d Q46 %d 50 %d Q54 %d 58 %d' % (y, y - 5, y, y + 5, y), INK, 3)

def moods():
    return [dot_eyes() + cheeks() + [smile(50, 63, 8)], arcs() + cheeks() + mouth_open(50, 61, 9), hearts() + cheeks() + mouth_open(50, 64, 8),
            wink() + cheeks() + [smile(50, 63, 9)], shades() + cheeks(66) + [smile(50, 68, 10)], squint() + cheeks() + mouth_open(50, 60, 9),
            [cross(36, 50), cross(64, 50), wavy()] + cheeks(), dot_eyes() + cheeks() + [F(ellipse(50, 68, 6, 7), 'FF6B2436')]]

for c1, c2 in (('FFFFAE7A', 'FFFF6F59'), ('FF7FEBD3', 'FF14B8A6')):
    for m in moods():
        add_blob(c1, c2, *m)

def cat(*face_):
    add(21, F(poly((15, 46), (17, 9), (45, 26)), 'FFB7BEDD', 'FF8089B5'), F(poly((85, 46), (83, 9), (55, 26)), 'FFB7BEDD', 'FF8089B5'),
        F(poly((22, 33), (23, 18), (36, 27)), 'FFFF9DB4'), F(poly((78, 33), (77, 18), (64, 27)), 'FFFF9DB4'),
        F(ellipse(50, 57, 40, 35), 'FFAAB2D6', 'FF737CAB'), L('M6 58L24 62M6 70L24 69M94 58L76 62M94 70L76 69', 'FF4B5280', 2), *face_)

def bear(*face_):
    add(21, F(ellipse(22, 24, 15), 'FFC9935C', 'FF9A6334'), F(ellipse(78, 24, 15), 'FFC9935C', 'FF9A6334'), F(ellipse(22, 24, 7), 'FFF2CBA0'),
        F(ellipse(78, 24, 7), 'FFF2CBA0'), F(ellipse(50, 56, 40, 37), 'FFC9935C', 'FF9A6334'), F(ellipse(50, 70, 19, 15), 'FFFFEBD2'), *face_)

nose = F(ellipse(50, 62, 5.5, 4), INK)
for maker, up in ((cat, 0), (bear, 0)):
    maker(*(dot_eyes() + cheeks(66) + [nose, smile(50, 71, 6)]))
    maker(*(hearts(48) + cheeks(66) + [nose] + mouth_open(50, 71, 6)))
    maker(*(arcs() + cheeks(66) + [nose, F(ellipse(50, 74, 3.5, 4), 'FF6B2436'), zzz()]))
    maker(*(shades() + cheeks(66) + [nose, smile(50, 71, 7)]))
    maker(*(squint() + cheeks(66) + [nose] + mouth_open(50, 70, 7)))
    maker(*(wink() + cheeks(66) + [nose, smile(50, 71, 6)]))

def petals(n, R, r, c1, c2, cx=50, cy=50):
    return [F(ellipse(cx + R * math.cos(2 * math.pi * i / n), cy + R * math.sin(2 * math.pi * i / n), r), c1, c2) for i in range(n)]

for a, b in (('FFFF9DC2', 'FFF4558F'), ('FFFFF2A6', 'FFFFC93C'), ('FFC7B2FF', 'FF8B6CF6')):
    add(22, petals(6, 26, 17, a, b), F(ellipse(50, 50, 19), 'FFFFE259', 'FFFF9F1C'), *face(50, 46, 7))
add(22, [F('M%sL%sL%sZ' % (pt(50 + 26 * math.cos(a - .2), 50 + 26 * math.sin(a - .2)), pt(50 + 46 * math.cos(a), 50 + 46 * math.sin(a)),
            pt(50 + 26 * math.cos(a + .2), 50 + 26 * math.sin(a + .2))), 'FFFFC93C', 'FFFF9F1C') for a in [i * math.pi / 5 for i in range(10)]],
    F(ellipse(50, 50, 28), 'FFFFE259', 'FFFFB000'), *face(50, 45, 11))
add(22, F(ellipse(32, 58, 20), 'FFFFFFFF', 'FFCFE3FF'), F(ellipse(52, 45, 26), 'FFFFFFFF', 'FFCFE3FF'), F(ellipse(72, 58, 19), 'FFFFFFFF', 'FFCFE3FF'),
    F(rrect(14, 54, 76, 24, 12), 'FFFFFFFF', 'FFCFE3FF'), *face(51, 54, 12))
add(22, F('M50 6C50 6 82 46 82 64C82 82 68 94 50 94C32 94 18 82 18 64C18 46 50 6 50 6Z', 'FF8FDBFF', 'FF1E8FE0'), shine(35, 58, 6, 11), *face(50, 60, 11))
add(22, F('M10 90C10 40 40 10 90 10C90 60 60 90 10 90Z', 'FF8BE05A', 'FF2F9A2E'), L('M12 88Q45 55 78 22', 'FF1F6B1F', 3), *face(52, 46, 11))
add(22, F('M62 8C34 12 14 30 14 54C14 78 34 94 58 94C74 94 86 86 92 74C58 82 36 62 40 38C42 24 50 14 62 8Z', 'FFFFE9A0', 'FFFFC43C'),
    happy(34, 52, 5), blush(30, 64), smile(42, 70, 5), sparkle(72, 30, 10), sparkle(84, 52, 6))

add(23, F(heart(50, 52, 84, 76), 'FFFF6B8B', 'FFD6114A'), shine(31, 34, 10, 7), *face(50, 48, 14))
add(23, F(star(50, 53, 5, 46, 24), 'FFFFE259', 'FFFF9F1C'), *face(50, 52, 9, True))
add(23, F(rrect(14, 40, 72, 52, 8), 'FFFF7A9A', 'FFE0355F'), F(rrect(9, 30, 82, 18, 6), 'FFFF93AE', 'FFFF5C7E'), F(rrect(43, 30, 14, 62, 0), 'FFFFE259', 'FFFFB000'),
    L('M50 29C30 2 14 24 50 29C86 24 70 2 50 29', 'FFFFC93C', 6))
add(23, F('M50 6C74 6 86 24 86 42C86 62 68 74 50 76C32 74 14 62 14 42C14 24 26 6 50 6Z', 'FF9DD6FF', 'FF3A86F0'), F(poly((44, 74), (56, 74), (50, 84)), 'FF3A86F0'),
    L('M50 84Q40 90 52 96', 'FF5B6B7A', 2), shine(31, 26, 7, 12), *face(50, 40, 12))
add(23, F(rrect(18, 24, 56, 62, 12), 'FFFFF6EC', 'FFE8D9C6'), L('M74 40C98 38 98 72 72 70', 'FFE8D9C6', 9), L('M34 6Q28 12 34 18M48 4Q42 12 48 18M62 6Q56 12 62 18', 'FFB7C0CC', 3), *face(46, 52, 11))
add(23, F(rrect(16, 16, 68, 74, 8), 'FF7C9CFF', 'FF3D5BD9'), F(rrect(26, 16, 58, 66, 4), 'FFFFFFFF', 'FFE7ECFF'), L('M36 30L72 30', 'FF9AA8D9', 4), *face(55, 52, 9))

# ribbons, rosettes and price cards
def rosette(c1, c2, centre):
    add(30, F(poly((30, 56), (20, 96), (33, 88), (42, 98), (50, 62)), c2), F(poly((70, 56), (80, 96), (67, 88), (58, 98), (50, 62)), c2),
        petals(16, 30, 8, c1, c2, 50, 40), F(ellipse(50, 40, 31), c1, c2), F(ellipse(50, 40, 21), centre, centre))
rosette('FF4F9BFF', 'FF1B5FD0', 'FFFFFFFF'); rosette('FFFF6B6B', 'FFC81E3A', 'FFFFF3D6'); rosette('FFFFD45C', 'FFE09400', 'FFFFFFFF')
add(30, F('M14 18L86 18L86 82L14 82Z', 'FFFFF0C8', 'FFF0D79A'), F(ellipse(14, 24, 9, 8), 'FFEFD08A', 'FFC99B4A'), F(ellipse(86, 76, 9, 8), 'FFEFD08A', 'FFC99B4A'),
    L('M14 16L86 16M14 84L86 84', 'FFC99B4A', 4))
add(30, F(poly((28, 24), (94, 24), (94, 76), (28, 76), (6, 50)), 'FFD9AE74', 'FFB9854A'), F(ellipse(26, 50, 6), 'FFFFFFFF'), L('M22 50Q4 40 8 62', 'FF7A5A32', 2.5))
add(30, F('M6 24L94 24L94 40C84 40 84 60 94 60L94 76L6 76L6 60C16 60 16 40 6 40Z', 'FFFFB53C', 'FFFF8A00'), L('M68 30L68 70', 'B0FFFFFF', 2.5))
add(30, petals(20, 38, 7, 'FF2A2A33', 'FF101015'), F(ellipse(50, 50, 40), 'FF2A2A33', 'FF101015'), L(ellipse(50, 50, 31), 'FFD9A93C', 2.5))
add(30, F(poly((0, 30), (30, 30), (100, 100), (70, 100)), 'FFFF5A5A', 'FFC4162E'), L('M20 30L90 100', 'B0FFD0D0', 2))
add(30, F(poly((4, 34), (96, 34), (82, 52), (96, 70), (4, 70), (18, 52)), 'FF7C5CFF', 'FF4A2FC0'))
add(30, F(poly((24, 6), (76, 6), (76, 94), (50, 76), (24, 94)), 'FFFF5E7A', 'FFD11A4A'), F(star(50, 38, 5, 16, 7), 'FFFFFFFF'))

# speech marks
def bubble(c1, c2, *inside):
    add(31, F('M20 14L80 14C90 14 94 22 94 32L94 58C94 70 88 76 78 76L46 76L26 92L30 76L20 76C10 76 6 68 6 58L6 32C6 22 10 14 20 14Z', c1, c2), *inside)
bubble('FFFF5C7C', 'FFE11D55', F(heart(30, 45, 20, 18), 'FFFFFFFF'),
    L('M58 41C58 34 45 34 45 41C45 48 58 48 58 41L58 45C58 54 50 56 46 53M78 41C78 34 65 34 65 41C65 48 78 48 78 41L78 45C78 54 70 56 66 53', 'FFFFFFFF', 4))
bubble('FF8B6CF6', 'FF5B36D6', F(ellipse(36, 40, 9), 'FFFFFFFF'), F(ellipse(62, 40, 9), 'FFFFFFFF'), L('M44 40Q44 56 30 58M70 40Q70 56 56 58', 'FFFFFFFF', 6))
bubble('FF2DD4BF', 'FF0F9488', F(ellipse(28, 45, 6), 'FFFFFFFF'), F(ellipse(50, 45, 6), 'FFFFFFFF'), F(ellipse(72, 45, 6), 'FFFFFFFF'))
bubble('FFFFFFFF', 'FFE6ECF2', L('M24 34L76 34M24 46L70 46M24 58L56 58', 'FF9AA7B5', 5))
bubble('FFFFD23F', 'FFFF9F1C', L('M50 30L50 50', 'FF3A2A10', 8), F(ellipse(50, 63, 5), 'FF3A2A10'))
bubble('FF4F9BFF', 'FF1B5FD0', L('M28 46L44 60L74 30', 'FFFFFFFF', 8))

# hand-drawn marks
for c in ('FFFF4D6D', 'FF2F6BFF'):
    add(32, L('M8 66C30 30 58 26 86 44', c, 5), L('M68 40L87 45L80 26', c, 5))
add(32, L('M52 12C20 10 6 34 10 56C16 90 66 96 86 70C100 44 80 14 40 16', 'FFFF4D6D', 4.5))
add(32, L('M6 52C30 44 64 42 94 46M14 64C40 56 62 56 86 58', 'FFFF9F1C', 5))
add(32, L('M50 8L61 38L93 39L68 58L78 90L50 70L22 90L32 58L7 39L39 38Z', 'FFFFB000', 4.5))
add(32, L('M50 86C10 60 8 26 30 18C42 14 50 24 50 32C50 24 60 12 74 18C96 30 86 62 50 86C46 90 40 88 36 84', 'FFFF3D6E', 4.5))
add(32, L('M8 50Q18 30 28 50Q38 70 48 50Q58 30 68 50Q78 70 92 46', 'FF7B2FF7', 5.5))
add(32, L('M50 12L50 30M50 70L50 88M12 50L30 50M70 50L88 50M23 23L35 35M65 65L77 77M23 77L35 65M65 35L77 23', 'FF14B8A6', 5.5))
add(32, L('M10 80C40 70 20 30 46 30C72 30 50 76 76 66C92 58 86 34 88 20', 'FF2A2233', 4), L('M76 28L89 17L96 33', 'FF2A2233', 4))

# paper
for c1, c2, fold in (('FFFFF1A8', 'FFFFE066', 'FFE9C32E'), ('FFFFC9DD', 'FFFF9DC2', 'FFE86A9C'), ('FFC9F2FF', 'FF9DE0F5', 'FF4FB7DA')):
    add(33, F('M10 10L90 10L90 70L70 92L10 92Z', c1, c2), F('M90 70L70 72L70 92Z', fold, fold))
add(33, F('M8 20L20 14L32 22L46 13L60 21L74 12L92 20L90 78L78 86L64 77L50 87L36 78L22 86L10 80Z', 'FFFFFDF6', 'FFEDE6D6'))
for c in ('C0FFD166', 'C07FDBDA', 'C0FF9AA2'):
    add(33, F('M4 40L10 34L4 30L96 36L90 44L96 50L90 58L96 66L4 62L10 54L4 48Z', c, c))
add(33, F(rrect(14, 16, 72, 78, 6), 'FFFFFFFF', 'FFF1F4F8'), L('M24 36L76 36M24 50L76 50M24 64L76 64M24 78L56 78', 'FFB8C6DA', 2.5), F(ellipse(50, 14, 9), 'FFE8483C', 'FFB31F17'))

# geometric decorations
T1, O1, N1 = 'FF14B8A6', 'FFFF7A2F', 'FF1E2A52'
add(34, F('M6 30C6 6 48 6 48 30Z', T1, T1), F('M52 6C52 30 94 30 94 6Z', O1, O1), F('M6 38C6 62 48 62 48 38Z', O1, O1), F('M52 62C52 38 94 38 94 62Z', N1, N1),
    F('M6 94C6 70 48 70 48 94Z', N1, N1), F(ellipse(73, 82, 12), T1, T1))
add(34, L('M6 62L22 38L38 62L54 38L70 62L86 38L96 52', 'FFFFC93C', 7))
add(34, L('M6 30Q17 18 28 30T50 30T72 30T94 30M6 50Q17 38 28 50T50 50T72 50T94 50M6 70Q17 58 28 70T50 70T72 70T94 70', 'FF2F80ED', 4.5) if False else
    L(''.join('M6 %d' % y + ''.join('Q%d %d %d %d' % (12 + i * 11, y - 8 if i % 2 == 0 else y + 8, 17 + i * 11, y) for i in range(8)) for y in (30, 50, 70)), 'FF2F80ED', 4))
add(34, L('M16 92L16 50C16 2 84 2 84 50L84 92', 'FFE07A5F', 13), L('M33 92L33 52C33 26 67 26 67 52L67 92', 'FFF2CC8F', 12))
add(34, [F(rrect(10 + i * 16, 10 + j * 16, 16, 16, 0), N1, N1) for i in range(5) for j in range(5) if (i + j) % 2 == 0])
add(34, [L('M%d %dL%d %dM%d %dL%d %d' % (x - 7, y, x + 7, y, x, y - 7, x, y + 7), c, 4.5) for y, c in ((20, 'FFFF5C7C'), (50, 'FF7B2FF7'), (80, T1)) for x in (20, 50, 80)])
add(34, [F(ellipse(16 + i * 17, 16 + j * 17, 5), O1, O1) for i in range(5) for j in range(5)])
add(34, [F('M50 50L%sL%sZ' % (pt(50 + 46 * math.cos(i * math.pi / 8), 50 + 46 * math.sin(i * math.pi / 8)), pt(50 + 46 * math.cos((i + 1) * math.pi / 8), 50 + 46 * math.sin((i + 1) * math.pi / 8))), 'FFFFC93C', 'FFFF9F1C') for i in range(0, 16, 2)])

# islamic motifs
G1, G2, TEAL1, TEAL2 = 'FFFFE08A', 'FFD39A1E', 'FF1C8C7C', 'FF0B5348'
MOON = 'M58 8C30 10 8 28 8 52C8 76 28 94 52 94C68 94 80 86 88 74C56 80 34 62 36 40C37 26 45 14 58 8Z'
add(35, F(MOON, G1, G2), F(star(68, 40, 5, 18, 8), G1, G2))
add(35, L('M50 4L50 16', G2, 3), F(poly((34, 30), (50, 14), (66, 30)), G1, G2), F('M34 30L66 30L76 56L66 80L34 80L24 56Z', TEAL1, TEAL2),
    F('M42 38L58 38L64 56L58 72L42 72L36 56Z', 'FFFFF3B8', 'FFFFC93C'), F(rrect(38, 80, 24, 9, 3), G1, G2), L('M50 89L50 97', G2, 3))
add(35, F(rrect(12, 58, 76, 34, 3), TEAL1, TEAL2), F('M28 60C28 40 44 36 50 26C56 36 72 40 72 60Z', TEAL1, TEAL2), F(rrect(8, 30, 10, 62, 3), TEAL1, TEAL2), F(rrect(82, 30, 10, 62, 3), TEAL1, TEAL2),
    F(poly((7, 30), (13, 16), (19, 30)), G1, G2), F(poly((81, 30), (87, 16), (93, 30)), G1, G2), L('M50 26L50 16', G2, 2.5), F(ellipse(50, 13, 4), G1, G2),
    F('M42 92L42 78C42 70 50 66 50 66C50 66 58 70 58 78L58 92Z', 'FFFFF3B8', 'FFFFC93C'))
add(35, F(rrect(20, 20, 60, 60, 2), TEAL1, TEAL2), F(poly((50, 8), (92, 50), (50, 92), (8, 50)), TEAL1, TEAL2), F(star(50, 50, 8, 28, 19), G1, G2), F(ellipse(50, 50, 10), TEAL2, TEAL2))
add(35, [F(ellipse(50 + 30 * math.cos(math.radians(a)), 40 + 30 * math.sin(math.radians(a)), 5.4), TEAL1, TEAL2) for a in range(115, 426, 19)],
    F(ellipse(50, 73, 7), G1, G2), L('M50 80L50 86M50 84L43 97M50 84L50 98M50 84L57 97', G2, 3))
add(35, F(star(50, 50, 8, 46, 36), G1, G2), F(ellipse(50, 50, 33), TEAL1, TEAL2), F('M55 26C41 28 30 38 30 51C30 64 40 73 52 73C60 73 66 69 70 63C54 66 43 57 44 45C44 37 48 30 55 26Z', G1, G2), F(star(62, 42, 5, 9, 4), G1, G2))

NAMES = {1: 'Sevimli', 2: 'Kutlama', 3: 'Yılbaşı', 4: 'Doğa', 5: 'Yiyecek'}

with open('app/src/main/java/app/darknes/designlab/StickerArt.java', 'w') as out:
    out.write('package app.darknes.designlab;\n\n/** Generated by tools/stickers.py: group, then drawing steps (F top bottom|path, L colour width|path). */\nfinal class StickerArt {\n    static final String[][] ALL = {\n')
    for group, ops in ALL:
        out.write('        {' + ', '.join([java_string(str(group))] + [java_string(o) for o in ops]) + '},\n')
    out.write('    };\n}\n')

def rgba(h):
    return '#' + h[2:], int(h[:2], 16) / 255

if len(sys.argv) > 1:
    cols = 8
    svg = ['<svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d"><rect width="100%%" height="100%%" fill="#c9cfc0"/>' % (cols * 130, 130 * ((len(ALL) + cols - 1) // cols))]
    n = 0
    for i, (group, ops) in enumerate(ALL):
        body, outline = [], []
        for o in ops:
            head, d = o.split('|')
            p = head.split()
            if p[0] == 'F':
                (c1, a1), (c2, a2) = rgba(p[1]), rgba(p[2])
                n += 1
                body.append('<linearGradient id="g%d" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="%s" stop-opacity="%.2f"/><stop offset="1" stop-color="%s" stop-opacity="%.2f"/></linearGradient><path d="%s" fill="url(#g%d)"/>' % (n, c1, a1, c2, a2, d, n))
                outline.append('<path d="%s" fill="white" stroke="white" stroke-width="10" stroke-linejoin="round"/>' % d)
            else:
                c, a = rgba(p[1])
                body.append('<path d="%s" fill="none" stroke="%s" stroke-opacity="%.2f" stroke-width="%s" stroke-linecap="round" stroke-linejoin="round"/>' % (d, c, a, p[2]))
                outline.append('<path d="%s" fill="none" stroke="white" stroke-width="%s" stroke-linecap="round" stroke-linejoin="round"/>' % (d, float(p[2]) + 10))
        svg.append('<g transform="translate(%d %d)">%s%s</g>' % (i % cols * 130 + 15, i // cols * 130 + 15, ''.join(outline), ''.join(body)))
    open(sys.argv[1], 'w').write(''.join(svg) + '</svg>')
print(len(ALL), 'stickers')
