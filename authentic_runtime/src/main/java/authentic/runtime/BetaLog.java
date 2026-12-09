package authentic.runtime;

/** Stdout/stderr are already captured into the launcher log by JavaUWP. */
final class BetaLog {
    private BetaLog() { }
    static void info(String s) { System.out.println("[authentic] " + s); }
    static void warn(String s) { System.out.println("[authentic] WARN " + s); }
    static void error(String s, Throwable t) {
        System.err.println("[authentic] ERROR " + s);
        if (t != null) t.printStackTrace();
    }
}
