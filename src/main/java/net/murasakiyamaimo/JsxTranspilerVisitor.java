package net.murasakiyamaimo;

public class JsxTranspilerVisitor extends JsxBaseVisitor<String> {

    @Override
    public String visitElement(JsxParser.ElementContext ctx) {
        StringBuilder code = new StringBuilder();
        String tagName = ctx.name.getText();

        code.append("// --- Start Element: ").append(tagName).append(" ---\n");

        // 属性（className, onClickなど）の解析
        for (var attr : ctx.attribute()) {
            if (attr instanceof JsxParser.AttrStringContext attrStr) {
                if (attrStr.ID().getText().equals("className")) {
                    String classes = attrStr.STRING().getText().replace("\"", "");
                    // Tailwindクラスを静的なNanoVGコードに変換して追加
                    code.append(generateStyleCode(classes));
                }
            } else if (attr instanceof JsxParser.AttrMethodActionContext clickMethod) {
                String methodName = clickMethod.STRING().getText().replace("\"", "");
                // リフレクションではなく、メソッド参照 (this::method) を直接登録するコードを生成！
                code.append(String.format("eventManager.registerClickZone(nodeX, nodeY, nodeW, nodeH, this::%s);\n", methodName));
            } else if (attr instanceof JsxParser.AttrCodeActionContext clickCode) {
                String rawCode = clickCode.code.getText();
                // ラムダ式 () -> { ... } としてコードを生成！
                code.append(String.format("eventManager.registerClickZone(nodeX, nodeY, nodeW, nodeH, () -> { %s; });\n", rawCode));
            }
        }

        // 子要素の描画コード生成
        for (var child : ctx.content()) {
            code.append(visit(child));
        }

        return code.toString();
    }

    private String generateStyleCode(String classNames) {
        StringBuilder sb = new StringBuilder();
        // 例: "bg-yellow-200" を nvgFillColor(...) に事前変換
        if (classNames.contains("bg-yellow-200")) {
            sb.append("nvgBeginPath(vg);\n");
            sb.append("nvgFillColor(vg, nvgRGBAf(0.99f, 0.93f, 0.61f, 1.0f, tempColor));\n");
            sb.append("nvgRect(vg, currentX, currentY, currentW, currentH);\n");
            sb.append("nvgFill(vg);\n");
        }
        return sb.toString();
    }
}