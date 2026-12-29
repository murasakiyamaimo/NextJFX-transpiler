package net.murasakiyamaimo.transpiler.JsxToJava;

import java.util.HashMap;
import java.util.Map;

/**
 * HTML Living Standard の全要素と、JSX独自の Text / Fragment。
 * defaults はブラウザの既定スタイルに相当し、className より先に適用される(= className で上書きできる)。
 */
public enum HtmlTag {
    // ルート・メタデータ
    HTML("html"), HEAD("head", Kind.HIDDEN), BASE("base", Kind.HIDDEN), LINK("link", Kind.HIDDEN),
    META("meta", Kind.HIDDEN), STYLE("style", Kind.HIDDEN), TITLE("title", Kind.HIDDEN), BODY("body"),

    // セクション
    ADDRESS("address", "italic"), ARTICLE("article"), ASIDE("aside"), FOOTER("footer"), HEADER("header"),
    H1("h1", "text-[2em] font-bold"), H2("h2", "text-[1.5em] font-bold"), H3("h3", "text-[1.17em] font-bold"),
    H4("h4", "font-bold"), H5("h5", "text-[0.83em] font-bold"), H6("h6", "text-[0.67em] font-bold"),
    HGROUP("hgroup"), MAIN("main"), NAV("nav"), SECTION("section"), SEARCH("search"),

    // テキストコンテンツ
    BLOCKQUOTE("blockquote", "ml-10"), DD("dd", "ml-10"), DIV("div"), DL("dl"), DT("dt"),
    FIGCAPTION("figcaption"), FIGURE("figure", "ml-10"), HR("hr", Kind.RULE, "w-full h-px bg-[#808080]"),
    LI("li", Kind.LIST_ITEM), MENU("menu", "pl-10"), OL("ol", "pl-10"), P("p"),
    PRE("pre", "font-mono whitespace-pre"), UL("ul", "pl-10"),

    // インライン
    A("a", Kind.BOX, true, "text-[#0000ee] underline"), ABBR("abbr", Kind.BOX, true, "underline"),
    B("b", Kind.BOX, true, "font-bold"), BDI("bdi", Kind.BOX, true, ""), BDO("bdo", Kind.BOX, true, ""),
    BR("br", Kind.LINE_BREAK), CITE("cite", Kind.BOX, true, "italic"),
    CODE("code", Kind.BOX, true, "font-mono"), DATA("data", Kind.BOX, true, ""),
    DFN("dfn", Kind.BOX, true, "italic"), EM("em", Kind.BOX, true, "italic"), I("i", Kind.BOX, true, "italic"),
    KBD("kbd", Kind.BOX, true, "font-mono"), MARK("mark", Kind.BOX, true, "bg-[#ffff00] text-[#000000]"),
    Q("q", Kind.BOX, true, ""), RP("rp", Kind.HIDDEN), RT("rt", Kind.BOX, true, "text-[0.5em] align-ruby"),
    RUBY("ruby", Kind.BOX, true, ""), S("s", Kind.BOX, true, "line-through"),
    SAMP("samp", Kind.BOX, true, "font-mono"), SMALL("small", Kind.BOX, true, "text-[0.83em]"),
    SPAN("span", Kind.BOX, true, ""), STRONG("strong", Kind.BOX, true, "font-bold"),
    SUB("sub", Kind.BOX, true, "text-[0.75em] align-sub"), SUP("sup", Kind.BOX, true, "text-[0.75em] align-super"),
    TIME("time", Kind.BOX, true, ""), U("u", Kind.BOX, true, "underline"),
    VAR("var", Kind.BOX, true, "italic"), WBR("wbr", Kind.HIDDEN),

    // 画像・マルチメディア・埋め込み
    AREA("area", Kind.HIDDEN), AUDIO("audio", Kind.MEDIA), IMG("img", Kind.IMAGE), MAP("map"),
    TRACK("track", Kind.HIDDEN), VIDEO("video", Kind.MEDIA), EMBED("embed", Kind.MEDIA),
    IFRAME("iframe", Kind.MEDIA), OBJECT("object", Kind.MEDIA), PICTURE("picture"),
    SOURCE("source", Kind.HIDDEN), SVG("svg", Kind.MEDIA), MATH("math", Kind.MATH),

    // スクリプト
    CANVAS("canvas", Kind.MEDIA), NOSCRIPT("noscript", Kind.HIDDEN), SCRIPT("script", Kind.HIDDEN),

    // 編集
    DEL("del", Kind.BOX, true, "line-through"), INS("ins", Kind.BOX, true, "underline"),

    // テーブル
    CAPTION("caption", "text-center"), COL("col", Kind.HIDDEN), COLGROUP("colgroup", Kind.HIDDEN),
    TABLE("table"), TBODY("tbody"), TD("td"), TFOOT("tfoot"), TH("th", "font-bold text-center"),
    THEAD("thead"), TR("tr"),

    // フォーム
    BUTTON("button", "w-24 h-6 bg-[#efefef] border border-[#767676] rounded-sm text-center"),
    DATALIST("datalist", Kind.HIDDEN), FIELDSET("fieldset", "p-2 border border-[#c0c0c0]"), FORM("form"),
    INPUT("input", Kind.INPUT), LABEL("label", Kind.BOX, true, ""), LEGEND("legend"),
    METER("meter", Kind.METER, "w-20 h-4"), OPTGROUP("optgroup"), OPTION("option"),
    OUTPUT("output", Kind.BOX, true, ""), PROGRESS("progress", Kind.PROGRESS, "w-40 h-4"),
    SELECT("select", Kind.SELECT, "w-40 h-6 bg-[#ffffff] border border-[#767676] rounded-sm"),
    SELECTEDCONTENT("selectedcontent", Kind.BOX, true, ""),
    TEXTAREA("textarea", Kind.TEXTAREA, "w-48 h-12 bg-[#ffffff] border border-[#767676] font-mono"),

    // インタラクティブ・Web Components
    DETAILS("details"), DIALOG("dialog", "p-4 bg-[#ffffff] border-2 border-[#000000]"),
    SUMMARY("summary", Kind.SUMMARY), SLOT("slot"), TEMPLATE("template", Kind.HIDDEN),

    // JSX独自
    TEXT("Text"), FRAGMENT("Fragment");

    /** 描画方法の分類 */
    public enum Kind {
        BOX, HIDDEN, LINE_BREAK, RULE, LIST_ITEM, IMAGE, MEDIA, MATH,
        INPUT, SELECT, TEXTAREA, PROGRESS, METER, SUMMARY
    }

    private static final Map<String, HtmlTag> BY_NAME = new HashMap<>();

    static {
        for (HtmlTag tag : values()) {
            BY_NAME.put(tag.tagName, tag);
        }
    }

    public final String tagName;
    public final Kind kind;
    public final boolean inline;
    public final String defaults;

    HtmlTag(String tagName) {
        this(tagName, Kind.BOX, false, "");
    }

    HtmlTag(String tagName, String defaults) {
        this(tagName, Kind.BOX, false, defaults);
    }

    HtmlTag(String tagName, Kind kind) {
        this(tagName, kind, false, "");
    }

    HtmlTag(String tagName, Kind kind, String defaults) {
        this(tagName, kind, false, defaults);
    }

    HtmlTag(String tagName, Kind kind, boolean inline, String defaults) {
        this.tagName = tagName;
        this.kind = kind;
        this.inline = inline;
        this.defaults = defaults;
    }

    /** 未知のタグ名なら null */
    public static HtmlTag of(String tagName) {
        return BY_NAME.get(tagName);
    }
}
