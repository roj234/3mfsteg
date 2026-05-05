package jor.asm;

import jor.asm.cp.CstRef;

/**
 * 对象描述符
 *
 * @author Jor233
 */
public class MemberDescriptor implements Member {
	public static final char FLAG_UNSET = Opcodes.ACC_PUBLIC | Opcodes.ACC_PRIVATE;

	public String owner, name, param;
	public char modifier;

	public MemberDescriptor() {
		owner = name = param = "";
		modifier = FLAG_UNSET;
	}

	// As a Wildcard Field Descriptor
	public MemberDescriptor(String owner, String name) {
		this.owner = owner;
		this.name = name;
		this.param = "";
		this.modifier = FLAG_UNSET;
	}

	public MemberDescriptor(String owner, String name, String param) {
		this.owner = owner;
		this.name = name;
		this.param = param;
		this.modifier = FLAG_UNSET;
	}

	public MemberDescriptor(String owner, String name, String param, int modifier) {
		this.owner = owner;
		this.name = name;
		this.param = param;
		this.modifier = (char) modifier;
	}

	public static MemberDescriptor fromJavapLike(String jpdesc) {
		String owner, name, param;

		int klass = jpdesc.lastIndexOf('.');
		int pvrvm = jpdesc.indexOf('(');
		if (pvrvm < 0) pvrvm = jpdesc.indexOf(' ');
		if (pvrvm < 0) throw new IllegalStateException("Invalid javap desc: "+jpdesc);

		owner = klass > 0 ? jpdesc.substring(0, klass).replace('.', '/') : "";
		name = jpdesc.substring(klass+1, pvrvm);
		param = jpdesc.substring(jpdesc.charAt(pvrvm)==' '?pvrvm+1:pvrvm);

		return new MemberDescriptor(owner, name, param);
	}

	@Override
	public String toString() { return owner + '.' + name + (param.isEmpty()?"":(param.startsWith("(")?"":" ") + param); }

	@Override
	public boolean equals(Object o) {
		if (!(o instanceof MemberDescriptor other)) return false;
		return this.param.equals(other.param) && other.owner.equals(this.owner) && other.name.equals(this.name);
	}

	@Override
	public int hashCode() { return owner.hashCode() ^ param.hashCode() ^ name.hashCode(); }

	public final MemberDescriptor read(CstRef ref) {
		this.owner = ref.className();
		this.name = ref.descName();
		this.param = ref.descType();
		return this;
	}

	public final MemberDescriptor copy() { return new MemberDescriptor(owner, name, param, modifier); }

	public static boolean paramEqual(String a, String b) {
		if (a.equals(b)) return true;
		if (!a.startsWith("(") || !b.startsWith("(")) return false;
		int i = a.lastIndexOf(')');
		return i == b.lastIndexOf(')') && a.regionMatches(0, b, 0, i);
	}

	@Override public final String owner() {return owner;}
	@Override public final String name() { return name; }
	@Override public final String rawDesc() { return param; }
	@Override public final char modifier() { return modifier; }
}