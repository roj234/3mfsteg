package jor.util;

/**
 * Indicates a JNI Error has occurred.
 *
 * @author Jor234
 * @since 2021/10/14 22:35
 */
public final class NativeException extends RuntimeException {
	public NativeException(String msg) { super(msg); }
}