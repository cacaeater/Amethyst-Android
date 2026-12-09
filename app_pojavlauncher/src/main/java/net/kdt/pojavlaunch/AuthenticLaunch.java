package net.kdt.pojavlaunch;

import android.util.Log;

import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Authentic launch for Alpha 1.x and Beta: the vanilla client boots straight to its own title
 * screen with console-style controller support, instead of going through launchwrapper's
 * applet frame and LWJGLX.
 *
 * The game runs on authentic_runtime.jar (assets/components/authentic_runtime), which remaps
 * the client's LWJGL 2 calls onto this launcher's LWJGL 3 and generates the window-less
 * Minecraft subclass. The game's own code is not changed.
 *
 * Sign-in is untouched: the account and access token come from the launcher's normal
 * Microsoft login, exactly as for every other version.
 */
public final class AuthenticLaunch {
    public static final String COMPONENT = "authentic_runtime";
    public static final String MAIN_CLASS = "authentic.runtime.AuthenticMain";
    private static final String LWJGL = "3.3.3";
    private static final Pattern ELIGIBLE = Pattern.compile("^(a1\\.[0-9].*|b1\\.[0-9].*)$");

    private AuthenticLaunch() { }

    /** Vanilla Alpha 1.x / Beta only: modded profiles (inheritsFrom) keep the normal launch path. */
    public static boolean isEligible(JMinecraftVersionList.Version info, String versionId) {
        if (!LauncherPreferences.PREF_AUTHENTIC_LEGACY) return false;
        if (info == null || info.inheritsFrom != null || versionId == null) return false;
        if (!ELIGIBLE.matcher(versionId).matches()) return false;
        if (!new File(Tools.getClientClasspath(versionId)).isFile()) return false;
        if (!runtimeJar().isFile()) {
            Log.w("AuthenticLaunch", "authentic_runtime.jar missing, using the normal launch path");
            return false;
        }
        return true;
    }

    static File runtimeJar() {
        return new File(Tools.DIR_GAME_HOME, COMPONENT + "/" + COMPONENT + ".jar");
    }

    /**
     * Runtime first, then the launcher's LWJGL 3.3.3 (without LWJGLX). The client jar is NOT on
     * the classpath: the runtime loads a remapped copy in its own class loader.
     */
    public static String classpath(JMinecraftVersionList.Version info) {
        // run the library scan for its side effects: it picks the LWJGL natives folder
        Tools.generateLibClasspath(info);
        File lwjgl = new File(Tools.DIR_GAME_HOME, "lwjgl3/" + LWJGL);
        StringBuilder cp = new StringBuilder();
        cp.append(runtimeJar().getAbsolutePath());
        cp.append(':').append(new File(lwjgl, "lwjgl.jar").getAbsolutePath());
        cp.append(':').append(new File(lwjgl, "lwjgl-" + LWJGL + "-merged-modules.jar").getAbsolutePath());
        File[] modules = lwjgl.listFiles(f -> f.getName().endsWith(".jar")
                && !f.getName().equals("lwjgl.jar")
                && !f.getName().equals("lwjgl-" + LWJGL + "-merged-modules.jar")
                && !f.getName().endsWith("lwjglx.jar"));
        if (modules != null) for (File m : modules) cp.append(':').append(m.getAbsolutePath());
        return cp.toString();
    }

    public static String[] gameArgs(MinecraftAccount account, JMinecraftVersionList.Version info, String versionId, File gameDir) {
        List<String> a = new ArrayList<>();
        a.add("--username"); a.add(account.username.replace("Demo.", ""));
        a.add("--accessToken"); a.add(account.accessToken);
        a.add("--uuid"); a.add(account.profileId.replace("-", ""));
        a.add("--version"); a.add(versionId);
        a.add("--gameDir"); a.add(gameDir.getAbsolutePath());
        a.add("--assetsDir"); a.add(Tools.ASSETS_PATH);
        a.add("--assetIndex"); a.add(info.assets != null ? info.assets : "pre-1.6");
        return a.toArray(new String[0]);
    }

    public static void addJvmArgs(List<String> javaArgs, String versionId) {
        javaArgs.add("-Dbeta.clientJar=" + Tools.getClientClasspath(versionId));
        javaArgs.add("-Dauthentic.controllerStyle=" + LauncherPreferences.PREF_AUTHENTIC_CONTROLLER_STYLE);
        javaArgs.add("-Dauthentic.panorama=" + LauncherPreferences.PREF_AUTHENTIC_PANORAMA);
    }
}
