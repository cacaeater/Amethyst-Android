package betacompat.lwjgl.opengl;

import betacompat.lwjgl.LWJGLException;
import betacompat.lwjgl.input.InputBridge;
import java.awt.Canvas;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;

/**
 * LWJGL 2 Display on a single GLFW window. On Xbox the JavaUWP GLFW shim turns that
 * window into the full-screen CoreWindow, so mode/fullscreen requests are accepted and
 * the real size is always the framebuffer size.
 *
 * Two hooks let the launcher add console behaviour without touching game code:
 * pre-swap (draws the controller overlay on top of the finished frame) and post-poll
 * (reads the gamepad right after GLFW has pumped input).
 */
public final class Display {
    private static long window;
    private static DisplayMode mode = new DisplayMode(1280, 720);
    private static String title = "Minecraft Beta";
    private static boolean created;
    private static volatile boolean active = true;
    private static int fbWidth = 1280;
    private static int fbHeight = 720;
    private static double winToFbX = 1.0;
    private static double winToFbY = 1.0;
    private static final int[] tmpW = new int[1];
    private static final int[] tmpH = new int[1];
    private static final List<Runnable> preSwap = new CopyOnWriteArrayList<>();
    private static final List<Runnable> postPoll = new CopyOnWriteArrayList<>();

    private Display() { }

    public static void addPreSwapHook(Runnable r) { preSwap.add(r); }
    public static void addPostPollHook(Runnable r) { postPoll.add(r); }
    public static long handle() { return window; }
    public static int getWidth() { return fbWidth; }
    public static int getHeight() { return fbHeight; }
    public static double windowToFramebufferX() { return winToFbX; }
    public static double windowToFramebufferY() { return winToFbY; }

    public static void create() throws LWJGLException {
        if (created) return;
        if (!GLFW.glfwInit()) throw new LWJGLException("glfwInit failed");
        GLFW.glfwDefaultWindowHints();
        window = GLFW.glfwCreateWindow(mode.getWidth(), mode.getHeight(), title, 0L, 0L);
        if (window == 0L) throw new LWJGLException("glfwCreateWindow failed");
        GLFW.glfwMakeContextCurrent(window);
        GL.createCapabilities();
        GLContext.reset();
        GLFW.glfwSwapInterval(1);
        InputBridge.install(window);
        GLFW.glfwSetWindowFocusCallback(window, (w, focused) -> {
            active = focused;
            if (!focused) InputBridge.onFocusLost();
        });
        GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
        created = true;
        refreshSize();
        System.out.println("[authentic] Display created " + fbWidth + "x" + fbHeight
            + " GL " + org.lwjgl.opengl.GL11.glGetString(0x1F02) + " / " + org.lwjgl.opengl.GL11.glGetString(0x1F01));
    }

    public static boolean isCreated() { return created; }

    public static void destroy() {
        if (!created) return;
        GLFW.glfwDestroyWindow(window);
        window = 0L;
        created = false;
    }

    public static void update() {
        if (!created) return;
        for (Runnable r : preSwap) runSafely(r);
        GLFW.glfwSwapBuffers(window);
        processMessages();
    }

    public static void processMessages() {
        if (!created) return;
        GLFW.glfwPollEvents();
        refreshSize();
        for (Runnable r : postPoll) runSafely(r);
    }

    public static void swapBuffers() throws LWJGLException {
        if (created) GLFW.glfwSwapBuffers(window);
    }

    public static boolean isCloseRequested() { return created && GLFW.glfwWindowShouldClose(window); }
    public static boolean isActive() { return true; } // never auto-pause on a console; focus loss releases input instead
    public static boolean isVisible() { return true; }
    public static boolean isFullscreen() { return true; }

    public static DisplayMode getDisplayMode() { return created ? new DisplayMode(fbWidth, fbHeight) : mode; }
    public static DisplayMode getDesktopDisplayMode() { return new DisplayMode(fbWidth, fbHeight); }
    public static DisplayMode[] getAvailableDisplayModes() { return new DisplayMode[] { getDesktopDisplayMode() }; }
    public static void setDisplayMode(DisplayMode m) { if (m != null) mode = m; }
    public static void setFullscreen(boolean fullscreen) { }
    public static void setParent(Canvas parent) { }
    public static void setVSyncEnabled(boolean vsync) { if (created) GLFW.glfwSwapInterval(vsync ? 1 : 0); }
    public static void sync(int fps) { }

    public static void setTitle(String t) {
        title = t == null ? "" : t;
        if (created) GLFW.glfwSetWindowTitle(window, title);
    }

    public static String getTitle() { return title; }

    private static void refreshSize() {
        GLFW.glfwGetFramebufferSize(window, tmpW, tmpH);
        int fw = tmpW[0];
        int fh = tmpH[0];
        GLFW.glfwGetWindowSize(window, tmpW, tmpH);
        int ww = tmpW[0];
        int wh = tmpH[0];
        if (fw > 0 && fh > 0) {
            fbWidth = fw;
            fbHeight = fh;
        }
        winToFbX = ww > 0 ? (double) fbWidth / ww : 1.0;
        winToFbY = wh > 0 ? (double) fbHeight / wh : 1.0;
    }

    private static void runSafely(Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            System.err.println("[authentic] display hook failed: " + t);
            t.printStackTrace();
        }
    }
}
