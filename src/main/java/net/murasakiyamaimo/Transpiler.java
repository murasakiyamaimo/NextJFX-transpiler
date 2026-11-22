package net.murasakiyamaimo;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.stmt.ReturnStmt;

import java.io.File;
import java.io.FileNotFoundException;

import static net.murasakiyamaimo.JsxToJavaTranspiler.transpileJsxToNanoVG;

public class Transpiler {
    public static void main(String[] args) throws FileNotFoundException {
        File sourceFile = new File("src/main/java/net/murasakiyamaimo/layout.java");

        // 1. JavaParserで layout.java をパース
        CompilationUnit cu = JavaParser.parse(sourceFile);

        // クラス定義の取得
        ClassOrInterfaceDeclaration clazz = cu.getClassByName("layout")
                .orElseThrow(() -> new IllegalArgumentException("Class 'layout' not found"));

        // クラス名を layoutGenerated に変更
        clazz.setName("layoutGenerated");

        // 2. render() メソッドの特定と JSX 文字列の抽出
        MethodDeclaration renderMethod = clazz.getMethodsByName("render").stream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Method 'render()' not found"));

        String jsxCode = extractJsxString(renderMethod);

        // 3. ANTLRで JSX を NanoVG Javaコードにトランスパイル
        String nanoVGCode = transpileJsxToNanoVG(jsxCode);

        // 4. render() メソッドを削除し、代わりに renderFrame() メソッドを新設
        renderMethod.remove();

        String newMethodSource = String.format("""
            public void renderFrame(long vg, YogaLayoutEngine engine, EventManager eventManager, NVGColor tempColor) {
                // 自動生成されたNanoVG描画コード
                %s
            }
            """, nanoVGCode);

        clazz.addMember(JavaParser.parseBodyDeclaration(newMethodSource));
    }

    private static String extractJsxString(MethodDeclaration method) {
        return method.getBody()
                .flatMap(body -> body.getAncestorOfType(ReturnStmt.class))
                .flatMap(ReturnStmt::getExpression)
                .map(expr -> {
                    String raw = "";
                    // ( """...""" ) のように括弧で囲まれている場合を解除
                    if (expr.toString().startsWith("\"\"\"") && expr.toString().endsWith("\"\"\"")) {
                        raw = expr.toString().substring(3, expr.toString().length() - 4);
                    }
                    // 通常の String ("...") の場合
                    else if (expr.toString().startsWith("\"") && expr.toString().endsWith("\"")) {
                        raw = expr.toString().substring(1, expr.toString().length() - 2);
                    }
                    else {throw new TranspileThrow("Unsupported return expression: " + expr);}
                    return raw;
                })
                .orElseThrow(() -> new TranspileThrow("Could not find valid return statement in render()"));
    }
}
