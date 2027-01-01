package net.murasakiyamaimo.transpiler.JsxToJava;

import net.murasakiyamaimo.transpiler.ColorPalette;
import net.murasakiyamaimo.transpiler.Element.Style;
import net.murasakiyamaimo.transpiler.Sizer;
import net.murasakiyamaimo.transpiler.Transpiler;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TailWindParser {
    private static final float rem = Transpiler.settings.rem;

    public static Style parseTailWind(String tailwind) {
        List<String> tailwindList = List.of(tailwind.trim().split("\\s+"));
        Style result = new Style("0", "0", "0", "0");
        for (String s : tailwindList) {
            processCommon(s, result);
        }
        return result;
    }

    private static void processCommon(String css, Style style) {
        ColorPalette cp = new ColorPalette();
        String[] parts = css.split("-");

        // 表示・文字スタイル
        if (css.equals("hidden")) {
            style.setHidden(true);
        } else if (css.equals("font-bold") || css.equals("font-semibold")
                || css.equals("font-extrabold") || css.equals("font-black")) {
            style.setBold(true);
        } else if (css.equals("font-normal") || css.equals("font-medium") || css.equals("font-light")) {
            style.setBold(false);
        } else if (css.equals("font-mono")) {
            style.setMono(true);
        } else if (css.equals("font-sans")) {
            style.setMono(false);
        } else if (css.equals("italic") || css.equals("not-italic")) {
            style.setItalic(css.equals("italic"));
        } else if (css.equals("underline")) {
            style.setUnderline(true);
        } else if (css.equals("line-through")) {
            style.setLineThrough(true);
        } else if (css.equals("no-underline")) {
            style.setUnderline(false);
            style.setLineThrough(false);
        } else if (css.startsWith("whitespace-")) {
            style.setPreformatted(css.startsWith("whitespace-pre"));
        } else if (css.startsWith("align-")) {
            style.setVerticalAlign(css.substring("align-".length()));
        } else if (css.startsWith("text-")) {
            parseText(css, parts, style, cp);
        }

        // 枠線
        else if (css.equals("border")) {
            style.setBorderWidth(1);
        } else if (css.startsWith("border-")) {
            if (parts.length == 2 && parts[1].matches("\\d+")) {
                style.setBorderWidth(Float.parseFloat(parts[1]));
            } else {
                int[] rgb = parseColor(css.substring("border-".length()), cp);
                if (rgb != null) style.setBorderColor(rgb);
            }
        }

        // 背景色
        else if (css.startsWith("bg-")) {
            int[] rgb = parseColor(css.substring("bg-".length()), cp);
            if (rgb != null) style.setBackgroundColor(rgb);
        }

        // 高さ
        else if (css.startsWith("h-")) {
            parseHeight(parts, style);
        }

        // 幅
        else if (css.startsWith("w-")) {
            parseWidth(parts, style);
        }

        // 最小/最大高さ
        else if (css.startsWith("min-h-")) {
            style.setMinHeight(parseSize(parts[2]));
        } else if (css.startsWith("max-h-")) {
            style.setMaxHeight(parseSize(parts[2]));
        }

        // 最小/最大幅
        else if (css.startsWith("min-w-")) {
            style.setMinWidth(parseSize(parts[2]));
        } else if (css.startsWith("max-w-")) {
            style.setMaxWidth(parseSize(parts[2]));
        }

        // パディング
        else if (css.matches("p[xytrbl]?-.+")) {
            parsePadding(parts, style);
        }

        // マージン
        else if (css.matches("m[xytrbl]?-.+")) {
            parseMargin(parts, style);
        }

        // Flexbox
        else if (css.equals("flex")) {
            style.setDisplay("FLEX");
        }

        // Flex Direction
        else if (css.equals("flex-row")) {
            style.setFlexDirection("ROW");
        } else if (css.equals("flex-row-reverse")) {
            style.setFlexDirection("ROW_REVERSE");
        } else if (css.equals("flex-col")) {
            style.setFlexDirection("COLUMN");
        } else if (css.equals("flex-col-reverse")) {
            style.setFlexDirection("COLUMN_REVERSE");
        }

        // Flex Wrap
        else if (css.equals("flex-wrap")) {
            style.setFlexWrap("WRAP");
        } else if (css.equals("flex-wrap-reverse")) {
            style.setFlexWrap("WRAP_REVERSE");
        } else if (css.equals("flex-nowrap")) {
            style.setFlexWrap("NO_WRAP");
        } else if (css.startsWith("flex-")) {
            parseFlex(parts, style);
        }

        // Justify Content
        else if (css.startsWith("justify-")) {
            parseJustifyContent(parts[1], style);
        }

        // Align Items
        else if (css.startsWith("items-")) {
            parseAlignItems(parts[1], style);
        }

        // Align Self
        else if (css.startsWith("self-")) {
            parseAlignSelf(parts[1], style);
        }

        // 角丸
        else if (css.equals("rounded") || css.startsWith("rounded-")) {
            parseRounded(parts, style);
        }

        // Position
        else if (css.equals("absolute")) {
            style.setPositionType("ABSOLUTE");
        } else if (css.equals("relative")) {
            style.setPositionType("RELATIVE");
        }

        // Gap
        else if (css.startsWith("gap-")) {
            style.setGap(parseNumericValue(parts[parts.length - 1]) * rem / 4);
        }

        else if (css.startsWith("gap-x-")) {
            style.setGapX(parseGapValue(css.substring("gap-x-".length())));
        } else if (css.startsWith("gap-y-")) {
            style.setGapY(parseGapValue(css.substring("gap-y-".length())));
        } else if (css.startsWith("gap-")) {
            style.setGap(parseGapValue(css.substring("gap-".length())));
        } else if (css.equals("grid") || css.equals("inline-grid") || css.startsWith("grid-")) {
            parseGrid(css, style);
        } else if (css.startsWith("col-")) {
            parseGridSpan(css.substring("col-".length()), true, style);
        } else if (css.startsWith("row-")) {
            parseGridSpan(css.substring("row-".length()), false, style);
        } else if (css.startsWith("auto-cols-")) {
            style.setGridAutoColumns(parseTrackExpr(css.substring("auto-cols-".length())));
        } else if (css.startsWith("auto-rows-")) {
            style.setGridAutoRows(parseTrackExpr(css.substring("auto-rows-".length())));
        }
    }

    private static void parseHeight(String[] parts, Style style) {
        switch (parts[1]) {
            case "screen" -> style.setHeight("fbHeight");
            case "full" -> style.setHeight("parentHeight");
            case "auto" -> style.setHeight("autoHeight");
            default -> {
                float value = parseSpacing(parts[1]);
                style.setHeight(String.valueOf(value * rem / 4)); // Tailwindは4単位
            }
        }
    }

    private static void parseWidth(String[] parts, Style style) {
        switch (parts[1]) {
            case "screen" -> style.setWidth("fbWidth");
            case "full" -> style.setWidth("parentWidth");
            case "auto" -> style.setWidth("autoWidth");
            default -> {
                float value = parseSpacing(parts[1]);
                style.setWidth(String.valueOf(value * rem / 4));
            }
        }
    }

    private static void parsePadding(String[] parts, Style style) {
        String value = String.valueOf(parseSpacing(parts[1]) * rem / 4);
        for (char c : sides(parts[0])) {
            style.setPadding(value, c);
        }
    }

    private static void parseMargin(String[] parts, Style style) {
        String value = parts[1].equals("auto")
                ? "auto" // YogaではNaNがautoを表す
                : String.valueOf(parseSpacing(parts[1]) * rem / 4);
        for (char c : sides(parts[0])) {
            style.setMargin(value, c);
        }
    }

    /** "p" / "px" / "mt" などから対象の辺を返す */
    private static char[] sides(String prefix) {
        return switch (prefix.substring(1)) {
            case "x" -> new char[]{'L', 'R'};
            case "y" -> new char[]{'T', 'B'};
            case "t" -> new char[]{'T'};
            case "r" -> new char[]{'R'};
            case "b" -> new char[]{'B'};
            case "l" -> new char[]{'L'};
            default -> new char[]{'T', 'B', 'R', 'L'};
        };
    }

    private static void parseFlex(String[] parts, Style style) {
        if (parts.length == 2) {
            switch (parts[1]) {
                case "auto" -> {
                    style.setFlexGrow(1);
                    style.setFlexShrink(1);
                    style.setFlexBasis("auto"); // auto
                }
                case "initial" -> {
                    style.setFlexGrow(0);
                    style.setFlexShrink(1);
                    style.setFlexBasis("auto"); // auto
                }
                case "none" -> {
                    style.setFlexGrow(0);
                    style.setFlexShrink(0);
                    style.setFlexBasis("auto"); // auto
                }
                // flex-1, flex-2, etc.
                default -> style.setFlex(parts[1]);
            }
        } else if (parts.length == 3) {
            // flex-grow-1, flex-shrink-1
            float value = parseNumericValue(parts[2]);
            if (parts[1].equals("grow")) {
                style.setFlexGrow(value);
            } else if (parts[1].equals("shrink")) {
                style.setFlexShrink(value);
            }
        }
    }

    private static void parseText(String css, String[] parts, Style style, ColorPalette cp) {
        String value = css.substring("text-".length());
        if (value.equals("left") || value.equals("center") || value.equals("right")) {
            style.setTextAlign(value);
            return;
        }
        if (value.startsWith("[") && value.endsWith("em]")) {
            style.setFontScale(parseNumericValue(value.substring(1, value.length() - 3)));
            return;
        }
        Float size = new Sizer().textSize(value);
        if (size != null) {
            style.setFontSize(size * rem);
            return;
        }
        int[] rgb = parseColor(value, cp);
        if (rgb != null) style.setTextColor(rgb);
    }

    /** "red-500" / "white" / "[#ff0000]" を RGB にする。色でなければ null */
    private static int[] parseColor(String value, ColorPalette cp) {
        String hex;
        if (value.startsWith("[#") && value.endsWith("]")) {
            hex = value.substring(1, value.length() - 1);
        } else {
            String[] parts = value.split("-");
            if (parts.length == 2 && parts[1].matches("\\d+")) {
                hex = cp.get(parts[0], parts[1]);
            } else if (value.equals("white") || value.equals("black")) {
                hex = cp.get(value, "none");
            } else {
                return null;
            }
        }
        if (hex == null || !hex.matches("#[0-9a-fA-F]{6}")) {
            return null;
        }
        int rgb = Integer.parseInt(hex.substring(1), 16);
        return new int[]{(rgb >> 16) & 0xff, (rgb >> 8) & 0xff, rgb & 0xff};
    }

    private static void parseJustifyContent(String value, Style style) {
        style.setJustifyContent(value);
    }

    private static void parseAlignItems(String value, Style style) {
        style.setAlignItems(value);
    }

    private static void parseAlignSelf(String value, Style style) {
        style.setAlignSelf(value);
    }

    private static void parseRounded(String[] parts, Style style) {
        // rounded, rounded-md, rounded-t, rounded-tl-md など
        String side = "";
        String size = "default";
        if (parts.length == 2) {
            if (parts[1].matches("t|r|b|l|tl|tr|br|bl")) side = parts[1];
            else size = parts[1];
        } else if (parts.length == 3) {
            side = parts[1];
            size = parts[2];
        }
        float radius = new Sizer().rounded(size) * rem;
        List<String> corners = switch (side) {
            case "t" -> List.of("TL", "TR");
            case "r" -> List.of("TR", "BR");
            case "b" -> List.of("BL", "BR");
            case "l" -> List.of("TL", "BL");
            case "tl", "tr", "br", "bl" -> List.of(side.toUpperCase(Locale.ROOT));
            default -> List.of("TL", "TR", "BR", "BL");
        };
        for (String corner : corners) {
            style.setRadius(radius, corner);
        }
    }

    private static void parseGrid(String css, Style style) {
        if (css.equals("grid") || css.equals("inline-grid")) {
            style.setDisplay("GRID");
            return;
        }
        if (css.startsWith("grid-cols-")) {
            style.setDisplay("GRID");
            style.setGridTemplateColumns(parseTrackList(css.substring("grid-cols-".length())));
        } else if (css.startsWith("grid-rows-")) {
            style.setDisplay("GRID");
            style.setGridTemplateRows(parseTrackList(css.substring("grid-rows-".length())));
        } else if (css.startsWith("grid-flow-")) {
            String flow = css.substring("grid-flow-".length());
            style.setGridAutoFlow(switch (flow) {
                case "row" -> "row";
                case "col" -> "column";
                case "dense", "row-dense" -> "row-dense";
                case "col-dense" -> "column-dense";
                default -> flow;
            });
        }
    }

    private static String parseTrackList(String raw) {
        if (raw.matches("\\d+")) {
            int n = Integer.parseInt(raw);
            return repeatTrack("evenFr(1)", n);
        }
        if (raw.startsWith("[") && raw.endsWith("]")) {
            String inner = raw.substring(1, raw.length() - 1);
            // 例: repeat(3,minmax(0,1fr))
            if (inner.startsWith("repeat(") && inner.endsWith(")")) {
                String body = inner.substring("repeat(".length(), inner.length() - 1);
                int comma = body.indexOf(',');
                if (comma > 0) {
                    int count = Integer.parseInt(body.substring(0, comma).trim());
                    String track = parseTrackExpr(body.substring(comma + 1).trim());
                    return repeatTrack(track, count);
                }
            }
            String[] parts = inner.split("_");
            List<String> tracks = new ArrayList<>(parts.length);
            for (String p : parts) {
                tracks.add(parseTrackExpr(p));
            }
            return String.join(",", tracks);
        }
        return parseTrackExpr(raw);
    }

    private static String parseTrackExpr(String token) {
        switch (token) {
            case "auto" -> {
                return "auto()";
            }
            case "min", "min-content" -> {
                return "minContent()";
            }
            case "max", "max-content" -> {
                return "maxContent()";
            }
            case "fr" -> {
                return "fr(1)";
            }
        }
        if (token.endsWith("fr")) {
            return "fr(" + parseNumericValue(token.substring(0, token.length() - 2)) + ")";
        }
        if (token.endsWith("%")) {
            return "percent(" + parseNumericValue(token.substring(0, token.length() - 1)) + ")";
        }
        if (token.endsWith("px")) {
            return "px(" + parseNumericValue(token.substring(0, token.length() - 2)) + ")";
        }
        if (token.endsWith("rem")) {
            return "px(" + (parseNumericValue(token.substring(0, token.length() - 3)) * rem) + ")";
        }
        return "px(" + (parseNumericValue(token) * rem / 4f) + ")";
    }

    private static String repeatTrack(String expr, int count) {
        List<String> list = new ArrayList<>(Math.max(0, count));
        for (int i = 0; i < count; i++) {
            list.add(expr);
        }
        return String.join(",", list);
    }

    private static void parseGridSpan(String body, boolean isCol, Style style) {
        String current = isCol ? style.getGridColumn() : style.getGridRow();
        int start = 0;
        int span = 1;
        if (current != null && current.contains(",")) {
            String[] sp = current.split(",");
            start = Integer.parseInt(sp[0]);
            span = Integer.parseInt(sp[1]);
        }

        if (body.equals("auto")) {
            start = 0;
            span = 1;
        } else if (body.startsWith("span-")) {
            String v = body.substring("span-".length());
            if (v.matches("\\d+")) {
                span = Integer.parseInt(v);
            }
        } else if (body.startsWith("start-")) {
            String v = body.substring("start-".length());
            if (v.matches("-?\\d+")) {
                start = Integer.parseInt(v);
            }
        }

        String out = start + "," + span;
        if (isCol) style.setGridColumn(out);
        else style.setGridRow(out);
    }

    private static float parseGapValue(String raw) {
        if (raw.startsWith("[") && raw.endsWith("]")) {
            String inner = raw.substring(1, raw.length() - 1);
            if (inner.endsWith("px")) return parseNumericValue(inner.substring(0, inner.length() - 2));
            if (inner.endsWith("rem")) return parseNumericValue(inner.substring(0, inner.length() - 3)) * rem;
            return parseNumericValue(inner);
        }
        return parseSpacing(raw) * rem / 4;
    }

    private static float parseSpacing(String value) {
        // "px" は rem に関係なく 1px(呼び出し側で * rem / 4 されるので逆算する)
        return value.equals("px") ? 4 / rem : parseNumericValue(value);
    }

    private static float parseNumericValue(String value) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String parseSize(String value) {
        if (value.equals("screen")) {
            return "fbHeight";
        } else if (value.equals("full")) {
            return "full"; // percent
        } else if (value.equals("3xs")) {
            return String.valueOf(16 * rem);
        } else if (value.equals("2xs")) {
            return String.valueOf(18 * rem);
        } else if (value.equals("xs")) {
            return String.valueOf(20 * rem);
        } else if (value.equals("sm")) {
            return String.valueOf(24 * rem);
        } else if (value.equals("md")) {
            return String.valueOf(28 * rem);
        } else if (value.equals("lg")) {
            return String.valueOf(32 * rem);
        } else if (value.equals("xl")) {
            return String.valueOf(36 * rem);
        } else if (value.equals("2xl")) {
            return String.valueOf(42 * rem);
        } else if (value.equals("3xl")) {
            return String.valueOf(48 * rem);
        } else if (value.equals("4xl")) {
            return String.valueOf(56 * rem);
        } else if (value.equals("5xl")) {
            return String.valueOf(64 * rem);
        } else if (value.equals("6xl")) {
            return String.valueOf(72 * rem);
        } else if (value.equals("7xl")) {
            return String.valueOf(80 * rem);
        } else {
            return String.valueOf(parseNumericValue(value) * rem / 4);
        }
    }
}
