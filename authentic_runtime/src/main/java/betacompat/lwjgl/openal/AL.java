package betacompat.lwjgl.openal;

import betacompat.lwjgl.LWJGLException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;

/** LWJGL 2 AL lifecycle on top of LWJGL 3's explicit device/context API. */
public final class AL {
    private static long device;
    private static long context;
    private static boolean created;

    private AL() { }

    public static void create() throws LWJGLException {
        if (created) return;
        device = ALC10.alcOpenDevice((ByteBuffer) null);
        if (device == 0L) throw new LWJGLException("Could not open the default OpenAL device");
        context = ALC10.alcCreateContext(device, (IntBuffer) null);
        if (context == 0L) {
            ALC10.alcCloseDevice(device);
            device = 0L;
            throw new LWJGLException("Could not create an OpenAL context");
        }
        ALC10.alcMakeContextCurrent(context);
        ALCCapabilities alc = ALC.createCapabilities(device);
        org.lwjgl.openal.AL.createCapabilities(alc);
        created = true;
    }

    public static boolean isCreated() { return created; }

    public static void destroy() {
        if (!created) return;
        ALC10.alcMakeContextCurrent(0L);
        ALC10.alcDestroyContext(context);
        ALC10.alcCloseDevice(device);
        context = 0L;
        device = 0L;
        created = false;
    }
}
