package net.murasakiyamaimo.transpiler.JsxToJava;

public final class Output {
    final StringBuilder build = new StringBuilder();
    final StringBuilder draw = new StringBuilder();
    final StringBuilder event = new StringBuilder();
    int nextId;

    public static void set(Output out, int id, String call) {
        out.build.append('n').append(id).append('.').append(call).append(";\n");
    }

    public static void call(StringBuilder sb, String method, String... args) {
        sb.append("NvgHtml.").append(method).append('(').append(String.join(", ", args)).append(");\n");
    }
}
