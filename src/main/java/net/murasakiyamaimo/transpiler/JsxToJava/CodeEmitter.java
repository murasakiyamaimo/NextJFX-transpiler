package net.murasakiyamaimo.transpiler.JsxToJava;

import net.murasakiyamaimo.transpiler.Element.Block;
import net.murasakiyamaimo.transpiler.Element.Style;
import net.murasakiyamaimo.transpiler.JXML;

import static net.murasakiyamaimo.transpiler.JsxToJava.JsxToJavaTranspiler.children;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.*;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.lit;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.parseOrZero;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.pixels;
import static net.murasakiyamaimo.transpiler.JsxToJava.LayoutClassifier.*;
import static net.murasakiyamaimo.transpiler.JsxToJava.NanoVgDrawEmitter.draw;
import static net.murasakiyamaimo.transpiler.JsxToJava.NanoVgDrawEmitter.number;
import static net.murasakiyamaimo.transpiler.JsxToJava.Output.call;
import static net.murasakiyamaimo.transpiler.JsxToJava.Output.set;

public class CodeEmitter {
    private static String justify(String value) {
        if (value == null) return null;
        return switch (value) {
            case "start" -> "FLEX_START";
            case "center" -> "CENTER";
            case "end" -> "FLEX_END";
            case "between" -> "SPACE_BETWEEN";
            case "around" -> "SPACE_AROUND";
            case "evenly" -> "SPACE_EVENLY";
            default -> null;
        };
    }

    private static String align(String value) {
        if (value == null) return null;
        return switch (value) {
            case "start" -> "FLEX_START";
            case "center" -> "CENTER";
            case "end" -> "FLEX_END";
            case "stretch" -> "STRETCH";
            case "baseline" -> "BASELINE";
            case "auto" -> "AUTO";
            default -> null;
        };
    }

    /** 要素1つ分のノード作成コードと描画コードを出力する */
    public static void element(Output out, JXML jxml, int parentId, Parent parent) {
        Block block = jxml.block;
        Style style = block.tailwind;
        HtmlTag tag = block.tag;
        int id = out.nextId++;

        out.build.append("// <").append(tag.tagName).append(">\n");
        boolean image = tag == HtmlTag.IMG
                || tag == HtmlTag.INPUT && inputType(block.attr("type", "")).equals("image");
        if (image) {
            out.build.append("Style n").append(id).append(" = engine.image(").append(id).append(", ")
                    .append(parentId).append(", ").append(quote(block.attr("src", ""))).append(", ")
                    .append(quote(block.attr("alt", tag == HtmlTag.INPUT ? "Submit" : ""))).append(", ")
                    .append(lit(style.getFontSize())).append(");\n");
        } else {
            out.build.append("Style n").append(id).append(" = engine.add(").append(id).append(", ")
                    .append(parentId).append(");\n");
        }
        Parent container = containerOf(block);
        applyContainer(out, id, block, container);
        applyItem(out, id, jxml, parent);
        applyBox(out, id, block);

        boolean disabled = block.has("disabled") && switch (tag) {
            case BUTTON, INPUT, SELECT, TEXTAREA, FIELDSET, OPTGROUP, OPTION -> true;
            default -> false;
        };
        StringBuilder sb = out.draw;
        sb.append("// <").append(tag.tagName).append(">\n");
        if (disabled) call(sb, "pushAlpha", "vg", "0.5f");
        draw(sb, id, block);
        if (!image) children(out, jxml, id, container);
        if (disabled) call(sb, "pop", "vg");
    }

    private static Parent containerOf(Block block) {
        if (block.tailwind.getDisplay().equals("GRID")) {
            return Parent.GRID;
        }
        if (block.tailwind.getDisplay().equals("FLEX")) {
            String direction = block.tailwind.getFlexDirection();
            return direction != null && direction.startsWith("COLUMN") ? Parent.FLEX_COLUMN : Parent.FLEX_ROW;
        }
        return block.tag == HtmlTag.TR ? Parent.TABLE_ROW : Parent.BLOCK;
    }

    /** 子の並べ方 */
    private static void applyContainer(Output out, int id, Block block, Parent container) {
        Style style = block.tailwind;
        if (style.getDisplay() != null) {
            set(out, id, "setDisplay(Style.Display." + style.getDisplay() + ")");
        }
        if (style.getGridTemplateColumns() != null) {
            set(out, id, "setGridTemplateColumns(" + style.getGridTemplateColumns() + ")");
        }
        if (style.getGridTemplateRows() != null) {
            set(out, id, "setGridTemplateRows(" + style.getGridTemplateRows() + ")");
        }
        if (style.getGridAutoColumns() != null) {
            set(out, id, "setGridTemplateColumns(" + style.getGridAutoColumns() + ")");
        }
        if (style.getGridAutoRows() != null) {
            set(out, id, "setGridTemplateRows(" + style.getGridAutoRows() + ")");
        }
        if (container == Parent.FLEX_ROW || container == Parent.FLEX_COLUMN) {
            String direction = style.getFlexDirection() != null ? style.getFlexDirection() : "ROW";
            set(out, id, "setFlexDirection(Style.FlexDirection." + direction + ")");
            if (style.getFlexWrap() != null) set(out, id, "setWrap(Style.Wrap." + style.getFlexWrap() + ")");
            String justify = justify(style.getJustifyContent());
            if (justify != null) set(out, id, "setJustifyContent(Style.Justify." + justify + ")");
            String align = align(style.getAlignItems());
            if (align != null) set(out, id, "setAlignItems(Style.Align." + align + ")");
        } else if (container == Parent.TABLE_ROW) {
            set(out, id, "setFlexDirection(Style.FlexDirection.ROW)");
        } else if (block.tag == HtmlTag.BUTTON || isButtonInput(block)) {
            set(out, id, "setJustifyContent(Style.Justify.CENTER)");
        }
        if (style.getGapX() > 0) set(out, id, "setGap(Style.Gutter.COLUMN, " + lit(style.getGapX()) + ")");
        if (style.getGapY() > 0) set(out, id, "setGap(Style.Gutter.ROW, " + lit(style.getGapY()) + ")");
    }

    /** 親の中での振る舞い */
    private static void applyItem(Output out, int id, JXML jxml, Parent parent) {
        Block block = jxml.block;
        Style style = block.tailwind;

        Float grow = style.getFlexGrow();
        Float shrink = style.getFlexShrink();
        String basis = style.getFlexBasis();
        Float flex = parseFloat(style.getFlex()); // flex-1 は "1 1 0%"
        if (flex != null) {
            if (grow == null) grow = flex;
            if (shrink == null) shrink = 1f;
            if (basis == null) basis = "0%";
        }
        if (parent == Parent.TABLE_ROW && (block.tag == HtmlTag.TD || block.tag == HtmlTag.TH)
                && style.getWidth().equals("0") && flex == null) {
            // 列幅は均等。colspan の分だけ広くする
            grow = Math.max(1, number(block, "colspan", 1));
            shrink = 1f;
            basis = "0%";
        }
        // CSSの flex-shrink の既定値は1(Yogaは0)。ただしYogaは中身より小さくも縮めるため、
        // 重なりやすい縦並びと、大きさが決まっている部品は縮めない
        if (shrink == null && parent == Parent.FLEX_ROW && !isReplaced(block)) shrink = 1f;
        if (grow != null) set(out, id, "setFlexGrow(" + lit(grow) + ")");
        if (shrink != null) set(out, id, "setFlexShrink(" + lit(shrink) + ")");
        if (basis != null) dimension(out, id, "setFlexBasis", basis);

        String self = align(style.getAlignSelf());
        // ブロック内に単独で置かれたボタンや画像は、横いっぱいに伸ばさない
        if (self == null && parent == Parent.BLOCK && isAtomicInline(jxml)
                && !"auto".equals(style.getMargin('L')) && !"auto".equals(style.getMargin('R'))) {
            self = switch (style.getTextAlign()) {
                case "center" -> "CENTER";
                case "right" -> "FLEX_END";
                default -> "FLEX_START";
            };
        }
        if (self != null) set(out, id, "setAlignSelf(Style.Align." + self + ")");
    }

    /** 大きさ・余白・枠線・位置 */
    private static void applyBox(Output out, int id, Block block) {
        Style style = block.tailwind;
        HtmlTag tag = block.tag;
        String width = style.getWidth().equals("0") ? null : style.getWidth();
        String height = style.getHeight().equals("0") ? null : style.getHeight();
        // width / height 属性(単位はpx)
        if (tag.kind == HtmlTag.Kind.IMAGE || tag.kind == HtmlTag.Kind.MEDIA || tag == HtmlTag.INPUT) {
            if (width == null) width = pixels(block, "width");
            if (height == null) height = pixels(block, "height");
        }
        if (tag.kind == HtmlTag.Kind.MEDIA) { // HTMLの既定サイズ
            if (width == null) width = "300.0";
            if (height == null) height = tag == HtmlTag.AUDIO ? "54.0" : "150.0";
        }
        if (width != null) dimension(out, id, "setWidth", width);
        if (height != null) dimension(out, id, "setHeight", height);
        if (style.getMinWidth() != null) dimension(out, id, "setMinWidth", style.getMinWidth());
        if (style.getMaxWidth() != null) dimension(out, id, "setMaxWidth", style.getMaxWidth());
        if (style.getMinHeight() != null) dimension(out, id, "setMinHeight", style.getMinHeight());
        if (style.getMaxHeight() != null) dimension(out, id, "setMaxHeight", style.getMaxHeight());

        String[] edges = {"TOP", "RIGHT", "BOTTOM", "LEFT"};
        for (String edge : edges) {
            char side = edge.charAt(0);
            float padding = parseOrZero(style.getPadding(side));
            // summary は開閉マークの分だけ左を空ける
            if (tag == HtmlTag.SUMMARY && side == 'L') padding += style.getFontSize();
            if (padding != 0) set(out, id, "setPadding(Style.Edge." + edge + ", " + lit(padding) + ")");
            String margin = style.getMargin(side);
            if ("auto".equals(margin)) set(out, id, "setMarginAuto(Style.Edge." + edge + ")");
            else if (parseOrZero(margin) != 0) {
                set(out, id, "setMargin(Style.Edge." + edge + ", " + lit(parseOrZero(margin)) + ")");
            }
        }
        if (style.getBorderWidth() > 0) {
            set(out, id, "setBorder(Style.Edge.ALL, " + lit(style.getBorderWidth()) + ")");
        }
        if (style.getPositionType() != null) {
            set(out, id, "setPositionType(Style.Position." + style.getPositionType() + ")");
        }
        for (int i = 0; i < edges.length; i++) {
            String offset = style.getOffset(i);
            if (offset == null) continue;
            if (offset.endsWith("%")) {
                set(out, id, "setPositionPercent(Style.Edge." + edges[i] + ", "
                        + lit(parseOrZero(offset.substring(0, offset.length() - 1))) + ")");
            } else {
                set(out, id, "setPosition(Style.Edge." + edges[i] + ", " + lit(parseOrZero(offset)) + ")");
            }
        }
    }

    private static void dimension(Output out, int id, String setter, String value) {
        switch (value) {
            case "fbWidth", "fbHeight" -> {
                String screen = value.equals("fbWidth") ? "screenWidth" : "screenHeight";
                out.build.append("engine.onResize((screenWidth, screenHeight) -> n").append(id).append('.')
                        .append(setter).append('(').append(screen).append("));\n");
            }
            case "parentWidth", "parentHeight" -> set(out, id, setter + "Percent(100.0f)");
            case "autoWidth", "autoHeight", "auto" -> set(out, id, setter + "Auto()");
            default -> {
                if (value.endsWith("%")) {
                    set(out, id, setter + "Percent(" + lit(parseOrZero(value.substring(0, value.length() - 1))) + ")");
                } else {
                    set(out, id, setter + "(" + lit(parseOrZero(value)) + ")");
                }
            }
        }
    }
}
