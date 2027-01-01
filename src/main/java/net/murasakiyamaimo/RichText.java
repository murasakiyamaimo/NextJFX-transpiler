package net.murasakiyamaimo;

import org.lwjgl.nanovg.NVGColor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.lwjgl.nanovg.NanoVG.*;

/**
 * 書式の異なる文字列(strong や a など)を1つの段落として折り返し、描画する。
 * 空白はHTMLと同じくまとめ、日本語は文字の間で折り返す(簡易禁則あり)。
 */
public final class RichText {
    public static final int NORMAL = 0;
    public static final int SUPER = 1;
    public static final int SUB = 2;
    public static final int RUBY = 3;

    private static final float LINE_HEIGHT = 1.2f;
    /** 行頭に置かない文字 */
    private static final String NO_LINE_START = "、。，．・：；？！）」』】〕》〉｝］ー々ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮ…”’";
    /** 行末に置かない文字 */
    private static final String NO_LINE_END = "（「『【〔《〈｛［“‘";

    /** 同じ書式が続く文字列。color は 0xRRGGBB、highlight は -1 で「なし」 */
    public static class Run {
        String text;
        Supplier<String> textSupplier;
        float size; String font; int color; int highlight; boolean underline;
        boolean lineThrough; boolean preformatted; int shift;

        Run(String text, float size, String font, int color, int highlight, boolean underline,
            boolean lineThrough, boolean preformatted, int shift) {
            this.text = text;
            this.size = size;
            this.font = font;
            this.color = color;
            this.highlight = highlight;
            this.underline = underline;
            this.lineThrough = lineThrough;
            this.preformatted = preformatted;
            this.shift = shift;
        }

        Run(Supplier<String> textSupplier, float size, String font, int color, int highlight, boolean underline,
            boolean lineThrough, boolean preformatted, int shift) {
            this((String) null, size, font, color, highlight, underline, lineThrough, preformatted, shift);
            this.textSupplier = textSupplier;
        }

        String text() {
            return textSupplier != null ? textSupplier.get() : text;
        }
    }

    /** x は行の左端から、baseline はノードの上端からの距離 */
    public record Piece(Run run, String text, float x, float baseline, float width, float lineWidth) {
    }

    public record Result(List<Piece> pieces, float width, float height) {
    }

    @FunctionalInterface
    public interface Measurer {
        float width(Run run, String text);
    }

    private RichText() {
    }

    public static Measurer measurer(long vg) {
        return (run, text) -> {
            nvgSave(vg);
            nvgFontSize(vg, run.size);
            nvgFontFace(vg, NvgHtml.font(vg, run.font));
            nvgTextAlign(vg, NVG_ALIGN_LEFT | NVG_ALIGN_BASELINE);
            float width = nvgTextBounds(vg, 0, 0, text, (float[]) null);
            nvgRestore(vg);
            return width;
        };
    }

    // ------------------------------------------------------------------
    // 折り返し
    // ------------------------------------------------------------------

    private enum Type {WORD, SPACE, NEWLINE}

    private record Token(Type type, Run run, String text, boolean breakBefore) {
    }

    private record Placed(Token token, float x, float width) {
    }

    public static Result layout(Measurer measurer, Run[] runs, float maxWidth, boolean keepEdgeSpaces) {
        List<Token> tokens = tokenize(runs);
        Lines lines = new Lines(measurer);
        Token space = null;
        int i = 0;
        while (i < tokens.size()) {
            Token token = tokens.get(i);
            if (token.type == Type.NEWLINE) {
                if (keepEdgeSpaces && space != null) lines.add(space);
                lines.finish(token.run);
                space = null;
                i++;
                continue;
            }
            if (token.type == Type.SPACE) {
                if (space == null) space = token;
                i++;
                continue;
            }
            // 途中で折り返せない単語のまとまりを取り出す
            int end = i + 1;
            while (end < tokens.size() && tokens.get(end).type == Type.WORD && !tokens.get(end).breakBefore) {
                end++;
            }
            float chunk = 0;
            for (int j = i; j < end; j++) {
                Token t = tokens.get(j);
                if (t.run.shift != RUBY) chunk += measurer.width(t.run, t.text);
            }
            // 行頭の空白は捨てる
            boolean useSpace = space != null && (!lines.isEmpty() || keepEdgeSpaces);
            float spaceWidth = useSpace ? measurer.width(space.run, " ") : 0;
            if (!lines.isEmpty() && !token.run.preformatted
                    && lines.x + spaceWidth + chunk > maxWidth + 0.5f) {
                lines.finish(token.run);
                useSpace = false;
            }
            if (useSpace) lines.add(space);
            for (; i < end; i++) {
                lines.add(tokens.get(i));
            }
            space = null;
        }
        if (keepEdgeSpaces && space != null) lines.add(space);
        if (!lines.isEmpty()) lines.finish(null);
        return new Result(lines.pieces, lines.width, lines.y);
    }

    private static final class Lines {
        final Measurer measurer;
        final List<Piece> pieces = new ArrayList<>();
        final List<Placed> current = new ArrayList<>();
        float x;
        float y;
        float width;

        Lines(Measurer measurer) {
            this.measurer = measurer;
        }

        boolean isEmpty() {
            return current.isEmpty();
        }

        void add(Token token) {
            String text = token.type == Type.SPACE ? " " : token.text;
            float w = measurer.width(token.run, text);
            Token t = new Token(token.type, token.run, text, token.breakBefore);
            if (token.run.shift == RUBY) {
                // 直前の文字列の中央上に置く(横幅は消費しない)
                float end = x;
                float start = x;
                Run base = null;
                for (int i = current.size() - 1; i >= 0; i--) {
                    Placed p = current.get(i);
                    if (p.token.run.shift == RUBY) continue;
                    if (base == null) base = p.token.run;
                    if (p.token.run != base) break;
                    start = p.x;
                }
                current.add(new Placed(t, (start + end - w) / 2, w));
            } else {
                current.add(new Placed(t, x, w));
                x += w;
            }
        }

        /** 現在の行を確定する。empty は空行の高さを決める書式 */
        void finish(Run empty) {
            float size = 0;
            float ruby = 0;
            for (Placed p : current) {
                if (p.token.run.shift == RUBY) ruby = Math.max(ruby, p.token.run.size);
                else size = Math.max(size, p.token.run.size);
            }
            if (size == 0) size = empty != null ? empty.size : ruby;
            float height = size * LINE_HEIGHT + ruby;
            float baseline = y + ruby + size * (LINE_HEIGHT - 1) / 2 + size * 0.8f;

            Placed first = null;
            StringBuilder text = new StringBuilder();
            float pieceWidth = 0;
            for (Placed p : current) {
                if (first != null && p.token.run != first.token.run) {
                    pieces.add(piece(first, text.toString(), pieceWidth, baseline, size));
                    first = null;
                }
                if (first == null) {
                    first = p;
                    text.setLength(0);
                    pieceWidth = 0;
                }
                text.append(p.token.text);
                pieceWidth += p.width;
            }
            if (first != null) pieces.add(piece(first, text.toString(), pieceWidth, baseline, size));

            width = Math.max(width, x);
            y += height;
            x = 0;
            current.clear();
        }

        private Piece piece(Placed first, String text, float pieceWidth, float baseline, float lineSize) {
            Run run = first.token.run;
            float shifted = switch (run.shift) {
                case SUPER -> baseline - lineSize * 0.35f;
                case SUB -> baseline + lineSize * 0.2f;
                case RUBY -> baseline - lineSize * 0.9f;
                default -> baseline;
            };
            return new Piece(run, text, first.x, shifted, pieceWidth, x);
        }
    }

    private static List<Token> tokenize(Run[] runs) {
        List<Token> tokens = new ArrayList<>();
        boolean canBreak = false; // 次の単語の前で折り返せるか
        boolean glue = false; // 直前が行末に置けない文字
        for (Run run : runs) {
            if (run.preformatted) {
                String[] lines = run.text().replace("\t", "    ").split("\n", -1);
                for (int i = 0; i < lines.length; i++) {
                    if (i > 0) tokens.add(new Token(Type.NEWLINE, run, "", false));
                    if (!lines[i].isEmpty()) tokens.add(new Token(Type.WORD, run, lines[i], false));
                }
                canBreak = false;
                continue;
            }
            StringBuilder word = new StringBuilder();
            boolean wordBreak = canBreak;
            for (int i = 0; i < run.text().length(); ) {
                int c = run.text().codePointAt(i);
                i += Character.charCount(c);
                boolean separator = c == '\n' || c == ' ' || c == '\t' || c == '\r' || c == 0x200B;
                boolean wide = isWide(c);
                if (separator) {
                    if (!word.isEmpty()) {
                        tokens.add(new Token(Type.WORD, run, word.toString(), wordBreak));
                        word.setLength(0);
                    }
                    if (c == '\n') tokens.add(new Token(Type.NEWLINE, run, "", false));
                    else if (c != 0x200B) tokens.add(new Token(Type.SPACE, run, " ", false));
                    canBreak = true;
                    wordBreak = true;
                    glue = false;
                    continue;
                }
                boolean noStart = NO_LINE_START.indexOf(c) >= 0;
                // 日本語は前後どちらでも折り返せる
                boolean breakHere = (wide || canBreak) && !noStart && !glue;
                glue = NO_LINE_END.indexOf(c) >= 0;
                if (wide && !word.isEmpty() && breakHere) {
                    tokens.add(new Token(Type.WORD, run, word.toString(), wordBreak));
                    word.setLength(0);
                }
                if (word.isEmpty()) wordBreak = breakHere;
                word.appendCodePoint(c);
                if (wide) {
                    tokens.add(new Token(Type.WORD, run, word.toString(), wordBreak));
                    word.setLength(0);
                    canBreak = !glue;
                    wordBreak = canBreak;
                } else {
                    canBreak = false;
                }
            }
            if (!word.isEmpty()) tokens.add(new Token(Type.WORD, run, word.toString(), wordBreak));
        }
        return tokens;
    }

    private static boolean isWide(int c) {
        return (c >= 0x2E80 && c <= 0x9FFF) || (c >= 0xAC00 && c <= 0xD7AF) || (c >= 0xF900 && c <= 0xFAFF)
                || (c >= 0xFF00 && c <= 0xFF60) || (c >= 0x20000 && c <= 0x3FFFF);
    }

    // ------------------------------------------------------------------
    // 描画
    // ------------------------------------------------------------------

    public static void draw(long vg, NVGColor c, Result result, float x, float y, float width, int align) {
        for (Piece piece : result.pieces()) {
            Run run = piece.run();
            float offset = align == NvgHtml.CENTER ? (width - piece.lineWidth()) / 2
                    : align == NvgHtml.RIGHT ? width - piece.lineWidth() : 0;
            float px = x + offset + piece.x();
            float baseline = y + piece.baseline();
            if (run.highlight >= 0) {
                NvgHtml.rect(vg, c, px, baseline - run.size * 0.85f, piece.width(), run.size * 1.1f,
                        run.highlight);
            }
            nvgFontSize(vg, run.size);
            nvgFontFace(vg, NvgHtml.font(vg, run.font));
            nvgTextAlign(vg, NVG_ALIGN_LEFT | NVG_ALIGN_BASELINE);
            NvgHtml.setColor(vg, c, run.color);
            nvgText(vg, px, baseline, piece.text());
            float thickness = Math.max(1, run.size / 16);
            if (run.underline) {
                NvgHtml.rect(vg, c, px, baseline + run.size * 0.1f, piece.width(), thickness, run.color);
            }
            if (run.lineThrough) {
                NvgHtml.rect(vg, c, px, baseline - run.size * 0.28f, piece.width(), thickness, run.color);
            }
        }
    }
}
