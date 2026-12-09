package betacompat.lwjgl.opengl;

import org.lwjgl.opengl.GL;

public final class GLContext {
    private static ContextCapabilities cached;
    private GLContext() { }
    public static ContextCapabilities getCapabilities() {
        if (cached == null) cached = new ContextCapabilities(GL.getCapabilities());
        return cached;
    }
    static void reset() { cached = null; }
}
