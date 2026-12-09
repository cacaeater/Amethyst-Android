package betacompat.lwjgl.input;

import java.nio.IntBuffer;

/** Minecraft builds a blank native cursor it never needs on Xbox; keep it as a harmless value object. */
public class Cursor {
    public Cursor(int width, int height, int xHotspot, int yHotspot, int numImages, IntBuffer images, IntBuffer delays) { }
    public void destroy() { }
}
