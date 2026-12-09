package betacompat.lwjgl.opengl;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

public final class ARBVertexBufferObject {
    private ARBVertexBufferObject() { }
    public static void glGenBuffersARB(IntBuffer ids) { org.lwjgl.opengl.ARBVertexBufferObject.glGenBuffersARB(ids); }
    public static void glBindBufferARB(int target, int id) { org.lwjgl.opengl.ARBVertexBufferObject.glBindBufferARB(target, id); }
    public static void glBufferDataARB(int target, ByteBuffer data, int usage) { org.lwjgl.opengl.ARBVertexBufferObject.glBufferDataARB(target, data, usage); }
}
