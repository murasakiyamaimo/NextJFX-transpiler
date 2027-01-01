package net.murasakiyamaimo.transpiler.JsxToJava;

import net.murasakiyamaimo.transpiler.TranspileThrow;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * JSX のうちXMLパーサーが読めない書き方をXMLに直す。
 * 対応: 値なし属性(disabled)、{"文字列"} {123}、{/* コメント *&#47;}、&lt;&gt;...&lt;/&gt;、&amp;nbsp; などの実体参照。
 * 変数や式 {count} はトランスパイル時に値が決まらないためエラーにする。
 */
public final class JsxNormalizer {
    private static final Pattern ENTITY = Pattern.compile("&(#[0-9]+|#x[0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);|&");
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Map<String, Integer> ENTITIES = Map.ofEntries(
            Map.entry("nbsp", 160), Map.entry("copy", 169), Map.entry("reg", 174), Map.entry("trade", 8482),
            Map.entry("hellip", 8230), Map.entry("mdash", 8212), Map.entry("ndash", 8211),
            Map.entry("lsquo", 8216), Map.entry("rsquo", 8217), Map.entry("ldquo", 8220),
            Map.entry("rdquo", 8221), Map.entry("times", 215), Map.entry("divide", 247),
            Map.entry("larr", 8592), Map.entry("uarr", 8593), Map.entry("rarr", 8594),
            Map.entry("darr", 8595), Map.entry("middot", 183), Map.entry("bull", 8226),
            Map.entry("yen", 165), Map.entry("deg", 176), Map.entry("plusmn", 177),
            Map.entry("laquo", 171), Map.entry("raquo", 187), Map.entry("ensp", 8194),
            Map.entry("emsp", 8195), Map.entry("thinsp", 8201));

    private final String src;
    private final StringBuilder out = new StringBuilder();
    private int pos;

    private JsxNormalizer(String src) {
        this.src = src;
    }

    static String toXml(String jsx) {
        return new JsxNormalizer(jsx.strip()).run();
    }

    private String run() {
        StringBuilder text = new StringBuilder();
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '<' || c == '{') {
                out.append(escape(text.toString()));
                text.setLength(0);
                if (c == '{') {
                    expressionChild();
                } else if (src.startsWith("<!--", pos)) {
                    int end = src.indexOf("-->", pos + 4);
                    if (end < 0) throw new TranspileThrow("Unclosed comment");
                    pos = end + 3;
                } else {
                    tag();
                }
            } else {
                text.append(c);
                pos++;
            }
        }
        out.append(escape(text.toString()));
        return out.toString();
    }

    private void tag() {
        if (src.startsWith("<>", pos)) {
            out.append("<Fragment>");
            pos += 2;
            return;
        }
        if (src.startsWith("</>", pos)) {
            out.append("</Fragment>");
            pos += 3;
            return;
        }
        if (src.startsWith("</", pos)) {
            int end = src.indexOf('>', pos);
            if (end < 0) throw new TranspileThrow("Unclosed tag");
            out.append(src, pos, end + 1);
            pos = end + 1;
            return;
        }
        out.append('<');
        pos++;
        out.append(readName());
        while (true) {
            skipSpaces();
            if (pos >= src.length()) throw new TranspileThrow("Unclosed tag");
            if (src.startsWith("/>", pos)) {
                out.append("/>");
                pos += 2;
                return;
            }
            if (src.charAt(pos) == '>') {
                out.append('>');
                pos++;
                return;
            }
            if (src.charAt(pos) == '{') {
                String inner = readBraces().strip();
                if (isComment(inner)) continue;
                throw new TranspileThrow("Spread attributes are not supported: {" + inner + "}");
            }
            attribute();
        }
    }

    private void attribute() {
        String name = readName();
        if (name.isEmpty()) {
            throw new TranspileThrow("Invalid JSX near: " + src.substring(pos, Math.min(src.length(), pos + 20)));
        }
        skipSpaces();
        String value = "true"; // <input disabled /> のような値なし属性
        if (pos < src.length() && src.charAt(pos) == '=') {
            pos++;
            skipSpaces();
            if (pos >= src.length()) throw new TranspileThrow("Missing value for attribute: " + name);
            char c = src.charAt(pos);
            if (c == '"' || c == '\'') {
                int end = src.indexOf(c, pos + 1);
                if (end < 0) throw new TranspileThrow("Unclosed attribute: " + name);
                value = src.substring(pos + 1, end);
                pos = end + 1;
            } else if (c == '{') {
                String inner = readBraces().strip();
                // 描画に影響しない(静的出力では扱えない)属性は読み飛ばす
                if (name.matches("on[A-Z].*") || name.equals("style") || name.equals("key") || name.equals("ref")) {
                    System.err.println("[warn] ignored attribute: " + name);
                    return;
                }
                String literal = literal(inner);
                if (literal == null) {
                    throw new TranspileThrow("Unsupported expression: " + name + "={" + inner + "}");
                }
                // 文字列リテラル内の & は実体参照ではないのでそのまま残す
                value = literal.replace("&", "&amp;");
            } else {
                throw new TranspileThrow("Attribute value must be quoted: " + name);
            }
        }
        // 属性値の改行・タブは、そのままだとXMLパーサーに空白へ置き換えられる
        String escaped = escape(value).replace("\"", "&quot;")
                .replace("\r", "&#13;").replace("\n", "&#10;").replace("\t", "&#9;");
        out.append(' ').append(name).append("=\"").append(escaped).append('"');
    }

    private void expressionChild() {
        String inner = readBraces().strip();
        if (inner.isEmpty() || isComment(inner)) return;
        String literal = literal(inner);
        if (literal != null) {
            // 改行まわりの空白除去の対象にしないよう、専用タグで包む
            out.append("<jsx-expr>").append(escape(literal.replace("&", "&amp;"))).append("</jsx-expr>");
        } else if (!inner.matches("true|false|null|undefined")) {
            // 変数や式は XML パースを通すため CDATA で保護する
            out.append("<jsx-expr><![CDATA[").append("{" + escapeCdata(inner) + "}").append("]]></jsx-expr>");
        }
    }

    /** CDATA 終端シーケンス (]]>) が XML パースを壊さないよう分割する */
    private static String escapeCdata(String s) {
        return s.replace("]]>", "]]]]><![CDATA[>");
    }

    private static boolean isComment(String s) {
        return s.startsWith("/*") && s.indexOf("*/", 2) == s.length() - 2;
    }

    /** 文字列・数値・真偽値リテラルならその値、それ以外は null */
    private static String literal(String s) {
        if (NUMBER.matcher(s).matches() || s.equals("true") || s.equals("false")) return s;
        if (s.length() < 2) return null;
        char quote = s.charAt(0);
        if (quote != '"' && quote != '\'' && quote != '`') return null;
        StringBuilder result = new StringBuilder();
        for (int i = 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == quote) {
                return i == s.length() - 1 ? result.toString() : null;
            }
            if (quote == '`' && c == '$' && s.startsWith("${", i)) return null;
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                if (next == 'u' && i + 4 < s.length() && s.substring(i + 1, i + 5).matches("[0-9a-fA-F]{4}")) {
                    result.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                    i += 4;
                } else {
                    result.append(next == 'n' ? '\n' : next == 't' ? '\t' : next);
                }
            } else {
                result.append(c);
            }
        }
        return null;
    }

    /** pos の '{' から対応する '}' までを読み、中身を返す */
    private String readBraces() {
        int start = ++pos;
        int depth = 1;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '"' || c == '\'' || c == '`') {
                pos++;
                while (pos < src.length() && src.charAt(pos) != c) {
                    pos += src.charAt(pos) == '\\' ? 2 : 1;
                }
            } else if (src.startsWith("/*", pos)) {
                int end = src.indexOf("*/", pos + 2);
                pos = end < 0 ? src.length() : end + 1;
            } else if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return src.substring(start, pos++);
            }
            pos++;
        }
        throw new TranspileThrow("Unclosed '{'");
    }

    private String readName() {
        int start = pos;
        while (pos < src.length() && !Character.isWhitespace(src.charAt(pos)) && "=/>{".indexOf(src.charAt(pos)) < 0) {
            pos++;
        }
        return src.substring(start, pos);
    }

    private void skipSpaces() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
    }

    /** HTMLの実体参照をXMLで読める形にし、裸の & と < をエスケープする */
    private static String escape(String s) {
        Matcher m = ENTITY.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String name = m.group(1);
            String replacement;
            if (name == null) {
                replacement = "&amp;";
            } else if (name.startsWith("#") || name.matches("amp|lt|gt|quot|apos")) {
                replacement = m.group();
            } else if (ENTITIES.containsKey(name)) {
                replacement = "&#" + ENTITIES.get(name) + ";";
            } else {
                replacement = "&amp;" + name + ";";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString().replace("<", "&lt;");
    }
}
