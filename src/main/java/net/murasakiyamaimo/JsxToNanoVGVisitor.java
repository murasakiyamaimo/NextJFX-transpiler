package net.murasakiyamaimo;

import org.antlr.v4.runtime.tree.AbstractParseTreeVisitor;

public class JsxToNanoVGVisitor extends JsxBaseVisitor<String> {

    @Override
    public String visitJsxRoot(JsxParser.JsxRootContext ctx) {
        return visit(ctx.element());
    }

    @Override
    public String visitElement(JsxParser.ElementContext ctx) {
        StringBuilder code = new StringBuilder();
        String tagName = ctx.name.getText();

        code.append("// --- Begin Element: ").append(tagName).append(" ---\n");

        String className = null;
        String onClickCode = null;

        // 属性の解析
        for (var attr : ctx.attribute()) {
            if (attr instanceof JsxParser.AttrStringContext attrStr) {
                if (attrStr.name.getText().equals("className")) {
                    className = attrStr.value.getText().replace("\"", "");
                }
            } else if (attr instanceof JsxParser.AttrCodeExprContext attrCode) {
                if (attrCode.name.getText().equals("onClick")) {
                    // onClick={System.out.println("Hello World")} のような直接コード
                    onClickCode = "() -> { " + attrCode.code.getText().trim() + "; }";
                }
            } else if (attr instanceof JsxParser.AttrStringMethodContext attrMethod) {
                if (attrMethod.name.getText().equals("onClick")) {
                    // onClick="view" のようなメソッド名指定
                    onClickCode = "this::" + attrMethod.code.getText().trim();
                }
            }
        }

        // 1. 背景やレイアウトの描画コード（className (Tailwind) の簡易パース例）
        if (className != null) {
            if (className.contains("bg-yellow-200")) {
                code.append("nvgBeginPath(vg);\n");
                code.append("nvgRect(vg, nodeX, nodeY, nodeW, nodeH);\n");
                code.append("nvgFillColor(vg, nvgRGBAf(0.99f, 0.93f, 0.61f, 1.0f, tempColor));\n");
                code.append("nvgFill(vg);\n");
            } else if (className.contains("bg-blue-300")) {
                code.append("nvgBeginPath(vg);\n");
                code.append("nvgRect(vg, nodeX, nodeY, nodeW, nodeH);\n");
                code.append("nvgFillColor(vg, nvgRGBAf(0.58f, 0.77f, 0.98f, 1.0f, tempColor));\n");
                code.append("nvgFill(vg);\n");
            }
        }

        // 2. クリックイベントの登録コード
        if (onClickCode != null) {
            code.append(String.format(
                    "eventManager.registerClickZone(nodeX, nodeY, nodeW, nodeH, %s);\n",
                    onClickCode
            ));
        }

        // 3. 子要素（テキストや子要素タグ）の処理
        for (var child : ctx.content()) {
            if (child.element() != null) {
                code.append(visit(child.element()));
            } else if (child.text != null) {
                String text = child.text.getText().trim();
                if (!text.isEmpty()) {
                    code.append("nvgFontSize(vg, 32.0f);\n");
                    code.append("nvgFontFace(vg, FONT_NAME);\n");
                    code.append("nvgFillColor(vg, nvgRGBAf(0.0f, 0.0f, 0.0f, 1.0f, tempColor));\n");
                    code.append(String.format("nvgText(vg, nodeX, nodeY, \"%s\");\n", text));
                }
            }
        }

        code.append("// --- End Element: ").append(tagName).append(" ---\n");
        return code.toString();
    }
}