package jor.asm;

import jor.asm.attr.AttributeList;
import jor.asm.cp.ConstantPool;
import jor.asm.cp.CstUTF;
import jor.util.DynByteBuf;

/**
 * @author Jor234
 * @since 2023/9/24 13:54
 */
public abstract class MemberNode implements Member {
	public char modifier;
	Object name, desc;
	public AttributeList attributes;

	public final void toByteArray(DynByteBuf w, ConstantPool pool) {
		w.putShort(modifier)
		 .putShort(name.getClass() == CstUTF.class ? pool.fit((CstUTF) name) : pool.getUtfId(name.toString()))
		 .putShort(desc.getClass() == CstUTF.class ? pool.fit((CstUTF) desc) : pool.getUtfId(rawDesc()));

		if (attributes == null) w.putShort(0);
		else attributes.toByteArray(w, pool);
	}

	public final AttributeList attributes() { return attributes == null ? attributes = new AttributeList() : attributes; }
	public final AttributeList attributesNullable() { return attributes; }

	public final String name() { return name.getClass() == String.class ? name.toString() : ((CstUTF) name).str(); }
	public final void name(String name) { this.name = name.toString(); } // null check

	public final char modifier() { return modifier; }
}