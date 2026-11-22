package net.murasakiyamaimo.Element;

public class Style {
    private String x;
    private String y;
    private String width;
    private String height;
    private String minWidth;
    private String maxWidth;
    private String minHeight;
    private String maxHeight;
    private int backgroundColor;
    private final String[] padding;
    private final String[] margin;
    private final float[] radius;
    private boolean isFlex;
    private String flex;
    private float flexGrow;
    private float flexShrink;
    private float flexBasis;
    private String justifyContent;
    private String alignItems;
    private String alignSelf;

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
    public int getBackgroundColor() {return backgroundColor;}
    public void setBackgroundColor(int backgroundColor) {this.backgroundColor = backgroundColor;}
    public boolean getIsFlex() {return isFlex;}
    public void setIsFlex(boolean isFlex) {this.isFlex = isFlex;}
    public String getFlex() {return flex;}
    public void setFlex(String flex) {this.flex = flex;}
    public float getFlexGrow() {return flexGrow;}
    public void setFlexGrow(float flexGrow) {this.flexGrow = flexGrow;}
    public float getFlexShrink() {return flexShrink;}
    public void setFlexShrink(float flexShrink) {this.flexShrink = flexShrink;}
    public float getFlexBasis() {return flexBasis;}
    public void setFlexBasis(float flexBasis) {this.flexBasis = flexBasis;}
    public String getJustifyContent() {return justifyContent;}
    public void setJustifyContent(String justifyContent) {this.justifyContent = justifyContent;}
    public String getAlignItems() {return alignItems;}
    public void setAlignItems(String alignItems) {this.alignItems = alignItems;}
    public String getAlignSelf() {return alignSelf;}
    public void setAlignSelf(String alignSelf) {this.alignSelf = alignSelf;}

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

    public Style(String x, String y, String width, String height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.padding = new String[4];
        this.margin = new String[4];
        this.radius = new float[4];
    }
}
