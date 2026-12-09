package betacompat.lwjgl.util.glu;

import org.lwjgl.opengl.GL11;

public final class GLU {
    private GLU() { }

    /** Same projection as the LWJGL 2 software GLU, expressed as a frustum. */
    public static void gluPerspective(float fovy, float aspect, float zNear, float zFar) {
        double top = zNear * Math.tan(Math.toRadians(fovy) / 2.0);
        double right = top * aspect;
        GL11.glFrustum(-right, right, -top, top, zNear, zFar);
    }

    public static String gluErrorString(int code) {
        switch (code) {
            case 0: return "No error";
            case 0x0500: return "Invalid enum";
            case 0x0501: return "Invalid value";
            case 0x0502: return "Invalid operation";
            case 0x0503: return "Stack overflow";
            case 0x0504: return "Stack underflow";
            case 0x0505: return "Out of memory";
            case 0x0506: return "Invalid framebuffer operation";
            default: return "Unknown error 0x" + Integer.toHexString(code);
        }
    }
}
