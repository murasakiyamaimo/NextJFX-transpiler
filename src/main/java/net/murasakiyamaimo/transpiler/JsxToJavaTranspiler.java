package net.murasakiyamaimo.transpiler;

import net.murasakiyamaimo.transpiler.Element.Block;
import net.murasakiyamaimo.transpiler.Element.Div;
import net.murasakiyamaimo.transpiler.Element.HtmlElement;
import net.murasakiyamaimo.transpiler.Element.Style;
import net.murasakiyamaimo.transpiler.Element.Text;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static net.murasakiyamaimo.transpiler.ClickableCodeBuilder.clickableCode;
import static net.murasakiyamaimo.transpiler.TailWindParser.parseTailWind;

public class JsxToJavaTranspiler {
    private static final String EXPRESSION_TAG = "jsx-expr";

    /** buildLayout はYogaツリーの構築コード、render は描画コード */
    public record Generated(String buildLayout, String render) {
    }

    public static Generated transpileJsxToNanoVG(String jsxCode) throws ParserConfigurationException, IOException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        // parse(String) はURI扱いになるため InputSource で渡す
        Document doc = builder.parse(new InputSource(new StringReader(JsxNormalizer.toXml(jsxCode))));
        Element root = doc.getDocumentElement();
        JXML jxml = new JXML();
        convert(root, jxml);
        return transpile(jxml);
    }

    // ------------------------------------------------------------------
    // 1. XML -> JXML
    // ------------------------------------------------------------------

    public static void convert(Element xml, JXML jxml) {
        Style base = new Style("0", "0", "0", "0");
        base.setFontSize(Transpiler.settings.rem);
        base.setTextColor(new int[]{0, 0, 0});
        base.setTextAlign("left");
        convert(xml, jxml, base);
    }

    private static void convert(Element xml, JXML jxml, Style parentStyle) {
        HtmlTag tag = tagOf(xml);
        List<String[]> attributes = new ArrayList<>();
        for (int i = 0; i < xml.getAttributes().getLength(); i++) {
            Node a = xml.getAttributes().item(i);
            attributes.add(new String[]{a.getNodeName(), a.getNodeValue()});
        }

        if (xml.hasAttribute("onClick")) {
            clickableCode.put(clickableCode.size(), xml.getAttribute("onClick"));
            jxml.block.clickId = clickableCode.size();
        }

        String className = xml.hasAttribute("className") ? xml.getAttribute("className") : xml.getAttribute("class");
        Style style = parseTailWind(defaultClasses(tag, xml) + " " + className);
        // インライン要素の背景は、箱としての指定がなければ文字の背景にする
        if (tag.inline && !isBoxStyled(style) && style.hasBackgroundColor()) {
            style.setHighlight(style.getBackgroundColor());
        }
        style.inheritTextFrom(parentStyle);

        Block block = createBlock(tag, style);
        for (String[] a : attributes) {
            block.attributes.put(a[0], a[1]);
        }
        jxml.block = block;

        switch (tag.kind) {
            case SELECT -> block.attributes.put("data-label", selectLabel(xml));
            case TEXTAREA -> block.attributes.put("data-text", xml.getTextContent());
            case MATH -> block.attributes.put("data-text", collapse(xml.getTextContent()));
            case HIDDEN, RULE, LINE_BREAK, IMAGE, MEDIA, INPUT, PROGRESS, METER -> {
                // 子要素は描画しない(video の代替テキストや svg の中身など)
            }
            default -> convertChildren(xml, jxml);
        }
        // 中身が属性や子の文字列で決まる要素は、テキストの子を作ってレイアウトさせる
        if (tag.kind == HtmlTag.Kind.MATH) {
            flushText(new StringBuilder(block.attr("data-text", "")), jxml);
        } else if (tag == HtmlTag.INPUT) {
            String value = block.attr("value", block.attr("defaultValue", ""));
            String label = switch (inputType(block.attr("type", ""))) {
                case "file" -> "Choose file";
                case "submit" -> block.attr("value", "Submit");
                case "reset" -> block.attr("value", "Reset");
                case "button" -> value;
                default -> "";
            };
            flushText(new StringBuilder(label), jxml);
        }

        if (tag == HtmlTag.LI) {
            block.marker = hasClass(block, "list-none") ? null : "•";
        } else if (tag == HtmlTag.OL) {
            numberList(jxml);
        } else if (tag == HtmlTag.UL || tag == HtmlTag.MENU) {
            if (hasClass(block, "list-none")) {
                jxml.children.stream().filter(c -> c.block.tag == HtmlTag.LI).forEach(c -> c.block.marker = null);
            }
        }
    }

    /** 隣り合うテキストと br / wbr は1つのテキストにまとめる */
    private static void convertChildren(Element xml, JXML jxml) {
        HtmlTag tag = jxml.block.tag;
        Style style = jxml.block.tailwind;
        boolean closedDetails = tag == HtmlTag.DETAILS && !jxml.block.has("open");
        boolean summaryFound = false;
        StringBuilder text = new StringBuilder();

        if (tag == HtmlTag.Q) text.append('“');

        for (Node node = xml.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE) {
                if (!closedDetails) {
                    String raw = node.getNodeValue();
                    text.append(style.isPreformatted() ? raw : normalizeJsxText(raw));
                }
                continue;
            }
            if (node.getNodeType() != Node.ELEMENT_NODE) continue;

            Element element = (Element) node;
            if (element.getTagName().equals(EXPRESSION_TAG)) {
                if (!closedDetails) text.append(element.getTextContent());
                continue;
            }
            HtmlTag childTag = tagOf(element);
            if (closedDetails && (childTag != HtmlTag.SUMMARY || summaryFound)) continue;
            if (childTag == HtmlTag.BR) {
                if (!element.hasAttribute("hidden")) text.append('\n');
                continue;
            }
            if (childTag == HtmlTag.WBR) {
                text.append('\u200B'); // 折り返してよい位置
                continue;
            }
            if (childTag.kind == HtmlTag.Kind.HIDDEN || element.hasAttribute("hidden")) continue;

            flushText(text, jxml);
            JXML child = new JXML();
            jxml.children.add(child);
            convert(element, child, style);
            if (childTag == HtmlTag.SUMMARY && tag == HtmlTag.DETAILS) {
                summaryFound = true;
                if (!closedDetails) child.block.attributes.put("open", "true");
                else child.block.attributes.remove("open");
            }
        }

        if (tag == HtmlTag.Q) text.append('”');
        flushText(text, jxml);

        // summary のない details にはブラウザ同様に既定の見出しを付ける
        if (tag == HtmlTag.DETAILS && !summaryFound) {
            Style summaryStyle = new Style("0", "0", "0", "0");
            summaryStyle.inheritTextFrom(style);
            JXML summary = new JXML();
            summary.block = new HtmlElement(summaryStyle);
            summary.block.tag = HtmlTag.SUMMARY;
            if (!closedDetails) summary.block.attributes.put("open", "true");
            flushText(new StringBuilder("Details"), summary);
            jxml.children.add(0, summary);
        }
    }

    private static void flushText(StringBuilder buffer, JXML parent) {
        String text = buffer.toString();
        buffer.setLength(0);
        if (parent.block.tailwind.isPreformatted() && text.startsWith("\n")) {
            text = text.substring(1);
        }
        // 空白だけの文字列も、インライン要素の間の空白として残す
        if (text.isEmpty()) return;
        if (parent.block.tag == HtmlTag.BDO && parent.block.attr("dir", "").equals("rtl")) {
            text = new StringBuilder(text).reverse().toString();
        }
        Style style = new Style("0", "0", "0", "0");
        style.inheritTextFrom(parent.block.tailwind);
        JXML child = new JXML();
        child.block = new Text(style);
        child.block.text = text;
        parent.children.add(child);
    }

    /** JSXと同じ規則: 改行を含む前後の空白は取り除き、行どうしは空白1つでつなぐ */
    private static String normalizeJsxText(String raw) {
        String[] lines = raw.split("\r\n|\r|\n", -1);
        List<String> result = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].replace('\t', ' ');
            if (i > 0) line = line.replaceFirst("^ +", "");
            if (i < lines.length - 1) line = line.replaceFirst(" +$", "");
            if (!line.isEmpty()) result.add(line);
        }
        return String.join(" ", result);
    }

    private static HtmlTag tagOf(Element element) {
        HtmlTag tag = HtmlTag.of(element.getTagName());
        if (tag == null) {
            throw new TranspileThrow("Unsupported tag: <" + element.getTagName() + ">");
        }
        return tag;
    }

    private static Block createBlock(HtmlTag tag, Style style) {
        Block block = switch (tag) {
            case DIV -> new Div(style);
            case TEXT -> new Text(style);
            default -> new HtmlElement(style);
        };
        block.tag = tag;
        return block;
    }

    /** 属性によって変わる既定スタイル */
    private static String defaultClasses(HtmlTag tag, Element xml) {
        if (tag == HtmlTag.A && !xml.hasAttribute("href")) return "";
        if (tag == HtmlTag.ABBR && !xml.hasAttribute("title")) return "";
        if (tag == HtmlTag.SELECT && xml.hasAttribute("multiple")) return tag.defaults + " h-16";
        if (tag != HtmlTag.INPUT) return tag.defaults;
        return switch (inputType(xml.getAttribute("type"))) {
            case "hidden" -> "hidden";
            case "checkbox", "radio" -> "w-4 h-4";
            case "range" -> "w-32 h-4";
            case "color" -> "w-12 h-6 border border-[#767676]";
            case "image" -> "";
            case "button", "submit", "reset", "file" -> HtmlTag.BUTTON.defaults;
            default -> "w-40 h-6 px-1 bg-[#ffffff] border border-[#767676]";
        };
    }

    private static String inputType(String type) {
        return type.isEmpty() ? "text" : type.toLowerCase(java.util.Locale.ROOT);
    }

    private static boolean hasClass(Block block, String name) {
        String classes = block.attr("className", block.attr("class", ""));
        return List.of(classes.trim().split("\\s+")).contains(name);
    }

    /** サイズ・余白・枠線など、文字の装飾だけでは表せない指定があるか */
    private static boolean isBoxStyled(Style style) {
        for (char side : new char[]{'T', 'R', 'B', 'L'}) {
            if (style.getPadding(side) != null || style.getMargin(side) != null) return true;
        }
        for (float radius : style.getRadius()) {
            if (radius > 0) return true;
        }
        return !style.getWidth().equals("0") || !style.getHeight().equals("0")
                || style.getMinWidth() != null || style.getMinHeight() != null
                || style.getMaxWidth() != null || style.getMaxHeight() != null
                || style.getBorderWidth() > 0 || style.getIsFlex();
    }

    private static String collapse(String s) {
        return s.strip().replaceAll("\\s+", " ");
    }

    /** select に表示する文字列。multiple の場合は全選択肢を改行区切りにする */
    private static String selectLabel(Element select) {
        var options = select.getElementsByTagName("option");
        String value = select.hasAttribute("value") ? select.getAttribute("value")
                : select.hasAttribute("defaultValue") ? select.getAttribute("defaultValue") : null;
        List<String> lines = new ArrayList<>();
        String selected = null;
        for (int i = 0; i < options.getLength(); i++) {
            Element option = (Element) options.item(i);
            if (option.hasAttribute("hidden")) continue;
            String label = option.hasAttribute("label") ? option.getAttribute("label")
                    : collapse(option.getTextContent());
            String optionValue = option.hasAttribute("value") ? option.getAttribute("value") : label;
            boolean isSelected = value != null ? value.equals(optionValue) : option.hasAttribute("selected");
            lines.add((isSelected ? "✓ " : "   ") + label);
            if (isSelected || (selected == null && value == null && i == 0)) selected = label;
        }
        if (select.hasAttribute("multiple")) return String.join("\n", lines);
        if (selected != null) return selected;
        // value に一致する選択肢がなければ先頭を表示
        return lines.isEmpty() ? "" : lines.get(0).substring(lines.get(0).startsWith("✓ ") ? 2 : 3);
    }

    private static void numberList(JXML list) {
        List<JXML> items = list.children.stream().filter(c -> c.block.tag == HtmlTag.LI).toList();
        boolean reversed = list.block.has("reversed");
        int number = (int) number(list.block, "start", reversed ? items.size() : 1);
        String type = list.block.attr("type", "1");
        boolean none = hasClass(list.block, "list-none");
        for (JXML item : items) {
            number = (int) number(item.block, "value", number);
            item.block.marker = none || hasClass(item.block, "list-none") ? null : formatNumber(number, type) + ".";
            number += reversed ? -1 : 1;
        }
    }

    private static String formatNumber(int n, String type) {
        if (n > 0 && type.equalsIgnoreCase("a")) {
            StringBuilder sb = new StringBuilder();
            for (int v = n; v > 0; v = (v - 1) / 26) {
                sb.insert(0, (char) (type.charAt(0) + (v - 1) % 26));
            }
            return sb.toString();
        }
        if (n > 0 && n < 4000 && type.equalsIgnoreCase("i")) {
            int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
            String[] symbols = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
            StringBuilder sb = new StringBuilder();
            for (int i = 0, v = n; i < values.length; i++) {
                for (; v >= values[i]; v -= values[i]) sb.append(symbols[i]);
            }
            return type.equals("i") ? sb.toString().toLowerCase(java.util.Locale.ROOT) : sb.toString();
        }
        return String.valueOf(n);
    }

    private static float number(Block block, String name, float fallback) {
        Float value = parseFloat(block.attr(name, ""));
        return value == null ? fallback : value;
    }

    // ------------------------------------------------------------------
    // 2. JXML -> Java
    // ------------------------------------------------------------------

    /** 親がどのように子を並べるか。LINE はインライン要素を横に並べる無名の行 */
    private enum Parent {
        ROOT, BLOCK, FLEX_ROW, FLEX_COLUMN, TABLE_ROW, LINE
    }

    private static final class Output {
        final StringBuilder build = new StringBuilder();
        final StringBuilder draw = new StringBuilder();
        int nextId;
    }

    public static Generated transpile(JXML jxml) {
        Output out = new Output();
        if (!isInvisible(jxml.block)) {
            element(out, jxml, -1, Parent.ROOT);
        }
        return new Generated(out.build.toString(), out.draw.toString());
    }

    /** 要素1つ分のノード作成コードと描画コードを出力する */
    private static void element(Output out, JXML jxml, int parentId, Parent parent) {
        Block block = jxml.block;
        Style style = block.tailwind;
        HtmlTag tag = block.tag;
        int id = out.nextId++;

        out.build.append("// <").append(tag.tagName).append(">\n");
        boolean image = tag == HtmlTag.IMG
                || tag == HtmlTag.INPUT && inputType(block.attr("type", "")).equals("image");
        if (image) {
            out.build.append("YogaNode n").append(id).append(" = engine.image(").append(id).append(", ")
                    .append(parentId).append(", ").append(quote(block.attr("src", ""))).append(", ")
                    .append(quote(block.attr("alt", tag == HtmlTag.INPUT ? "Submit" : ""))).append(", ")
                    .append(lit(style.getFontSize())).append(");\n");
        } else {
            out.build.append("YogaNode n").append(id).append(" = engine.add(").append(id).append(", ")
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
        if (block.tailwind.getIsFlex()) {
            String direction = block.tailwind.getFlexDirection();
            return direction != null && direction.startsWith("COLUMN") ? Parent.FLEX_COLUMN : Parent.FLEX_ROW;
        }
        return block.tag == HtmlTag.TR ? Parent.TABLE_ROW : Parent.BLOCK;
    }

    /** 子の並べ方 */
    private static void applyContainer(Output out, int id, Block block, Parent container) {
        Style style = block.tailwind;
        if (container == Parent.FLEX_ROW || container == Parent.FLEX_COLUMN) {
            String direction = style.getFlexDirection() != null ? style.getFlexDirection() : "ROW";
            set(out, id, "setFlexDirection(YogaFlexDirection." + direction + ")");
            if (style.getFlexWrap() != null) set(out, id, "setWrap(YogaWrap." + style.getFlexWrap() + ")");
            String justify = justify(style.getJustifyContent());
            if (justify != null) set(out, id, "setJustifyContent(YogaJustify." + justify + ")");
            String align = align(style.getAlignItems());
            if (align != null) set(out, id, "setAlignItems(YogaAlign." + align + ")");
        } else if (container == Parent.TABLE_ROW) {
            set(out, id, "setFlexDirection(YogaFlexDirection.ROW)");
        } else if (block.tag == HtmlTag.BUTTON || isButtonInput(block)) {
            set(out, id, "setJustifyContent(YogaJustify.CENTER)");
        }
        if (style.getGapX() > 0) set(out, id, "setGap(YogaGutter.COLUMN, " + lit(style.getGapX()) + ")");
        if (style.getGapY() > 0) set(out, id, "setGap(YogaGutter.ROW, " + lit(style.getGapY()) + ")");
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
        if (self != null) set(out, id, "setAlignSelf(YogaAlign." + self + ")");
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
            if (padding != 0) set(out, id, "setPadding(YogaEdge." + edge + ", " + lit(padding) + ")");
            String margin = style.getMargin(side);
            if ("auto".equals(margin)) set(out, id, "setMarginAuto(YogaEdge." + edge + ")");
            else if (parseOrZero(margin) != 0) {
                set(out, id, "setMargin(YogaEdge." + edge + ", " + lit(parseOrZero(margin)) + ")");
            }
        }
        if (style.getBorderWidth() > 0) {
            set(out, id, "setBorder(YogaEdge.ALL, " + lit(style.getBorderWidth()) + ")");
        }
        if (style.getPositionType() != null) {
            set(out, id, "setPositionType(YogaPositionType." + style.getPositionType() + ")");
        }
        for (int i = 0; i < edges.length; i++) {
            String offset = style.getOffset(i);
            if (offset == null) continue;
            if (offset.endsWith("%")) {
                set(out, id, "setPositionPercent(YogaEdge." + edges[i] + ", "
                        + lit(parseOrZero(offset.substring(0, offset.length() - 1))) + ")");
            } else {
                set(out, id, "setPosition(YogaEdge." + edges[i] + ", " + lit(parseOrZero(offset)) + ")");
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

    private static void set(Output out, int id, String call) {
        out.build.append('n').append(id).append('.').append(call).append(";\n");
    }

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

    // --- 子要素の配置 -----------------------------------------------------

    private static void children(Output out, JXML jxml, int id, Parent container) {
        List<JXML> visible = jxml.children.stream().filter(c -> !isInvisible(c.block)).toList();
        if (container == Parent.FLEX_ROW || container == Parent.FLEX_COLUMN || container == Parent.TABLE_ROW) {
            // flexコンテナでは子要素がそれぞれ1つの項目になる
            for (JXML child : visible) {
                if (isTextual(child)) text(out, List.of(child), jxml.block.tailwind, id, container, false);
                else element(out, child, id, container);
            }
            return;
        }
        // ブロックでは、連続するインライン要素を1つの段落や行にまとめる
        List<JXML> inline = new ArrayList<>();
        for (JXML child : visible) {
            if (isTextual(child) || isAtomicInline(child)) {
                inline.add(child);
            } else {
                inlineGroup(out, inline, jxml.block.tailwind, id);
                inline.clear();
                element(out, child, id, Parent.BLOCK);
            }
        }
        inlineGroup(out, inline, jxml.block.tailwind, id);
    }

    private static void inlineGroup(Output out, List<JXML> group, Style style, int parentId) {
        List<JXML> atoms = group.stream().filter(c -> !isTextual(c)).toList();
        if (atoms.isEmpty()) {
            text(out, group, style, parentId, Parent.BLOCK, false);
            return;
        }
        boolean onlyBlankText = group.stream().filter(JsxToJavaTranspiler::isTextual)
                .allMatch(c -> isBlank(runs(c)));
        if (atoms.size() == 1 && onlyBlankText) {
            element(out, atoms.get(0), parentId, Parent.BLOCK);
            return;
        }
        // 文字と部品が混ざる場合は、折り返し可能な横並びの行にする
        int line = out.nextId++;
        out.build.append("// 行\nYogaNode n").append(line).append(" = engine.add(").append(line).append(", ")
                .append(parentId).append(");\n");
        set(out, line, "setFlexDirection(YogaFlexDirection.ROW)");
        set(out, line, "setWrap(YogaWrap.WRAP)");
        set(out, line, "setAlignItems(YogaAlign.CENTER)");
        if (style.getTextAlign().equals("center")) set(out, line, "setJustifyContent(YogaJustify.CENTER)");
        if (style.getTextAlign().equals("right")) set(out, line, "setJustifyContent(YogaJustify.FLEX_END)");
        List<JXML> words = new ArrayList<>();
        for (JXML child : group) {
            if (isTextual(child)) {
                words.add(child);
            } else {
                text(out, words, style, line, Parent.LINE, true);
                words.clear();
                element(out, child, line, Parent.LINE);
            }
        }
        text(out, words, style, line, Parent.LINE, true);
    }

    private static void text(Output out, List<JXML> nodes, Style style, int parentId, Parent parent,
                             boolean keepEdgeSpaces) {
        List<RichRun> runs = new ArrayList<>();
        nodes.forEach(n -> runs.addAll(runs(n)));
        if (isBlank(runs)) return;
        int id = out.nextId++;
        out.build.append("// text\nYogaNode n").append(id).append(" = engine.text(").append(id).append(", ")
                .append(parentId).append(", NvgHtml.").append(align(style)).append(", ").append(keepEdgeSpaces);
        for (RichRun run : runs) {
            out.build.append(",\n        ").append(run.code());
        }
        out.build.append(");\n");
        if (parent == Parent.FLEX_ROW || parent == Parent.LINE) set(out, id, "setFlexShrink(1.0f)");
        out.draw.append("engine.drawText(vg, tempColor, ").append(id).append(");\n");
    }

    /** 生成する RichText.Run */
    private record RichRun(String text, boolean preformatted, String code) {
    }

    private static List<RichRun> runs(JXML jxml) {
        List<RichRun> result = new ArrayList<>();
        Block block = jxml.block;
        if (block.text == null) {
            for (JXML child : jxml.children) {
                if (!isInvisible(child.block)) result.addAll(runs(child));
            }
            return result;
        }
        Style style = block.tailwind;
        String vertical = style.getVerticalAlign();
        String shift = "super".equals(vertical) ? "SUPER" : "sub".equals(vertical) ? "SUB"
                : "ruby".equals(vertical) ? "RUBY" : "NORMAL";
        String code = "new RichText.Run(" + quote(block.text) + ", " + lit(style.getFontSize()) + ", "
                + quote(font(style)) + ", " + rgb(style.getTextColor()) + ", "
                + (style.getHighlight() == null ? "-1" : rgb(style.getHighlight())) + ", "
                + style.isUnderline() + ", " + style.isLineThrough() + ", " + style.isPreformatted() + ", "
                + "RichText." + shift + ")";
        result.add(new RichRun(block.text, style.isPreformatted(), code));
        return result;
    }

    /** 画面に何も出ない(空白だけの)文字列か */
    private static boolean isBlank(List<RichRun> runs) {
        return runs.stream().allMatch(r -> r.preformatted() ? r.text().isEmpty()
                : r.text().chars().allMatch(c -> c == ' ' || c == '\t' || c == 0x200B));
    }

    /** 段落の一部として文字だけで表せるか */
    private static boolean isTextual(JXML jxml) {
        Block block = jxml.block;
        if (block.text != null) return true;
        Style style = block.tailwind;
        boolean inline = "inline".equals(style.getDisplay()) || style.getDisplay() == null && block.tag.inline;
        return inline && block.tag.kind == HtmlTag.Kind.BOX && !isBoxStyled(style)
                && !"ABSOLUTE".equals(style.getPositionType())
                && jxml.children.stream().filter(c -> !isInvisible(c.block)).allMatch(JsxToJavaTranspiler::isTextual);
    }

    /** 文章の中に横並びで置かれる箱(ボタン、画像、余白付きの span など) */
    private static boolean isAtomicInline(JXML jxml) {
        Block block = jxml.block;
        if (block.text != null || isTextual(jxml)) return false;
        Style style = block.tailwind;
        if ("ABSOLUTE".equals(style.getPositionType()) || "block".equals(style.getDisplay())) return false;
        if (style.getDisplay() != null) return true;
        if (style.getIsFlex()) return false;
        if (isReplaced(block) || block.tag == HtmlTag.BUTTON) return true;
        // ブロック要素を含むインライン要素(a の中の div など)はブロック扱い
        return block.tag.inline && jxml.children.stream()
                .allMatch(c -> isInvisible(c.block) || isTextual(c) || isAtomicInline(c));
    }

    private static boolean isReplaced(Block block) {
        return switch (block.tag.kind) {
            case INPUT, SELECT, TEXTAREA, PROGRESS, METER, IMAGE, MEDIA -> true;
            default -> false;
        };
    }

    private static boolean isButtonInput(Block block) {
        return block.tag == HtmlTag.INPUT
                && inputType(block.attr("type", "")).matches("button|submit|reset|file");
    }

    private static boolean isInvisible(Block block) {
        if (block.text != null) return false;
        if (block.tag.kind == HtmlTag.Kind.HIDDEN || block.tag.kind == HtmlTag.Kind.LINE_BREAK) return true;
        if (block.tailwind.isHidden() || block.has("hidden") || block.has("popover")) return true;
        if (block.tag == HtmlTag.DIALOG && !block.has("open")) return true;
        return block.tag == HtmlTag.AUDIO && !block.has("controls");
    }

    // --- 描画 -------------------------------------------------------------

    private static void draw(StringBuilder sb, int id, Block block) {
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

    private static String centerY(int id, float size) {
        return "engine.y(" + id + ") + (engine.height(" + id + ") - " + lit(size) + ") / 2";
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
                style.hasBackgroundColor() ? rgb(style.getBackgroundColor()) : "-1",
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

    private static String font(Style style) {
        return style.isMono() ? "mono"
                : style.isBold() && style.isItalic() ? "sans-bold-italic"
                : style.isBold() ? "sans-bold"
                : style.isItalic() ? "sans-italic" : "sans";
    }

    private static void call(StringBuilder sb, String method, String... args) {
        sb.append("NvgHtml.").append(method).append('(').append(String.join(", ", args)).append(");\n");
    }

    private static String align(Style style) {
        return style.getTextAlign().toUpperCase(java.util.Locale.ROOT);
    }

    private static String pixels(Block block, String name) {
        Float value = parseFloat(block.attr(name, ""));
        return value == null ? null : String.valueOf(value.floatValue());
    }

    private static float parseOrZero(String value) {
        Float result = parseFloat(value);
        return result == null ? 0 : result;
    }

    private static Float parseFloat(String value) {
        if (value == null) return null;
        try {
            float result = Float.parseFloat(value);
            return Float.isFinite(result) ? result : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    /** 実行時の式 + 定数 */
    private static String add(String expression, float delta) {
        if (delta == 0) return expression;
        return "(" + expression + (delta < 0 ? " - " : " + ") + lit(Math.abs(delta)) + ")";
    }

    private static String lit(float value) {
        return value + "f";
    }

    private static String rgb(int[] c) {
        return String.format("0x%02X%02X%02X", c[0], c[1], c[2]);
    }

    private static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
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
        return sb.append('"').toString();
    }
}
