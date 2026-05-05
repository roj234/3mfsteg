package jor.reflect;

import jor.util.Helpers;
import sun.misc.Unsafe;

import java.io.IOException;
import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.function.Function;

/**
 * 在"不归路"上越走越远
 * @author Jor234
 * @since 2023/2/11 14:16
 */
final class VMInternals {
	private static final String PROP_NAME = "_ILJ9DC_", CLASS_NAME = "java/lang/🔓_IL🐟"; // "海阔凭鱼跃，天高任鸟飞"

	static final Unsafe u;

	static {
		Unsafe uu;
		try {
			Field f = Unsafe.class.getDeclaredField("theUnsafe");
			f.setAccessible(true);
			uu = (Unsafe) f.get(null);
		} catch (IllegalAccessException | NoSuchFieldException e) {
			catchException(e);
			uu = null;
		}
		u = uu;

		if (ReflectionUtils.JAVA_VERSION > 8) {
			try (var in = VMInternals.class.getClassLoader().getResourceAsStream("jor/reflect/Fish")) {
				if (ReflectionUtils.JAVA_VERSION >= 17) {
					Field implLookup = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
					_ImplLookup = (MethodHandles.Lookup) uu.getObject(uu.staticFieldBase(implLookup), uu.staticFieldOffset(implLookup));
				}

				defineClass(readClassData(in));
			} catch (Exception e) {
				catchException(e);
			}
		}
	}

	private static byte[] readClassData(InputStream in) throws IOException {
		byte[] b = new byte[1646];
		int off = 0;
		while (off < b.length) {
			int r = in.read(b, off, b.length - off);
			if (r < 0) {
				assert off == 1645 : "data corrupt";
				return Arrays.copyOf(b, off);
			}
			off += r;
		}
		return b;
	}

	static MethodHandles.Lookup _ImplLookup;
	private static Function<Object[], Class<?>> _ClassDefiner;

	private static void defineClass(byte[] bytes) {
		Class<?> type;
		try {
			if (ReflectionUtils.JAVA_VERSION < 17) {
				type = DefineWeakClass("jor.reflect.VMInternals", bytes);
			} else {
				if (ReflectionUtils.JAVA_VERSION > 21) {
					bytes[175] = 0x3F;
					bytes[1324] = 0x3F;
				}
				type = _ImplLookup.defineClass(bytes);
			}

			u.ensureClassInitialized(type);
		} catch (Exception e) {
			catchException(e);
			return;
		}

		Object o = System.getProperties().remove(PROP_NAME);
		_ClassDefiner = Helpers.cast(o);
	}

	static String HackMagicAccessor() { return ReflectionUtils.JAVA_VERSION > 21 ? "java/lang/Object" : ReflectionUtils.JAVA_VERSION <= 8 ? "sun/reflect/MagicAccessorImpl" : CLASS_NAME; }
	static Class<?> DefineWeakClass(String displayName, byte[] b) {
		if (ReflectionUtils.JAVA_VERSION < 17) {
		}
		/*
		 * Flags for Lookup.ClassOptions
		 */
		return _ClassDefiner.apply(new Object[]{VMInternals.class.getClassLoader(), VMInternals.class, displayName, b, 0, b.length, VMInternals.class.getProtectionDomain(), false, 2/*HIDDEN_CLASS*/|8/*ACCESS_VM_ANNOTATIONS*/, null});
	}

	private static void catchException(Throwable e) {
		String msg = ReflectionUtils.JAVA_VERSION < 8 || ReflectionUtils.JAVA_VERSION > 21 ? "您使用的JVM版本"+ ReflectionUtils.JAVA_VERSION+"不受支持!" : "未预料的内部错误";
		throw new InternalError(msg, e);
	}
}