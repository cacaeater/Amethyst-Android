package authentic.runtime;

import betacompat.lwjgl.opengl.Display;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Read-only reflective view of the client's menus for the controller and overlay.
 *
 * Names are obfuscated and differ per version, so they live in {@link #MAPPINGS}; b1.7.3:
 * <pre>
 *  Minecraft  d,e = display size   h = player   q = font (sj)   r = current screen (da)   z = settings (kv)
 *  da  (GuiScreen)     c,d = scaled width/height   e = button list
 *  ke  (GuiButton)     a,b = w,h   c,d = x,y   g = enabled   h = visible
 *  id  (GuiContainer)  a = xSize   i = ySize   j = container (dw)
 *  dw  (Container)     d / e = lists; the one holding gp objects is the slot list
 *  gp  (Slot)          b,c = x,y inside the container GUI
 *  sj  (FontRenderer)  a(String,int,int,int) = draw with shadow, a(String) = width
 *  qq  (ScaledResolution) qq(kv,int,int), a() = width, b() = height
 * </pre>
 * Any lookup failure disables menu snapping and prompts only; the game itself is unaffected.
 */
final class GameAccess {
    enum Kind { BUTTON, SLOT }

    static final class Target {
        final Kind kind;
        final double cx;
        final double cy;
        final double halfW;
        final double halfH;
        Target(Kind kind, double cx, double cy, double halfW, double halfH) {
            this.kind = kind; this.cx = cx; this.cy = cy; this.halfW = halfW; this.halfH = halfH;
        }
    }

    private static Object mc;
    private static boolean ok;
    private static Field fScreen, fFont, fPlayer, fSettings;
    private static Class<?> cScreen, cButton, cContainerGui, cSlot;
    private static Field sW, sH, sButtons;
    private static Field bX, bY, bW, bH, bEnabled, bVisible;
    private static Field gXSize, gYSize, gContainer;
    private static Field slotX, slotY;
    private static Method fontDraw, fontWidth;
    private static Constructor<?> scaledCtor;
    private static Method scaledW, scaledH;

    private GameAccess() { }

    /** Obfuscated names of one client version. Add a row to support menu snapping in another version. */
    static final class Mapping {
        final String screen, font, player, settings;
        final String guiScreen, guiW, guiH, guiButtons;
        final String button, btnW, btnH, btnX, btnY, btnEnabled, btnVisible;
        final String containerGui, xSize, ySize, container;
        final String slot, slotX, slotY;
        final String fontClass, scaled, settingsClass;
        Mapping(String... n) {
            int i = 0;
            screen = n[i++]; font = n[i++]; player = n[i++]; settings = n[i++];
            guiScreen = n[i++]; guiW = n[i++]; guiH = n[i++]; guiButtons = n[i++];
            button = n[i++]; btnW = n[i++]; btnH = n[i++]; btnX = n[i++]; btnY = n[i++]; btnEnabled = n[i++]; btnVisible = n[i++];
            containerGui = n[i++]; xSize = n[i++]; ySize = n[i++]; container = n[i++];
            slot = n[i++]; slotX = n[i++]; slotY = n[i++];
            fontClass = n[i++]; scaled = n[i++]; settingsClass = n[i];
        }
    }

    private static final java.util.Map<String, Mapping> MAPPINGS = new java.util.HashMap<>();
    static {
        MAPPINGS.put("b1.7.3", new Mapping(
            "r", "q", "h", "z",
            "da", "c", "d", "e",
            "ke", "a", "b", "c", "d", "g", "h",
            "id", "a", "i", "j",
            "gp", "b", "c",
            "sj", "qq", "kv"));
    }

    /** Without a mapping for this version the controller still works, using a free pointer in menus. */
    static void init(Object minecraft, String version) {
        mc = minecraft;
        Mapping n = MAPPINGS.get(version);
        if (n == null) {
            ok = false;
            BetaLog.info("no menu layout for " + version + ": controller uses a free pointer in menus");
            return;
        }
        try {
            ClassLoader cl = minecraft.getClass().getClassLoader();
            Class<?> m = cl.loadClass("net.minecraft.client.Minecraft");
            fScreen = field(m, n.screen);
            fFont = field(m, n.font);
            fPlayer = field(m, n.player);
            fSettings = field(m, n.settings);
            cScreen = cl.loadClass(n.guiScreen);
            sW = field(cScreen, n.guiW);
            sH = field(cScreen, n.guiH);
            sButtons = field(cScreen, n.guiButtons);
            cButton = cl.loadClass(n.button);
            bW = field(cButton, n.btnW);
            bH = field(cButton, n.btnH);
            bX = field(cButton, n.btnX);
            bY = field(cButton, n.btnY);
            bEnabled = field(cButton, n.btnEnabled);
            bVisible = field(cButton, n.btnVisible);
            cContainerGui = cl.loadClass(n.containerGui);
            gXSize = field(cContainerGui, n.xSize);
            gYSize = field(cContainerGui, n.ySize);
            gContainer = field(cContainerGui, n.container);
            cSlot = cl.loadClass(n.slot);
            slotX = field(cSlot, n.slotX);
            slotY = field(cSlot, n.slotY);
            Class<?> font = cl.loadClass(n.fontClass);
            fontDraw = font.getMethod("a", String.class, int.class, int.class, int.class);
            fontWidth = font.getMethod("a", String.class);
            Class<?> scaled = cl.loadClass(n.scaled);
            scaledCtor = scaled.getConstructor(cl.loadClass(n.settingsClass), int.class, int.class);
            scaledW = scaled.getMethod("a");
            scaledH = scaled.getMethod("b");
            ok = true;
            BetaLog.info("menu layout for " + version + " loaded: controller snaps to buttons and slots");
        } catch (Throwable t) {
            ok = false;
            BetaLog.error("menu layout for " + version + " did not match; using a free pointer", t);
        }
    }

    static boolean ready() { return ok; }

    static Object screen() { return ok ? get(fScreen, mc) : null; }
    static boolean hasPlayer() { return ok && get(fPlayer, mc) != null; }
    static boolean isContainer(Object screen) { return ok && screen != null && cContainerGui.isInstance(screen); }

    /** GUI-space size {width, height}: the open screen's, or a fresh ScaledResolution in game. */
    static int[] guiSize(Object screen) {
        if (!ok) return null;
        try {
            if (screen != null) {
                int w = sW.getInt(screen);
                int h = sH.getInt(screen);
                if (w > 0 && h > 0) return new int[] { w, h };
            }
            Object sr = scaledCtor.newInstance(get(fSettings, mc), Display.getWidth(), Display.getHeight());
            return new int[] { (Integer) scaledW.invoke(sr), (Integer) scaledH.invoke(sr) };
        } catch (Throwable t) {
            return null;
        }
    }

    /** Focusable things on the open screen, in framebuffer pixels (top-left origin). */
    static List<Target> targets(Object screen) {
        if (!ok || screen == null) return Collections.emptyList();
        List<Target> out = new ArrayList<>();
        try {
            int gw = sW.getInt(screen);
            int gh = sH.getInt(screen);
            if (gw <= 0 || gh <= 0) return out;
            double sx = (double) Display.getWidth() / gw;
            double sy = (double) Display.getHeight() / gh;

            if (cContainerGui.isInstance(screen)) {
                int left = (gw - gXSize.getInt(screen)) / 2;
                int top = (gh - gYSize.getInt(screen)) / 2;
                List<?> slots = slotList(gContainer.get(screen));
                for (Object s : slots) {
                    double cx = left + slotX.getInt(s) + 8;
                    double cy = top + slotY.getInt(s) + 8;
                    out.add(new Target(Kind.SLOT, cx * sx, cy * sy, 8 * sx, 8 * sy));
                }
            }
            Object list = sButtons.get(screen);
            if (list instanceof List) {
                for (Object b : (List<?>) list) {
                    if (!cButton.isInstance(b) || !bVisible.getBoolean(b) || !bEnabled.getBoolean(b)) continue;
                    double w = bW.getInt(b);
                    double h = bH.getInt(b);
                    double cx = bX.getInt(b) + w / 2.0;
                    double cy = bY.getInt(b) + h / 2.0;
                    out.add(new Target(Kind.BUTTON, cx * sx, cy * sy, w / 2.0 * sx, h / 2.0 * sy));
                }
            }
        } catch (Throwable t) {
            // a screen mid-initialisation can briefly have nulls; just offer nothing this frame
        }
        return out;
    }

    private static List<?> slotList(Object container) throws IllegalAccessException {
        if (container == null) return Collections.emptyList();
        for (Class<?> c = container.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!List.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                Object v = f.get(container);
                if (v instanceof List && !((List<?>) v).isEmpty() && cSlot.isInstance(((List<?>) v).get(0))) {
                    return (List<?>) v;
                }
            }
        }
        return Collections.emptyList();
    }

    static boolean drawText(String s, int x, int y, int rgb) {
        Object font = ok ? get(fFont, mc) : null;
        if (font == null) return false;
        try {
            fontDraw.invoke(font, s, x, y, rgb);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static int textWidth(String s) {
        Object font = ok ? get(fFont, mc) : null;
        if (font == null) return s.length() * 6;
        try {
            return (Integer) fontWidth.invoke(font, s);
        } catch (Throwable t) {
            return s.length() * 6;
        }
    }

    static boolean fontReady() { return ok && get(fFont, mc) != null; }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Object get(Field f, Object o) {
        try {
            return f.get(o);
        } catch (Throwable t) {
            return null;
        }
    }
}
