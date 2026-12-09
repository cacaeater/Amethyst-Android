package betacompat.lwjgl.opengl;

import org.lwjgl.opengl.GLCapabilities;

/** Only the three extension flags Beta 1.7.3 reads. */
public final class ContextCapabilities {
    public final boolean GL_ARB_occlusion_query;
    public final boolean GL_ARB_vertex_buffer_object;
    public final boolean GL_NV_fog_distance;

    ContextCapabilities(GLCapabilities caps) {
        GL_ARB_occlusion_query = caps.GL_ARB_occlusion_query;
        GL_ARB_vertex_buffer_object = caps.GL_ARB_vertex_buffer_object;
        GL_NV_fog_distance = caps.GL_NV_fog_distance;
    }
}
