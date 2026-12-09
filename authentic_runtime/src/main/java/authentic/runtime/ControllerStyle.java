package authentic.runtime;

/**
 * How controller play is drawn, chosen by the launcher with -Dauthentic.controllerStyle=...
 *  VANILLA  only a plain arrow pointer in menus; the game's own hover highlights do the rest.
 *           Looks exactly like the PC version. (default)
 *  SUBTLE   VANILLA plus small grey button prompts in the game's own font.
 *  XBOX360  coloured A/B/X/Y prompts and a white slot frame, like Minecraft: Xbox 360 Edition.
 * Prompts need a menu layout for the version (see GameAccess); without one, every style
 * falls back to the pointer.
 */
enum ControllerStyle {
    VANILLA, SUBTLE, XBOX360;

    static ControllerStyle fromProperty() {
        String v = System.getProperty("authentic.controllerStyle", "vanilla").trim().toUpperCase(java.util.Locale.ROOT);
        for (ControllerStyle s : values()) if (s.name().equals(v)) return s;
        return VANILLA;
    }
}
