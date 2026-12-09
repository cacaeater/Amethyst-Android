package betacompat.lwjgl.input;

/** JInput is not available on UWP; the Xbox pad is read through GLFW by XboxController instead. */
public final class Controllers {
    private Controllers() { }
    public static void create() { }
}
