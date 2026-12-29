package net.murasakiyamaimo.transpiler.JsxToJava;

import net.murasakiyamaimo.transpiler.Element.Block;
import net.murasakiyamaimo.transpiler.Element.Style;
import net.murasakiyamaimo.transpiler.JXML;

import java.util.List;

public class LayoutClassifier {
    /** 画面に何も出ない(空白だけの)文字列か */
    public static boolean isBlank(List<RichRun> runs) {
        return runs.stream().allMatch(r -> r.preformatted() ? r.text().isEmpty()
                : r.text().chars().allMatch(c -> c == ' ' || c == '\t' || c == 0x200B));
    }

    /** 段落の一部として文字だけで表せるか */
    public static boolean isTextual(JXML jxml) {
        Block block = jxml.block;
        if (block.text != null) return true;
        Style style = block.tailwind;
        boolean inline = "inline".equals(style.getDisplay()) || style.getDisplay() == null && block.tag.inline;
        return inline && block.tag.kind == HtmlTag.Kind.BOX && !isBoxStyled(style)
                && !"ABSOLUTE".equals(style.getPositionType())
                && jxml.children.stream().filter(c -> !isInvisible(c.block)).allMatch(LayoutClassifier::isTextual);
    }

    /** 文章の中に横並びで置かれる箱(ボタン、画像、余白付きの span など) */
    public static boolean isAtomicInline(JXML jxml) {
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

    public static boolean isReplaced(Block block) {
        return switch (block.tag.kind) {
            case INPUT, SELECT, TEXTAREA, PROGRESS, METER, IMAGE, MEDIA -> true;
            default -> false;
        };
    }

    public static boolean isButtonInput(Block block) {
        return block.tag == HtmlTag.INPUT
                && inputType(block.attr("type", "")).matches("button|submit|reset|file");
    }

    public static boolean isInvisible(Block block) {
        if (block.text != null) return false;
        if (block.tag.kind == HtmlTag.Kind.HIDDEN || block.tag.kind == HtmlTag.Kind.LINE_BREAK) return true;
        if (block.tailwind.isHidden() || block.has("hidden") || block.has("popover")) return true;
        if (block.tag == HtmlTag.DIALOG && !block.has("open")) return true;
        return block.tag == HtmlTag.AUDIO && !block.has("controls");
    }

    /** サイズ・余白・枠線など、文字の装飾だけでは表せない指定があるか */
    public static boolean isBoxStyled(Style style) {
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

    public static String inputType(String type) {
        return type.isEmpty() ? "text" : type.toLowerCase(java.util.Locale.ROOT);
    }
}
