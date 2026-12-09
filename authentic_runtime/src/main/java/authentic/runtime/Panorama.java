package authentic.runtime;

import betacompat.lwjgl.opengl.Display;
import betacompat.lwjgl.util.glu.GLU;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import org.lwjgl.opengl.GL11;

/**
 * Optional moving-world title background for versions whose menu only has dirt.
 *
 * The images are Mojang's own Beta 1.8.1 panorama (title/bg/panorama0-5.png), read from the
 * b1.8.1 client jar: an existing download if the launcher has one, otherwise fetched once from
 * Mojang's servers. Nothing is redrawn or bundled.
 *
 * The title screen's single call to its dirt-background method is redirected here while the
 * class loads (see {@link #patchTitleScreen}). Until the images are ready, or if anything goes
 * wrong, the original dirt background is drawn instead.
 */
public final class Panorama {
    /** Per-version: title screen class, its draw method, and the background method it calls. */
    private static final Map<String, String[]> TITLE = new HashMap<>();
    static {
        TITLE.put("b1.7.3", new String[] { "fu", "a", "(IIF)V", "i", "()V", "da" });
    }

    private static volatile BufferedImage[] images;
    private static int[] textures;
    private static Method original;
    private static boolean failed;
    private static final long START = System.nanoTime();

    private Panorama() { }

    static boolean enabled() { return Boolean.parseBoolean(System.getProperty("authentic.panorama", "false")); }

    /** Name of the class to patch for this version, or null. */
    static String titleClass(String version) {
        String[] t = TITLE.get(version);
        return enabled() && t != null ? t[0] : null;
    }

    /** Loads the images in the background so the title screen never waits on the network. */
    static void prepare(final String version, final File gameDir, final File assetsDir) {
        if (titleClass(version) == null) return;
        Thread t = new Thread(() -> {
            try {
                File cache = new File(gameDir, "authentic/panorama");
                BufferedImage[] loaded = loadCached(cache);
                if (loaded == null) {
                    File jar = findLocalJar(gameDir, assetsDir);
                    if (jar == null) jar = download(new File(gameDir, "authentic/b1.8.1.jar"));
                    extract(jar, cache);
                    loaded = loadCached(cache);
                }
                images = loaded;
                BetaLog.info(loaded != null ? "title panorama ready" : "title panorama unavailable, keeping dirt");
            } catch (Throwable e) {
                BetaLog.error("title panorama unavailable, keeping dirt", e);
            }
        }, "Panorama loader");
        t.setDaemon(true);
        t.start();
    }

    // ---- drawing (called from the patched title screen, on the render thread) ------------------

    /** Replaces the title screen's background call; same stack effect (consumes the screen). */
    public static void drawBackground(Object screen) {
        BufferedImage[] imgs = images;
        if (imgs == null || failed) {
            drawOriginal(screen);
            return;
        }
        try {
            if (textures == null) textures = upload(imgs);
            render();
        } catch (Throwable t) {
            failed = true;
            BetaLog.error("title panorama failed, using dirt", t);
            drawOriginal(screen);
        }
    }

    private static void drawOriginal(Object screen) {
        try {
            if (original == null) {
                for (String[] t : TITLE.values()) {
                    Class<?> base = Class.forName(t[5], false, screen.getClass().getClassLoader());
                    if (base.isInstance(screen)) { original = base.getMethod(t[3]); break; }
                }
            }
            if (original != null) original.invoke(screen);
        } catch (Throwable ignored) { }
    }

    private static void render() {
        int w = Math.max(1, Display.getWidth());
        int h = Math.max(1, Display.getHeight());
        float ticks = (System.nanoTime() - START) / 50_000_000f; // 20 per second, like the game
        GL11.glPushAttrib(0x000FFFFF);
        GL11.glMatrixMode(0x1701);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GLU.gluPerspective(85f, (float) w / h, 0.05f, 10f);
        GL11.glMatrixMode(0x1700);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GL11.glRotatef(180f, 1f, 0f, 0f);
        GL11.glEnable(0x0BE2);            // blend
        GL11.glBlendFunc(0x0302, 0x0303);
        GL11.glDisable(0x0BC0);           // alpha test
        GL11.glDisable(0x0B44);           // cull face
        GL11.glDisable(0x0B71);           // depth test
        GL11.glDisable(0x0B50);           // lighting
        GL11.glDisable(0x0B60);           // fog
        GL11.glDepthMask(false);
        GL11.glEnable(0x0DE1);            // texture 2D
        // a few slightly offset passes give the soft blur of the original, cheaply enough for phones
        int passes = 9;
        for (int i = 0; i < passes; i++) {
            GL11.glPushMatrix();
            float jx = ((i % 3) - 1) / 160f;
            float jy = ((i / 3) - 1) / 160f;
            GL11.glTranslatef(jx, jy, 0f);
            GL11.glRotatef((float) Math.sin(ticks / 400f) * 25f + 20f, 1f, 0f, 0f);
            GL11.glRotatef(-ticks * 0.1f, 0f, 1f, 0f);
            for (int face = 0; face < 6; face++) {
                GL11.glPushMatrix();
                if (face == 1) GL11.glRotatef(90f, 0f, 1f, 0f);
                if (face == 2) GL11.glRotatef(180f, 0f, 1f, 0f);
                if (face == 3) GL11.glRotatef(-90f, 0f, 1f, 0f);
                if (face == 4) GL11.glRotatef(90f, 1f, 0f, 0f);
                if (face == 5) GL11.glRotatef(-90f, 1f, 0f, 0f);
                GL11.glBindTexture(0x0DE1, textures[face]);
                GL11.glColor4f(1f, 1f, 1f, 1f / (i + 1));
                GL11.glBegin(0x0007);
                GL11.glTexCoord2f(0f, 0f); GL11.glVertex3f(-1f, -1f, 1f);
                GL11.glTexCoord2f(1f, 0f); GL11.glVertex3f(1f, -1f, 1f);
                GL11.glTexCoord2f(1f, 1f); GL11.glVertex3f(1f, 1f, 1f);
                GL11.glTexCoord2f(0f, 1f); GL11.glVertex3f(-1f, 1f, 1f);
                GL11.glEnd();
                GL11.glPopMatrix();
            }
            GL11.glPopMatrix();
        }
        // soft light-to-dark wash so the logo and buttons stay readable
        GL11.glMatrixMode(0x1701);
        GL11.glLoadIdentity();
        GL11.glOrtho(0, 1, 1, 0, -1, 1);
        GL11.glMatrixMode(0x1700);
        GL11.glLoadIdentity();
        GL11.glDisable(0x0DE1);
        GL11.glShadeModel(0x1D01);        // smooth
        GL11.glBegin(0x0007);
        GL11.glColor4f(1f, 1f, 1f, 0.18f); GL11.glVertex2f(0f, 0f); GL11.glVertex2f(1f, 0f);
        GL11.glColor4f(0f, 0f, 0f, 0.45f); GL11.glVertex2f(1f, 1f); GL11.glVertex2f(0f, 1f);
        GL11.glEnd();
        GL11.glMatrixMode(0x1701);
        GL11.glPopMatrix();
        GL11.glMatrixMode(0x1700);
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private static int[] upload(BufferedImage[] imgs) {
        int[] ids = new int[6];
        IntBuffer one = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).asIntBuffer();
        for (int i = 0; i < 6; i++) {
            BufferedImage img = imgs[i];
            int w = img.getWidth();
            int h = img.getHeight();
            int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
            ByteBuffer px = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
            for (int p : argb) {
                px.put((byte) (p >> 16)).put((byte) (p >> 8)).put((byte) p).put((byte) (p >>> 24));
            }
            px.flip();
            one.clear();
            GL11.glGenTextures(one);
            ids[i] = one.get(0);
            GL11.glBindTexture(0x0DE1, ids[i]);
            GL11.glTexParameteri(0x0DE1, 0x2801, 0x2601); // min linear
            GL11.glTexParameteri(0x0DE1, 0x2800, 0x2601); // mag linear
            GL11.glTexParameteri(0x0DE1, 0x2802, 0x812F); // clamp to edge
            GL11.glTexParameteri(0x0DE1, 0x2803, 0x812F);
            GL11.glTexImage2D(0x0DE1, 0, 0x1908, w, h, 0, 0x1908, 0x1401, px);
        }
        return ids;
    }

    // ---- images ----------------------------------------------------------------------------------

    private static BufferedImage[] loadCached(File dir) {
        BufferedImage[] out = new BufferedImage[6];
        try {
            for (int i = 0; i < 6; i++) {
                File f = new File(dir, "panorama" + i + ".png");
                if (!f.isFile()) return null;
                out[i] = ImageIO.read(f);
                if (out[i] == null) return null;
            }
            return out;
        } catch (IOException e) {
            return null;
        }
    }

    private static File findLocalJar(File gameDir, File assetsDir) {
        File[] roots = {
            gameDir, gameDir.getParentFile(),
            assetsDir == null ? null : assetsDir.getParentFile()
        };
        for (File r : roots) {
            if (r == null) continue;
            File j = new File(r, "versions/b1.8.1/b1.8.1.jar");
            if (j.isFile()) return j;
        }
        return null;
    }

    private static void extract(File jar, File dir) throws IOException {
        dir.mkdirs();
        try (ZipFile z = new ZipFile(jar)) {
            for (int i = 0; i < 6; i++) {
                ZipEntry e = z.getEntry("title/bg/panorama" + i + ".png");
                if (e == null) throw new IOException("panorama image " + i + " not found in " + jar);
                try (InputStream in = z.getInputStream(e); FileOutputStream out = new FileOutputStream(new File(dir, "panorama" + i + ".png"))) {
                    copy(in, out);
                }
            }
        }
    }

    private static final Pattern MANIFEST_ENTRY = Pattern.compile("\\{[^{}]*\"id\"\\s*:\\s*\"b1\\.8\\.1\"[^{}]*\\}");
    private static final Pattern URL_FIELD = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern CLIENT = Pattern.compile("\"client\"\\s*:\\s*\\{([^{}]*)\\}");
    private static final Pattern SHA1 = Pattern.compile("\"sha1\"\\s*:\\s*\"([0-9a-fA-F]{40})\"");

    /** The official b1.8.1 client from Mojang's servers, checked against Mojang's SHA-1. */
    private static File download(File target) throws Exception {
        if (target.isFile()) return target;
        String manifest = fetchText("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json");
        Matcher entry = MANIFEST_ENTRY.matcher(manifest);
        if (!entry.find()) throw new IOException("b1.8.1 not in version manifest");
        Matcher url = URL_FIELD.matcher(entry.group());
        if (!url.find()) throw new IOException("b1.8.1 has no metadata URL");
        String json = fetchText(url.group(1));
        Matcher client = CLIENT.matcher(json);
        if (!client.find()) throw new IOException("b1.8.1 has no client download");
        Matcher clientUrl = URL_FIELD.matcher(client.group(1));
        Matcher sha = SHA1.matcher(client.group(1));
        if (!clientUrl.find() || !sha.find()) throw new IOException("b1.8.1 client entry incomplete");
        byte[] data = fetch(clientUrl.group(1));
        if (!sha.group(1).equalsIgnoreCase(sha1(data))) throw new IOException("b1.8.1 client checksum mismatch");
        target.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(target)) { out.write(data); }
        BetaLog.info("downloaded b1.8.1 client for the title panorama");
        return target;
    }

    private static String fetchText(String url) throws IOException { return new String(fetch(url), StandardCharsets.UTF_8); }

    private static byte[] fetch(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            copy(in, out);
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    private static void copy(InputStream in, java.io.OutputStream out) throws IOException {
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }

    private static String sha1(byte[] data) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-1").digest(data)) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    // ---- class patch -----------------------------------------------------------------------------

    /**
     * In the title screen's draw method, turns {@code invokevirtual this.background()} into
     * {@code invokestatic Panorama.drawBackground(Object)}. Both take the screen off the stack and
     * the instruction length is unchanged, so nothing else in the class moves.
     */
    static byte[] patchTitleScreen(byte[] c, String version) throws IOException {
        String[] t = TITLE.get(version);
        int count = u2(c, 8);
        int[] start = new int[count];
        int[] tag = new int[count];
        String[] utf = new String[count];
        int off = 10;
        for (int i = 1; i < count; i++) {
            start[i] = off;
            tag[i] = c[off] & 0xFF;
            off++;
            switch (tag[i]) {
                case 1: { int len = u2(c, off); utf[i] = new String(c, off + 2, len, StandardCharsets.UTF_8); off += 2 + len; break; }
                case 3: case 4: off += 4; break;
                case 5: case 6: off += 8; i++; break;
                case 7: case 8: case 16: case 19: case 20: off += 2; break;
                case 9: case 10: case 11: case 12: case 17: case 18: off += 4; break;
                case 15: off += 3; break;
                default: throw new IOException("bad constant pool tag " + tag[i]);
            }
        }
        int poolEnd = off;

        // the Methodref this.<background>()V
        int target = -1;
        for (int i = 1; i < count; i++) {
            if (tag[i] != 10) continue;
            int nat = u2(c, start[i] + 3);
            if (tag[nat] != 12) continue;
            if (t[3].equals(utf[u2(c, start[nat] + 1)]) && t[4].equals(utf[u2(c, start[nat] + 3)])) { target = i; break; }
        }
        if (target < 0) throw new IOException("background call not found");

        // new constant pool entries for Panorama.drawBackground(Object)
        ByteArrayOutputStream extra = new ByteArrayOutputStream();
        DataOutputStream x = new DataOutputStream(extra);
        int next = count;
        int uOwner = next++; x.writeByte(1); x.writeUTF("authentic/runtime/Panorama");
        int cOwner = next++; x.writeByte(7); x.writeShort(uOwner);
        int uName = next++; x.writeByte(1); x.writeUTF("drawBackground");
        int uDesc = next++; x.writeByte(1); x.writeUTF("(Ljava/lang/Object;)V");
        int nat = next++; x.writeByte(12); x.writeShort(uName); x.writeShort(uDesc);
        int ref = next++; x.writeByte(10); x.writeShort(cOwner); x.writeShort(nat);
        x.flush();

        // find the draw method's code and patch the first matching call
        byte[] rest = java.util.Arrays.copyOfRange(c, poolEnd, c.length);
        int p = 6;
        int ifaces = u2(rest, p); p += 2 + ifaces * 2;
        int fields = u2(rest, p); p += 2;
        for (int f = 0; f < fields; f++) { p += 6; int ac = u2(rest, p); p += 2; for (int a = 0; a < ac; a++) p += 6 + u4(rest, p + 2); }
        int methods = u2(rest, p); p += 2;
        boolean patched = false;
        for (int m = 0; m < methods && !patched; m++) {
            String name = utf[u2(rest, p + 2)];
            String desc = utf[u2(rest, p + 4)];
            int ac = u2(rest, p + 6);
            p += 8;
            for (int a = 0; a < ac; a++) {
                int len = u4(rest, p + 2);
                if (t[1].equals(name) && t[2].equals(desc) && "Code".equals(utf[u2(rest, p)])) {
                    int codeLen = u4(rest, p + 10);
                    int code = p + 14;
                    for (int k = code; k + 2 < code + codeLen; k++) {
                        if ((rest[k] & 0xFF) == 0xB6 && u2(rest, k + 1) == target) {
                            rest[k] = (byte) 0xB8;
                            rest[k + 1] = (byte) (ref >> 8);
                            rest[k + 2] = (byte) ref;
                            patched = true;
                            break;
                        }
                    }
                }
                p += 6 + len;
            }
        }
        if (!patched) throw new IOException("background call site not found");

        ByteArrayOutputStream out = new ByteArrayOutputStream(c.length + extra.size());
        out.write(c, 0, 8);
        out.write(next >> 8);
        out.write(next);
        out.write(c, 10, poolEnd - 10);
        extra.writeTo(out);
        out.write(rest);
        return out.toByteArray();
    }

    private static int u2(byte[] b, int o) { return ((b[o] & 0xFF) << 8) | (b[o + 1] & 0xFF); }
    private static int u4(byte[] b, int o) { return (u2(b, o) << 16) | u2(b, o + 2); }
}
