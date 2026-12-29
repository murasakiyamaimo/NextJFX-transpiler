package net.murasakiyamaimo.transpiler.Element;

import net.murasakiyamaimo.transpiler.JsxToJava.BindKey;

import java.util.Map;

import static net.murasakiyamaimo.transpiler.JsxToJava.JavaLiteralFormatter.rgb;

public class Style {
    private String x;
    private String y;
    private String width;
    private String height;
    private String minWidth;
    private String maxWidth;
    private String minHeight;
    private String maxHeight;

    private int[] backgroundColor;
    private int[] borderColor;
    private float borderWidth;
    private boolean hidden;

    // 文字スタイル。null は「親から継承」
    private int[] textColor;
    private int[] highlight;
    private Float fontSize;
    private Float fontScale;
    private Boolean bold;
    private Boolean italic;
    private Boolean underline;
    private Boolean lineThrough;
    private Boolean mono;
    private Boolean preformatted;
    private String textAlign;
    private String verticalAlign;

    private final String[] padding;
    private final String[] margin;
    private float gapX;
    private float gapY;
    /** top, right, bottom, left。null は未指定 */
    private final String[] offsets = new String[4];
    /** block / inline / inline-block。null はタグの既定 */
    private String display;
    private final float[] radius;

    private boolean isFlex;
    private String flex;
    private Float flexGrow;
    private Float flexShrink;
    /** null は未指定。"auto"、"50%"、数値 */
    private String flexBasis;
    private String flexDirection;
    private String flexWrap;

    private String positionType;
    private String justifyContent;
    private String alignItems;
    private String alignSelf;

    private String gridTemplateColumns; // 例: "evenFr(1),evenFr(1),evenFr(1)", "px(200),fr(1)"
    private String gridTemplateRows;    // 例: "auto(),fr(1)"
    private String gridColumn;          // 例: "0,2" (start,span / 0は自動)
    private String gridRow;             // 例: "0,1" (start,span / 0は自動)
    private String gridAutoFlow;        // 例: "row", "column", "row-dense", "column-dense"
    private String gridAutoColumns;     // 例: "auto()", "minContent()", "maxContent()", "fr(1)"
    private String gridAutoRows;

    private Map<BindKey, String> binds;

    //getterとsetter

    public String getX() {return x;}
    public void setX(String x) {this.x = x;}
    public String getY() {return y;}
    public void setY(String y) {this.y = y;}
    public String getWidth() {return width;}

    public void setWidth(String width) {this.width = width;}
    public String getHeight() {return height;}
    public void setHeight(String height) {this.height = height;}
    public String getMinWidth() {return minWidth;}
    public void setMinWidth(String minWidth) {this.minWidth = minWidth;}
    public String getMaxWidth() {return maxWidth;}
    public void setMaxWidth(String maxWidth) {this.maxWidth = maxWidth;}
    public String getMinHeight() {return minHeight;}
    public void setMinHeight(String minHeight) {this.minHeight = minHeight;}
    public String getMaxHeight() {return maxHeight;}
    public void setMaxHeight(String maxHeight) {this.maxHeight = maxHeight;}

    public boolean hasBackgroundColor() {
        return backgroundColor != null || binds.get(BindKey.BG) != null;
    }
    public int getBackgroundColor(int i) {return backgroundColor[i];}
    public String getBackgroundColor() {return rgb(backgroundColor);}
    public void setBackgroundColor(int[] backgroundColor) {this.backgroundColor = backgroundColor;}

    public int[] getBorderColor() {return borderColor;}
    public void setBorderColor(int[] borderColor) {this.borderColor = borderColor;}
    public float getBorderWidth() {return borderWidth;}
    public void setBorderWidth(float borderWidth) {this.borderWidth = borderWidth;}
    public boolean isHidden() {return hidden;}
    public void setHidden(boolean hidden) {this.hidden = hidden;}

    public int[] getTextColor() {return textColor;}
    public void setTextColor(int[] textColor) {this.textColor = textColor;}
    public int[] getHighlight() {return highlight;}
    public void setHighlight(int[] highlight) {this.highlight = highlight;}
    public Float getFontSize() {return fontSize;}
    /** 絶対指定(text-xl など)。相対指定は打ち消す */
    public void setFontSize(float fontSize) {this.fontSize = fontSize; this.fontScale = null;}
    /** 親に対する相対指定(text-[1.5em] など)。絶対指定は打ち消す */
    public void setFontScale(float fontScale) {this.fontScale = fontScale; this.fontSize = null;}
    public boolean isBold() {return Boolean.TRUE.equals(bold);}
    public void setBold(boolean bold) {this.bold = bold;}
    public boolean isItalic() {return Boolean.TRUE.equals(italic);}
    public void setItalic(boolean italic) {this.italic = italic;}
    public boolean isUnderline() {return Boolean.TRUE.equals(underline);}
    public void setUnderline(boolean underline) {this.underline = underline;}
    public boolean isLineThrough() {return Boolean.TRUE.equals(lineThrough);}
    public void setLineThrough(boolean lineThrough) {this.lineThrough = lineThrough;}
    public boolean isMono() {return Boolean.TRUE.equals(mono);}
    public void setMono(boolean mono) {this.mono = mono;}
    public boolean isPreformatted() {return Boolean.TRUE.equals(preformatted);}
    public void setPreformatted(boolean preformatted) {this.preformatted = preformatted;}
    public String getTextAlign() {return textAlign;}
    public void setTextAlign(String textAlign) {this.textAlign = textAlign;}
    public String getVerticalAlign() {return verticalAlign;}
    public void setVerticalAlign(String verticalAlign) {this.verticalAlign = verticalAlign;}

    /** 未指定の文字スタイルを親から引き継ぎ、相対フォントサイズを確定する */
    public void inheritTextFrom(Style parent) {
        if (fontSize == null && parent.fontSize != null) {
            fontSize = parent.fontSize * (fontScale == null ? 1f : fontScale);
        }
        if (textColor == null) textColor = parent.textColor;
        if (highlight == null) highlight = parent.highlight;
        if (bold == null) bold = parent.bold;
        if (italic == null) italic = parent.italic;
        if (underline == null) underline = parent.underline;
        if (lineThrough == null) lineThrough = parent.lineThrough;
        if (mono == null) mono = parent.mono;
        if (preformatted == null) preformatted = parent.preformatted;
        if (textAlign == null) textAlign = parent.textAlign;
        if (verticalAlign == null) verticalAlign = parent.verticalAlign; // sup などの中の文字にも適用する
    }

    public boolean getIsFlex() {return isFlex;}
    public void setIsFlex(boolean isFlex) {this.isFlex = isFlex;}
    public String getFlex() {return flex;}
    public void setFlex(String flex) {this.flex = flex;}
    public Float getFlexGrow() {return flexGrow;}
    public void setFlexGrow(float flexGrow) {this.flexGrow = flexGrow;}
    public Float getFlexShrink() {return flexShrink;}
    public void setFlexShrink(float flexShrink) {this.flexShrink = flexShrink;}
    public String getFlexBasis() {return flexBasis;}
    public void setFlexBasis(String flexBasis) {this.flexBasis = flexBasis;}
    public String getJustifyContent() {return justifyContent;}
    public String getFlexDirection() {return flexDirection;}
    public void setFlexDirection(String flexDirection) {this.flexDirection = flexDirection;}
    public String getFlexWrap() {return flexWrap;}
    public void setFlexWrap(String flexWrap) {this.flexWrap = flexWrap;}

    public void setPositionType(String positionType) {this.positionType = positionType;}
    public String getPositionType() {return positionType;}
    public void setJustifyContent(String justifyContent) {this.justifyContent = justifyContent;}
    public String getAlignItems() {return alignItems;}
    public void setAlignItems(String alignItems) {this.alignItems = alignItems;}
    public String getAlignSelf() {return alignSelf;}
    public void setAlignSelf(String alignSelf) {this.alignSelf = alignSelf;}
    public void setGap(float gap) {this.gapX = gap; this.gapY = gap;}
    public void setGapX(float gapX) {this.gapX = gapX;}
    public void setGapY(float gapY) {this.gapY = gapY;}
    public float getGapX() {return gapX;}
    public float getGapY() {return gapY;}
    public String getDisplay() {return display;}
    public void setDisplay(String display) {this.display = display;}
    /** side は 0:top 1:right 2:bottom 3:left */
    public String getOffset(int side) {return offsets[side];}
    public void setOffset(int side, String value) {this.offsets[side] = value;}

    public String getPadding(char d) {
        if (d == 'T') {return padding[0];}
        else if (d == 'B') {return padding[1];}
        else if (d == 'R') {return padding[2];}
        else if (d == 'L') {return padding[3];}
        else {return "error";}
    }

    public void setPadding(String padding ,char d) {
        if (d == 'T') {this.padding[0] = padding;}
        else if (d == 'B') {this.padding[1] = padding;}
        else if (d == 'R') {this.padding[2] = padding;}
        else if (d == 'L') {this.padding[3] = padding;}
    }

    public String getMargin(char d) {
        return switch (d) {
            case 'T' -> margin[0];
            case 'B' -> margin[1];
            case 'R' -> margin[2];
            case 'L' -> margin[3];
            default -> "error";
        };
    }

    public void setMargin(String margin ,char d) {
        switch (d) {
            case 'T' -> this.margin[0] = margin;
            case 'B' -> this.margin[1] = margin;
            case 'R' -> this.margin[2] = margin;
            case 'L' -> this.margin[3] = margin;
        }
    }

    public void setRadius(float radius , String d) {
        switch (d) {
            case "TL" -> this.radius[0] = radius;
            case "TR" -> this.radius[1] = radius;
            case "BR" -> this.radius[2] = radius;
            case "BL" -> this.radius[3] = radius;
        }
    }

    public float[] getRadius() {
        return radius;
    }

    public Style(String x, String y, String width, String height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.padding = new String[4];
        this.margin = new String[4];
        this.radius = new float[4];
    }

    public String getGridTemplateColumns() {return gridTemplateColumns;}
    public void setGridTemplateColumns(String gridTemplateColumns) {this.gridTemplateColumns = gridTemplateColumns;}
    public String getGridTemplateRows() {return gridTemplateRows;}
    public void setGridTemplateRows(String gridTemplateRows) {this.gridTemplateRows = gridTemplateRows;}
    public String getGridColumn() {return gridColumn;}
    public void setGridColumn(String gridColumn) {this.gridColumn = gridColumn;}
    public String getGridRow() {return gridRow;}
    public void setGridRow(String gridRow) {this.gridRow = gridRow;}
    public String getGridAutoFlow() {return gridAutoFlow;}
    public void setGridAutoFlow(String gridAutoFlow) {this.gridAutoFlow = gridAutoFlow;}
    public String getGridAutoColumns() {return gridAutoColumns;}
    public void setGridAutoColumns(String gridAutoColumns) {this.gridAutoColumns = gridAutoColumns;}
    public String getGridAutoRows() {return gridAutoRows;}
    public void setGridAutoRows(String gridAutoRows) {this.gridAutoRows = gridAutoRows;}

    public void setBinds(Map<BindKey, String> binds) {this.binds = binds;}
    public boolean hasBinds(BindKey key) {return binds.containsKey(key);}
    public String getBinds(BindKey key) {return binds.get(key);}
}
