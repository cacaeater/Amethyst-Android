package betacompat.lwjgl.opengl;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * The LWJGL 2 GL11 entry points Beta 1.7.3 calls, forwarded to LWJGL 3.
 * Most are 1:1; the renamed ones (glFog -> glFogfv, glLight -> glLightfv, ...) and
 * the LWJGL 2 pointer overloads without a type argument are translated here.
 * Constants are inlined by javac in the game, so none are needed.
 */
public final class GL11 {
    private static final int GL_BYTE = 0x1400;
    private static final int GL_UNSIGNED_BYTE = 0x1401;
    private static final int GL_FLOAT = 0x1406;

    private GL11() { }

    public static void glAlphaFunc(int func, float ref) { org.lwjgl.opengl.GL11.glAlphaFunc(func, ref); }
    public static void glBindTexture(int target, int tex) { org.lwjgl.opengl.GL11.glBindTexture(target, tex); }
    public static void glBlendFunc(int s, int d) { org.lwjgl.opengl.GL11.glBlendFunc(s, d); }
    public static void glCallList(int list) { org.lwjgl.opengl.GL11.glCallList(list); }
    public static void glCallLists(IntBuffer lists) { org.lwjgl.opengl.GL11.glCallLists(lists); }
    public static void glClear(int mask) { org.lwjgl.opengl.GL11.glClear(mask); }
    public static void glClearColor(float r, float g, float b, float a) { org.lwjgl.opengl.GL11.glClearColor(r, g, b, a); }
    public static void glClearDepth(double d) { org.lwjgl.opengl.GL11.glClearDepth(d); }
    public static void glColor3f(float r, float g, float b) { org.lwjgl.opengl.GL11.glColor3f(r, g, b); }
    public static void glColor4f(float r, float g, float b, float a) { org.lwjgl.opengl.GL11.glColor4f(r, g, b, a); }
    public static void glColorMask(boolean r, boolean g, boolean b, boolean a) { org.lwjgl.opengl.GL11.glColorMask(r, g, b, a); }
    public static void glColorMaterial(int face, int mode) { org.lwjgl.opengl.GL11.glColorMaterial(face, mode); }
    public static void glColorPointer(int size, int type, int stride, long offset) { org.lwjgl.opengl.GL11.glColorPointer(size, type, stride, offset); }
    public static void glColorPointer(int size, boolean unsigned, int stride, ByteBuffer ptr) {
        org.lwjgl.opengl.GL11.glColorPointer(size, unsigned ? GL_UNSIGNED_BYTE : GL_BYTE, stride, ptr);
    }
    public static void glCullFace(int mode) { org.lwjgl.opengl.GL11.glCullFace(mode); }
    public static void glDeleteLists(int list, int range) { org.lwjgl.opengl.GL11.glDeleteLists(list, range); }
    public static void glDeleteTextures(IntBuffer tex) { org.lwjgl.opengl.GL11.glDeleteTextures(tex); }
    public static void glDepthFunc(int func) { org.lwjgl.opengl.GL11.glDepthFunc(func); }
    public static void glDepthMask(boolean flag) { org.lwjgl.opengl.GL11.glDepthMask(flag); }
    public static void glDisable(int cap) { org.lwjgl.opengl.GL11.glDisable(cap); }
    public static void glDisableClientState(int cap) { org.lwjgl.opengl.GL11.glDisableClientState(cap); }
    public static void glDrawArrays(int mode, int first, int count) { org.lwjgl.opengl.GL11.glDrawArrays(mode, first, count); }
    public static void glEnable(int cap) { org.lwjgl.opengl.GL11.glEnable(cap); }
    public static void glEnableClientState(int cap) { org.lwjgl.opengl.GL11.glEnableClientState(cap); }
    public static void glEndList() { org.lwjgl.opengl.GL11.glEndList(); }
    public static void glFog(int pname, FloatBuffer params) { org.lwjgl.opengl.GL11.glFogfv(pname, params); }
    public static void glFogf(int pname, float v) { org.lwjgl.opengl.GL11.glFogf(pname, v); }
    public static void glFogi(int pname, int v) { org.lwjgl.opengl.GL11.glFogi(pname, v); }
    public static int glGenLists(int range) { return org.lwjgl.opengl.GL11.glGenLists(range); }
    public static void glGenTextures(IntBuffer tex) { org.lwjgl.opengl.GL11.glGenTextures(tex); }
    public static int glGetError() { return org.lwjgl.opengl.GL11.glGetError(); }
    public static void glGetFloat(int pname, FloatBuffer params) { org.lwjgl.opengl.GL11.glGetFloatv(pname, params); }
    public static String glGetString(int name) { return org.lwjgl.opengl.GL11.glGetString(name); }
    public static void glLight(int light, int pname, FloatBuffer params) { org.lwjgl.opengl.GL11.glLightfv(light, pname, params); }
    public static void glLightModel(int pname, FloatBuffer params) { org.lwjgl.opengl.GL11.glLightModelfv(pname, params); }
    public static void glLineWidth(float w) { org.lwjgl.opengl.GL11.glLineWidth(w); }
    public static void glLoadIdentity() { org.lwjgl.opengl.GL11.glLoadIdentity(); }
    public static void glMatrixMode(int mode) { org.lwjgl.opengl.GL11.glMatrixMode(mode); }
    public static void glNewList(int list, int mode) { org.lwjgl.opengl.GL11.glNewList(list, mode); }
    public static void glNormal3f(float x, float y, float z) { org.lwjgl.opengl.GL11.glNormal3f(x, y, z); }
    public static void glNormalPointer(int type, int stride, long offset) { org.lwjgl.opengl.GL11.glNormalPointer(type, stride, offset); }
    public static void glNormalPointer(int stride, ByteBuffer ptr) { org.lwjgl.opengl.GL11.glNormalPointer(GL_BYTE, stride, ptr); }
    public static void glOrtho(double l, double r, double b, double t, double n, double f) { org.lwjgl.opengl.GL11.glOrtho(l, r, b, t, n, f); }
    public static void glPixelStorei(int pname, int v) { org.lwjgl.opengl.GL11.glPixelStorei(pname, v); }
    public static void glPolygonOffset(float factor, float units) { org.lwjgl.opengl.GL11.glPolygonOffset(factor, units); }
    public static void glPopMatrix() { org.lwjgl.opengl.GL11.glPopMatrix(); }
    public static void glPushMatrix() { org.lwjgl.opengl.GL11.glPushMatrix(); }
    public static void glReadPixels(int x, int y, int w, int h, int format, int type, ByteBuffer pixels) {
        org.lwjgl.opengl.GL11.glReadPixels(x, y, w, h, format, type, pixels);
    }
    public static void glRotatef(float a, float x, float y, float z) { org.lwjgl.opengl.GL11.glRotatef(a, x, y, z); }
    public static void glScaled(double x, double y, double z) { org.lwjgl.opengl.GL11.glScaled(x, y, z); }
    public static void glScalef(float x, float y, float z) { org.lwjgl.opengl.GL11.glScalef(x, y, z); }
    public static void glShadeModel(int mode) { org.lwjgl.opengl.GL11.glShadeModel(mode); }
    public static void glTexCoordPointer(int size, int type, int stride, long offset) { org.lwjgl.opengl.GL11.glTexCoordPointer(size, type, stride, offset); }
    public static void glTexCoordPointer(int size, int stride, FloatBuffer ptr) { org.lwjgl.opengl.GL11.glTexCoordPointer(size, GL_FLOAT, stride, ptr); }
    public static void glTexImage2D(int target, int level, int internal, int w, int h, int border, int format, int type, ByteBuffer pixels) {
        org.lwjgl.opengl.GL11.glTexImage2D(target, level, internal, w, h, border, format, type, pixels);
    }
    public static void glTexParameteri(int target, int pname, int v) { org.lwjgl.opengl.GL11.glTexParameteri(target, pname, v); }
    public static void glTexSubImage2D(int target, int level, int x, int y, int w, int h, int format, int type, ByteBuffer pixels) {
        org.lwjgl.opengl.GL11.glTexSubImage2D(target, level, x, y, w, h, format, type, pixels);
    }
    public static void glTranslatef(float x, float y, float z) { org.lwjgl.opengl.GL11.glTranslatef(x, y, z); }
    public static void glVertexPointer(int size, int type, int stride, long offset) { org.lwjgl.opengl.GL11.glVertexPointer(size, type, stride, offset); }
    public static void glVertexPointer(int size, int stride, FloatBuffer ptr) { org.lwjgl.opengl.GL11.glVertexPointer(size, GL_FLOAT, stride, ptr); }
    public static void glViewport(int x, int y, int w, int h) { org.lwjgl.opengl.GL11.glViewport(x, y, w, h); }
}
