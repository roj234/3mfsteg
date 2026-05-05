package jor.asm;

import jor.asm.attr.Attribute;
import jor.asm.attr.AttributeList;
import jor.asm.cp.ConstantPool;
import jor.asm.cp.CstUTF;
import jor.asm.type.Type;
import jor.util.TypedKey;

import java.util.List;

/**
 * @author Jor234
 * @since 2021/6/18 9:51
 */
public final class MethodNode extends MemberNode {
	public MethodNode(int acc, String owner, String name, String desc) { this(acc, owner, (Object) name, desc); }
	private MethodNode(int acc, String owner, Object name, Object type) {
		this.modifier = (char) acc;
		this.owner = owner;
		this.name = name;
		this.desc = type;
	}

	public MethodNode copyDesc() { return new MethodNode(modifier, owner, name, in != null ? rawDesc() : desc); }
	public MethodNode copy() {
		MethodNode inst = copyDesc();
		if (attributes != null) inst.attributes = new AttributeList(attributes);
		return inst;
	}

	public String owner;
	public String owner() { return owner; }

	private List<Type> in;
	private Type out;

	@Override
	public <T extends Attribute> T getAttribute(ConstantPool cp, TypedKey<T> type) {
		Attribute attr = (Attribute) attributes.getByName(type.name);

		return (T) attr;
	}

	public String rawDesc() {
		if (in != null) {
			in.add(out);
			desc = Type.toMethodDesc(in, desc.getClass() == String.class ? desc.toString() : null);
			in.remove(in.size()-1);
			return desc.toString();
		}
		return desc.getClass() == CstUTF.class ? ((CstUTF) desc).str() : desc.toString();
	}
}