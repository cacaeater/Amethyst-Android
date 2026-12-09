package authentic.runtime;

import betacompat.lwjgl.opengl.Display;
import java.awt.Canvas;
import java.awt.Graphics;

/**
 * Stand-in for the AWT canvas vanilla renders into. It is never shown; it only reports
 * the console's framebuffer size, which makes Minecraft's own resize check in its game
 * loop follow the Xbox output resolution with no patching.
 */
final class BetaCanvas extends Canvas {
    private static final long serialVersionUID = 1L;

    @Override public int getWidth() { return Math.max(1, Display.getWidth()); }
    @Override public int getHeight() { return Math.max(1, Display.getHeight()); }
    @Override public Graphics getGraphics() { return null; }
}
