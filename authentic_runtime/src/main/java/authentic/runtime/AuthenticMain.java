package authentic.runtime;

import betacompat.lwjgl.opengl.Display;
import java.awt.Canvas;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Starts a vanilla Alpha or Beta client straight to its own title screen.
 *
 * The launcher has already signed the player in and verified ownership before the JVM
 * starts; this class only receives the resulting session, as the original 2010-2011
 * launcher passed it to Minecraft.
 *
 *  1. remap the client jar so org.lwjgl (LWJGL 2) points at betacompat.lwjgl (LWJGL 3 backed);
 *  2. lay out the legacy sound files these versions read from .minecraft/resources;
 *  3. find the game's constructor, game-folder field and session class by their shape (names
 *     are obfuscated differently in every version) and create the game with a stand-in canvas;
 *  4. attach the controller and overlay to the display and run the game on this thread.
 *
 * No applet wrapper, no frame, no replacement menu: the first thing on screen is the game's
 * own title screen.
 */
public final class AuthenticMain {
    private AuthenticMain() { }

    public static void main(String[] argv) throws Throwable {
        Map<String, String> args = parseArgs(argv);
        File gameDir = new File(args.containsKey("gameDir") ? args.get("gameDir") : System.getProperty("user.dir", "."));
        String version = args.containsKey("version") ? args.get("version") : "unknown";
        String clientJarPath = System.getProperty("beta.clientJar");
        if (clientJarPath == null || !new File(clientJarPath).isFile()) {
            throw new IllegalStateException("beta.clientJar is not set or missing: " + clientJarPath);
        }
        String username = args.get("username");
        String accessToken = args.get("accessToken");
        if (username == null || username.isEmpty() || accessToken == null || accessToken.isEmpty()) {
            throw new IllegalStateException("launcher did not supply a signed-in session");
        }
        BetaLog.info("Minecraft " + version + ", player " + username + ", gameDir " + gameDir);

        File remapped = new File(gameDir, "bin/minecraft-" + version + "-authentic.jar");
        JarRemapper.remapIfNeeded(new File(clientJarPath), remapped);

        String assets = args.get("assetsDir");
        LegacyResources.install(assets == null ? null : new File(assets), args.get("assetIndex"), new File(gameDir, "resources"));

        GameLoader loader = new GameLoader(new URL[] { remapped.toURI().toURL() }, AuthenticMain.class.getClassLoader());
        loader.titleClass = Panorama.titleClass(version);
        loader.version = version;
        Panorama.prepare(version, gameDir, assets == null ? null : new File(assets));
        Thread.currentThread().setContextClassLoader(loader);
        Class<?> mcClass = loader.loadClass("net.minecraft.client.Minecraft");

        Field dir = findGameDirField(mcClass);
        if (dir != null) {
            dir.setAccessible(true);
            dir.set(null, gameDir);
        } else {
            BetaLog.warn("no static game-folder field found; using user.dir");
        }

        Constructor<?> base = findCanvasConstructor(mcClass);
        Class<?> sub = loader.define(MinecraftSubclass.NAME, MinecraftSubclass.generate(mcClass, base));
        Constructor<?> ctor = sub.getDeclaredConstructors()[0];
        Object mc = ctor.newInstance(constructorArgs(ctor.getParameterTypes(), new BetaCanvas()));

        setSession(mcClass, mc, username, accessToken);

        GameAccess.init(mc, version);
        XboxController pad = new XboxController();
        XboxOverlay overlay = new XboxOverlay(pad, ControllerStyle.fromProperty());
        Display.addPostPollHook(pad::poll);
        Display.addPreSwapHook(overlay::draw);

        Thread.currentThread().setName("Minecraft main thread");
        ((Runnable) mc).run();
        BetaLog.info("game loop ended");
        System.exit(0);
    }

    // ---- discovery ------------------------------------------------------------------------------

    /** The one static File field: Minecraft's working directory (".minecraft"). */
    static Field findGameDirField(Class<?> mc) {
        Field found = null;
        for (Field f : mc.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == File.class) {
                if (found != null) return null; // ambiguous: leave the default rather than guess
                found = f;
            }
        }
        return found;
    }

    /** The desktop constructor: the one that takes the AWT Canvas the game renders into. */
    static Constructor<?> findCanvasConstructor(Class<?> mc) {
        for (Constructor<?> c : mc.getDeclaredConstructors()) {
            for (Class<?> p : c.getParameterTypes()) {
                if (p == Canvas.class) return c;
            }
        }
        throw new IllegalStateException("this client has no Canvas constructor; only Alpha 1.x and Beta are supported");
    }

    /** Canvas gets the stand-in, ints are width then height, everything else is null/false. */
    static Object[] constructorArgs(Class<?>[] types, Canvas canvas) {
        Object[] a = new Object[types.length];
        int ints = 0;
        for (int i = 0; i < types.length; i++) {
            Class<?> t = types[i];
            if (t == Canvas.class) a[i] = canvas;
            else if (t == int.class) a[i] = (ints++ == 0) ? 1280 : 720;
            else if (t == boolean.class) a[i] = Boolean.FALSE;
            else if (t == long.class) a[i] = 0L;
            else if (t == float.class) a[i] = 0f;
            else if (t == double.class) a[i] = 0d;
            else if (t.isPrimitive()) a[i] = 0;
            else a[i] = null;
        }
        return a;
    }

    /** The session object: the only field type built from (username, session id). */
    static void setSession(Class<?> mc, Object instance, String user, String token) throws Exception {
        List<Field> candidates = new ArrayList<>();
        for (Field f : mc.getDeclaredFields()) {
            Class<?> t = f.getType();
            if (Modifier.isStatic(f.getModifiers()) || t.isPrimitive() || t.getName().startsWith("java")) continue;
            try {
                t.getConstructor(String.class, String.class);
                candidates.add(f);
            } catch (NoSuchMethodException ignored) { }
        }
        if (candidates.size() != 1) {
            BetaLog.warn("session field not identified (" + candidates.size() + " candidates); playing with the game's default session");
            return;
        }
        Field f = candidates.get(0);
        f.setAccessible(true);
        f.set(instance, f.getType().getConstructor(String.class, String.class).newInstance(user, token));
    }

    // ---- crash handling ----------------------------------------------------------------------------

    /** Called by the generated Minecraft subclass instead of vanilla's AWT crash screen. */
    public static void onCrash(Object crashInfo) {
        String description = "unknown";
        Throwable cause = null;
        if (crashInfo instanceof Throwable) {
            cause = (Throwable) crashInfo;
        } else if (crashInfo != null) {
            for (Field f : crashInfo.getClass().getDeclaredFields()) {
                try {
                    f.setAccessible(true);
                    Object v = f.get(crashInfo);
                    if (v instanceof String && "unknown".equals(description)) description = (String) v;
                    if (v instanceof Throwable && cause == null) cause = (Throwable) v;
                } catch (Throwable ignored) { }
            }
        }
        BetaLog.error("Minecraft crashed: " + description, cause);
        try {
            File dir = new File(System.getProperty("user.dir", "."), "crash-reports");
            dir.mkdirs();
            File out = new File(dir, "crash-" + new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss").format(new Date()) + "-client.txt");
            PrintWriter w = new PrintWriter(new FileWriter(out));
            try {
                w.println("Minecraft crashed: " + description);
                w.println("Java " + System.getProperty("java.version"));
                if (cause != null) cause.printStackTrace(w);
            } finally {
                w.close();
            }
        } catch (Throwable ignored) { }
    }

    static Map<String, String> parseArgs(String[] argv) {
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < argv.length; i++) {
            if (argv[i].startsWith("--")) {
                String key = argv[i].substring(2);
                String value = (i + 1 < argv.length && !argv[i + 1].startsWith("--")) ? argv[++i] : "";
                m.put(key, value);
            }
        }
        return m;
    }

    /** Child loader for the remapped game, able to define the generated subclass next to it. */
    static final class GameLoader extends URLClassLoader {
        static { registerAsParallelCapable(); }
        /** Optional title-screen class whose background call goes to {@link Panorama}. */
        volatile String titleClass;
        volatile String version;

        GameLoader(URL[] urls, ClassLoader parent) { super(urls, parent); }

        Class<?> define(String name, byte[] bytes) { return defineClass(name, bytes, 0, bytes.length); }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            if (name.equals(titleClass)) {
                try {
                    URL u = findResource(name.replace('.', '/') + ".class");
                    if (u != null) {
                        byte[] original;
                        java.io.InputStream in = u.openStream();
                        try {
                            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                            original = b.toByteArray();
                        } finally {
                            in.close();
                        }
                        byte[] patched = Panorama.patchTitleScreen(original, version);
                        BetaLog.info("title screen background routed to the panorama");
                        return defineClass(name, patched, 0, patched.length);
                    }
                } catch (Throwable t) {
                    BetaLog.error("title panorama patch skipped; the title screen stays original", t);
                }
            }
            return super.findClass(name);
        }
    }
}
