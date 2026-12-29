package net.murasakiyamaimo;

import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.ReadableByteChannel;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.nanovg.NVGColor.create;
import static org.lwjgl.nanovg.NanoVG.*;
import static org.lwjgl.nanovg.NanoVGGL3.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.system.MemoryUtil.NULL;
import static org.lwjgl.glfw.Callbacks.glfwFreeCallbacks;
import static net.murasakiyamaimo.Style.Track.evenFr;

public class App {

    int[] bg = { 0x38BDF8, 0x38BDF8, 0x38BDF8, 0x38BDF8 };

    public void change(int i) {
        if (bg[i] == 0x38BDF8) {
            bg[i] = 0x1D293D;
        } else {
            bg[i] = 0x38BDF8;
        }
    }

    private ByteBuffer ioResourceToByteBuffer(String resource, int bufferSize) throws IOException {
        ByteBuffer buffer;
        try (InputStream source = App.class.getClassLoader().getResourceAsStream(resource);
            ReadableByteChannel rbc = Channels.newChannel(source)) {
            if (source == null)
                throw new IOException("Resource not found: " + resource);
            buffer = MemoryUtil.memAlloc(bufferSize);
            while (true) {
                int bytes = rbc.read(buffer);
                if (bytes == -1) {
                    break;
                }
                if (buffer.remaining() == 0) {
                    buffer = MemoryUtil.memRealloc(buffer, buffer.capacity() * 2);
                }
            }
        }
        buffer.flip();
        return buffer;
    }

    private void init() {
        // エラーコールバック
        GLFWErrorCallback.createPrint(System.err).set();
        // GLFW初期化
        if (!glfwInit())
            throw new IllegalStateException("Unable to initialize GLFW");
        // OpenGLのバージョン指定 (ここでは3.2 Core Profile)
        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 2);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
        glfwWindowHint(GLFW_STENCIL_BITS, 8);
        // ウィンドウ作成
        window = glfwCreateWindow(800, 600, "window on mac", NULL, NULL);
        if (window == NULL)
            throw new RuntimeException("Failed to create the GLFW window");
        // コンテキスト設定
        glfwMakeContextCurrent(window);
        // V-Sync有効化
        glfwSwapInterval(1);
        GL.createCapabilities();
        vg = nvgCreate(NVG_ANTIALIAS | NVG_STENCIL_STROKES);
        if (vg == NULL) {
            throw new RuntimeException("Could not init nanovg");
        }
        glfwSetMouseButtonCallback(window, (window, button, action, mods) -> {
            if (button == GLFW_MOUSE_BUTTON_LEFT && action == GLFW_PRESS) {
                double[] x = new double[1], y = new double[1];
                glfwGetCursorPos(window, x, y);
                this.clickX = (float) x[0];
                this.clickY = (float) y[0];
                this.isClicked = true;
            }
        });
        try {
            ByteBuffer fontBuffer = ioResourceToByteBuffer("fonts/MPLUS1p-Regular.ttf", 512 * 1024);
            int font = nvgCreateFontMem(vg, "mplus-1p", fontBuffer, false);
            if (font == -1) {
                throw new RuntimeException("Could not add font");
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        // ウィンドウ表示
        glfwShowWindow(window);
    }

    public void run() {
        init();
        LayoutEngine engine = new LayoutEngine(vg);
        EventManager event = new EventManager();
        //ネイティブメモリ確保
        NVGColor color = NVGColor.calloc();
        NVGColor tempColor = NVGColor.calloc();
        while (!glfwWindowShouldClose(window)) {
            // フレームバッファサイズの取得
            int[] fw = new int[1];
            int[] fh = new int[1];
            glfwGetFramebufferSize(window, fw, fh);
            int fbWidth = fw[0];
            int fbHeight = fh[0];
            int[] w = new int[1];
            int[] h = new int[1];
            glfwGetWindowSize(window, w, h);
            winWidth = w[0];
            winHeight = h[0];
            float pixelRatio = (float) fbWidth / (float) winWidth;
            // --- 描画前の初期設定 ---
            glViewport(0, 0, fbWidth, fbHeight);
            glClearColor(0.1f, 0.12f, 0.14f, 1.0f);
            glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT | GL_STENCIL_BUFFER_BIT);
            // --- NanoVG描画開始 ---
            nvgBeginFrame(vg, winWidth, winHeight, pixelRatio);
            // 背景描画
            nvgBeginPath(vg);
            nvgRect(vg, 0, 0, fbWidth, fbHeight);
            nvgFillColor(vg, nvgRGBAf((float) 255 / 255, (float) 255 / 255, (float) 255 / 255, 1.0f, color));
            nvgFill(vg);
            renderFrame(vg, engine, event, tempColor);
            // --- NanoVG描画終了 ---
            nvgEndFrame(vg);
            // バッファ入れ替え
            glfwSwapBuffers(window);
            // イベント処理
            glfwPollEvents();
            if (isClicked) {
                execute(event.check(clickX, clickY));
                isClicked = false;
            }
        }
        color.free();
        tempColor.free();
        // この行を追加
        nvgDelete(vg);
        glfwFreeCallbacks(window);
        glfwDestroyWindow(window);
        glfwTerminate();
        glfwSetErrorCallback(null).free();
    }

    private static int winWidth;

    private static int winHeight;

    private static long window;

    private static long vg;

    float clickX;

    float clickY;

    boolean isClicked;

    private void buildPart0(LayoutEngine engine) {
        // <div>
        Style n0 = engine.add(0, -1);
        n0.setDisplay(Style.Display.FLEX);
        n0.setFlexDirection(Style.FlexDirection.ROW);
        n0.setJustifyContent(Style.Justify.CENTER);
        n0.setAlignItems(Style.Align.CENTER);
        n0.setWidthPercent(100.0f);
        engine.onResize((screenWidth, screenHeight) -> n0.setMinHeight(screenHeight));
        n0.setPadding(Style.Edge.TOP, 16.0f);
        n0.setPadding(Style.Edge.RIGHT, 16.0f);
        n0.setPadding(Style.Edge.BOTTOM, 16.0f);
        n0.setPadding(Style.Edge.LEFT, 16.0f);
        // <div>
        Style n1 = engine.add(1, 0);
        n1.setFlexShrink(1.0f);
        n1.setPadding(Style.Edge.TOP, 16.0f);
        n1.setPadding(Style.Edge.RIGHT, 16.0f);
        n1.setPadding(Style.Edge.BOTTOM, 16.0f);
        n1.setPadding(Style.Edge.LEFT, 16.0f);
        n1.setBorder(Style.Edge.ALL, 1.0f);
        // <div>
        Style n2 = engine.add(2, 1);
        n2.setDisplay(Style.Display.GRID);
        n2.setGridTemplateColumns(evenFr(1), evenFr(1));
        n2.setGap(Style.Gutter.COLUMN, 12.0f);
        n2.setGap(Style.Gutter.ROW, 12.0f);
        n2.setAlignSelf(Style.Align.FLEX_START);
        n2.setWidth(224.0f);
        n2.setHeight(224.0f);
        // <div>
        Style n3 = engine.add(3, 2);
        n3.setWidthPercent(100.0f);
        n3.setHeightPercent(100.0f);
        // <div>
        Style n4 = engine.add(4, 2);
        n4.setWidthPercent(100.0f);
        n4.setHeightPercent(100.0f);
        // <div>
        Style n5 = engine.add(5, 2);
        n5.setWidthPercent(100.0f);
        n5.setHeightPercent(100.0f);
        // <div>
        Style n6 = engine.add(6, 2);
        n6.setWidthPercent(100.0f);
        n6.setHeightPercent(100.0f);
    }

    private void drawPart0(long vg, LayoutEngine engine, EventManager event, NVGColor tempColor) {
        // <div>
        NvgHtml.box(vg, tempColor, engine.x(0), engine.y(0), engine.width(0), engine.height(0), 0.0f, 0.0f, 0.0f, 0.0f, 0x020618, -1, 0.0f);
        // <div>
        NvgHtml.box(vg, tempColor, engine.x(1), engine.y(1), engine.width(1), engine.height(1), 24.0f, 24.0f, 24.0f, 24.0f, 0x0F172B, 0x1D293D, 1.0f);
        // <div>
        // <div>
        event.clickableRegions.add(new ClickableRegion(engine.x(3), engine.y(3), engine.width(3), engine.height(3)));
        NvgHtml.box(vg, tempColor, engine.x(3), engine.y(3), engine.width(3), engine.height(3), 16.0f, 16.0f, 16.0f, 16.0f, bg[0], -1, 0.0f);
        // <div>
        event.clickableRegions.add(new ClickableRegion(engine.x(4), engine.y(4), engine.width(4), engine.height(4)));
        NvgHtml.box(vg, tempColor, engine.x(4), engine.y(4), engine.width(4), engine.height(4), 16.0f, 16.0f, 16.0f, 16.0f, bg[1], -1, 0.0f);
        // <div>
        event.clickableRegions.add(new ClickableRegion(engine.x(5), engine.y(5), engine.width(5), engine.height(5)));
        NvgHtml.box(vg, tempColor, engine.x(5), engine.y(5), engine.width(5), engine.height(5), 16.0f, 16.0f, 16.0f, 16.0f, bg[2], -1, 0.0f);
        // <div>
        event.clickableRegions.add(new ClickableRegion(engine.x(6), engine.y(6), engine.width(6), engine.height(6)));
        NvgHtml.box(vg, tempColor, engine.x(6), engine.y(6), engine.width(6), engine.height(6), 16.0f, 16.0f, 16.0f, 16.0f, bg[3], -1, 0.0f);
    }

    private void buildLayout(LayoutEngine engine) {
        // 自動生成されたレイアウト構築コード
        engine.beginBuild(this);
        buildPart0(engine);
    }

    public void renderFrame(long vg, LayoutEngine engine, EventManager event, NVGColor tempColor) {
        // 自動生成されたNanoVG描画コード
        if (engine.needsBuild(this)) {
            buildLayout(engine);
        }
        engine.calculate(winWidth, winHeight);
        drawPart0(vg, engine, event, tempColor);
    }

    public void execute(int key) {
        if (key == 0) {
            change(0);
        } else if (key == 1) {
            change(1);
        } else if (key == 2) {
            change(2);
        } else if (key == 3) {
            change(3);
        }
    }
}
