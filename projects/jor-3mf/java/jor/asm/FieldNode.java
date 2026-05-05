package jor.asm;

import jor.asm.attr.Attribute;
import jor.asm.cp.ConstantPool;
import jor.asm.cp.CstUTF;
import jor.asm.type.Type;
import jor.util.TypedKey;

/**
 * @author Jor234
 * @since 2021/6/18 9:51
 */
public final class FieldNode extends MemberNode {
	public FieldNode(int acc, String name, String type) { this(acc, (Object) name, type); }
	public FieldNode(int acc, String name, Type type) { this(acc, (Object) name, type); }
	private FieldNode(int acc, Object name, Object type) {
		this.modifier = (char) acc;
		this.name = name;
		this.desc = type;
	}

	public <T extends Attribute> T getAttribute(ConstantPool cp, TypedKey<T> type) {
		Attribute attr = (Attribute) attributes.getByName(type.name);
		return (T) attr;
	}

	public String rawDesc() { return desc.getClass() == CstUTF.class ? ((CstUTF) desc).str() : desc instanceof Type ? ((Type) desc).toDesc() : desc.toString(); }
}