package betacompat.lwjgl;

public class LWJGLException extends Exception {
    private static final long serialVersionUID = 1L;
    public LWJGLException() { super(); }
    public LWJGLException(String msg) { super(msg); }
    public LWJGLException(String msg, Throwable cause) { super(msg, cause); }
    public LWJGLException(Throwable cause) { super(cause); }
}
