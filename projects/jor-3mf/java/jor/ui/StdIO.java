package jor.ui;

import java.io.IOException;

/**
 * @author Jor234
 * @since 2024/7/21 7:37
 */
public interface StdIO {
	default boolean unicode() {return false;}
	boolean read(boolean sync) throws IOException;
	void write(CharSequence str);
	default void flush() {}
}