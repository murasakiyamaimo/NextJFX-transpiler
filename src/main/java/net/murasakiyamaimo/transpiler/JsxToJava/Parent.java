package net.murasakiyamaimo.transpiler.JsxToJava;

/** 親がどのように子を並べるか。LINE はインライン要素を横に並べる無名の行 */
public enum Parent {
    ROOT, BLOCK, FLEX_ROW, FLEX_COLUMN, TABLE_ROW, LINE, GRID
}