package jor.util;

import jor.reflect.Bypass;
import jor.reflect.ReflectionUtils;
import jor.reflect.Unaligned;

import java.util.*;
import java.util.function.ToIntFunction;

/**
 * @author Jor234
 * @since 2020/10/15 0:43
 */
public final class ArrayUtil {
	interface H {
		H SCOPED_MEMORY_ACCESS = init();
		private static H init() {
			try {
				return Bypass.builder(H.class).inline().delegate(Class.forName("jdk.internal.util.ArraysSupport"), "vectorizedMismatch").build();
			} catch (Throwable ignored) {}
			return null;
		}

		int vectorizedMismatch(Object a, long aOffset,
							   Object b, long bOffset,
							   int length,
							   int log2ArrayIndexScale);
	}

	public static final int LOG2_ARRAY_BYTE_INDEX_SCALE = 0;

	public static int vectorizedMismatch(Object a, long aOffset,
										 Object b, long bOffset,
										 int length,
										 int log2ArrayIndexScale) {
		int i = 0;
		// 当null时也就意味着是Java8 ... 无法确定处理器是否支持不对齐访问呢
		if (length > (8 >> log2ArrayIndexScale) - 1 && H.SCOPED_MEMORY_ACCESS != null) {
			if (Unaligned.U.getByte(a, aOffset) != Unaligned.U.getByte(b, bOffset))
				return 0;
			i = H.SCOPED_MEMORY_ACCESS.vectorizedMismatch(a, aOffset, b, bOffset, length, log2ArrayIndexScale);
			if (i >= 0) return i;
			i = length - ~i;
		}

		for (; i < length; i++) {
			if (Unaligned.U.getByte(a, aOffset+i) != Unaligned.U.getByte(b, bOffset+i))
				return i;
		}

		return -1;
	}

	public static int binarySearch(Object[] a, int low, int high, Object key, Comparator<Object> cmp) {
		high--;

		while (low <= high) {
			int mid = (low + high) >>> 1;
			int midVal = cmp.compare(a[mid], key);

			if (midVal < 0) {
				low = mid + 1;
			} else if (midVal > 0) {
				high = mid - 1;
			} else {
				return mid; // key found
			}
		}

		// low ...

		return -(low + 1);  // key not found.
	}

	public static String toString(Object[] list, int i, int length) {
		if (length - i <= 0) return "[]";
		StringBuilder sb = new StringBuilder().append('[');

		for (; i < length; i++) {
			sb.append(list[i]).append(", ");
		}
		sb.delete(sb.length() - 2, sb.length());
		return sb.append(']').toString();
	}

	public static int byteHashCode(Object o, long off, int len) {
		if (len == 0) return 0;

		long end = off+len;
		int hash = 1;
		while (off < end) {
			hash = Unaligned.U.getByte(o, off++) + 31 * hash;
		}
		return hash;
	}

	public static void checkRange(byte[] b, int off, int len) {
		if ((off|len|(off+len)) < 0 || off + len > b.length)
			throw new IndexOutOfBoundsException("off="+off+",len="+len+",cap="+b.length);
	}
}