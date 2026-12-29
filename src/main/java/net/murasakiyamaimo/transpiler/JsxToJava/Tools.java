package net.murasakiyamaimo.transpiler.JsxToJava;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.stmt.ReturnStmt;
import net.murasakiyamaimo.transpiler.TranspileThrow;

public class Tools {
    private static final int BLOCKS_PER_METHOD = 50;

    /**
     * Javaの1メソッドは64KBまでなので、コードを要素の区切り("// "で始まる行)で分けてメソッドにする。
     * 戻り値はそれらを順に呼び出すコード
     */
    public static String addSplitMethods(ClassOrInterfaceDeclaration clazz, String prefix, String parameters,
                                          String arguments, String code) {
        StringBuilder calls = new StringBuilder();
        StringBuilder body = new StringBuilder();
        int blocks = 0;
        int part = 0;
        for (String block : code.split("(?m)^(?=// )")) {
            body.append(block);
            if (++blocks == BLOCKS_PER_METHOD) {
                addPart(clazz, prefix + part, parameters, body.toString());
                calls.append(prefix).append(part++).append('(').append(arguments).append(");\n");
                body.setLength(0);
                blocks = 0;
            }
        }
        if (blocks > 0) {
            addPart(clazz, prefix + part, parameters, body.toString());
            calls.append(prefix).append(part).append('(').append(arguments).append(");\n");
        }
        return calls.toString();
    }

    public static void addPart(ClassOrInterfaceDeclaration clazz, String name, String parameters, String body) {
        clazz.addMember(StaticJavaParser.parseBodyDeclaration(
                "private void " + name + "(" + parameters + ") {\n" + body + "}\n"));
    }

    public static String extractJsxString(MethodDeclaration method) {
        Expression expr = method.getBody()
                .flatMap(body -> body.findFirst(ReturnStmt.class))
                .flatMap(ReturnStmt::getExpression)
                .orElseThrow(() -> new TranspileThrow("Could not find valid return statement in render()"));
        // ( """...""" ) のように括弧で囲まれている場合を解除
        while (expr.isEnclosedExpr()) {
            expr = expr.asEnclosedExpr().getInner();
        }
        if (expr.isTextBlockLiteralExpr()) {
            return expr.asTextBlockLiteralExpr().asString();
        }
        // 通常の String ("...") の場合
        if (expr.isStringLiteralExpr()) {
            return expr.asStringLiteralExpr().asString();
        }
        throw new TranspileThrow("Unsupported return expression: " + expr);
    }
}
