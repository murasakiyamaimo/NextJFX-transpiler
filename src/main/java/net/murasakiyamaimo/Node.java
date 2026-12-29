package net.murasakiyamaimo;

import java.util.List;
import java.util.function.Supplier;

/**
 * レイアウトライブラリのノード(N)を包むエントリー。
 * Yoga と Grid の API の違いは、このクラスのサブクラスだけが知っている。
 */
public abstract class Node<N> {
    public enum MeasureMode {UNDEFINED, EXACTLY, AT_MOST}

    public enum Side {LEFT, TOP, RIGHT, BOTTOM}

    public record Size(float width, float height) {}

    @FunctionalInterface
    public interface Measure {
        Size measure(float width, MeasureMode widthMode, float height, MeasureMode heightMode);
    }

    final N node;

    Node(N node) {
        this.node = node;
    }

    /** 子を追加する。child は同じライブラリのノード */
    abstract void addChild(Node<?> child);

    /**
     * @param measure    制約に応じた大きさを返す
     * @param measureMin 最小の大きさ(min-content)を返す。Grid の列幅決定に使う
     */
    abstract void setMeasure(Measure measure, Supplier<Size> measureMin);

    abstract void markDirtyIfMeasured();

    /** このノードを根としてレイアウトする。NaN は指定なし */
    abstract void calculateLayout(float width, float height);

    /**
     * このノードを根とした部分木の最小サイズ(min-content)
     *
     * @param children 子の最小サイズ(padding などを含まない、追加順)
     */
    abstract Size minContent(List<Size> children);

    /** 親からの相対座標 */
    abstract float layoutX();

    abstract float layoutY();

    abstract float width();

    abstract float height();

    /** padding と border の合計 */
    abstract float inset(Side side);
}
