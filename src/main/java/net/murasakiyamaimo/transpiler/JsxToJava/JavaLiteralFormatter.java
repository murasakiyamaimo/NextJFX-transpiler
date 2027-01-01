package net.murasakiyamaimo.transpiler.JsxToJava;

import net.murasakiyamaimo.transpiler.Element.Block;
import net.murasakiyamaimo.transpiler.Element.Style;

public class JavaLiteralFormatter {
    public static String font(Style style) {
        return style.isMono() ? "mono"
                : style.isBold() && style.isItalic() ? "sans-bold-italic"
                : style.isBold() ? "sans-bold"
                : style.isItalic() ? "sans-italic" : "mplus-1p";
    }

    public static String align(Style style) {
        return style.getTextAlign().toUpperCase(java.util.Locale.ROOT);
    }

    public static String pixels(Block block, String name) {
        Float value = parseFloat(block.attr(name, ""));
        return value == null ? null : String.valueOf(value.floatValue());
    }

    public static float parseOrZero(String value) {
        Float result = parseFloat(value);
        return result == null ? 0 : result;
    }

    public static Float parseFloat(String value) {
        if (value == null) return null;
        try {
            float result = Float.parseFloat(value);
            return Float.isFinite(result) ? result : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    /** 実行時の式 + 定数 */
    public static String add(String expression, float delta) {
        if (delta == 0) return expression;
        return "(" + expression + (delta < 0 ? " - " : " + ") + lit(Math.abs(delta)) + ")";
    }

    public static String lit(float value) {
        return value + "f";
    }

    public static String rgb(int[] c) {
        return String.format("0x%02X%02X%02X", c[0], c[1], c[2]);
    }
    public static int[] parseRgb(String hex) {
        if (hex == null) {
            throw new IllegalArgumentException("hex must not be null");
        }

        String normalized = hex.trim();
        if (normalized.startsWith("0x") || normalized.startsWith("0X")) {
            normalized = normalized.substring(2);
        } else if (normalized.startsWith("#")) {
            normalized = normalized.substring(1);
        }

        if (normalized.length() != 6) {
            throw new IllegalArgumentException("Expected 6 hex digits, got: " + hex);
        }

        int value = Integer.parseInt(normalized, 16);
        return new int[] {
                (value >>> 16) & 0xFF,
                (value >>> 8) & 0xFF,
                value & 0xFF
        };
    }

    public static String quote(String s) {
        boolean isValue = s.startsWith("{") && s.endsWith("}");
        if (isValue) {
            s = s.replace('{', ' ');
            s = s.replace('}', ' ');
        }
        StringBuilder sb = new StringBuilder(!isValue ? "\"" : "");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\%03o", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append(!isValue ? '"' : "");
        if (isValue) {
            return "() -> " + sb;
        } else {
            return sb.toString();
        }
    }
}
