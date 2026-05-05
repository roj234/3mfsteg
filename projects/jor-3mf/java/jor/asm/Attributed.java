package jor.asm;

import jor.asm.attr.Attribute;
import jor.asm.attr.AttributeList;
import jor.asm.cp.ConstantPool;
import jor.util.TypedKey;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

/**
 * @author Jor233
 * @since 2022/4/23 14:30
 */
public interface Attributed {
	@Contract(pure = true) default @Nullable Attribute getRawAttribute(String name) {
		var attributes = attributesNullable();
		return attributes == null ? null : (Attribute) attributes.getByName(name);
	}
	default <T extends Attribute> T getAttribute(ConstantPool cp, TypedKey<T> type) {throw new UnsupportedOperationException("未实现");}
	default void addAttribute(Attribute attr) {attributes().add(attr);}

	default AttributeList attributes() {throw new UnsupportedOperationException(getClass().getName());}
	@Contract(pure = true) default @Nullable AttributeList attributesNullable() {return null;}

	char modifier();
}