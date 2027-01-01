package net.murasakiyamaimo.transpiler.JsxToJava;

import net.murasakiyamaimo.transpiler.Element.Block;
import net.murasakiyamaimo.transpiler.Element.Style;

import static net.murasakiyamaimo.transpiler.JsxToJava.HtmlTag.OUTPUT;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.*;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.add;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.clamp;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.lit;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.parseFloat;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.quote;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.rgb;
import static net.murasakiyamaimo.transpiler.JsxToJava.LayoutClassifier.inputType;
import static net.murasakiyamaimo.transpiler.JsxToJava.Output.call;

public class NanoVgDrawEmitter {
    private static final int UNASSIGNED = -1;

    // --- 描画 -------------------------------------------------------------

    public static void draw(StringBuilder sb, int id, Block block) {
        Style style = block.tailwind;
        HtmlTag tag = block.tag;
        float fontSize = style.getFontSize();
        String x = "engine.x(" + id + ")";
        String y = "engine.y(" + id + ")";
        String w = "engine.width(" + id + ")";
        String h = "engine.height(" + id + ")";
        String cx = "engine.contentX(" + id + ")";
        String cy = "engine.contentY(" + id + ")";
        String cw = "engine.contentWidth(" + id + ")";
        String ch = "engine.contentHeight(" + id + ")";

        if (!block.binds.isEmpty()) {
            if (block.binds.get(BindKey.X) != null) {
                x = block.binds.get(BindKey.X);
            }
            if (block.binds.get(BindKey.Y) != null) {
                y = block.binds.get(BindKey.Y);
            }
            if (block.binds.get(BindKey.WIDTH) != null) {
                w = block.binds.get(BindKey.WIDTH);
            }
            if (block.binds.get(BindKey.HEIGHT) != null) {
                h = block.binds.get(BindKey.HEIGHT);
            }

        }

        if (block.clickId != UNASSIGNED) {
            sb.append("event.clickableRegions.add(new ClickableRegion(")
                    .append(x).append(", ").append(y).append(", ")
                    .append(w).append(", ").append(h).append("));");
        }

        emitBox(sb, x, y, w, h, style);
        switch (tag.kind) {
            case LIST_ITEM -> {
                if (block.marker != null) {
                    emitText(sb, block.marker, add(x, -0.4f * fontSize), add(cy, 0.1f * fontSize), "0",
                            style, "RIGHT");
                }
            }
            case SUMMARY -> call(sb, "triangle", "vg", "tempColor", add(cx, -fontSize),
                    add(cy, 0.25f * fontSize), lit(0.7f * fontSize), String.valueOf(block.has("open")),
                    rgb(style.getTextColor()));
            case IMAGE -> emitImage(sb, block.attr("src", ""), block.attr("alt", ""), cx, cy, cw, ch, style);
            case MEDIA -> {
                if (tag == HtmlTag.VIDEO && block.has("poster")) {
                    emitImage(sb, block.attr("poster", ""), "video", cx, cy, cw, ch, style);
                } else {
                    String source = block.attr("src", block.attr("data", block.attr("id", "")));
                    String label = source.isEmpty() ? tag.tagName : tag.tagName + ": " + source;
                    call(sb, "placeholder", "vg", "tempColor", quote(label), x, y, w, h, lit(fontSize));
                }
            }
            case INPUT -> emitInput(sb, id, block);
            case TEXTAREA -> {
                String value = block.attr("value", block.attr("defaultValue", block.attr("data-text", "")));
                emitField(sb, id, value, block.attr("placeholder", ""), cy, cw, style);
            }
            case SELECT -> {
                float arrow = 0.6f * fontSize;
                boolean multiple = block.has("multiple");
                emitField(sb, id, block.attr("data-label", ""), "", multiple ? cy : centerY(id, fontSize),
                        "0", style);
                if (!multiple) {
                    call(sb, "triangle", "vg", "tempColor", add("(" + x + " + " + w + ")", -1.5f * arrow),
                            centerY(id, arrow), lit(arrow), "true", rgb(style.getTextColor()));
                }
            }
            case PROGRESS -> {
                float max = number(block, "max", 1);
                if (max <= 0) max = 1;
                float value = number(block, "value", 0); // value なし(不確定)は空のバー
                call(sb, "bar", "vg", "tempColor", x, y, w, h, lit(clamp(value / max)), "0x1A73E8");
            }
            case METER -> emitMeter(sb, block, x, y, w, h);
            default -> {
                // BOX / RULE / MATH は箱と子要素だけで描ける
            }
        }
    }

    private static void emitInput(StringBuilder sb, int id, Block block) {
        Style style = block.tailwind;
        String x = "engine.x(" + id + ")";
        String y = "engine.y(" + id + ")";
        String w = "engine.width(" + id + ")";
        String h = "engine.height(" + id + ")";
        String type = inputType(block.attr("type", ""));
        String value = block.attr("value", block.attr("defaultValue", ""));
        boolean checked = block.has("checked") || block.has("defaultChecked");
        switch (type) {
            case "checkbox", "radio" -> call(sb, type, "vg", "tempColor", x, y, h, String.valueOf(checked));
            case "range" -> {
                float min = number(block, "min", 0);
                float max = number(block, "max", 100);
                float current = parseFloat(value) != null ? parseFloat(value) : (min + max) / 2;
                float fraction = max > min ? clamp((current - min) / (max - min)) : 0;
                call(sb, "range", "vg", "tempColor", x, y, w, h, lit(fraction));
            }
            case "color" -> {
                String hex = value.matches("#[0-9a-fA-F]{6}") ? value.substring(1) : "000000";
                call(sb, "box", "vg", "tempColor", add(x, 2), add(y, 2), add(w, -4), add(h, -4),
                        "0f", "0f", "0f", "0f", "0x" + hex.toUpperCase(java.util.Locale.ROOT), "-1", "0f");
            }
            case "image" -> emitImage(sb, block.attr("src", ""), block.attr("alt", "Submit"),
                    "engine.contentX(" + id + ")", "engine.contentY(" + id + ")",
                    "engine.contentWidth(" + id + ")", "engine.contentHeight(" + id + ")", style);
            case "button", "submit", "reset", "file" -> {
                // ラベルはテキストの子ノードとして描画する
            }
            default -> {
                if (type.equals("password")) value = "•".repeat(value.codePointCount(0, value.length()));
                emitField(sb, id, value, block.attr("placeholder", ""), centerY(id, style.getFontSize()),
                        "0", style);
            }
        }
    }

    /** 入力欄の中身。はみ出した文字は切り取る。wrapWidth が "0" なら折り返さない */
    private static void emitField(StringBuilder sb, int id, String value, String placeholder, String textY,
                                  String wrapWidth, Style style) {
        boolean empty = value.isEmpty();
        String shown = empty ? placeholder : value;
        if (shown.isEmpty()) return;
        call(sb, "pushClip", "vg", "engine.x(" + id + ")", "engine.y(" + id + ")",
                "engine.width(" + id + ")", "engine.height(" + id + ")");
        emitText(sb, shown, "engine.contentX(" + id + ")", textY, wrapWidth, style, "LEFT",
                empty ? "0x757575" : rgb(style.getTextColor()));
        call(sb, "pop", "vg");
    }

    private static void emitMeter(StringBuilder sb, Block block, String x, String y, String w, String h) {
        float min = number(block, "min", 0);
        float max = Math.max(min, number(block, "max", 1));
        float value = Math.max(min, Math.min(max, number(block, "value", 0)));
        float low = Math.max(min, Math.min(max, number(block, "low", min)));
        float high = Math.max(low, Math.min(max, number(block, "high", max)));
        float optimum = number(block, "optimum", (min + max) / 2);
        // 0: 良好(緑) 1: 注意(黄) 2: 悪い(赤)
        int level;
        if (optimum < low) level = value <= low ? 0 : value <= high ? 1 : 2;
        else if (optimum > high) level = value >= high ? 0 : value >= low ? 1 : 2;
        else level = value >= low && value <= high ? 0 : 1;
        String color = new String[]{"0x107C10", "0xFFB900", "0xD83B01"}[level];
        float fraction = max > min ? (value - min) / (max - min) : 0;
        call(sb, "bar", "vg", "tempColor", x, y, w, h, lit(fraction), color);
    }

    private static void emitBox(StringBuilder sb, String x, String y, String w, String h, Style style) {
        boolean border = style.getBorderWidth() > 0;
        if (!style.hasBackgroundColor() && !border) return;
        float[] r = style.getRadius();
        int[] borderColor = style.getBorderColor() != null ? style.getBorderColor() : style.getTextColor();
        call(sb, "box", "vg", "tempColor", x, y, w, h, lit(r[0]), lit(r[1]), lit(r[2]), lit(r[3]),
                style.hasBackgroundColor() ? (style.hasBinds(BindKey.BG) ? style.getBinds(BindKey.BG) : style.getBackgroundColor()) : "-1",
                border ? rgb(borderColor) : "-1", lit(style.getBorderWidth()));
    }

    private static void emitImage(StringBuilder sb, String src, String alt, String x, String y,
                                  String w, String h, Style style) {
        call(sb, "image", "vg", "tempColor", quote(src), quote(alt), x, y, w, h,
                lit(style.getFontSize()), rgb(style.getTextColor()));
    }

    private static void emitText(StringBuilder sb, String text, String x, String y, String w,
                                 Style style, String align) {
        emitText(sb, text, x, y, w, style, align, rgb(style.getTextColor()));
    }

    private static void emitText(StringBuilder sb, String text, String x, String y, String w,
                                 Style style, String align, String color) {
        call(sb, "text", "vg", "tempColor", quote(text), x, y, w, lit(style.getFontSize()), quote(font(style)),
                "NvgHtml." + align, color,
                style.getHighlight() == null ? "-1" : rgb(style.getHighlight()),
                String.valueOf(style.isUnderline()), String.valueOf(style.isLineThrough()),
                String.valueOf(style.isPreformatted()));
    }

    private static String centerY(int id, float size) {
        return "engine.y(" + id + ") + (engine.height(" + id + ") - " + lit(size) + ") / 2";
    }

    public static float number(Block block, String name, float fallback) {
        Float value = parseFloat(block.attr(name, ""));
        return value == null ? fallback : value;
    }
}
