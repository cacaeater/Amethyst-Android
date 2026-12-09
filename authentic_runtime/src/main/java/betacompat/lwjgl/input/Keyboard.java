package betacompat.lwjgl.input;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;

/**
 * LWJGL 2 Keyboard on GLFW. Key codes are LWJGL 2 (DirectInput) codes, which is what
 * Beta 1.7.3 stores in options.txt, so GLFW keys are translated on the way in.
 *
 * Two sources feed it: a physical keyboard through the GLFW callbacks, and the Xbox
 * controller through {@link #inject}. isKeyDown is true if either holds the key.
 */
public final class Keyboard {
    public static final int CHAR_NONE = 0;
    public static final int KEY_NONE = 0;
    public static final int KEY_ESCAPE = 1, KEY_1 = 2, KEY_2 = 3, KEY_3 = 4, KEY_4 = 5, KEY_5 = 6, KEY_6 = 7,
        KEY_7 = 8, KEY_8 = 9, KEY_9 = 10, KEY_0 = 11, KEY_MINUS = 12, KEY_EQUALS = 13, KEY_BACK = 14, KEY_TAB = 15,
        KEY_Q = 16, KEY_W = 17, KEY_E = 18, KEY_R = 19, KEY_T = 20, KEY_Y = 21, KEY_U = 22, KEY_I = 23, KEY_O = 24,
        KEY_P = 25, KEY_LBRACKET = 26, KEY_RBRACKET = 27, KEY_RETURN = 28, KEY_LCONTROL = 29, KEY_A = 30, KEY_S = 31,
        KEY_D = 32, KEY_F = 33, KEY_G = 34, KEY_H = 35, KEY_J = 36, KEY_K = 37, KEY_L = 38, KEY_SEMICOLON = 39,
        KEY_APOSTROPHE = 40, KEY_GRAVE = 41, KEY_LSHIFT = 42, KEY_BACKSLASH = 43, KEY_Z = 44, KEY_X = 45, KEY_C = 46,
        KEY_V = 47, KEY_B = 48, KEY_N = 49, KEY_M = 50, KEY_COMMA = 51, KEY_PERIOD = 52, KEY_SLASH = 53,
        KEY_RSHIFT = 54, KEY_MULTIPLY = 55, KEY_LMENU = 56, KEY_SPACE = 57, KEY_CAPITAL = 58, KEY_F1 = 59,
        KEY_F2 = 60, KEY_F3 = 61, KEY_F4 = 62, KEY_F5 = 63, KEY_F6 = 64, KEY_F7 = 65, KEY_F8 = 66, KEY_F9 = 67,
        KEY_F10 = 68, KEY_NUMLOCK = 69, KEY_SCROLL = 70, KEY_NUMPAD7 = 71, KEY_NUMPAD8 = 72, KEY_NUMPAD9 = 73,
        KEY_SUBTRACT = 74, KEY_NUMPAD4 = 75, KEY_NUMPAD5 = 76, KEY_NUMPAD6 = 77, KEY_ADD = 78, KEY_NUMPAD1 = 79,
        KEY_NUMPAD2 = 80, KEY_NUMPAD3 = 81, KEY_NUMPAD0 = 82, KEY_DECIMAL = 83, KEY_F11 = 87, KEY_F12 = 88,
        KEY_NUMPADEQUALS = 141, KEY_NUMPADENTER = 156, KEY_RCONTROL = 157, KEY_DIVIDE = 181, KEY_RMENU = 184,
        KEY_PAUSE = 197, KEY_HOME = 199, KEY_UP = 200, KEY_PRIOR = 201, KEY_LEFT = 203, KEY_RIGHT = 205,
        KEY_END = 207, KEY_DOWN = 208, KEY_NEXT = 209, KEY_INSERT = 210, KEY_DELETE = 211, KEY_LMETA = 219,
        KEY_RMETA = 220;
    public static final int KEYBOARD_SIZE = 256;

    private static final String[] NAMES = new String[KEYBOARD_SIZE];
    private static final boolean[] physical = new boolean[KEYBOARD_SIZE];
    private static final int[] virtualHolds = new int[KEYBOARD_SIZE];
    private static final ArrayDeque<int[]> queue = new ArrayDeque<>();
    private static final int MAX_QUEUE = 256;

    private static int[] current;            // {key, state, char}
    private static int[] lastQueuedPress;    // so a following char callback can attach to its key
    private static boolean repeatEvents;
    private static boolean created;

    static {
        for (Field f : Keyboard.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == int.class && f.getName().startsWith("KEY_")
                    && !f.getName().equals("KEY_NONE")) {
                try {
                    int code = f.getInt(null);
                    if (code > 0 && code < KEYBOARD_SIZE && NAMES[code] == null) NAMES[code] = f.getName().substring(4);
                } catch (IllegalAccessException ignored) { }
            }
        }
    }

    private Keyboard() { }

    public static void create() { created = true; }
    public static boolean isCreated() { return created; }
    public static void destroy() { created = false; synchronized (queue) { queue.clear(); } }
    public static void enableRepeatEvents(boolean enable) { repeatEvents = enable; }
    public static boolean areRepeatEventsEnabled() { return repeatEvents; }

    public static String getKeyName(int key) {
        if (key <= 0 || key >= KEYBOARD_SIZE) return "NONE";
        String n = NAMES[key];
        return n != null ? n : "#" + key;
    }

    public static int getKeyIndex(String name) {
        for (int i = 1; i < KEYBOARD_SIZE; i++) if (name.equals(NAMES[i])) return i;
        return KEY_NONE;
    }

    public static boolean isKeyDown(int key) {
        if (key <= 0 || key >= KEYBOARD_SIZE) return false;
        return physical[key] || virtualHolds[key] > 0;
    }

    public static boolean next() {
        synchronized (queue) {
            current = queue.poll();
            if (current == lastQueuedPress) lastQueuedPress = null;
            return current != null;
        }
    }

    public static int getEventKey() { return current == null ? KEY_NONE : current[0]; }
    public static boolean getEventKeyState() { return current != null && current[1] != 0; }
    public static char getEventCharacter() { return current == null ? 0 : (char) current[2]; }
    public static int getNumKeyboardEvents() { synchronized (queue) { return queue.size(); } }

    // ---- sources -------------------------------------------------------------------------

    /** Controller input: press or release an LWJGL 2 key code. Presses nest, so two sources can hold one key. */
    public static void inject(int key, boolean down) {
        if (key <= 0 || key >= KEYBOARD_SIZE) return;
        boolean before = isKeyDown(key);
        virtualHolds[key] = down ? virtualHolds[key] + 1 : Math.max(0, virtualHolds[key] - 1);
        boolean after = isKeyDown(key);
        if (before != after) push(key, after, 0);
    }

    /** Press and release in one go, for toggles like Escape, E or F5. */
    public static void tap(int key) {
        push(key, true, 0);
        push(key, false, 0);
    }

    /** Typed character without a key (used for future on-screen text entry). */
    public static void injectChar(char c) { push(KEY_NONE, true, c); }

    /** Release everything the controller is holding (focus loss, controller unplugged, menu switch). */
    public static void releaseVirtual() {
        for (int k = 1; k < KEYBOARD_SIZE; k++) {
            if (virtualHolds[k] > 0) {
                virtualHolds[k] = 0;
                if (!physical[k]) push(k, false, 0);
            }
        }
    }

    static void onGlfwKey(int glfwKey, int action) {
        int key = translate(glfwKey);
        if (key == KEY_NONE) return;
        if (action == 2) { // GLFW_REPEAT
            if (repeatEvents) push(key, true, 0);
            return;
        }
        boolean down = action == 1;
        boolean before = isKeyDown(key);
        physical[key] = down;
        if (before != isKeyDown(key) || down) push(key, down, 0);
    }

    static void onGlfwChar(int codepoint) {
        if (codepoint <= 0 || codepoint > 0xFFFF) return;
        synchronized (queue) {
            if (lastQueuedPress != null && lastQueuedPress[2] == 0) {
                lastQueuedPress[2] = codepoint;
                lastQueuedPress = null;
                return;
            }
        }
        push(KEY_NONE, true, codepoint);
    }

    static void releasePhysical() {
        for (int k = 1; k < KEYBOARD_SIZE; k++) {
            if (physical[k]) {
                physical[k] = false;
                if (virtualHolds[k] == 0) push(k, false, 0);
            }
        }
    }

    private static void push(int key, boolean down, int ch) {
        int[] ev = {key, down ? 1 : 0, ch};
        synchronized (queue) {
            if (queue.size() >= MAX_QUEUE) queue.poll();
            queue.add(ev);
            lastQueuedPress = (down && key != KEY_NONE) ? ev : null;
        }
    }

    /** GLFW key -> LWJGL 2 key. */
    static int translate(int k) {
        if (k >= 65 && k <= 90) return LETTERS[k - 65];
        if (k >= 49 && k <= 57) return KEY_1 + (k - 49);
        if (k >= 290 && k <= 299) return KEY_F1 + (k - 290);
        switch (k) {
            case 48: return KEY_0;
            case 32: return KEY_SPACE;
            case 39: return KEY_APOSTROPHE;
            case 44: return KEY_COMMA;
            case 45: return KEY_MINUS;
            case 46: return KEY_PERIOD;
            case 47: return KEY_SLASH;
            case 59: return KEY_SEMICOLON;
            case 61: return KEY_EQUALS;
            case 91: return KEY_LBRACKET;
            case 92: return KEY_BACKSLASH;
            case 93: return KEY_RBRACKET;
            case 96: return KEY_GRAVE;
            case 256: return KEY_ESCAPE;
            case 257: return KEY_RETURN;
            case 258: return KEY_TAB;
            case 259: return KEY_BACK;
            case 260: return KEY_INSERT;
            case 261: return KEY_DELETE;
            case 262: return KEY_RIGHT;
            case 263: return KEY_LEFT;
            case 264: return KEY_DOWN;
            case 265: return KEY_UP;
            case 266: return KEY_PRIOR;
            case 267: return KEY_NEXT;
            case 268: return KEY_HOME;
            case 269: return KEY_END;
            case 280: return KEY_CAPITAL;
            case 281: return KEY_SCROLL;
            case 282: return KEY_NUMLOCK;
            case 284: return KEY_PAUSE;
            case 300: return KEY_F11;
            case 301: return KEY_F12;
            case 320: return KEY_NUMPAD0;
            case 321: return KEY_NUMPAD1;
            case 322: return KEY_NUMPAD2;
            case 323: return KEY_NUMPAD3;
            case 324: return KEY_NUMPAD4;
            case 325: return KEY_NUMPAD5;
            case 326: return KEY_NUMPAD6;
            case 327: return KEY_NUMPAD7;
            case 328: return KEY_NUMPAD8;
            case 329: return KEY_NUMPAD9;
            case 330: return KEY_DECIMAL;
            case 331: return KEY_DIVIDE;
            case 332: return KEY_MULTIPLY;
            case 333: return KEY_SUBTRACT;
            case 334: return KEY_ADD;
            case 335: return KEY_NUMPADENTER;
            case 336: return KEY_NUMPADEQUALS;
            case 340: return KEY_LSHIFT;
            case 341: return KEY_LCONTROL;
            case 342: return KEY_LMENU;
            case 343: return KEY_LMETA;
            case 344: return KEY_RSHIFT;
            case 345: return KEY_RCONTROL;
            case 346: return KEY_RMENU;
            case 347: return KEY_RMETA;
            default: return KEY_NONE;
        }
    }

    private static final int[] LETTERS = {
        KEY_A, KEY_B, KEY_C, KEY_D, KEY_E, KEY_F, KEY_G, KEY_H, KEY_I, KEY_J, KEY_K, KEY_L, KEY_M,
        KEY_N, KEY_O, KEY_P, KEY_Q, KEY_R, KEY_S, KEY_T, KEY_U, KEY_V, KEY_W, KEY_X, KEY_Y, KEY_Z
    };
}
