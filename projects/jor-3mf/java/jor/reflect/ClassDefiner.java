package jor.reflect;

import jor.asm.ClassNode;
import jor.asm.Parser;
import jor.text.logging.Logger;
import jor.util.ByteList;
import jor.util.Helpers;

import java.security.ProtectionDomain;

import static jor.reflect.Unaligned.U;

/**
 * @author Jor234
 * @since 2021/6/16 1:31
 */
public final class ClassDefiner extends ClassLoader {
	static {registerAsParallelCapable();}
	private final String desc;
	public ClassDefiner(ClassLoader parent, String desc) {super(parent);this.desc = desc;}
	public String toString() {return "ClassDefiner<"+desc+">";}

	public static final ClassLoader APP_LOADER = ClassDefiner.class.getClassLoader();

	public static void premake(ClassNode clz) {clz.npConstructor();}
	public static Object make(ClassNode data) {return make(data, APP_LOADER);}
	public static Object make(ClassNode data, ClassLoader cl) {
		try {
			ByteList buf = Parser.toByteArrayShared(data);
			Class<?> klass = cl == null ? ReflectionUtils.defineWeakClass(buf) : defineClass(cl, null, buf);
			return postMake(klass);
		} catch (Throwable e) {
			throw new IllegalStateException("初始化失败", e);
		}
	}
	public static Object postMake(Class<?> klass) {
		try {
			return U.allocateInstance(klass);
		} catch (InstantiationException e) {
			Logger.FALLBACK.fatal("创建对象失败", e);
			return Helpers.maybeNull();
		}
	}

	// 用weak(), 这样不会走ClassDefiner#defineClass分支
	// 另外，这里不允许deferred
	private static final H def = Bypass.builder(H.class).inline().delegate(ClassLoader.class, new String[] {"defineClass"}).build();
	private interface H {
		Class<?> defineClass(ClassLoader loader, String name, byte[] b, int off, int len, ProtectionDomain pd);
	}

	public static Class<?> defineClass(ClassLoader cl, String name, ByteList buf) throws ClassFormatError {
		if (cl == null) throw new NullPointerException("classLoader cannot be null");
		int off = buf.arrayOffset()+buf.rIndex;
		try {
			return def.defineClass(cl, name, buf.list, off, buf.readableBytes(), cl.getClass().getProtectionDomain());
		} finally {
			buf.rIndex = buf.wIndex();
		}
	}
}