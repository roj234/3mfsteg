package jor.asm;

import jor.util.ByteList;

/**
 * 字节码解析器
 * @author Jor234
 * @version 3.1
 * @since 2021/5/29 17:16
 */
public final class Parser {
	public static ByteList toByteArrayShared(ClassDefinition c) {
		ByteList buf = AsmCache.buf();
		c.toByteArray(buf);
		AsmCache.buf(buf);
		return buf;
	}
}