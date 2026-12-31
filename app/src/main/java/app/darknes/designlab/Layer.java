package app.darknes.designlab;

import android.graphics.Bitmap;

final class Layer {
    String shape = "square";
    String name = "";                   // given by the user; empty: "Resim N"
    boolean backdrop = false;           // the picture behind everything, listed as the canvas ground
    boolean clip = false;               // shows only where the layer below has paint
    String device = "";                 // a device frame from Mockup, with its own screen picture
    Bitmap screen;
    float screenZoom = 1, screenX = 0, screenY = 0;   // offset as a share of the screen
    float screenWide = 1, screenTall = 1;             // stretch of the picture, sideways and upwards
    Bitmap image;                       // null for a shape
    float cx = 540, cy = 540, w = 500, h = 500, angle = 0;
    int radius = 0, opacity = 100;
    int fillAlpha = 100, strokeBlur = 0, strokeBlurKind = 0, strokeCorners = 0;
    int[] fill = {0xFFFFFFFF};          // one colour, or two for a gradient
    int[] stroke = {0xFF000000};
    int strokeWidth = 0;
    int strokeStyle = 0, strokePos = 0, strokeShape = 0;   // see Stroke
    int strokeAlpha = 100;              // the outline's own opacity
    boolean strokeSharp = false;        // pointed corners instead of round ones
    boolean shadow = false, visible = true, locked = false;
    int shadowColor = 0xFF000000, blur = 18, dx = 0, dy = 10;
    int shadowClear = 30;               // transparency of the shadow, 0..100

    String text = "";                   // used when shape is "text"
    String font = "sans-serif";
    String glyphs = "";                 // redrawn letters, see Glyphs
    String fontName = "";               // name in "My fonts"
    String outline = "";                // used when shape is "letter"
    int depth = 0;                      // 3D extrusion
    boolean bold = true, reflection = false;

    int warp = 0, bend = 50;           // text shaping, see Warp
    int thick = 14, cells = 5;         // line thickness and count of LineShapes
    int glow = 0, glowColor = 0xFFFFE066, glowPower = 2;
    int track = 0, leading = 115, align = 0, slant = 0;    // letter and line spacing, side, lean
    int wrap = 0;                      // longest line at text size 100 before words move down; 0 = never
    int anim = 0, animSpeed = 2;        // see Anim
    int padL = 0, padT = 0, padR = 0, padB = 0;           // room kept free inside a lettering box
    String mask = "";                   // shape that clips the layer
    boolean maskOut = false;
    int maskSize = 100;
    String erased = "", mesh = "";      // see Fx2
    int fold = 0, foldShift = 25, foldShade = 45;
    int foldNotch = 0, foldHeight = 100, foldAngle = 0;
    int group = 0;                     // layers with the same number move together
    String blend = "Normal";
    int inner = 0, bevel = 0, light = 135;
    boolean justify = false, vertical = false, underline = false;
    int keyX = 0, keyY = 0, skewY = 0, rotX = 0, rotY = 0;   // perspective, lean and turning in depth
    int soft = 0;                       // blur of the letters themselves
    int drop3d = 0, drop3dAngle = 45;   // solid shadow
    int mirrorGap = 4, mirrorAlpha = 55, mirrorLength = 60;
    int back = 0, backRound = 20;       // colour behind the words, 0 = none
    int side = 0;                       // colour of the 3D sides, 0 = taken from the outline or fill

    String echo = "";                   // depth made of repeats, see Echo
    String spans = "";                  // letters given their own look, see Spans
    int wave = 0, tilt = 0;             // letters riding up and down, and leaning, one by one
    boolean innerOn = false;            // coloured inner shadow
    int innerColor = 0xFF06224A, innerBlur = 6, innerX = 4, innerY = 6, innerAlpha = 80;
    int stroke2Width = 0, stroke3Width = 0;          // further outlines outside the first
    int[] stroke2 = {0xFF0D2C5A}, stroke3 = {0xFFFFEA3C};

    Layer copy() {
        Layer l = new Layer();
        l.shape = shape; l.device = device; l.screen = screen; l.screenZoom = screenZoom; l.screenX = screenX; l.screenY = screenY; l.screenWide = screenWide; l.screenTall = screenTall; l.image = image; l.cx = cx; l.cy = cy; l.w = w; l.h = h; l.angle = angle;
        l.spans = spans; l.wave = wave; l.tilt = tilt; l.innerOn = innerOn; l.innerColor = innerColor; l.innerBlur = innerBlur;
        l.innerX = innerX; l.innerY = innerY; l.innerAlpha = innerAlpha; l.stroke2Width = stroke2Width; l.stroke3Width = stroke3Width;
        l.stroke2 = stroke2.clone(); l.stroke3 = stroke3.clone();
        l.radius = radius; l.opacity = opacity; l.fillAlpha = fillAlpha; l.strokeBlur = strokeBlur; l.strokeBlurKind = strokeBlurKind; l.strokeCorners = strokeCorners; l.fill = fill.clone(); l.stroke = stroke.clone();
        l.strokeWidth = strokeWidth; l.shadow = shadow; l.visible = visible; l.locked = locked;
        l.shadowColor = shadowColor; l.shadowClear = shadowClear; l.blur = blur; l.dx = dx; l.dy = dy;
        l.text = text; l.font = font; l.glyphs = glyphs; l.fontName = fontName; l.outline = outline; l.strokeStyle = strokeStyle; l.strokePos = strokePos; l.strokeShape = strokeShape; l.strokeAlpha = strokeAlpha; l.strokeSharp = strokeSharp; l.depth = depth; l.bold = bold; l.reflection = reflection;
        l.thick = thick; l.cells = cells; l.glow = glow; l.glowColor = glowColor; l.glowPower = glowPower;
        l.anim = anim; l.animSpeed = animSpeed; l.padL = padL; l.padT = padT; l.padR = padR; l.padB = padB; l.mask = mask; l.maskOut = maskOut; l.maskSize = maskSize;
        l.erased = erased; l.mesh = mesh; l.fold = fold; l.foldShift = foldShift; l.foldShade = foldShade; l.foldNotch = foldNotch; l.foldHeight = foldHeight; l.foldAngle = foldAngle; l.warp = warp; l.bend = bend; l.group = group;
        l.track = track; l.leading = leading; l.align = align; l.slant = slant; l.wrap = wrap;
        l.blend = blend; l.inner = inner; l.bevel = bevel; l.light = light;
        l.justify = justify; l.vertical = vertical; l.underline = underline; l.keyX = keyX; l.keyY = keyY; l.skewY = skewY; l.rotX = rotX; l.rotY = rotY;
        l.soft = soft; l.drop3d = drop3d; l.drop3dAngle = drop3dAngle; l.back = back; l.backRound = backRound; l.mirrorGap = mirrorGap; l.mirrorAlpha = mirrorAlpha; l.mirrorLength = mirrorLength;
        l.side = side; l.echo = echo; l.name = name; l.clip = clip; l.backdrop = backdrop;
        return l;
    }
}
