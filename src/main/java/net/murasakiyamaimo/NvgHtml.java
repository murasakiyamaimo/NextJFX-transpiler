package net.murasakiyamaimo;

import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;

import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.nanovg.NanoVG.*;

/**
 * 生成コードから呼ぶ描画ヘルパー。色は 0xRRGGBB、-1 は「なし」。
 * フォントは nvgCreateFont で "sans" を登録しておくこと。
 * "sans-bold" "sans-italic" "sans-bold-italic" "mono" は未登録なら "sans" で代用する。
 */
public final class NvgHtml {
    public static final int LEFT = NVG_ALIGN_LEFT;
    public static final int CENTER = NVG_ALIGN_CENTER;
    public static final int RIGHT = NVG_ALIGN_RIGHT;

    private static final float LINE_HEIGHT = 1.2f;
    private static final Map<String, Integer> IMAGES = new HashMap<>();
    private static final NVGPaint PAINT = NVGPaint.create();

    private NvgHtml() {
    }

    public static void box(long vg, NVGColor c, float x, float y, float w, float h,
                           float tl, float tr, float br, float bl, int bg, int borderColor, float borderWidth) {
        nvgBeginPath(vg);
        nvgRoundedRectVarying(vg, x, y, w, h, tl, tr, br, bl);
        if (bg >= 0) fill(vg, c, bg);
        if (borderColor >= 0 && borderWidth > 0) {
            // 線がボックスからはみ出さないよう、太さの半分だけ内側に引く
            float half = borderWidth / 2;
            nvgBeginPath(vg);
            nvgRoundedRectVarying(vg, x + half, y + half, w - borderWidth, h - borderWidth, tl, tr, br, bl);
            stroke(vg, c, borderColor, borderWidth);
        }
    }

    /** 未登録のフォント名は "sans" で代用する */
    static String font(long vg, String name) {
        return nvgFindFont(vg, name) >= 0 ? name : "MPLUS1p-Regular";
    }

    /** 画像を読み込む(2回目以降はキャッシュ)。失敗したら0 */
    private static int load(long vg, String src) {
        return IMAGES.computeIfAbsent(vg + ":" + src, key -> src.isEmpty() ? 0 : nvgCreateImage(vg, src, 0));
    }

    /** 画像の実寸 {幅, 高さ}。読み込めなければ null */
    static float[] imageSize(long vg, String src) {
        int image = load(vg, src);
        if (image == 0) return null;
        int[] w = new int[1];
        int[] h = new int[1];
        nvgImageSize(vg, image, w, h);
        return new float[]{w[0], h[0]};
    }

    public static void text(long vg, NVGColor c, String text, float x, float y, float w, float size, String font,
                            int align, int color, int highlight, boolean underline, boolean lineThrough,
                            boolean preformatted) {
        nvgFontSize(vg, size);
        nvgFontFace(vg, font(vg, font));
        nvgTextAlign(vg, align | NVG_ALIGN_TOP);
        float[] bounds = new float[4];
        float lineY = y;
        for (String line : text.replace("\t", "    ").split("\n", -1)) {
            if (line.isEmpty()) {
                lineY += size * LINE_HEIGHT;
                continue;
            }
            float width = nvgTextBounds(vg, 0, 0, line, bounds);
            if (!preformatted && w > 0 && width > w) {
                // 折り返し(下線・打ち消し線は1行に収まる場合のみ)
                nvgTextBoxBounds(vg, x, lineY, w, line, bounds);
                float bottom = bounds[3];
                if (highlight >= 0) rect(vg, c, bounds[0], bounds[1], bounds[2] - bounds[0],
                        bounds[3] - bounds[1], highlight);
                setColor(vg, c, color);
                nvgTextBox(vg, x, lineY, w, line);
                lineY = bottom;
                continue;
            }
            float anchor = x;
            if (w > 0 && align == CENTER) anchor = x + w / 2;
            if (w > 0 && align == RIGHT) anchor = x + w;
            float start = align == CENTER ? anchor - width / 2 : align == RIGHT ? anchor - width : anchor;
            if (highlight >= 0) rect(vg, c, start, lineY, width, size, highlight);
            setColor(vg, c, color);
            nvgText(vg, anchor, lineY, line);
            float thickness = Math.max(1, size / 16);
            if (underline) rect(vg, c, start, lineY + size * 0.9f, width, thickness, color);
            if (lineThrough) rect(vg, c, start, lineY + size * 0.5f, width, thickness, color);
            lineY += size * LINE_HEIGHT;
        }
    }

    /** src はローカルファイルのパス。読み込めない場合は alt を表示する */
    public static void image(long vg, NVGColor c, String src, String alt, float x, float y, float w, float h,
                             float fontSize, int color) {
        int image = load(vg, src);
        if (image == 0) {
            if (!alt.isEmpty()) text(vg, c, alt, x, y, w, fontSize, "sans", LEFT, color, -1, false, false, false);
            return;
        }
        nvgImagePattern(vg, x, y, w, h, 0, image, 1, PAINT);
        nvgBeginPath(vg);
        nvgRect(vg, x, y, w, h);
        nvgFillPaint(vg, PAINT);
        nvgFill(vg);
    }

    public static void checkbox(long vg, NVGColor c, float x, float y, float size, boolean checked) {
        box(vg, c, x, y, size, size, 2, 2, 2, 2, checked ? 0x1A73E8 : 0xFFFFFF, 0x767676, 1);
        if (checked) {
            nvgBeginPath(vg);
            nvgMoveTo(vg, x + size * 0.2f, y + size * 0.5f);
            nvgLineTo(vg, x + size * 0.42f, y + size * 0.72f);
            nvgLineTo(vg, x + size * 0.8f, y + size * 0.28f);
            stroke(vg, c, 0xFFFFFF, size * 0.12f);
        }
    }

    public static void radio(long vg, NVGColor c, float x, float y, float size, boolean checked) {
        float r = size / 2;
        nvgBeginPath(vg);
        nvgCircle(vg, x + r, y + r, r);
        fill(vg, c, 0xFFFFFF);
        stroke(vg, c, checked ? 0x1A73E8 : 0x767676, 1);
        if (checked) {
            nvgBeginPath(vg);
            nvgCircle(vg, x + r, y + r, r * 0.55f);
            fill(vg, c, 0x1A73E8);
        }
    }

    public static void range(long vg, NVGColor c, float x, float y, float w, float h, float fraction) {
        float knob = h / 2;
        float position = x + knob + (w - h) * fraction;
        rect(vg, c, x, y + h * 0.35f, w, h * 0.3f, 0xD0D0D0);
        rect(vg, c, x, y + h * 0.35f, position - x, h * 0.3f, 0x1A73E8);
        nvgBeginPath(vg);
        nvgCircle(vg, position, y + knob, knob);
        fill(vg, c, 0x1A73E8);
    }

    public static void bar(long vg, NVGColor c, float x, float y, float w, float h, float fraction, int color) {
        rect(vg, c, x, y, w, h, 0xE0E0E0);
        if (fraction > 0) rect(vg, c, x, y, w * fraction, h, color);
    }

    /** open なら下向き、そうでなければ右向き */
    public static void triangle(long vg, NVGColor c, float x, float y, float size, boolean open, int color) {
        nvgBeginPath(vg);
        nvgMoveTo(vg, x, y);
        if (open) {
            nvgLineTo(vg, x + size, y);
            nvgLineTo(vg, x + size / 2, y + size);
        } else {
            nvgLineTo(vg, x + size, y + size / 2);
            nvgLineTo(vg, x, y + size);
        }
        nvgClosePath(vg);
        fill(vg, c, color);
    }

    /** video / iframe / canvas など、NanoVGだけでは中身を描けない要素の代替表示 */
    public static void placeholder(long vg, NVGColor c, String label, float x, float y, float w, float h,
                                   float fontSize) {
        box(vg, c, x, y, w, h, 0, 0, 0, 0, 0xE0E0E0, 0x808080, 1);
        pushClip(vg, x, y, w, h);
        text(vg, c, label, x, y + (h - fontSize) / 2, w, fontSize, "sans", CENTER, 0x404040, -1,
                false, false, true);
        pop(vg);
    }

    public static void pushAlpha(long vg, float alpha) {
        nvgSave(vg);
        nvgGlobalAlpha(vg, alpha);
    }

    public static void pushClip(long vg, float x, float y, float w, float h) {
        nvgSave(vg);
        nvgIntersectScissor(vg, x, y, w, h);
    }

    public static void pop(long vg) {
        nvgRestore(vg);
    }

    static void rect(long vg, NVGColor c, float x, float y, float w, float h, int color) {
        nvgBeginPath(vg);
        nvgRect(vg, x, y, w, h);
        fill(vg, c, color);
    }

    static void setColor(long vg, NVGColor c, int rgb) {
        nvgFillColor(vg, color(c, rgb));
    }

    private static void fill(long vg, NVGColor c, int rgb) {
        setColor(vg, c, rgb);
        nvgFill(vg);
    }

    private static void stroke(long vg, NVGColor c, int rgb, float width) {
        nvgStrokeColor(vg, color(c, rgb));
        nvgStrokeWidth(vg, width);
        nvgStroke(vg);
    }

    private static NVGColor color(NVGColor c, int rgb) {
        return nvgRGBAf(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, 1f, c);
    }
}
