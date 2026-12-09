package betacompat.lwjgl.input;

import betacompat.lwjgl.opengl.Display;
import java.util.ArrayDeque;
import org.lwjgl.glfw.GLFW;

/**
 * LWJGL 2 Mouse on GLFW, in framebuffer pixels with LWJGL 2's bottom-left origin.
 *
 * The position is a single virtual cursor that both a real mouse and the Xbox controller
 * move, so Minecraft's own GUI code (which reads Mouse.getX/getY and the event queue)
 * works unchanged with either.
 */
public final class Mouse {
    private static final int BUTTONS = 8;
    private static final int MAX_QUEUE = 256;

    private static final boolean[] physical = new boolean[BUTTONS];
    private static final int[] virtualHolds = new int[BUTTONS];
    private static final ArrayDeque<int[]> queue = new ArrayDeque<>();

    // cursor, top-left origin, framebuffer pixels
    private static double x;
    private static double y;
    private static double accDx;
    private static double accDy;
    private static double lastRawX = Double.NaN;
    private static double lastRawY = Double.NaN;
    private static int[] current; // {button, state, dwheel, x, y}
    private static boolean grabbed;
    private static boolean created;

    private Mouse() { }

    public static void create() { created = true; }
    public static boolean isCreated() { return created; }
    public static void destroy() { created = false; synchronized (queue) { queue.clear(); } }

    public static int getX() { return (int) x; }
    public static int getY() { return flip(y); }

    public static int getDX() {
        int d = (int) accDx;
        accDx -= d;
        return d;
    }

    public static int getDY() {
        int d = (int) accDy;
        accDy -= d;
        return d;
    }

    public static boolean isButtonDown(int b) {
        if (b < 0 || b >= BUTTONS) return false;
        return physical[b] || virtualHolds[b] > 0;
    }

    public static boolean next() {
        synchronized (queue) {
            current = queue.poll();
            return current != null;
        }
    }

    public static int getEventButton() { return current == null ? -1 : current[0]; }
    public static boolean getEventButtonState() { return current != null && current[1] != 0; }
    public static int getEventDWheel() { return current == null ? 0 : current[2]; }
    public static int getEventX() { return current == null ? getX() : current[3]; }
    public static int getEventY() { return current == null ? getY() : current[4]; }
    public static boolean isGrabbed() { return grabbed; }
    public static int getButtonCount() { return BUTTONS; }
    public static boolean hasWheel() { return true; }

    public static void setGrabbed(boolean grab) {
        grabbed = grab;
        long w = Display.handle();
        if (w != 0L) {
            GLFW.glfwSetInputMode(w, GLFW.GLFW_CURSOR, grab ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_HIDDEN);
        }
        lastRawX = Double.NaN;
        lastRawY = Double.NaN;
        accDx = 0;
        accDy = 0;
    }

    /** LWJGL 2 coordinates (bottom-left origin). */
    public static void setCursorPosition(int newX, int newY) {
        setVirtualPosition(newX, Display.getHeight() - 1 - newY);
    }

    // ---- extensions used by the controller and the overlay ---------------------------------

    /** Top-left origin, framebuffer pixels. */
    public static void setVirtualPosition(double nx, double ny) {
        x = clamp(nx, 0, Math.max(0, Display.getWidth() - 1));
        y = clamp(ny, 0, Math.max(0, Display.getHeight() - 1));
    }

    public static double virtualX() { return x; }
    public static double virtualY() { return y; }

    /** Look movement in LWJGL 2 convention: positive dy is up. */
    public static void injectMove(double dx, double dy) {
        accDx += dx;
        accDy += dy;
    }

    public static void injectButton(int b, boolean down) {
        if (b < 0 || b >= BUTTONS) return;
        boolean before = isButtonDown(b);
        virtualHolds[b] = down ? virtualHolds[b] + 1 : Math.max(0, virtualHolds[b] - 1);
        if (before != isButtonDown(b)) push(b, isButtonDown(b), 0);
    }

    public static void injectWheel(int delta) {
        if (delta != 0) push(-1, false, delta);
    }

    public static void releaseVirtual() {
        for (int b = 0; b < BUTTONS; b++) {
            if (virtualHolds[b] > 0) {
                virtualHolds[b] = 0;
                if (!physical[b]) push(b, false, 0);
            }
        }
    }

    // ---- GLFW callbacks (window coordinates) --------------------------------------------------

    static void onGlfwCursor(double wx, double wy) {
        double fx = wx * Display.windowToFramebufferX();
        double fy = wy * Display.windowToFramebufferY();
        if (grabbed) {
            if (!Double.isNaN(lastRawX)) {
                accDx += fx - lastRawX;
                accDy -= fy - lastRawY;
            }
            lastRawX = fx;
            lastRawY = fy;
        } else {
            setVirtualPosition(fx, fy);
            lastRawX = Double.NaN;
        }
    }

    static void onGlfwButton(int glfwButton, int action) {
        if (glfwButton < 0 || glfwButton >= BUTTONS) return;
        boolean before = isButtonDown(glfwButton);
        physical[glfwButton] = action == 1;
        if (before != isButtonDown(glfwButton)) push(glfwButton, isButtonDown(glfwButton), 0);
    }

    static void onGlfwScroll(double dy) {
        int notches = (int) Math.round(dy * 120.0);
        if (notches != 0) push(-1, false, notches);
    }

    static void releasePhysical() {
        for (int b = 0; b < BUTTONS; b++) {
            if (physical[b]) {
                physical[b] = false;
                if (virtualHolds[b] == 0) push(b, false, 0);
            }
        }
    }

    private static void push(int button, boolean down, int wheel) {
        int[] ev = {button, down ? 1 : 0, wheel, getX(), getY()};
        synchronized (queue) {
            if (queue.size() >= MAX_QUEUE) queue.poll();
            queue.add(ev);
        }
    }

    private static int flip(double topY) { return Display.getHeight() - 1 - (int) topY; }

    private static double clamp(double v, double lo, double hi) { return v < lo ? lo : (v > hi ? hi : v); }
}
