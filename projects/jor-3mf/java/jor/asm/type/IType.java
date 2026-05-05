package jor.asm.type;

import jor.io.IOUtil;
import jor.text.CharList;
import org.jetbrains.annotations.Contract;

/**
 * 类型表示
 * Type Representation
 * @author solo6975
 * @since 2021/9/4 19:03
 */
public interface IType extends java.lang.reflect.Type, Cloneable {
	/**
	 * 返回该类型的Java内部表示形式.
	 * @return 该类型的Java内部表示形式
	 */
	@Contract(pure = true) default String toDesc() {
		int type = getActualType();
		if (type != Type.CLASS) return Type.getDesc(type);

		var sb = IOUtil.getSharedCharBuf();
		toDesc(sb);
		return sb.toString();
	}
	@Contract(pure = true) void toDesc(CharList sb);
	@Contract(pure = true) void toString(CharList sb);

	@Contract(pure = true) default boolean isPrimitive() { return false; }
	@Contract(pure = true) default int getActualType() { return Type.CLASS; }

	@Contract(pure = true) default Type rawType() { throw new UnsupportedOperationException(getClass().getName()); }
	@Contract(pure = true) default int array() { return 0; }
	default void setArrayDim(int array) { throw new UnsupportedOperationException(getClass().getName()); }

	@Contract(pure = true) default String owner() { throw new UnsupportedOperationException(getClass().getName()); }
	default void owner(String owner) { throw new UnsupportedOperationException(getClass().getName()); }

	IType clone();
}