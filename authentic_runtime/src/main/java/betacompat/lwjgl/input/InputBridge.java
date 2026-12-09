package betacompat.lwjgl.input;

import org.lwjgl.glfw.GLFW;

/** Wires GLFW window callbacks into the LWJGL 2 Keyboard and Mouse queues. */
public final class InputBridge {
    private InputBridge() { }

    public static void install(long window) {
        GLFW.glfwSetKeyCallback(window, (w, key, scancode, action, mods) -> Keyboard.onGlfwKey(key, action));
        GLFW.glfwSetCharCallback(window, (w, codepoint) -> Keyboard.onGlfwChar(codepoint));
        GLFW.glfwSetMouseButtonCallback(window, (w, button, action, mods) -> Mouse.onGlfwButton(button, action));
        GLFW.glfwSetCursorPosCallback(window, (w, x, y) -> Mouse.onGlfwCursor(x, y));
        GLFW.glfwSetScrollCallback(window, (w, dx, dy) -> Mouse.onGlfwScroll(dy));
    }

    /** Losing focus (Guide button, snapping another app) must not leave keys stuck down. */
    public static void onFocusLost() {
        Keyboard.releasePhysical();
        Keyboard.releaseVirtual();
        Mouse.releasePhysical();
        Mouse.releaseVirtual();
    }
}
