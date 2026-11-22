package net.murasakiyamaimo;

import net.murasakiyamaimo.Element.Style;

import java.util.Arrays;
import java.util.List;

public class TailWindParser {
    public static Style parseTailWind(String tailwind , String blockType) {
        List<String> tailwindList = List.of(tailwind.split(" "));
        for (String s : tailwindList) {

        }
    }

    private void processCommon(String css, Style style) {
        ColorPalette cp = new ColorPalette();
        String[] parts = css.split("-");

        // 背景色
        if (css.startsWith("bg-")) {
            String color = "";
            if (parts.length > 1) {
                cp.get(parts[1], parts[2]);
            }else {
                cp.get(parts[1], "none");
            }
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
        else if (css.startsWith("p-")) {
            parsePadding(parts, style);
        }

        // マージン
        else if (css.startsWith("m-")) {
            parseMargin(parts, style);
        }

        // Flexbox
        else if (css.equals("flex")) {
            style.setIsFlex(true);
        } else if (css.startsWith("flex-")) {
            parseFlex(parts, style);
        }

        // Flex Direction
        else if (css.equals("flex-row")) {
            style.flexDirection = YogaFlexDirection.ROW;
        } else if (css.equals("flex-row-reverse")) {
            style.flexDirection = YogaFlexDirection.ROW_REVERSE;
        } else if (css.equals("flex-col")) {
            style.flexDirection = YogaFlexDirection.COLUMN;
        } else if (css.equals("flex-col-reverse")) {
            style.flexDirection = YogaFlexDirection.COLUMN_REVERSE;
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

        // Flex Wrap
        else if (css.equals("flex-wrap")) {
            style.flexWrap = YogaWrap.WRAP;
        } else if (css.equals("flex-wrap-reverse")) {
            style.flexWrap = YogaWrap.WRAP_REVERSE;
        } else if (css.equals("flex-nowrap")) {
            style.flexWrap = YogaWrap.NO_WRAP;
        }

        // 角丸
        else if (css.startsWith("rounded-")) {
            parseRounded(parts, style);
        }

        // Position
        else if (css.equals("absolute")) {
            style.positionType = YogaPositionType.ABSOLUTE;
        } else if (css.equals("relative")) {
            style.positionType = YogaPositionType.RELATIVE;
        }

        // Gap
        else if (css.startsWith("gap-")) {
            style.gap = parseNumericValue(parts[1]) * rem;
        }
    }

    private void parseHeight(String[] parts, Style style) {
        if (parts[1].equals("screen")) {
            style.setHeight("fbHeight");
        } else if (parts[1].equals("full")) {
            style.setHeight("parentHeight");
        } else if (parts[1].equals("auto")) {
            style.setHeight("autoHeight");
        } else {
            float value = parseNumericValue(parts[1]);
            style.setHeight(value + " * rem / 4"); // Tailwindは4単位
        }
    }

    private void parseWidth(String[] parts, Style style) {
        if (parts[1].equals("screen")) {
            style.setWidth("fbWidth");
        } else if (parts[1].equals("full")) {
            style.setWidth("parentWidth");
        } else if (parts[1].equals("auto")) {
            style.setWidth("autoWidth");
        } else {
            float value = parseNumericValue(parts[1]);
            style.setWidth(value + " * rem / 4");
        }
    }

    private void parsePadding(String[] parts, Style style) {
        String value = String.valueOf(parseNumericValue(parts[parts.length - 1]) * rem / 4);

        if (parts.length == 2) {
            // p-4 (全方向)
            for (char c : new char[]{'T', 'B', 'R', 'L'}) {
                style.setPadding(value, c);
            }
        } else if (parts.length == 3) {
            // px-4, py-4, pt-4, pr-4, pb-4, pl-4
            switch (parts[1]) {
                case "x" -> {
                    style.setPadding(value ,'L');
                    style.setPadding(value ,'R');
                }
                case "y" -> {
                    style.setPadding(value ,'T');
                    style.setPadding(value ,'B');
                }
                case "t" -> style.setPadding(value ,'T');
                case "r" -> style.setPadding(value ,'R');
                case "b" -> style.setPadding(value ,'B');
                case "l" -> style.setPadding(value ,'L');
            }
        }
    }

    private void parseMargin(String[] parts, Style style) {
        String lastPart = parts[parts.length - 1];
        String value;

        if (lastPart.equals("auto")) {
            value = "auto"; // YogaではNaNがautoを表す
        } else {
            value = parseNumericValue(lastPart) * rem / 4;
        }

        if (parts.length == 2) {
            // m-4 (全方向)
            for (char c : new char[]{'T', 'B', 'R', 'L'}) {
                style.setMargin(value, c);
            }
        } else if (parts.length == 3) {
            // mx-4, my-4, mt-4, mr-4, mb-4, ml-4
            switch (parts[1]) {
                case "x" -> {
                    style.setMargin(value ,'L');
                    style.setMargin(value ,'R');
                }
                case "y" -> {
                    style.setMargin(value ,'T');
                    style.setMargin(value ,'B');
                }
                case "t" -> style.setMargin(value ,'T');
                case "r" -> style.setMargin(value ,'R');
                case "b" -> style.setMargin(value ,'B');
                case "l" -> style.setMargin(value ,'L');
            }
        }
    }

    private void parseFlex(String[] parts, Style style) {
        if (parts.length == 2) {
            // flex-1, flex-2, etc.
            try {
                String  flexValue = parts[1];
                style.setFlex(flexValue);
            } catch (NumberFormatException e) {
                // flex-auto, flex-initial, flex-none
                switch (parts[1]) {
                    case "auto" -> {
                        style.setFlexGrow(1);
                        style.setFlexShrink(1);
                        style.setFlexBasis(Float.NaN); // auto
                    }
                    case "initial" -> {
                        style.setFlexGrow(0);
                        style.setFlexShrink(1);
                        style.setFlexBasis(Float.NaN); // auto
                    }
                    case "none" -> {
                        style.setFlexGrow(0);
                        style.setFlexShrink(0);
                        style.setFlexBasis(Float.NaN); // auto
                    }
                }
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

    private void parseJustifyContent(String value, Style style) {
        style.setJustifyContent(value);
    }

    private void parseAlignItems(String value, Style style) {
        style.setAlignItems(value);
    }

    private void parseAlignSelf(String value, Style style) {
        style.setAlignSelf(value);
    }

    private void parseRounded(String[] parts, Style style) {
        Sizer sizer = new Sizer();
        if (parts.length == 2) {
            // rounded-md, rounded-lg, etc.
            float radius = sizer.rounded(parts[1]) * rem;
            for (String s : Arrays.asList("TL", "TR", "BR", "BL")) {
                style.setRadius(radius, s);
            }
        } else if (parts.length == 3) {
            // rounded-t-md, rounded-tl-md, etc.
            float radius = sizer.rounded(parts[2]) * rem;
            switch (parts[1]) {
                case "t" -> {
                    style.setRadius(radius, "TL");
                    style.setRadius(radius, "TR");
                }
                case "r" -> {
                    style.setRadius(radius, "BR");
                    style.setRadius(radius, "BR");
                }
                case "b" -> {
                    style.setRadius(radius, "BL");
                    style.setRadius(radius, "BR");
                }
                case "l" -> {
                    style.setRadius(radius, "TL");
                    style.setRadius(radius, "BL");
                }
                case "tl" -> style.setRadius(radius, "TL");
                case "tr" -> style.setRadius(radius, "TR");
                case "br" -> style.setRadius(radius, "BR");
                case "bl" -> style.setRadius(radius, "BL");
            }
        }
    }

    private float parseNumericValue(String value) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String parseSize(String value) {
        if (value.equals("screen")) {
            return "fbHeight";
        } else if (value.equals("full")) {
            return 100; // percent
        } else {
            return parseNumericValue(value) * rem / 4;
        }
    }
}
