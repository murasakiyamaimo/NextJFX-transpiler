package net.murasakiyamaimo.transpiler;

import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import net.murasakiyamaimo.transpiler.JsxToJava.JsxToJavaTranspiler;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static com.github.javaparser.ast.Modifier.Keyword.PRIVATE;
import static com.github.javaparser.ast.Modifier.Keyword.STATIC;
import static net.murasakiyamaimo.transpiler.JsxToJava.JsxToJavaTranspiler.transpileJsxToNanoVG;
import static net.murasakiyamaimo.transpiler.JsxToJava.Tools.addSplitMethods;
import static net.murasakiyamaimo.transpiler.JsxToJava.Tools.extractJsxString;

public class Transpiler {
    public static Settings settings;

    public static void main(String[] args) throws IOException, ParserConfigurationException, SAXException {
        File sourceFile = new File("sample/src/main/layout.krl");
        File settingsFile = new File("sample/settings.krl");
        SettingsParser sp = new SettingsParser();
        SettingsParser.SettingsDocument doc = sp.parseFile(Path.of("sample/settings.krl"));
        Map<String, Object> projectSec = doc.section("project");
        Map toolchainSec = doc.section("toolchain");
        settings = new Settings(projectSec.get("domain"), projectSec.get("name"), projectSec.get("version"), projectSec.get("entry"), toolchainSec.get("korel"), toolchainSec.get("elen"), toolchainSec.get("java"), doc.directives("dependencies.maven"), doc.directives("dependencies.korel"));

        // 1. JavaParserで layout.jfx をパース
        StaticJavaParser.getParserConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_17); // テキストブロックに必要
        CompilationUnit cu = StaticJavaParser.parse(sourceFile);

        // クラス定義の取得
        ClassOrInterfaceDeclaration clazz = cu.getClassByName("layout")
                .orElseThrow(() -> new IllegalArgumentException("Class 'layout' not found"));

        // クラス名を変更
        clazz.setName("App");

        clazz.addMember(StaticJavaParser.parseBodyDeclaration(StaticCode.ioResourceToByteBuffer));
        clazz.addMember(StaticJavaParser.parseBodyDeclaration(StaticCode.init));
        clazz.addMember(StaticJavaParser.parseBodyDeclaration(StaticCode.main));

        clazz.addField("int", "winWidth", PRIVATE, STATIC);
        clazz.addField("int", "winHeight", PRIVATE, STATIC);
        clazz.addField("long", "window", PRIVATE, STATIC);
        clazz.addField("long", "vg", PRIVATE, STATIC);

        clazz.addField("float", "clickX");
        clazz.addField("float", "clickY");
        clazz.addField("boolean", "isClicked");

        cu.addImport("org.lwjgl.glfw.GLFWErrorCallback");
        cu.addImport("org.lwjgl.nanovg.NVGColor");
        cu.addImport("org.lwjgl.opengl.GL");
        cu.addImport("org.lwjgl.system.MemoryUtil");

        cu.addImport("java.io.IOException");
        cu.addImport("java.io.InputStream");
        cu.addImport("java.nio.ByteBuffer");
        cu.addImport("java.nio.channels.Channels");
        cu.addImport("java.nio.channels.ReadableByteChannel");

        cu.addImport("org.lwjgl.glfw.GLFW", true, true);
        cu.addImport("org.lwjgl.nanovg.NVGColor.create", true, false);
        cu.addImport("org.lwjgl.nanovg.NanoVG", true, true);
        cu.addImport("org.lwjgl.nanovg.NanoVG.nvgFill", true, false);
        cu.addImport("org.lwjgl.nanovg.NanoVGGL3", true, true);
        cu.addImport("org.lwjgl.opengl.GL11", true, true);
        cu.addImport("org.lwjgl.opengl.GL11.GL_STENCIL_BUFFER_BIT", true, false);
        cu.addImport("org.lwjgl.system.MemoryUtil.NULL", true, false);
        cu.addImport("org.lwjgl.glfw.Callbacks.glfwFreeCallbacks", true, false);

        cu.addImport("net.murasakiyamaimo.Style.Track.evenFr", true, false);

        cu.setPackageDeclaration(settings.packageName);

        // 2. render() メソッドの特定と JSX 文字列の抽出
        MethodDeclaration renderMethod = clazz.getMethodsByName("render").stream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Method 'render()' not found"));

        String jsxCode = extractJsxString(renderMethod);

        // 3. JSX を NanoVG Javaコードにトランスパイル
        JsxToJavaTranspiler.Generated code = transpileJsxToNanoVG(jsxCode);

        // 4. render() メソッドを削除し、代わりに renderFrame() メソッドを新設
        renderMethod.remove();
        cu.addImport("org.lwjgl.nanovg.NVGColor");

        String buildCalls = addSplitMethods(clazz, "buildPart", "LayoutEngine engine", "engine",
                code.buildLayout());
        String drawCalls = addSplitMethods(clazz, "drawPart",
                "long vg, LayoutEngine engine, EventManager event, NVGColor tempColor", "vg, engine, event, tempColor", code.render());

        String buildSource = String.format("""
            private void buildLayout(LayoutEngine engine) {
                // 自動生成されたレイアウト構築コード
                engine.beginBuild(this);
                %s
            }
            """, buildCalls);
        String renderSource = String.format("""
            public void renderFrame(long vg, LayoutEngine engine, EventManager event, NVGColor tempColor) {
                // 自動生成されたNanoVG描画コード
                if (engine.needsBuild(this)) {
                    buildLayout(engine);
                }
                engine.calculate(winWidth, winHeight);
                %s
            }
            """, drawCalls);
        String eventSource = String.format("""
                public void execute(int key) {
                    %s
                }
                """, code.event());

        clazz.addMember(StaticJavaParser.parseBodyDeclaration(buildSource));
        clazz.addMember(StaticJavaParser.parseBodyDeclaration(renderSource));
        clazz.addMember(StaticJavaParser.parseBodyDeclaration(eventSource));

        // 5. layoutGenerated.java として書き出す
        File outputFile = new File("generated/app/src/main/java/net/murasakiyamaimo/", "App.java");
        Files.writeString(outputFile.toPath(), cu.toString());
    }
}
