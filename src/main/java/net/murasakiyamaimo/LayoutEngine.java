package net.murasakiyamaimo;

import com.sun.jna.Pointer;
import org.lwjgl.nanovg.NVGColor;

import java.util.ArrayList;
import java.util.List;

/**
 * Taffy(Flex / Grid)のレイアウトエンジン。ノードIDは追加順の連番で、0がルート。
 * 座標はすべて画面左上を原点とする絶対座標。
 * Flex と Grid は同じツリーで自由に入れ子にできる(Grid は setDisplay(Style.Display.GRID))。
 */
public class LayoutEngine implements AutoCloseable {
    /** 画面サイズに依存するスタイル(w-screen など)を再適用する */
    @FunctionalInterface
    public interface ScreenBinding {
        void apply(float screenWidth, float screenHeight);
    }

    private record Size(float width, float height) {}

    @FunctionalInterface
    private interface LeafMeasure {
        Size measure(float knownW, float knownH, float availW, float availH);
    }

    private static final class Entry {
        final int parent;
        final Style style;
        LeafMeasure measure;
        final float[] layout = new float[8]; // tf_layout の出力
        float x;
        float y;
        // テキストノードの場合のみ
        RichText.Run[] runs;
        int align;
        boolean keepEdgeSpaces;
        RichText.Result drawCache; // 毎フレーム折り返し直さないためのキャッシュ

        Entry(int parent, Style style) {
            this.parent = parent;
            this.style = style;
        }
    }

    // MIN_CONTENT は TaffyNative 側で -1、MAX_CONTENT は -2
    private static final float MIN_CONTENT = -1;

    private final long vg;
    private final List<Entry> entries = new ArrayList<>();
    private final List<ScreenBinding> bindings = new ArrayList<>();
    private NativeTree tree;
    private Object owner;
    private boolean layoutDirty = true;
    private float screenWidth = Float.NaN;
    private float screenHeight = Float.NaN;

    public LayoutEngine(long vg) {
        this.vg = vg;
    }

    // ------------------------------------------------------------------
    // ツリーの構築
    // ------------------------------------------------------------------

    /** owner のレイアウトがまだ構築されていなければ true */
    public boolean needsBuild(Object owner) {
        return this.owner != owner;
    }

    /** 既存のツリーを破棄して構築を始める */
    public void beginBuild(Object owner) {
        dispose();
        this.owner = owner;
    }

    public void clearTextCache() {
        for (Entry entry : entries) {
            entry.drawCache = null;
        }
    }

    /** ノードを追加する。ルートの parent は -1 */
    public Style add(int id, int parent) {
        return addEntry(id, parent).style;
    }

    /** 文字を折り返して表示するノードを追加する。align は NvgHtml.LEFT / CENTER / RIGHT */
    public Style text(int id, int parent, int align, boolean keepEdgeSpaces, RichText.Run... runs) {
        Entry entry = addEntry(id, parent);
        entry.runs = runs;
        entry.align = align;
        entry.keepEdgeSpaces = keepEdgeSpaces;
        entry.measure = (knownW, knownH, availW, availH) -> {
            // min-content は幅0で測る(折り返せる所ですべて折り返し、一番長い単語の幅になる)
            float maxWidth = !Float.isNaN(knownW) ? knownW
                    : availW >= 0 ? availW
                    : availW == MIN_CONTENT ? 0 : Float.POSITIVE_INFINITY;
            RichText.Result result = RichText.layout(RichText.measurer(vg), runs, maxWidth, keepEdgeSpaces);
            return new Size((float) Math.ceil(result.width()), (float) Math.ceil(result.height()));
        };
        return entry.style;
    }

    public void setText(int id, String text) {
        Entry entry = entries.get(id);
        if (entry.runs != null && entry.runs.length > 0) {
            entry.runs[0].text = text;
            entry.drawCache = null;
            tree.markDirty(entry.style.node);
            layoutDirty = true;
        }
    }

    /** 画像ノードを追加する。サイズ指定がない辺は画像の実寸(縦横比を維持)になる */
    public Style image(int id, int parent, String src, String alt, float fontSize) {
        Entry entry = addEntry(id, parent);
        entry.measure = (knownW, knownH, availW, availH) -> {
            float[] size = NvgHtml.imageSize(vg, src);
            if (size == null) { // 読み込めない場合は alt の大きさ
                RichText.Run run = new RichText.Run(alt, fontSize, "sans", 0, -1, false, false, false, 0);
                RichText.Result result = RichText.layout(RichText.measurer(vg), new RichText.Run[]{run},
                        Float.POSITIVE_INFINITY, false);
                // 文字は引き伸ばしても高さを変えない
                return new Size((float) Math.ceil(result.width()), (float) Math.ceil(result.height()));
            }
            float w = size[0];
            float h = size[1];
            // 片方だけ決まっていれば縦横比を保つ
            if (!Float.isNaN(knownW) && Float.isNaN(knownH)) {
                return new Size(knownW, w > 0 ? h * knownW / w : h);
            }
            if (!Float.isNaN(knownH) && Float.isNaN(knownW)) {
                return new Size(h > 0 ? w * knownH / h : w, knownH);
            }
            if (availW >= 0 && w > availW) { // 幅に収まらなければ縮小
                return new Size(availW, h * availW / w);
            }
            return new Size(w, h);
        };
        return entry.style;
    }

    public void onResize(ScreenBinding binding) {
        bindings.add(binding);
        layoutDirty = true;
    }

    private Entry addEntry(int id, int parent) {
        if (id != entries.size() || parent >= id || (parent < 0) != (id == 0)) {
            throw new IllegalArgumentException("Invalid node id=" + id + " parent=" + parent);
        }
        if (tree == null) tree = new NativeTree();
        Entry entry = new Entry(parent, new Style(tree, tree.newNode(id)));
        if (parent >= 0) {
            tree.addChild(entries.get(parent).style.node, entry.style.node);
        } else {
            entry.style.setWidthPercent(100); // ルートは画面幅いっぱい
        }
        entries.add(entry);
        layoutDirty = true;
        return entry;
    }

    // ------------------------------------------------------------------
    // レイアウト計算
    // ------------------------------------------------------------------

    /** フォントや画像を差し替えたときに呼ぶと、次の calculate で測り直す */
    public void markDirty() {
        for (Entry entry : entries) {
            if (entry.measure != null) tree.markDirty(entry.style.node);
        }
        layoutDirty = true;
    }

    public void calculate(float width, float height) {
        if (entries.isEmpty() || (!layoutDirty && width == screenWidth && height == screenHeight)) {
            return;
        }
        screenWidth = width;
        screenHeight = height;
        for (ScreenBinding binding : bindings) {
            binding.apply(width, height);
        }
        tree.compute(entries.get(0).style.node, width, this::measureNode);

        // Taffy の座標は親からの相対値なので、絶対座標に直す(親は必ず子より先に並ぶ)
        for (Entry entry : entries) {
            tree.layout(entry.style.node, entry.layout);
            Entry parent = entry.parent < 0 ? null : entries.get(entry.parent);
            entry.x = (parent == null ? 0 : parent.x) + entry.layout[0];
            entry.y = (parent == null ? 0 : parent.y) + entry.layout[1];
            entry.drawCache = null;
        }
        layoutDirty = false;
    }

    private void measureNode(int id, float knownW, float knownH, float availW, float availH, Pointer out) {
        LeafMeasure measure = entries.get(id).measure;
        if (measure == null) return; // 中身のない div は 0
        Size size = measure.measure(knownW, knownH, availW, availH);
        out.setFloat(0, size.width());
        out.setFloat(4, size.height());
    }

    // ------------------------------------------------------------------
    // 計算結果
    // ------------------------------------------------------------------

    public float x(int id) {
        return entries.get(id).x;
    }

    public float y(int id) {
        return entries.get(id).y;
    }

    public float width(int id) {
        return entries.get(id).layout[2];
    }

    public float height(int id) {
        return entries.get(id).layout[3];
    }

    /** border と padding を除いた内側の左端 */
    public float contentX(int id) {
        return x(id) + entries.get(id).layout[4];
    }

    public float contentY(int id) {
        return y(id) + entries.get(id).layout[5];
    }

    public float contentWidth(int id) {
        return Math.max(0, width(id) - entries.get(id).layout[4] - entries.get(id).layout[6]);
    }

    public float contentHeight(int id) {
        return Math.max(0, height(id) - entries.get(id).layout[5] - entries.get(id).layout[7]);
    }

    public void drawText(long vg, NVGColor color, int id) {
        Entry entry = entries.get(id);
        if (entry.drawCache == null) {
            entry.drawCache = RichText.layout(RichText.measurer(vg), entry.runs, width(id), entry.keepEdgeSpaces);
        }
        RichText.draw(vg, color, entry.drawCache, x(id), y(id), width(id), entry.align);
    }

    @Override
    public void close() {
        dispose();
    }

    public void dispose() {
        if (tree != null) {
            tree.close();
            tree = null;
        }
        entries.clear();
        bindings.clear();
        owner = null;
        layoutDirty = true;
        screenWidth = Float.NaN;
        screenHeight = Float.NaN;
    }
}
