package jor.util;

import jor.reflect.Unaligned;

import java.lang.ref.Reference;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;

public class ArrayCache {
	public static final byte[] BYTES = new byte[0];
	public static final char[] CHARS = new char[0];
	public static final int[] INTS = new int[0];
	public static final Object[] OBJECTS = new Object[0];
	public static final Class<?>[] CLASSES = new Class<?>[0];

	public static byte[] getByteArray(int size, boolean fillWithZeros) {
		return fillWithZeros ? new byte[size] : (byte[]) Unaligned.U.allocateUninitializedArray(byte.class, size);
	}
	public static void putArray(byte[] array) {}

	public static int[] getIntArray(int size, int fillWithZeros) {
		return fillWithZeros != 0 ? new int[size] : (int[]) Unaligned.U.allocateUninitializedArray(int.class, size);
	}
	public static void putArray(int[] array) {}

	public static char[] getCharArray(int size, boolean fillWithZeros) {
		return fillWithZeros ? new char[size] : (char[]) Unaligned.U.allocateUninitializedArray(char.class, size);
	}
	public static void putArray(char[] array) {}
}