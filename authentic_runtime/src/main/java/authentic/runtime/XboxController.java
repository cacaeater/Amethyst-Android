package authentic.runtime;

import betacompat.lwjgl.input.Keyboard;
import betacompat.lwjgl.input.Mouse;
import betacompat.lwjgl.opengl.Display;
import java.util.List;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWGamepadState;

/**
 * Gamepad for Alpha and Beta, laid out like Minecraft: Xbox 360 Edition.
 *
 * It never calls game code: it presses the same keys and mouse buttons a PC player would,
 * through the LWJGL 2 compatibility layer, so every action is a vanilla action.
 *
 * <pre>
 *  In game                              In menus and inventories
 *  Left stick   move (W A S D)          Left stick / D-pad  jump between buttons and slots
 *  Right stick  look                    Right stick         free pointer
 *  A            jump                    A  select / pick up
 *  B            drop item               X  pick up half (right click)
 *  X, Y         inventory               Y  quick move (shift-click)
 *  RT / LT      mine / use and place    B  back / close
 *  RB / LB      hotbar right / left     LB / RB  scroll
 *  D-pad L / R  hotbar left / right     Start  close
 *  RS click     sneak (toggle)
 *  Back         change camera (F5)
 *  D-pad up     hide HUD (F1)
 *  D-pad down   button prompts on/off
 *  Start        pause
 * </pre>
 */
final class XboxController {
    // GLFW gamepad layout
    static final int A = 0, B = 1, X = 2, Y = 3, LB = 4, RB = 5, BACK = 6, START = 7, GUIDE = 8,
        LTHUMB = 9, RTHUMB = 10, DUP = 11, DRIGHT = 12, DDOWN = 13, DLEFT = 14;
    private static final int LX = 0, LY = 1, RX = 2, RY = 3, LT = 4, RT = 5;

    private static final float MOVE_DEADZONE = 0.24f;
    private static final float LOOK_DEADZONE = 0.12f;
    private static final double LOOK_SPEED = 1300.0;   // "mouse pixels" per second at full tilt; game sensitivity still applies
    private static final long NAV_FIRST_REPEAT = 320_000_000L;
    private static final long NAV_REPEAT = 110_000_000L;

    private final GLFWGamepadState state = GLFWGamepadState.create();
    private final boolean[] cur = new boolean[15];
    private final boolean[] prev = new boolean[15];
    private final float[] axes = new float[6];

    private enum Mode { NONE, GAME, MENU }
    private Mode mode = Mode.NONE;
    private Object lastScreen;
    private boolean connected;
    private long lastNanos;
    private volatile long lastActivityNanos;

    // keys and buttons this class currently holds (so each press gets exactly one release)
    private final boolean[] heldKeys = new boolean[Keyboard.KEYBOARD_SIZE];
    private final boolean[] heldButtons = new boolean[8];
    private boolean sneakToggled;
    private long shiftReleaseAt;
    private boolean menuClickHeld;
    private boolean menuRightHeld;

    // menu navigation
    private int navDir = -1;
    private long navNextAt;
    private volatile GameAccess.Target focused;
    private volatile boolean showPrompts = true;

    private static final Object FREE_MENU = new Object();

    XboxController() {
        // On Amethyst/PojavLauncher this switches the Android side to direct gamepad input, which
        // turns off its own stick-to-mouse emulation so presses are not handled twice. Elsewhere
        // (the Xbox shim, desktop GLFW) it only answers whether a pad is present.
        try {
            GLFW.glfwJoystickIsGamepad(GLFW.GLFW_JOYSTICK_1);
        } catch (Throwable t) {
            BetaLog.warn("gamepad direct input unavailable: " + t);
        }
    }

    boolean inMenu() { return mode == Mode.MENU; }
    boolean inGame() { return mode == Mode.GAME; }
    boolean promptsEnabled() { return showPrompts; }
    GameAccess.Target focused() { return focused; }

    boolean recentlyActive() {
        return connected && System.nanoTime() - lastActivityNanos < 20_000_000_000L;
    }

    void poll() {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 1.0 / 60.0 : Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;

        if (shiftReleaseAt != 0 && now >= shiftReleaseAt) {
            shiftReleaseAt = 0;
            setKey(Keyboard.KEY_LSHIFT, sneakToggled && mode == Mode.GAME);
        }

        if (!GLFW.glfwGetGamepadState(GLFW.GLFW_JOYSTICK_1, state)) {
            if (connected) {
                connected = false;
                releaseAll();
            }
            return;
        }
        connected = true;
        boolean activity = false;
        for (int i = 0; i < cur.length; i++) {
            cur[i] = state.buttons(i) != 0;
            activity |= cur[i];
        }
        for (int i = 0; i < axes.length; i++) axes[i] = state.axes(i);
        activity |= Math.abs(axes[LX]) > 0.3f || Math.abs(axes[LY]) > 0.3f || Math.abs(axes[RX]) > 0.3f
            || Math.abs(axes[RY]) > 0.3f || axes[LT] > 0f || axes[RT] > 0f;
        if (activity) lastActivityNanos = now;

        // Every Alpha/Beta version grabs the mouse exactly while you are playing and releases it for
        // any menu, so the grab state tells game from menu without knowing the version's classes.
        Mode m = Mouse.isGrabbed() ? Mode.GAME : (Display.isCreated() ? Mode.MENU : Mode.NONE);
        Object screen = GameAccess.ready() ? GameAccess.screen() : (m == Mode.MENU ? FREE_MENU : null);
        if (m != mode) {
            releaseAll();
            mode = m;
        }
        if (screen != lastScreen) {
            lastScreen = screen;
            onScreenOpened(screen);
        }

        if (mode == Mode.GAME) game(dt);
        else if (mode == Mode.MENU) menu(screen, dt, now);

        System.arraycopy(cur, 0, prev, 0, cur.length);
    }

    // ---- gameplay ------------------------------------------------------------------------------

    private void game(double dt) {
        float lx = deadzone(axes[LX], MOVE_DEADZONE);
        float ly = deadzone(axes[LY], MOVE_DEADZONE);
        setKey(Keyboard.KEY_W, ly < -0.35f);
        setKey(Keyboard.KEY_S, ly > 0.35f);
        setKey(Keyboard.KEY_A, lx < -0.35f);
        setKey(Keyboard.KEY_D, lx > 0.35f);
        setKey(Keyboard.KEY_SPACE, cur[A]);

        // triggers rest at -1 in GLFW
        setButton(0, axes[RT] > 0.0f);
        setButton(1, axes[LT] > 0.0f);

        if (pressed(B)) Keyboard.tap(Keyboard.KEY_Q);
        if (pressed(X) || pressed(Y)) Keyboard.tap(Keyboard.KEY_E);
        if (pressed(LB) || pressed(DLEFT)) Mouse.injectWheel(120);
        if (pressed(RB) || pressed(DRIGHT)) Mouse.injectWheel(-120);
        if (pressed(RTHUMB)) {
            sneakToggled = !sneakToggled;
            setKey(Keyboard.KEY_LSHIFT, sneakToggled);
        }
        if (pressed(BACK)) Keyboard.tap(Keyboard.KEY_F5);
        if (pressed(DUP)) Keyboard.tap(Keyboard.KEY_F1);
        if (pressed(DDOWN)) showPrompts = !showPrompts;
        if (pressed(START)) Keyboard.tap(Keyboard.KEY_ESCAPE);

        float rx = deadzone(axes[RX], LOOK_DEADZONE);
        float ry = deadzone(axes[RY], LOOK_DEADZONE);
        if (rx != 0f || ry != 0f) {
            // squared response: fine aim near the centre, fast turns at the edge
            double vx = rx * Math.abs(rx) * LOOK_SPEED * dt;
            double vy = ry * Math.abs(ry) * LOOK_SPEED * dt;
            Mouse.injectMove(vx, -vy);
        }
    }

    // ---- menus ---------------------------------------------------------------------------------

    private void onScreenOpened(Object screen) {
        focused = null;
        navDir = -1;
        if (screen == null || screen == FREE_MENU) return;
        List<GameAccess.Target> targets = GameAccess.targets(screen);
        if (targets.isEmpty()) {
            Mouse.setVirtualPosition(Display.getWidth() / 2.0, Display.getHeight() / 2.0);
            return;
        }
        GameAccess.Target start = null;
        if (GameAccess.isContainer(screen)) {
            // like the 360 inventory: start on a slot near the middle of the window
            start = nearest(targets, Display.getWidth() / 2.0, Display.getHeight() / 2.0, GameAccess.Kind.SLOT);
        }
        if (start == null) {
            for (GameAccess.Target t : targets) {
                if (t.kind == GameAccess.Kind.BUTTON && (start == null || t.cy < start.cy - 1
                        || (Math.abs(t.cy - start.cy) <= 1 && t.cx < start.cx))) {
                    start = t;
                }
            }
        }
        focus(start != null ? start : targets.get(0));
    }

    private void menu(Object screen, double dt, long now) {
        List<GameAccess.Target> targets = GameAccess.targets(screen);

        // right stick: free pointer, for sliders and lists
        float rx = deadzone(axes[RX], LOOK_DEADZONE);
        float ry = deadzone(axes[RY], LOOK_DEADZONE);
        boolean freeLeft = targets.isEmpty();
        float lx = deadzone(axes[LX], MOVE_DEADZONE);
        float ly = deadzone(axes[LY], MOVE_DEADZONE);
        if (freeLeft) {
            rx = Math.abs(lx) > Math.abs(rx) ? lx : rx;
            ry = Math.abs(ly) > Math.abs(ry) ? ly : ry;
        }
        if (rx != 0f || ry != 0f) {
            double speed = Display.getHeight() * 1.1 * dt;
            Mouse.setVirtualPosition(Mouse.virtualX() + rx * Math.abs(rx) * speed,
                Mouse.virtualY() + ry * Math.abs(ry) * speed);
            focused = null;
        }

        // left stick / D-pad: hop between targets, with key-repeat timing
        if (!targets.isEmpty()) {
            int dir = -1;
            if (cur[DUP]) dir = 0;
            else if (cur[DDOWN]) dir = 1;
            else if (cur[DLEFT]) dir = 2;
            else if (cur[DRIGHT]) dir = 3;
            else if (Math.abs(ly) > 0.5f && Math.abs(ly) >= Math.abs(lx)) dir = ly < 0 ? 0 : 1;
            else if (Math.abs(lx) > 0.5f) dir = lx < 0 ? 2 : 3;
            if (dir < 0) {
                navDir = -1;
            } else if (dir != navDir) {
                navDir = dir;
                navNextAt = now + NAV_FIRST_REPEAT;
                step(targets, dir);
            } else if (now >= navNextAt) {
                navNextAt = now + NAV_REPEAT;
                step(targets, dir);
            }
            // keep the pointer glued to its target if the layout moved (resize, list refresh)
            GameAccess.Target f = focused;
            if (f != null) {
                GameAccess.Target again = nearest(targets, f.cx, f.cy, f.kind);
                if (again != null && Math.abs(again.cx - f.cx) + Math.abs(again.cy - f.cy) < Math.max(f.halfW, 4)) {
                    focus(again);
                }
            }
        }

        // A = left click, X = right click: edge-triggered so a held jump doesn't click on open
        if (pressed(A)) { Mouse.injectButton(0, true); menuClickHeld = true; }
        if (menuClickHeld && !cur[A]) { Mouse.injectButton(0, false); menuClickHeld = false; }
        if (pressed(X)) { Mouse.injectButton(1, true); menuRightHeld = true; }
        if (menuRightHeld && !cur[X]) { Mouse.injectButton(1, false); menuRightHeld = false; }

        // Y = shift-click. Shift is a held-key check in the game, so keep it down past the next tick.
        if (pressed(Y)) {
            setKey(Keyboard.KEY_LSHIFT, true);
            Mouse.injectButton(0, true);
            Mouse.injectButton(0, false);
            shiftReleaseAt = now + 150_000_000L;
        }

        if (pressed(B) || pressed(START)) Keyboard.tap(Keyboard.KEY_ESCAPE);
        if (pressed(LB)) Mouse.injectWheel(120);
        if (pressed(RB)) Mouse.injectWheel(-120);
    }

    private void step(List<GameAccess.Target> targets, int dir) {
        double fx = Mouse.virtualX();
        double fy = Mouse.virtualY();
        GameAccess.Target best = null;
        double bestScore = Double.MAX_VALUE;
        for (GameAccess.Target t : targets) {
            double dx = t.cx - fx;
            double dy = t.cy - fy;
            double along;
            double across;
            switch (dir) {
                case 0: along = -dy; across = Math.abs(dx); break;
                case 1: along = dy; across = Math.abs(dx); break;
                case 2: along = -dx; across = Math.abs(dy); break;
                default: along = dx; across = Math.abs(dy); break;
            }
            if (along < 4) continue;
            double score = along + across * 2.5;
            if (score < bestScore) {
                bestScore = score;
                best = t;
            }
        }
        if (best != null) focus(best);
    }

    private void focus(GameAccess.Target t) {
        focused = t;
        Mouse.setVirtualPosition(t.cx, t.cy);
    }

    private static GameAccess.Target nearest(List<GameAccess.Target> targets, double x, double y, GameAccess.Kind kind) {
        GameAccess.Target best = null;
        double bd = Double.MAX_VALUE;
        for (GameAccess.Target t : targets) {
            if (kind != null && t.kind != kind) continue;
            double d = (t.cx - x) * (t.cx - x) + (t.cy - y) * (t.cy - y);
            if (d < bd) {
                bd = d;
                best = t;
            }
        }
        return best;
    }

    // ---- helpers -------------------------------------------------------------------------------

    private boolean pressed(int b) { return cur[b] && !prev[b]; }

    private void setKey(int key, boolean down) {
        if (heldKeys[key] == down) return;
        heldKeys[key] = down;
        Keyboard.inject(key, down);
    }

    private void setButton(int b, boolean down) {
        if (heldButtons[b] == down) return;
        heldButtons[b] = down;
        Mouse.injectButton(b, down);
    }

    private void releaseAll() {
        for (int k = 0; k < heldKeys.length; k++) if (heldKeys[k]) setKey(k, false);
        for (int b = 0; b < heldButtons.length; b++) if (heldButtons[b]) setButton(b, false);
        if (menuClickHeld) { Mouse.injectButton(0, false); menuClickHeld = false; }
        if (menuRightHeld) { Mouse.injectButton(1, false); menuRightHeld = false; }
        sneakToggled = false;
        shiftReleaseAt = 0;
    }

    private static float deadzone(float v, float dz) {
        float a = Math.abs(v);
        if (a < dz) return 0f;
        return Math.signum(v) * Math.min(1f, (a - dz) / (1f - dz));
    }
}
