package net.murasakiyamaimo.transpiler.Element;

import net.murasakiyamaimo.transpiler.HtmlTag;

import java.util.HashMap;
import java.util.Map;

public abstract class Block {
    public Style tailwind;
    /** テキストノードの場合は null */
    public HtmlTag tag;
    public final Map<String, String> attributes = new HashMap<>();
    /** テキストノードの内容。要素の場合は null */
    public String text;
    /** li の行頭記号("•" や "1." など) */
    public String marker;
    public int clickId;

    public Block(Style tailwind) {
        this.tailwind = tailwind;
    }

    public boolean has(String name) {
        return attributes.containsKey(name) && !"false".equals(attributes.get(name));
    }

    public String attr(String name, String fallback) {
        return attributes.getOrDefault(name, fallback);
    }
}
