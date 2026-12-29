package net.murasakiyamaimo;

/** 1ノード分のスタイル設定。enum の順番は Rust 側の番号と一致させる */
public final class Style {
    public enum Display {FLEX, GRID, BLOCK, NONE}
    public enum FlexDirection {ROW, COLUMN, ROW_REVERSE, COLUMN_REVERSE}
    public enum Wrap {NO_WRAP, WRAP, WRAP_REVERSE}
    public enum Align {FLEX_START, CENTER, FLEX_END, STRETCH, BASELINE}
    public enum Justify {FLEX_START, CENTER, FLEX_END, SPACE_BETWEEN, SPACE_AROUND, SPACE_EVENLY}
    public enum Position {RELATIVE, ABSOLUTE}
    public enum Edge {LEFT, TOP, RIGHT, BOTTOM, ALL}
    public enum Gutter {COLUMN, ROW, ALL}

    /** Grid の列・行の定義 */
    public record Track(int kind, float value) {
        public static Track px(float v) { return new Track(0, v); }
        public static Track percent(float v) { return new Track(1, v); }
        public static Track fr(float v) { return new Track(2, v); }
        public static Track auto() { return new Track(3, 0); }
        public static Track minContent() { return new Track(4, 0); }
        public static Track maxContent() { return new Track(5, 0); }
        /** minmax(0, v fr)。Tailwind の grid-cols-N はこれ */
        public static Track evenFr(float v) { return new Track(6, v); }
    }

    private static final int PX = 0, PERCENT = 1;

    private final NativeTree tree;
    final long node;

    Style(NativeTree tree, long node) {
        this.tree = tree;
        this.node = node;
    }

    private void length(int prop, int edge, int unit, float v) {
        tree.setLength(node, prop, edge, unit, v);
    }

    private void set(int prop, Enum<?> v) {
        tree.setEnum(node, prop, v.ordinal());
    }

    public void setDisplay(Display v) { set(0, v); }
    public void setFlexDirection(FlexDirection v) { set(1, v); }
    public void setWrap(Wrap v) { set(2, v); }
    public void setAlignItems(Align v) { set(3, v); }
    public void setAlignSelf(Align v) { set(4, v); }
    public void setJustifyContent(Justify v) { set(5, v); }
    public void setPositionType(Position v) { set(6, v); }

    public void setFlexGrow(float v) { tree.setFloat(node, 0, v); }
    public void setFlexShrink(float v) { tree.setFloat(node, 1, v); }

    public void setWidth(float v) { length(0, 0, PX, v); }
    public void setWidthPercent(float v) { length(0, 0, PERCENT, v); }
    public void setHeight(float v) { length(1, 0, PX, v); }
    public void setHeightPercent(float v) { length(1, 0, PERCENT, v); }
    public void setMinWidth(float v) { length(2, 0, PX, v); }
    public void setMinHeight(float v) { length(3, 0, PX, v); }
    public void setMaxWidth(float v) { length(4, 0, PX, v); }
    public void setMaxHeight(float v) { length(5, 0, PX, v); }
    public void setFlexBasis(float v) { length(6, 0, PX, v); }
    public void setMargin(Edge e, float v) { length(7, e.ordinal(), PX, v); }
    public void setMarginAuto(Edge e) { length(7, e.ordinal(), 2, 0); }
    public void setPadding(Edge e, float v) { length(8, e.ordinal(), PX, v); }
    public void setBorder(Edge e, float v) { length(9, e.ordinal(), PX, v); }
    public void setPosition(Edge e, float v) { length(10, e.ordinal(), PX, v); }
    public void setGap(Gutter g, float v) { length(11, g.ordinal(), PX, v); }

    public void setGridTemplateColumns(Track... tracks) { tracks(0, tracks); }
    public void setGridTemplateRows(Track... tracks) { tracks(1, tracks); }
    /** start は1始まり(0 は自動) */
    public void setGridColumn(int start, int span) { tree.setPlacement(node, 0, start, span); }
    public void setGridRow(int start, int span) { tree.setPlacement(node, 1, start, span); }

    private void tracks(int axis, Track[] tracks) {
        int[] kinds = new int[tracks.length];
        float[] values = new float[tracks.length];
        for (int i = 0; i < tracks.length; i++) {
            kinds[i] = tracks[i].kind();
            values[i] = tracks[i].value();
        }
        tree.setTracks(node, axis, kinds, values);
    }
}
