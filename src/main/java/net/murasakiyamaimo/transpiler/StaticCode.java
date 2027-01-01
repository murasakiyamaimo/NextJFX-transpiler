package net.murasakiyamaimo.transpiler;

public class StaticCode {
    public static String ioResourceToByteBuffer = """
                private ByteBuffer ioResourceToByteBuffer(String resource, int bufferSize) throws IOException {
                    ByteBuffer buffer;
                    try (
                            InputStream source = App.class.getClassLoader().getResourceAsStream(resource);
                            ReadableByteChannel rbc = Channels.newChannel(source)
                    ) {
                        if (source == null) throw new IOException("Resource not found: " + resource);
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
            """;

    public static String init = """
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
            """;

    public static String main = """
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
                            engine.markDirty();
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
            """;
}
