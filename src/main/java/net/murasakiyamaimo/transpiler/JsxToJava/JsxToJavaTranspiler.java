package net.murasakiyamaimo.transpiler.JsxToJava;

import net.murasakiyamaimo.transpiler.*;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.murasakiyamaimo.transpiler.JsxToJava.JsxNormalizer.toXml;
import static net.murasakiyamaimo.transpiler.JsxToJava.LayoutClassifier.*;
import static net.murasakiyamaimo.transpiler.JsxToJava.NanoVgDrawEmitter.number;
import static net.murasakiyamaimo.transpiler.JsxToJava.CodeEmitter.element;
import static net.murasakiyamaimo.transpiler.JsxToJava.Output.set;
import static net.murasakiyamaimo.transpiler.JsxToJava.TailWindParser.parseTailWind;
import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.*;

public class JsxToJavaTranspiler {
    private static final String EXPRESSION_TAG = "jsx-expr";
    private static final int UNASSIGNED = -1;
    private static final ClickableCodeBuilder clickableCodeBuilder = new ClickableCodeBuilder();

    /** buildLayout はStyle.ツリーの構築コード、render は描画コード */
    public record Generated(String buildLayout, String render, String event) {
    }

    public static Generated transpileJsxToNanoVG(String jsxCode) throws ParserConfigurationException, IOException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        // parse(String) はURI扱いになるため InputSource で渡す
        Document doc = builder.parse(new InputSource(new StringReader(toXml(jsxCode))));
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

        String className = xml.hasAttribute("className") ? xml.getAttribute("className") : xml.getAttribute("class");
        Style style = parseTailWind(defaultClasses(tag, xml) + " " + className);
        // インライン要素の背景は、箱としての指定がなければ文字の背景にする
        if (tag.inline && !isBoxStyled(style) && style.hasBackgroundColor()) {
            style.setHighlight(parseRgb(style.getBackgroundColor()));
        }
        style.inheritTextFrom(parentStyle);

        Block block = createBlock(tag, style);
        for (String[] a : attributes) {
            block.attributes.put(a[0], a[1]);
        }
        jxml.block = block;

        if (xml.hasAttribute("onClick")) {
            clickableCodeBuilder.clickableCode.put(clickableCodeBuilder.clickableCode.size(), xml.getAttribute("onClick"));
            jxml.block.clickId = clickableCodeBuilder.clickableCode.size();
        } else {
            jxml.block.clickId = UNASSIGNED;
        }

        style.setBinds(parseBind(xml));
        //bindsを処理する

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

    private static Map<BindKey, String> parseBind(Element xml) {
        Map<BindKey, String> binds = new HashMap<>();
        if (xml.hasAttribute("bg")) {
            binds.put(BindKey.BG, xml.getAttribute("bg"));
        } if (xml.hasAttribute("height")) {
            binds.put(BindKey.HEIGHT, xml.getAttribute("height"));
        } if (xml.hasAttribute("width")) {
            binds.put(BindKey.WIDTH, xml.getAttribute("width"));
        } if (xml.hasAttribute("x")) {
            binds.put(BindKey.X, xml.getAttribute("x"));
        } if (xml.hasAttribute("y")) {
            binds.put(BindKey.Y, xml.getAttribute("y"));
        } if (xml.hasAttribute("TL")) {
            binds.put(BindKey.TL, "TL");
        } if (xml.hasAttribute("TR")) {
            binds.put(BindKey.TR, "TR");
        } if (xml.hasAttribute("BR")) {
            binds.put(BindKey.BR, "BR");
        } if (xml.hasAttribute("BL")) {
            binds.put(BindKey.BL, "BL");
        }
        return binds;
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

    private static boolean hasClass(Block block, String name) {
        String classes = block.attr("className", block.attr("class", ""));
        return List.of(classes.trim().split("\\s+")).contains(name);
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


    // ------------------------------------------------------------------
    // 2. JXML -> Java
    // ------------------------------------------------------------------

    public static Generated transpile(JXML jxml) {
        Output out = new Output();
        if (!isInvisible(jxml.block)) {
            element(out, jxml, -1, Parent.ROOT);
        }
        clickableCodeBuilder.buildExecute(out.event);
        return new Generated(out.build.toString(), out.draw.toString(), out.event.toString());
    }

    // --- 子要素の配置 -----------------------------------------------------

    public static void children(Output out, JXML jxml, int id, Parent container) {
        List<JXML> visible = jxml.children.stream().filter(c -> !isInvisible(c.block)).toList();
        if (container == Parent.FLEX_ROW || container == Parent.FLEX_COLUMN || container == Parent.TABLE_ROW) {
            // flexコンテナでは子要素がそれぞれ1つの項目になる
            for (JXML child : visible) {
                if (isTextual(child)) text(out, List.of(child), jxml.block.tailwind, id, container, false);
                else element(out, child, id, container);
            }
            return;
        }
        if (container == Parent.GRID) {
            // grid では子要素を inlineGroup にまとめず、各セル（要素）として配置する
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
        boolean onlyBlankText = group.stream().filter(LayoutClassifier::isTextual)
                .allMatch(c -> isBlank(runs(c)));
        if (atoms.size() == 1 && onlyBlankText) {
            element(out, atoms.get(0), parentId, Parent.BLOCK);
            return;
        }
        // 文字と部品が混ざる場合は、折り返し可能な横並びの行にする
        int line = out.nextId++;
        out.build.append("// 行\nStyle n").append(line).append(" = engine.add(").append(line).append(", ")
                .append(parentId).append(");\n");
        set(out, line, "setDisplay(Style.Display.FLEX)");
        set(out, line, "setFlexDirection(Style.FlexDirection.ROW)");
        set(out, line, "setWrap(Style.Wrap.WRAP)");
        set(out, line, "setAlignItems(Style.Align.CENTER)");
        if (style.getTextAlign().equals("center")) set(out, line, "setJustifyContent(Style.Justify.CENTER)");
        if (style.getTextAlign().equals("right")) set(out, line, "setJustifyContent(Style.Justify.FLEX_END)");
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
        out.build.append("// text\nStyle n").append(id).append(" = engine.text(").append(id).append(", ")
                .append(parentId).append(", NvgHtml.").append(align(style)).append(", ").append(keepEdgeSpaces);
        for (RichRun run : runs) {
            out.build.append(",\n        ").append(run.code());
        }
        out.build.append(");\n");
        if (parent == Parent.FLEX_ROW || parent == Parent.LINE) set(out, id, "setFlexShrink(1.0f)");
        out.draw.append("engine.drawText(vg, tempColor, ").append(id).append(");\n");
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
}
