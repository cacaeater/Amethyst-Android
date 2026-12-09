package betacompat.lwjgl.openal;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/** The OpenAL 1.0 calls Paulscode SoundSystem makes, mapped to LWJGL 3 names. */
public final class AL10 {
    private AL10() { }
    public static void alBufferData(int buffer, int format, ByteBuffer data, int freq) { org.lwjgl.openal.AL10.alBufferData(buffer, format, data, freq); }
    public static void alDeleteBuffers(IntBuffer b) { org.lwjgl.openal.AL10.alDeleteBuffers(b); }
    public static void alDeleteSources(IntBuffer s) { org.lwjgl.openal.AL10.alDeleteSources(s); }
    public static void alGenBuffers(IntBuffer b) { org.lwjgl.openal.AL10.alGenBuffers(b); }
    public static void alGenSources(IntBuffer s) { org.lwjgl.openal.AL10.alGenSources(s); }
    public static int alGetError() { return org.lwjgl.openal.AL10.alGetError(); }
    public static int alGetSourcei(int source, int param) { return org.lwjgl.openal.AL10.alGetSourcei(source, param); }
    public static void alListener(int param, FloatBuffer v) { org.lwjgl.openal.AL10.alListenerfv(param, v); }
    public static void alListenerf(int param, float v) { org.lwjgl.openal.AL10.alListenerf(param, v); }
    public static void alSource(int source, int param, FloatBuffer v) { org.lwjgl.openal.AL10.alSourcefv(source, param, v); }
    public static void alSourcePause(int s) { org.lwjgl.openal.AL10.alSourcePause(s); }
    public static void alSourcePlay(int s) { org.lwjgl.openal.AL10.alSourcePlay(s); }
    public static void alSourceRewind(int s) { org.lwjgl.openal.AL10.alSourceRewind(s); }
    public static void alSourceStop(int s) { org.lwjgl.openal.AL10.alSourceStop(s); }
    public static void alSourceStop(IntBuffer s) { org.lwjgl.openal.AL10.alSourceStopv(s); }
    public static void alSourceQueueBuffers(int s, IntBuffer b) { org.lwjgl.openal.AL10.alSourceQueueBuffers(s, b); }
    public static void alSourceUnqueueBuffers(int s, IntBuffer b) { org.lwjgl.openal.AL10.alSourceUnqueueBuffers(s, b); }
    public static void alSourcef(int s, int param, float v) { org.lwjgl.openal.AL10.alSourcef(s, param, v); }
    public static void alSourcei(int s, int param, int v) { org.lwjgl.openal.AL10.alSourcei(s, param, v); }
}
