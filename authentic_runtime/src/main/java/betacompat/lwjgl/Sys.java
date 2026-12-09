package betacompat.lwjgl;

public final class Sys {
    private Sys() { }
    public static String getVersion() { return "2.9.0 (authentic runtime on LWJGL 3)"; }
    /** No browser on the console; links are logged instead of opened. */
    public static boolean openURL(String url) {
        System.out.println("[authentic] openURL ignored: " + url);
        return false;
    }
}
