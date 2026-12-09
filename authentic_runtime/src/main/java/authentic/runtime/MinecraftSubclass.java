package authentic.runtime;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates the concrete Minecraft class at runtime, for any Alpha or Beta client.
 *
 * Vanilla's own subclass needs an AWT Frame for its crash screen, and a phone or console
 * has no desktop windows. This writes the equivalent class with no Frame:
 *
 * <pre>
 * public final class authentic.runtime.game.ConsoleMinecraft extends net.minecraft.client.Minecraft {
 *     public ConsoleMinecraft(...same parameters as the Canvas constructor...) { super(...); }
 *     // every abstract method (the crash handler in all Alpha/Beta versions):
 *     public void x(Crash c) { authentic.runtime.AuthenticMain.onCrash(c); }
 * }
 * </pre>
 *
 * The constructor and abstract methods are read from the loaded class, so obfuscated names
 * never have to be known in advance.
 */
final class MinecraftSubclass {
    static final String NAME = "authentic.runtime.game.ConsoleMinecraft";
    private static final String INTERNAL = NAME.replace('.', '/');
    private static final String CRASH_OWNER = "authentic/runtime/AuthenticMain";

    private MinecraftSubclass() { }

    static byte[] generate(Class<?> minecraft, Constructor<?> base) {
        List<Method> abstracts = new ArrayList<>();
        for (Method m : minecraft.getDeclaredMethods()) {
            if (Modifier.isAbstract(m.getModifiers())) abstracts.add(m);
        }
        try {
            Pool pool = new Pool();
            int thisClass = pool.cls(INTERNAL);
            int superClass = pool.cls(minecraft.getName().replace('.', '/'));
            int code = pool.utf("Code");
            String ctorDesc = descriptor(base.getParameterTypes(), void.class);
            int superCtor = pool.method(superClass, "<init>", ctorDesc);
            int onCrash = pool.method(pool.cls(CRASH_OWNER), "onCrash", "(Ljava/lang/Object;)V");

            // methods are serialised after the pool is complete
            List<byte[]> methods = new ArrayList<>();
            methods.add(method(pool, code, "<init>", ctorDesc, ctorBody(base.getParameterTypes(), superCtor)));
            for (Method m : abstracts) {
                String desc = descriptor(m.getParameterTypes(), m.getReturnType());
                methods.add(method(pool, code, m.getName(), desc, crashBody(m, onCrash)));
            }

            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream o = new DataOutputStream(bytes);
            o.writeInt(0xCAFEBABE);
            o.writeShort(0);
            o.writeShort(49); // Java 5 format: no stack map frames needed for straight-line code
            pool.write(o);
            o.writeShort(0x0031); // public final super
            o.writeShort(thisClass);
            o.writeShort(superClass);
            o.writeShort(0); // interfaces
            o.writeShort(0); // fields
            o.writeShort(methods.size());
            for (byte[] m : methods) o.write(m);
            o.writeShort(0); // attributes
            o.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- method bodies -------------------------------------------------------------------------

    private static final class Body {
        final byte[] code;
        final int maxStack;
        final int maxLocals;
        Body(byte[] code, int maxStack, int maxLocals) { this.code = code; this.maxStack = maxStack; this.maxLocals = maxLocals; }
    }

    private static Body ctorBody(Class<?>[] params, int superCtor) {
        ByteArrayOutputStream c = new ByteArrayOutputStream();
        c.write(0x2A); // aload_0
        int slot = 1;
        for (Class<?> p : params) {
            load(c, p, slot);
            slot += slots(p);
        }
        c.write(0xB7); // invokespecial
        c.write(superCtor >> 8);
        c.write(superCtor);
        c.write(0xB1); // return
        return new Body(c.toByteArray(), slot, slot);
    }

    private static Body crashBody(Method m, int onCrash) {
        ByteArrayOutputStream c = new ByteArrayOutputStream();
        Class<?>[] params = m.getParameterTypes();
        if (params.length > 0 && !params[0].isPrimitive()) c.write(0x2B); // aload_1
        else c.write(0x01);                                               // aconst_null
        c.write(0xB8); // invokestatic
        c.write(onCrash >> 8);
        c.write(onCrash);
        Class<?> r = m.getReturnType();
        if (r == void.class) c.write(0xB1);
        else if (r == long.class) { c.write(0x09); c.write(0xAD); }        // lconst_0 lreturn
        else if (r == float.class) { c.write(0x0B); c.write(0xAE); }       // fconst_0 freturn
        else if (r == double.class) { c.write(0x0E); c.write(0xAF); }      // dconst_0 dreturn
        else if (r.isPrimitive()) { c.write(0x03); c.write(0xAC); }        // iconst_0 ireturn
        else { c.write(0x01); c.write(0xB0); }                             // aconst_null areturn
        int locals = 1;
        for (Class<?> p : params) locals += slots(p);
        return new Body(c.toByteArray(), 2, locals);
    }

    private static void load(ByteArrayOutputStream c, Class<?> p, int slot) {
        int op;
        if (!p.isPrimitive()) op = 0x19;            // aload
        else if (p == long.class) op = 0x16;        // lload
        else if (p == float.class) op = 0x17;       // fload
        else if (p == double.class) op = 0x18;      // dload
        else op = 0x15;                             // iload (int, boolean, byte, char, short)
        c.write(op);
        c.write(slot);
    }

    private static int slots(Class<?> p) { return (p == long.class || p == double.class) ? 2 : 1; }

    private static byte[] method(Pool pool, int code, String name, String desc, Body b) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream o = new DataOutputStream(bytes);
        o.writeShort(0x0001);
        o.writeShort(pool.utf(name));
        o.writeShort(pool.utf(desc));
        o.writeShort(1);
        o.writeShort(code);
        o.writeInt(2 + 2 + 4 + b.code.length + 2 + 2);
        o.writeShort(b.maxStack);
        o.writeShort(b.maxLocals);
        o.writeInt(b.code.length);
        o.write(b.code);
        o.writeShort(0);
        o.writeShort(0);
        o.flush();
        return bytes.toByteArray();
    }

    static String descriptor(Class<?>[] params, Class<?> ret) {
        StringBuilder sb = new StringBuilder("(");
        for (Class<?> p : params) sb.append(type(p));
        return sb.append(')').append(type(ret)).toString();
    }

    private static String type(Class<?> c) {
        if (c == void.class) return "V";
        if (c == int.class) return "I";
        if (c == boolean.class) return "Z";
        if (c == long.class) return "J";
        if (c == float.class) return "F";
        if (c == double.class) return "D";
        if (c == byte.class) return "B";
        if (c == char.class) return "C";
        if (c == short.class) return "S";
        if (c.isArray()) return c.getName().replace('.', '/');
        return "L" + c.getName().replace('.', '/') + ";";
    }

    // ---- constant pool -----------------------------------------------------------------------

    private static final class Pool {
        private final Map<String, Integer> index = new LinkedHashMap<>();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final DataOutputStream out = new DataOutputStream(bytes);
        private int next = 1;

        int utf(String s) throws IOException {
            Integer i = index.get("U" + s);
            if (i != null) return i;
            out.writeByte(1);
            out.writeUTF(s);
            return add("U" + s);
        }

        int cls(String internal) throws IOException {
            Integer i = index.get("C" + internal);
            if (i != null) return i;
            int name = utf(internal);
            out.writeByte(7);
            out.writeShort(name);
            return add("C" + internal);
        }

        int method(int owner, String name, String desc) throws IOException {
            String key = "M" + owner + "." + name + desc;
            Integer i = index.get(key);
            if (i != null) return i;
            int n = utf(name);
            int d = utf(desc);
            out.writeByte(12);
            out.writeShort(n);
            out.writeShort(d);
            int nat = add("N" + key);
            out.writeByte(10);
            out.writeShort(owner);
            out.writeShort(nat);
            return add(key);
        }

        private int add(String key) {
            index.put(key, next);
            return next++;
        }

        void write(DataOutputStream o) throws IOException {
            out.flush();
            o.writeShort(next);
            bytes.writeTo(o);
        }
    }
}
