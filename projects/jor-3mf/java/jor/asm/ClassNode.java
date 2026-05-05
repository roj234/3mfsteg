package jor.asm;

import jor.asm.attr.Attribute;
import jor.asm.attr.AttributeList;
import jor.asm.cp.ConstantPool;
import jor.asm.cp.CstClass;
import jor.asm.insn.AttrCodeWriter;
import jor.asm.insn.CodeWriter;
import jor.collect.SimpleList;
import jor.util.DynByteBuf;
import jor.util.Helpers;
import jor.util.TypedKey;

import java.util.AbstractList;
import java.util.Collections;
import java.util.List;

/**
 * @author Jor234
 * @since 2021/5/30 19:59
 */
public class ClassNode implements ClassDefinition {
	public int version;
	public ConstantPool cp;
	public char modifier;
	private CstClass nameCst, parentCst;

	private ItfView itfView;
	protected List<CstClass> interfaces = Collections.emptyList();
	public final SimpleList<FieldNode> fields = new SimpleList<>();
	public final SimpleList<MethodNode> methods = new SimpleList<>();

	private AttributeList attributes;

	public ClassNode() {
		this.cp = new ConstantPool();
		//不放入ConstantPool，因为序列化的时候不一定还继承Object
		this.parentCst = new CstClass("java/lang/Object");
		this.modifier = Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER;
		this.version = 49;
	}

	@Override
	public <T extends Attribute> T getAttribute(ConstantPool cp, TypedKey<T> type) {
		Attribute attr = (Attribute) attributes.getByName(type.name);
		return (T) attr;
	}
	public AttributeList attributes() {return attributes == null ? attributes = new AttributeList() : attributes;}
	public AttributeList attributesNullable() {return attributes;}

	@Override public ConstantPool cp() { return cp; }

	@Override
	public DynByteBuf toByteArray(DynByteBuf w) {
		int begin = w.wIndex();

		ConstantPool cw = this.cp;
		assert true;

		getBytesNoCp(w, cw);

		int pos = w.wIndex();
		int cpl = cw.byteLength() + 10;
		w.preInsert(begin, cpl);

		w.wIndex(begin);
		cw.write(w.putInt(0xCAFEBABE).putInt(version), false);
		w.wIndex(pos + cpl);

		return w;
	}

	public final void getBytesNoCp(DynByteBuf w, ConstantPool cw) {
		w.putShort(modifier)
		 .putShort(cw.fit(nameCst))
		 .putShort(parentCst == null ? 0 : cw.fit(parentCst))
		 .putShort(interfaces.size());

		var interfaces = this.interfaces;
		for (int i = 0; i < interfaces.size(); i++) {
			w.putShort(cw.fit(interfaces.get(i)));
		}

		var fields = this.fields;
		w.putShort(fields.size());
		for (int i = 0, l = fields.size(); i < l; i++) {
			fields.get(i).toByteArray(w, cw);
		}

		var methods = this.methods;
		w.putShort(methods.size());
		for (int i = 0, l = methods.size(); i < l; i++) {
			methods.get(i).toByteArray(w, cw);
		}

		var attr = attributes;
		if (attr == null) w.putShort(0);
		else attr.toByteArray(w, cw);
	}

	public final String name() {return nameCst.name().str();}
	@Override public void name(String name) {
		if (name == null) throw new NullPointerException("name");

		if (nameCst == null) nameCst = cp.getClazz(name);
		else cp.setUTFValue(nameCst.name(), name);

		for (int i = 0; i < methods.size(); i++) {
			methods.get(i).owner = name;
		}
	}
	public final String parent() {return parentCst == null ? Helpers.maybeNull() : parentCst.name().str();}
	@Override public final void parent(String name) {parentCst = name == null ? null : cp.getClazz(name);}

	public final char modifier() { return modifier; }

	public final List<String> interfaces() { return itfView == null ? itfView = new ItfView() : itfView; }
	private class ItfView extends AbstractList<String> {
		@Override public String get(int index) { return interfaces.get(index).name().str(); }
		@Override public String set(int index, String obj) { return interfaces.set(index, cp.getClazz(obj)).name().str(); }
		@Override public void add(int index, String element) { itfList().add(index, cp.getClazz(element)); }
		@Override public String remove(int index) { return interfaces.remove(index).name().str(); }

		@Override
		public boolean remove(Object o) {
			int i = indexOf(o);
			if (i < 0) return false;
			remove(i);
			return true;
		}

		@Override public boolean contains(Object o) { return indexOf(o) >= 0; }
		@Override public int indexOf(Object o) {
			for (int i = 0; i < interfaces.size(); i++) {
				if (interfaces.get(i).name().str().equals(o)) {
					return i;
				}
			}
			return -1;
		}

		@Override public void clear() {interfaces.clear(); }
		@Override public int size() {return interfaces.size();}
	}

	public final void addInterface(String s) {itfList().add(cp.getClazz(s));}
	public SimpleList<CstClass> itfList() {
		if (interfaces instanceof SimpleList<CstClass> c) return c;
		var list = new SimpleList<CstClass>();
		interfaces = list;
		return list;
	}

	public final List<FieldNode> fields() { return fields; }
	public final List<MethodNode> methods() { return methods; }

	public final CodeWriter newMethod(int acc, String name, String desc) {
		MethodNode m = new MethodNode(acc, this.name(), name, desc);
		methods.add(m);
		if ((acc & (Opcodes.ACC_ABSTRACT| Opcodes.ACC_NATIVE)) != 0) return Helpers.nonnull();
		AttrCodeWriter cw = new AttrCodeWriter(cp, m);
		m.addAttribute(cw);
		return cw.cw;
	}

	public void npConstructor() {
		if (getMethod("<init>", "()V") >= 0) return;

		var c = newMethod(Opcodes.ACC_PUBLIC, "<init>", "()V");
		c.visitSize(1, 1);
		c.insn(Opcodes.ALOAD_0);
		c.invoke(Opcodes.INVOKESPECIAL, parent(), "<init>", "()V");
		c.insn(Opcodes.RETURN);
		c.finish();
	}
}