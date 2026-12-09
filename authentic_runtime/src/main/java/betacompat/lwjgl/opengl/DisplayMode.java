package betacompat.lwjgl.opengl;

public final class DisplayMode {
    private final int width;
    private final int height;
    public DisplayMode(int width, int height) { this.width = width; this.height = height; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getBitsPerPixel() { return 32; }
    public int getFrequency() { return 60; }
    @Override public String toString() { return width + " x " + height; }
}
