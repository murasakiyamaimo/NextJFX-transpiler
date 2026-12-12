package net.murasakiyamaimo;

import org.appliedenergistics.yoga.YogaEdge;
import org.appliedenergistics.yoga.YogaMeasureMode;
import org.appliedenergistics.yoga.YogaNode;
import org.appliedenergistics.yoga.YogaSize;
import org.lwjgl.nanovg.NVGColor;

import java.util.ArrayList;
import java.util.List;

/**
 * 生成コードが組み立てたYogaノードツリーを保持し、レイアウトを計算するエンジン。
 * <pre>
 * if (engine.needsBuild(this)) buildLayout(engine); // 最初の1回だけツリーを作る
 * engine.calculate(fbWidth, fbHeight);              // 画面サイズが変わったときだけ再計算
 * NvgHtml.box(vg, tempColor, engine.x(1), engine.y(1), engine.width(1), engine.height(1), ...);
 * </pre>
 * ノードIDは追加順の連番で、0がルート。座標はすべて画面左上を原点とする絶対座標。
 */
public class YogaLayoutEngine {
    /** 画面サイズに依存するスタイル(w-screen など)を再適用する */
    @FunctionalInterface
    public interface ScreenBinding {
        void apply(float screenWidth, float screenHeight);
    }

    private static final class Entry {
        final YogaNode node = new YogaNode();
        final int parent;
        float x;
        float y;
        // テキストノードの場合のみ
        RichText.Run[] runs;
        int align;
        boolean keepEdgeSpaces;
        RichText.Result drawCache; // 毎フレーム折り返し直さないためのキャッシュ

        Entry(int parent) {
            this.parent = parent;
        }
    }

    private final long vg;
    private final List<Entry> entries = new ArrayList<>();
    private final List<ScreenBinding> bindings = new ArrayList<>();
    private Object owner;
    private boolean layoutDirty = true;
    private float screenWidth = Float.NaN;
    private float screenHeight = Float.NaN;

    public YogaLayoutEngine(long vg) {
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

    /** ノードを追加する。ルートの parent は -1 */
    public YogaNode add(int id, int parent) {
        return addEntry(id, parent).node;
    }

    /** 文字を折り返して表示するノードを追加する。align は NvgHtml.LEFT / CENTER / RIGHT */
    public YogaNode text(int id, int parent, int align, boolean keepEdgeSpaces, RichText.Run... runs) {
        Entry entry = addEntry(id, parent);
        entry.runs = runs;
        entry.align = align;
        entry.keepEdgeSpaces = keepEdgeSpaces;
        entry.node.setMeasureFunction((node, width, widthMode, height, heightMode) -> {
            float maxWidth = widthMode == YogaMeasureMode.UNDEFINED ? Float.POSITIVE_INFINITY : width;
            RichText.Result result = RichText.layout(RichText.measurer(vg), runs, maxWidth, keepEdgeSpaces);
            return new YogaSize(
                    constrain((float) Math.ceil(result.width()), width, widthMode),
                    constrain((float) Math.ceil(result.height()), height, heightMode));
        });
        return entry.node;
    }

    /** 画像ノードを追加する。サイズ指定がない辺は画像の実寸(縦横比を維持)になる */
    public YogaNode image(int id, int parent, String src, String alt, float fontSize) {
        Entry entry = addEntry(id, parent);
        entry.node.setMeasureFunction((node, width, widthMode, height, heightMode) -> {
            float[] size = NvgHtml.imageSize(vg, src);
            if (size == null) { // 読み込めない場合は alt の大きさ
                RichText.Run run = new RichText.Run(alt, fontSize, "sans", 0, -1, false, false, false, 0);
                RichText.Result result = RichText.layout(RichText.measurer(vg), new RichText.Run[]{run},
                        Float.POSITIVE_INFINITY, false);
                // 文字は引き伸ばしても高さを変えない
                return new YogaSize(
                        constrain((float) Math.ceil(result.width()), width, widthMode),
                        constrain((float) Math.ceil(result.height()), height, heightMode));
            }
            float w = size[0];
            float h = size[1];
            if (widthMode == YogaMeasureMode.EXACTLY && heightMode != YogaMeasureMode.EXACTLY) {
                h = w > 0 ? h * width / w : h;
                w = width;
            } else if (heightMode == YogaMeasureMode.EXACTLY && widthMode != YogaMeasureMode.EXACTLY) {
                w = h > 0 ? w * height / h : w;
                h = height;
            } else if (widthMode == YogaMeasureMode.AT_MOST && w > width) {
                h = h * width / w;
                w = width;
            }
            return new YogaSize(constrain(w, width, widthMode), constrain(h, height, heightMode));
        });
        return entry.node;
    }

    public void onResize(ScreenBinding binding) {
        bindings.add(binding);
        layoutDirty = true;
    }

    private Entry addEntry(int id, int parent) {
        if (id != entries.size() || parent >= id || (parent < 0) != (id == 0)) {
            throw new IllegalArgumentException("Invalid node id=" + id + " parent=" + parent);
        }
        Entry entry = new Entry(parent);
        if (parent >= 0) {
            YogaNode parentNode = entries.get(parent).node;
            parentNode.addChildAt(entry.node, parentNode.getChildCount());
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
            if (entry.node.isMeasureDefined()) {
                entry.node.markDirtyAndPropagate();
            }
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
        entries.get(0).node.calculateLayout(width, height);

        // Yogaの座標は親からの相対値なので、絶対座標に直す(親は必ず子より先に並ぶ)
        for (Entry entry : entries) {
            Entry parent = entry.parent < 0 ? null : entries.get(entry.parent);
            entry.x = (parent == null ? 0 : parent.x) + entry.node.getLayoutX();
            entry.y = (parent == null ? 0 : parent.y) + entry.node.getLayoutY();
            entry.drawCache = null;
        }
        layoutDirty = false;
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
        return entries.get(id).node.getLayoutWidth();
    }

    public float height(int id) {
        return entries.get(id).node.getLayoutHeight();
    }

    /** border と padding を除いた内側の左端 */
    public float contentX(int id) {
        return x(id) + inset(id, YogaEdge.LEFT);
    }

    public float contentY(int id) {
        return y(id) + inset(id, YogaEdge.TOP);
    }

    public float contentWidth(int id) {
        return Math.max(0, width(id) - inset(id, YogaEdge.LEFT) - inset(id, YogaEdge.RIGHT));
    }

    public float contentHeight(int id) {
        return Math.max(0, height(id) - inset(id, YogaEdge.TOP) - inset(id, YogaEdge.BOTTOM));
    }

    public void drawText(long vg, NVGColor color, int id) {
        Entry entry = entries.get(id);
        if (entry.drawCache == null) {
            entry.drawCache = RichText.layout(RichText.measurer(vg), entry.runs, width(id), entry.keepEdgeSpaces);
        }
        RichText.draw(vg, color, entry.drawCache, x(id), y(id), width(id), entry.align);
    }

    public void dispose() {
        entries.clear();
        bindings.clear();
        owner = null;
        layoutDirty = true;
        screenWidth = Float.NaN;
        screenHeight = Float.NaN;
    }

    private float inset(int id, YogaEdge edge) {
        YogaNode node = entries.get(id).node;
        return node.getLayoutPadding(edge) + node.getLayoutBorder(edge);
    }

    private static float constrain(float measured, float limit, YogaMeasureMode mode) {
        if (mode == YogaMeasureMode.EXACTLY) return limit;
        if (mode == YogaMeasureMode.AT_MOST) return Math.min(measured, limit);
        return measured;
    }
}
