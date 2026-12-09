package authentic.runtime;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Beta reads its sounds and music from .minecraft/resources/ (the old S3 resource server
 * is gone). The launcher already downloads the "pre-1.6" asset index into the hashed
 * object store, so this lays those objects out under their legacy names.
 */
final class LegacyResources {
    private static final Pattern ENTRY = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\\{([^}]*)\\}");
    private static final Pattern HASH = Pattern.compile("\"hash\"\\s*:\\s*\"([0-9a-fA-F]{40})\"");
    private static final Pattern SIZE = Pattern.compile("\"size\"\\s*:\\s*(\\d+)");

    private LegacyResources() { }

    static void install(File assetsDir, String assetIndex, File resourcesDir) {
        if (assetsDir == null || assetIndex == null) return;
        File index = new File(assetsDir, "indexes/" + assetIndex + ".json");
        if (!index.isFile()) {
            BetaLog.warn("asset index not found: " + index + " (sounds may be missing)");
            return;
        }
        int copied = 0;
        int present = 0;
        int missing = 0;
        try {
            String json = new String(Files.readAllBytes(index.toPath()), StandardCharsets.UTF_8);
            int objects = json.indexOf("\"objects\"");
            Matcher m = ENTRY.matcher(json);
            if (objects >= 0) m.region(objects + 9, json.length());
            while (m.find()) {
                String name = m.group(1);
                Matcher h = HASH.matcher(m.group(2));
                if (!h.find() || name.contains("..")) continue;
                Matcher s = SIZE.matcher(m.group(2));
                long size = s.find() ? Long.parseLong(s.group(1)) : -1L;
                String hash = h.group(1).toLowerCase(java.util.Locale.ROOT);
                File src = new File(assetsDir, "objects/" + hash.substring(0, 2) + "/" + hash);
                File dst = new File(resourcesDir, name);
                if (dst.isFile() && (size < 0 || dst.length() == size)) { present++; continue; }
                if (!src.isFile()) { missing++; continue; }
                dst.getParentFile().mkdirs();
                Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
                copied++;
            }
        } catch (IOException | RuntimeException e) {
            BetaLog.error("installing legacy resources failed", e);
        }
        BetaLog.info("legacy resources: " + copied + " copied, " + present + " present, " + missing + " missing");
    }
}
