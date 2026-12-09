package authentic.runtime;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Points the vanilla client at the LWJGL 2 compatibility layer.
 *
 * Every constant-pool UTF-8 entry containing "org/lwjgl/" is rewritten to
 * "betacompat/lwjgl/". Only the constant pool changes; all code, fields and methods are
 * copied byte for byte, so game logic stays exactly vanilla. Mojang's signature files are
 * dropped because the class bytes no longer match them.
 */
public final class JarRemapper {
    static final int VERSION = 1;
    private static final byte[] FROM = "org/lwjgl/".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] TO = "betacompat/lwjgl/".getBytes(StandardCharsets.US_ASCII);

    private JarRemapper() { }

    /** Remaps {@code in} into {@code out} unless an up-to-date copy already exists. */
    public static void remapIfNeeded(File in, File out) throws IOException {
        String stamp = VERSION + ":" + in.length() + ":" + in.lastModified();
        File stampFile = new File(out.getPath() + ".stamp");
        if (out.isFile() && stampFile.isFile()
                && stamp.equals(new String(Files.readAllBytes(stampFile.toPath()), StandardCharsets.UTF_8).trim())) {
            return;
        }
        out.getParentFile().mkdirs();
        File tmp = new File(out.getPath() + ".tmp");
        int changed = remap(in, tmp);
        Files.move(tmp.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.write(stampFile.toPath(), stamp.getBytes(StandardCharsets.UTF_8));
        BetaLog.info("Remapped " + in.getName() + " -> " + out.getName() + " (" + changed + " classes touched)");
    }

    public static int remap(File in, File out) throws IOException {
        int changed = 0;
        try (ZipFile zip = new ZipFile(in);
             ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(out))) {
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String name = e.getName();
                if (e.isDirectory() || isSignatureFile(name)) continue;
                byte[] data;
                try (InputStream is = zip.getInputStream(e)) { data = readAll(is); }
                if (name.endsWith(".class")) {
                    byte[] mapped = remapClass(data);
                    if (mapped != data) changed++;
                    data = mapped;
                }
                zos.putNextEntry(new ZipEntry(name));
                zos.write(data);
                zos.closeEntry();
            }
        }
        return changed;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(16384);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    static boolean isSignatureFile(String name) {
        String n = name.toUpperCase(java.util.Locale.ROOT);
        return n.equals("META-INF/MANIFEST.MF")
            || (n.startsWith("META-INF/") && (n.endsWith(".SF") || n.endsWith(".RSA") || n.endsWith(".DSA") || n.endsWith(".EC")));
    }

    /** Returns the same array when nothing needed changing. */
    public static byte[] remapClass(byte[] c) throws IOException {
        if (c.length < 10 || (c[0] & 0xFF) != 0xCA || (c[1] & 0xFF) != 0xFE) return c;
        int count = u2(c, 8);
        int off = 10;
        boolean any = false;
        ByteArrayOutputStream pool = new ByteArrayOutputStream(c.length + 256);
        DataOutputStream out = new DataOutputStream(pool);
        for (int i = 1; i < count; i++) {
            int tag = c[off] & 0xFF;
            int start = off;
            off++;
            switch (tag) {
                case 1: {
                    int len = u2(c, off);
                    off += 2;
                    byte[] s = java.util.Arrays.copyOfRange(c, off, off + len);
                    off += len;
                    byte[] r = replaceAll(s);
                    if (r != s) any = true;
                    if (r.length > 0xFFFF) throw new IOException("constant too long after remap");
                    out.writeByte(1);
                    out.writeShort(r.length);
                    out.write(r);
                    continue;
                }
                case 3: case 4: off += 4; break;
                case 5: case 6: off += 8; i++; break;
                case 7: case 8: case 16: case 19: case 20: off += 2; break;
                case 9: case 10: case 11: case 12: case 17: case 18: off += 4; break;
                case 15: off += 3; break;
                default: throw new IOException("bad constant pool tag " + tag);
            }
            out.write(c, start, off - start);
        }
        if (!any) return c;
        ByteArrayOutputStream whole = new ByteArrayOutputStream(c.length + 256);
        whole.write(c, 0, 10);
        pool.writeTo(whole);
        whole.write(c, off, c.length - off);
        return whole.toByteArray();
    }

    private static byte[] replaceAll(byte[] s) {
        int idx = indexOf(s, 0);
        if (idx < 0) return s;
        ByteArrayOutputStream b = new ByteArrayOutputStream(s.length + 16);
        int from = 0;
        while (idx >= 0) {
            b.write(s, from, idx - from);
            b.write(TO, 0, TO.length);
            from = idx + FROM.length;
            idx = indexOf(s, from);
        }
        b.write(s, from, s.length - from);
        return b.toByteArray();
    }

    private static int indexOf(byte[] s, int from) {
        outer:
        for (int i = from; i <= s.length - FROM.length; i++) {
            for (int j = 0; j < FROM.length; j++) if (s[i + j] != FROM[j]) continue outer;
            return i;
        }
        return -1;
    }

    private static int u2(byte[] b, int o) { return ((b[o] & 0xFF) << 8) | (b[o + 1] & 0xFF); }

    /** Command-line entry for build-time checks: JarRemapper in.jar out.jar */
    public static void main(String[] args) throws IOException {
        int n = remap(new File(args[0]), new File(args[1]));
        System.out.println("remapped classes: " + n);
    }
}
