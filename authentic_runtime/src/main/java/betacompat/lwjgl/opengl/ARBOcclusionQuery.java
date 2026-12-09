package betacompat.lwjgl.opengl;

import java.nio.IntBuffer;

public final class ARBOcclusionQuery {
    private ARBOcclusionQuery() { }
    public static void glGenQueriesARB(IntBuffer ids) { org.lwjgl.opengl.ARBOcclusionQuery.glGenQueriesARB(ids); }
    public static void glBeginQueryARB(int target, int id) { org.lwjgl.opengl.ARBOcclusionQuery.glBeginQueryARB(target, id); }
    public static void glEndQueryARB(int target) { org.lwjgl.opengl.ARBOcclusionQuery.glEndQueryARB(target); }
    public static void glGetQueryObjectuARB(int id, int pname, IntBuffer params) { org.lwjgl.opengl.ARBOcclusionQuery.glGetQueryObjectuivARB(id, pname, params); }
}
