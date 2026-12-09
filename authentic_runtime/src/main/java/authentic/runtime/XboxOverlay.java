package authentic.runtime;

import betacompat.lwjgl.input.Mouse;
import betacompat.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

/**
 * Draws controller help on top of each finished frame, in the game's own font and GUI scale.
 * What appears depends on {@link ControllerStyle}; the XBOX360 style draws:
 *  - Xbox 360 Edition-style button prompts (coloured A/B/X/Y balls, grey bumper/trigger tabs)
 *    in the bottom-right safe area;
 *  - a highlight frame around the selected inventory slot;
 *  - a small pointer when the right stick is driving a free cursor.
 * Everything appears only while a controller is in use, so mouse and keyboard play looks vanilla.
 */
final class XboxOverlay {
    private static final int GL_ALL_ATTRIB_BITS = 0x000FFFFF;
    private static final int GL_PROJECTION = 0x1701, GL_MODELVIEW = 0x1700;
    private static final int GL_DEPTH_TEST = 0x0B71, GL_LIGHTING = 0x0B50, GL_FOG = 0x0B60, GL_CULL_FACE = 0x0B44,
        GL_TEXTURE_2D = 0x0DE1, GL_BLEND = 0x0BE2, GL_ALPHA_TEST = 0x0BC0;
    private static final int GL_SRC_ALPHA = 0x0302, GL_ONE_MINUS_SRC_ALPHA = 0x0303;
    private static final int GL_TRIANGLE_FAN = 0x0006, GL_QUADS = 0x0007, GL_TRIANGLES = 0x0004;

    // Xbox 360 face-button colours
    private static final int GREEN = 0x5DB83A, RED = 0xD9352B, BLUE = 0x2F6FDB, YELLOW = 0xF2C230;

    private final XboxController pad;
    private final ControllerStyle style;
    private int failures;

    XboxOverlay(XboxController pad, ControllerStyle style) {
        this.pad = pad;
        this.style = style;
    }

    void draw() {
        if (failures > 3 || !pad.recentlyActive()) return;
        boolean menu = pad.inMenu();
        boolean game = pad.inGame();
        if (!menu && !game) return;
        boolean layout = GameAccess.ready() && GameAccess.fontReady();
        if (style == ControllerStyle.VANILLA || !layout) {
            if (menu) drawFramebufferPointer();
            return;
        }

        Object screen = GameAccess.screen();
        if (game && !pad.promptsEnabled()) return;
        int[] gui = GameAccess.guiSize(screen);
        if (gui == null) return;
        int gw = gui[0];
        int gh = gui[1];
        double sx = (double) gw / Math.max(1, Display.getWidth());
        double sy = (double) gh / Math.max(1, Display.getHeight());

        begin(gw, gh);
        try {
            if (menu) {
                GameAccess.Target f = pad.focused();
                if (style == ControllerStyle.XBOX360 && f != null && f.kind == GameAccess.Kind.SLOT) {
                    drawSlotFrame(f.cx * sx, f.cy * sy, f.halfW * sx);
                } else if (f == null || style == ControllerStyle.SUBTLE) {
                    drawPointer(Mouse.virtualX() * sx, Mouse.virtualY() * sy, 1.0);
                }
                if (GameAccess.isContainer(screen)) {
                    drawPrompts(gw, gh, new Object[][] {
                        { "A", GREEN, "Pick Up" }, { "X", BLUE, "Half" }, { "Y", YELLOW, "Quick Move" }, { "B", RED, "Exit" } });
                } else {
                    drawPrompts(gw, gh, new Object[][] { { "A", GREEN, "Select" }, { "B", RED, "Back" } });
                }
            } else {
                // keep clear of the hotbar (182 wide, centred); fall back to the top-right corner if it would overlap
                Object[][] items = { { "RT", null, "Mine" }, { "LT", null, "Use" }, { "Y", YELLOW, "Inventory" } };
                int width = promptWidth(items);
                boolean roomBottom = (gw - 182) / 2 >= width + 12;
                if (roomBottom) drawPrompts(gw, gh, items);
                else drawPromptsAt(gw - 8 - width, 8, items);
            }
            failures = 0;
        } catch (Throwable t) {
            failures++;
            BetaLog.error("overlay draw failed", t);
        } finally {
            end();
        }
    }

    /** Works for every version: framebuffer coordinates, sized like the game's GUI scale. */
    private void drawFramebufferPointer() {
        int w = Math.max(1, Display.getWidth());
        int h = Math.max(1, Display.getHeight());
        double scale = Math.max(1.0, Math.floor(Math.min(w / 320.0, h / 240.0)));
        begin(w, h);
        try {
            drawPointer(Mouse.virtualX(), Mouse.virtualY(), scale);
            failures = 0;
        } catch (Throwable t) {
            failures++;
            BetaLog.error("pointer draw failed", t);
        } finally {
            end();
        }
    }

    private static void begin(int w, int h) {
        GL11.glPushAttrib(GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0, w, h, 0, 1000, 3000);
        GL11.glMatrixMode(GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glTranslatef(0f, 0f, -2000f);
        GL11.glViewport(0, 0, Display.getWidth(), Display.getHeight());
        GL11.glDisable(GL_DEPTH_TEST);
        GL11.glDisable(GL_LIGHTING);
        GL11.glDisable(GL_FOG);
        GL11.glDisable(GL_CULL_FACE);
        GL11.glDisable(GL_ALPHA_TEST);
        GL11.glEnable(GL_BLEND);
        GL11.glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
    }

    private static void end() {
        GL11.glMatrixMode(GL_MODELVIEW);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL_PROJECTION);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL_MODELVIEW);
        GL11.glPopAttrib();
    }

    private void drawPrompts(int gw, int gh, Object[][] items) {
        int width = promptWidth(items);
        // 360-style title-safe margin
        int x = gw - (int) (gw * 0.05) - width;
        int y = gh - (int) (gh * 0.05) - 10;
        drawPromptsAt(Math.max(4, x), y, items);
    }

    private static int promptWidth(Object[][] items) {
        int w = 0;
        for (Object[] it : items) w += glyphWidth((String) it[0]) + 3 + GameAccess.textWidth((String) it[2]) + 8;
        return w - 8;
    }

    private void drawPromptsAt(int x, int y, Object[][] items) {
        for (Object[] it : items) {
            String button = (String) it[0];
            Integer colour = (Integer) it[1];
            String label = (String) it[2];
            int gwid = glyphWidth(button);
            if (colour != null) drawFaceButton(x + 5, y + 4, button, style == ControllerStyle.SUBTLE ? 0x555555 : colour);
            else drawShoulder(x, y - 1, gwid, button);
            x += gwid + 3;
            text(label, x, y, 0xFFFFFF);
            x += GameAccess.textWidth(label) + 8;
        }
    }

    private static int glyphWidth(String button) {
        return button.length() == 1 ? 10 : GameAccess.textWidth(button) + 6;
    }

    /** Glossy coloured ball with a white letter, like the 360 face buttons. */
    private void drawFaceButton(double cx, double cy, String letter, int rgb) {
        untextured();
        circle(cx, cy, 5.6, 0x000000, 0.55f);
        circle(cx, cy, 5.0, rgb, 1f);
        circle(cx - 1.2, cy - 1.6, 2.4, 0xFFFFFF, 0.25f);
        textured();
        text(letter, (int) Math.round(cx - GameAccess.textWidth(letter) / 2.0 + 0.5), (int) Math.round(cy - 3.5), 0xFFFFFF);
    }

    /** Dark grey tab for LB/RB/LT/RT. */
    private void drawShoulder(int x, int y, int w, String label) {
        untextured();
        rect(x - 0.5, y - 0.5, x + w + 0.5, y + 10.5, 0x000000, 0.6f);
        rect(x, y, x + w, y + 10, 0x3A3A3A, 1f);
        rect(x, y, x + w, y + 1, 0x7A7A7A, 1f);
        textured();
        text(label, x + 3, y + 1, 0xE0E0E0);
    }

    /** Bright frame around the selected slot (the 360 inventory's white highlight). */
    private void drawSlotFrame(double cx, double cy, double half) {
        untextured();
        double h = half + 1.5;
        double t = 1.0;
        int c = 0xFFFFFF;
        rect(cx - h, cy - h, cx + h, cy - h + t, c, 0.95f);
        rect(cx - h, cy + h - t, cx + h, cy + h, c, 0.95f);
        rect(cx - h, cy - h, cx - h + t, cy + h, c, 0.95f);
        rect(cx + h - t, cy - h, cx + h, cy + h, c, 0.95f);
        textured();
    }

    /** Plain white arrow with a dark outline, like a desktop cursor. */
    private void drawPointer(double x, double y, double k) {
        untextured();
        GL11.glColor4f(0f, 0f, 0f, 0.8f);
        GL11.glBegin(GL_TRIANGLES);
        GL11.glVertex2f((float) (x - 1 * k), (float) (y - 1.5 * k));
        GL11.glVertex2f((float) (x - 1 * k), (float) (y + 11 * k));
        GL11.glVertex2f((float) (x + 8.5 * k), (float) (y + 7.5 * k));
        GL11.glEnd();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GL11.glBegin(GL_TRIANGLES);
        GL11.glVertex2f((float) x, (float) y);
        GL11.glVertex2f((float) x, (float) (y + 9 * k));
        GL11.glVertex2f((float) (x + 6.5 * k), (float) (y + 6.5 * k));
        GL11.glEnd();
        textured();
    }

    private static void untextured() {
        GL11.glDisable(GL_TEXTURE_2D);
    }

    private static void textured() {
        GL11.glEnable(GL_TEXTURE_2D);
        GL11.glColor4f(1f, 1f, 1f, 1f);
    }

    private static void text(String s, int x, int y, int rgb) {
        GL11.glEnable(GL_TEXTURE_2D);
        GameAccess.drawText(s, x, y, rgb);
    }

    private static void circle(double cx, double cy, double r, int rgb, float alpha) {
        color(rgb, alpha);
        GL11.glBegin(GL_TRIANGLE_FAN);
        GL11.glVertex2f((float) cx, (float) cy);
        for (int i = 0; i <= 20; i++) {
            double a = i * Math.PI * 2 / 20;
            GL11.glVertex2f((float) (cx + Math.cos(a) * r), (float) (cy + Math.sin(a) * r));
        }
        GL11.glEnd();
    }

    private static void rect(double x0, double y0, double x1, double y1, int rgb, float alpha) {
        color(rgb, alpha);
        GL11.glBegin(GL_QUADS);
        GL11.glVertex2f((float) x0, (float) y0);
        GL11.glVertex2f((float) x0, (float) y1);
        GL11.glVertex2f((float) x1, (float) y1);
        GL11.glVertex2f((float) x1, (float) y0);
        GL11.glEnd();
    }

    private static void color(int rgb, float alpha) {
        GL11.glColor4f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, alpha);
    }
}
