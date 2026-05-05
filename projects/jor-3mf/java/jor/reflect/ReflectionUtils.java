package jor.reflect;

import jor.asm.Opcodes;
import jor.util.ByteList;
import jor.util.Helpers;

import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicInteger;

import static jor.reflect.Unaligned.U;

/**
 * @author Jor234
 * @since 2021/6/17 19:51
 */
public final class ReflectionUtils {
	public static final int JAVA_VERSION;
	static {
		String v = System.getProperty("java.version");
		String major = v.substring(0, v.indexOf('.'));
		JAVA_VERSION = Integer.parseInt(major);
	}

	public static long fieldOffset(Class<?> type, String fieldName) {
		try {
			var field = getField(type, fieldName);
			return (field.getModifiers() & Opcodes.ACC_STATIC) == 0 ? U.objectFieldOffset(field) : U.staticFieldOffset(field);
		} catch (Exception e) {
			Helpers.athrow(e);
			return 0;
		}
	}

	public static Field getField(Class<?> type, String name) throws NoSuchFieldException {
		while (type != null && type != Object.class) {
			try {
				return type.getDeclaredField(name);
			} catch (NoSuchFieldException ignored) {}
			type = type.getSuperclass();
		}
		throw new NoSuchFieldException(name);
	}

	/**
	 * 在Class及其实例被GC时，自动从VM中卸载这个类
	 */
	public static Class<?> defineWeakClass(ByteList b) {
		return VMInternals.DefineWeakClass(null, b.toByteArray());
	}

	public static Class<?> getCallerClass(int backward) {return JAVA_VERSION < 9 ? T8.INSTANCE.getCallerClass(backward+1) : T9.getCallerClass(backward+1);}
	private static final class T8 extends SecurityManager {
		// avoid security manager creation warning
		static final T8 INSTANCE = new T8();

		public Class<?> getCallerClass(int backward) {
			Class<?>[] ctx = super.getClassContext();
			return ctx.length < backward ? null : ctx[backward];
		}
	}
	private static final class T9 {
		static final StackWalker NOT_LIVE = StackWalker.getInstance(EnumSet.of(StackWalker.Option.RETAIN_CLASS_REFERENCE), 5);
		public static Class<?> getCallerClass(int skip) {
			return NOT_LIVE.walk(stream -> {
				StackWalker.StackFrame frame = stream.skip(skip).findFirst().orElse(null);
				return frame == null ? null : frame.getDeclaringClass();
			});
		}
	}

	private static final AtomicInteger NEXT_ID = new AtomicInteger();
	public static int uniqueId() { return NEXT_ID.getAndIncrement(); }
}