package jor.asm.insn;

import jor.asm.ClassDefinition;
import jor.asm.Member;
import jor.asm.Opcodes;
import jor.asm.cp.*;
import jor.asm.type.Type;
import jor.collect.*;
import jor.util.DynByteBuf;
import org.intellij.lang.annotations.MagicConstant;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Range;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import static jor.asm.type.Type.*;

/**
 * @author Jor234
 * @since 2023/10/2 0:57
 */
public abstract class AbstractCodeWriter extends CodeVisitor {
	protected DynByteBuf codeOb;
	protected List<CodeBlock> codeBlocks = Collections.emptyList();

	protected final MyHashSet<Label> labels = new MyHashSet<>(Hasher.identity());

	IntMap<Label> bciR2W;
	final void validateBciRef() {
		for (IntMap.Entry<Label> entry : bciR2W.selfEntrySet()) {
			if (!entry.getValue().isValid()) throw new IllegalArgumentException("BCI #"+entry.getIntKey()+" 不存在");
		}
	}

	// region visitor
	protected final void multiArray(CstClass clz, int dimension) { multiArray(clz.name().str(), dimension); }
	protected final void clazz(byte code, CstClass clz) { clazz(code, clz.name().str()); }
	protected final void ldc(byte code, Constant c) { if (code == Opcodes.LDC2_W) ldc2(c); else ldc1(code, c); }
	protected final void invokeDyn(CstDynamic dyn, int type) { invokeDyn(dyn.tableIdx, dyn.desc().name().str(), dyn.desc().getType().str(), type); }
	protected final void invokeItf(CstRef method, short argc) {
		CstNameAndType desc = method.desc();
		invokeItf(method.className(), desc.name().str(), desc.getType().str());
	}
	protected final void invoke(byte code, CstRef method) {
		CstNameAndType desc = method.desc();
		invoke(code, method.className(), desc.name().str(), desc.getType().str(), method.type() == Constant.INTERFACE);
	}
	protected final void field(byte code, CstRef field) {
		CstNameAndType desc = field.desc();
		field(code, field.className(), desc.name().str(), desc.getType().str());
	}
	protected final void jump(byte code, int offset) { jump(code, _rel(offset)); }
	protected final void smallNum(byte code, int value) { ldc(value); }
	protected final void tableSwitch(DynByteBuf r) {
		int def = r.readInt();
		int low = r.readInt();
		int hig = r.readInt();
		int count = hig - low + 1;

		SimpleList<SwitchTarget> map = new SimpleList<>(count);

		if (count > 100000) throw new IllegalArgumentException("length > 100000");

		int i = 0;
		while (count > i) {
			map.add(new SwitchTarget(i++ + low, _rel(r.readInt())));
		}

		addSegment(new SwitchBlock(Opcodes.TABLESWITCH, _rel(def), map, bci));
	}
	protected final void lookupSwitch(DynByteBuf r) {
		int def = r.readInt();
		int count = r.readInt();

		SimpleList<SwitchTarget> map = new SimpleList<>(count);

		if (count > 100000) throw new IllegalArgumentException("length > 100000");

		while (count-- > 0) {
			map.add(new SwitchTarget(r.readInt(), _rel(r.readInt())));
		}

		addSegment(new SwitchBlock(Opcodes.LOOKUPSWITCH, _rel(def), map, bci));
	}
	abstract Label _rel(int pos);
	// endregion

	// region basic instruction
	public abstract void clazz(@MagicConstant(intValues = {Opcodes.NEW, Opcodes.ANEWARRAY, Opcodes.INSTANCEOF, Opcodes.CHECKCAST}) byte code, String clz);
	public void newArray(@Range(from = 4, to = 12) byte type) { codeOb.put(Opcodes.NEWARRAY).put(type); }
	public abstract void multiArray(String clz, int dimension);

	public final void invoke(@MagicConstant(intValues = {Opcodes.INVOKESTATIC, Opcodes.INVOKEVIRTUAL, Opcodes.INVOKESPECIAL}) byte code, String owner, String name, String desc) { invoke(code, owner, name, desc, false); }
	public abstract void invoke(@MagicConstant(intValues = {Opcodes.INVOKESTATIC, Opcodes.INVOKEVIRTUAL, Opcodes.INVOKESPECIAL, Opcodes.INVOKEINTERFACE}) byte code, String owner, String name, String desc, boolean isInterfaceMethod);
	public abstract void invokeItf(String owner, String name, String desc);
	public abstract void invokeDyn(int idx, String name, String desc, int type);

	public abstract void field(@MagicConstant(intValues = {Opcodes.GETFIELD, Opcodes.GETSTATIC, Opcodes.PUTFIELD, Opcodes.PUTSTATIC}) byte code, String owner, String name, String type);

	public void iinc(int id, int count) {
		DynByteBuf ob = codeOb;
		if (id >= 0xFF || (byte)count != count) ob.putShort(((Opcodes.WIDE&0xFF)<<8) | (Opcodes.IINC&0xFF)).putShort(id).putShort(count);
		else ob.put(Opcodes.IINC).put(id).put(count);
	}

	public final void ldc(Constant c) {
		switch (c.type()) {
			case Constant.DYNAMIC:
				String dyn = ((CstDynamic) c).desc().getType().str();
				if (dyn.charAt(0) == DOUBLE || dyn.charAt(0) == LONG) {
					ldc2(c);
					return;
				}
				break;
			case Constant.STRING:
			case Constant.FLOAT:
			case Constant.INT:
			case Constant.CLASS:
			case Constant.METHOD_HANDLE:
			case Constant.METHOD_TYPE:
				break;
			case Constant.DOUBLE:
			case Constant.LONG:
				ldc2(c);
				return;
			default: throw new IllegalStateException("Constant "+c+" is not loadable");
		}
		ldc1(Opcodes.LDC, c);
	}
	protected abstract void ldc1(@MagicConstant(intValues = {Opcodes.LDC, Opcodes.LDC_W}) byte code, Constant c);
	protected abstract void ldc2(Constant c);

	public void insn(@MagicConstant(valuesFromClass = Opcodes.class) byte code) { Opcodes.assertTrait(code, Opcodes.TRAIT_ZERO_ADDRESS); codeOb.put(code); }

	public void jump(@MagicConstant(intValues = {
			Opcodes.IFEQ, Opcodes.IFNE, Opcodes.IFLT, Opcodes.IFGE, Opcodes.IFGT, Opcodes.IFLE,
			Opcodes.IF_icmpeq, Opcodes.IF_icmpne, Opcodes.IF_icmplt, Opcodes.IF_icmpge, Opcodes.IF_icmpgt, Opcodes.IF_icmple,
			Opcodes.IF_acmpeq, Opcodes.IF_acmpne,
			Opcodes.IFNULL, Opcodes.IFNONNULL,
			Opcodes.GOTO, Opcodes.GOTO_W
	}) byte code, Label target) { Opcodes.assertTrait(code, Opcodes.TRAIT_JUMP); addSegment(new JumpBlock(code, target)); }
	public void vars(@MagicConstant(intValues = {Opcodes.ILOAD, Opcodes.LLOAD, Opcodes.FLOAD, Opcodes.DLOAD, Opcodes.ALOAD, Opcodes.ISTORE, Opcodes.LSTORE, Opcodes.FSTORE, Opcodes.DSTORE, Opcodes.ASTORE}) byte code, int value) {
		Opcodes.assertCate(code, Opcodes.CATE_LOAD_STORE_LEN);
		DynByteBuf ob = codeOb;
		if ((value&0xFF00) != 0) {
			ob.put(Opcodes.WIDE).put(code).putShort(value);
		} else {
			if (value <= 3) {
				byte c = code >= Opcodes.ISTORE ? Opcodes.ISTORE : Opcodes.ILOAD;
				ob.put((((code-c) << 2) + c + 5 + value));
			} else {
				ob.put(code).put(value);
			}
		}
	}

	public void ret(int value) {
		if (((byte)value != value)) codeOb.put(Opcodes.WIDE).put(Opcodes.RET).putShort(value);
		else codeOb.put(Opcodes.RET).put(value);
	}

	// endregion
	// region complex
	public final void clazz(@MagicConstant(intValues = {Opcodes.NEWARRAY, Opcodes.INSTANCEOF, Opcodes.CHECKCAST}) byte code, Type clz) {
		if (clz.isPrimitive()) throw new IllegalArgumentException(clz.toString());
		clazz(code, clz.getActualClass());
	}

	public final void invokeS(String owner, String name, String desc) { invoke(Opcodes.INVOKESTATIC, owner, name, desc); }

	public final void field(@MagicConstant(intValues = {Opcodes.GETFIELD, Opcodes.GETSTATIC, Opcodes.PUTFIELD, Opcodes.PUTSTATIC}) byte code, String owner, String name, Type type) { field(code, owner, name, type.toDesc()); }
	public final void field(@MagicConstant(intValues = {Opcodes.GETFIELD, Opcodes.GETSTATIC, Opcodes.PUTFIELD, Opcodes.PUTSTATIC}) byte code, ClassDefinition cz, int id) {
		Member node = cz.fields().get(id);
		field(code, cz.name(), node.name(), node.rawDesc());
	}
	public final void field(@MagicConstant(intValues = {Opcodes.GETFIELD, Opcodes.GETSTATIC, Opcodes.PUTFIELD, Opcodes.PUTSTATIC}) byte code, String desc) {
		int cIdx = desc.indexOf('.');
		String owner = desc.substring(0, cIdx++);

		int nIdx = desc.indexOf(':', cIdx);
		String name = desc.substring(cIdx, nIdx);
		if (name.charAt(0) == '"') name = name.substring(1, name.length()-1);

		field(code, owner, name, desc.substring(nIdx+1));
	}

	public final void ldc(int value) {
		DynByteBuf ob = codeOb;
		if (value >= -1 && value <= 5) ob.put((value+3));
		else if ((byte)value == value) ob.put(Opcodes.BIPUSH).put(value);
		else if ((short)value == value) ob.put(Opcodes.SIPUSH).putShort(value);
		else ldc(new CstInt(value));
	}
	public final void ldc(long n) {
		if (n != 0 && n != 1) ldc2(new CstLong(n));
		else insn((byte) (Opcodes.LCONST_0 + (int)n));
	}

	public final void return_(Type type) { insn(type.shiftedOpcode(Opcodes.IRETURN)); }
	public final void varLoad(Type type, int id) { vars(type.shiftedOpcode(Opcodes.ILOAD), id); }
	// endregion

	private static final Supplier<Label> _NEWLABEL = Label::new;
	@ApiStatus.Internal
	public final Label _monitor(int bci) { return bciR2W.computeIfAbsentIntS(bci, _NEWLABEL); }

	public static Label newLabel() { return new Label(); }
	public final Label label() {
		if (bciR2W != null) {
			Label label = bciR2W.get(bci);
			if (label != null) return label;
		}
		Label l = newLabel(); label(l); return l;
	}
	protected boolean skipFirstSegmentLabels() {return true;}
	public final void label(Label x) {
		if (!x.isUnset()) throw new IllegalStateException("标签的状态不是<unset>: "+x);

		if (codeBlocks.isEmpty()) {
			x.setFirst(bci());
			if (skipFirstSegmentLabels()) return;
		} else {
			x.block = (short) (codeBlocks.size()-1);
			x.offset = (char) codeOb.wIndex();
			x.value = (char) (x.offset + offset);
		}

		labels.add(x);
	}

	final boolean updateOffset(Collection<Label> labels, int[] offSum, int len) {
		int i = 0;
		offSum[0] = 0;
		if (i != codeBlocks.size()) {
			do {
				CodeBlock c = codeBlocks.get(i);
				offSum[++i] = offSum[i-1] + c.length();
			} while (i != codeBlocks.size());
		} else {
			offSum[1] = bci();
		}

		boolean changed = false;
		for (Label label : labels) {
			changed |= label.update(offSum, len);
		}
		return changed;
	}

	public abstract int bci();

	int offset;
	public abstract void addSegment(CodeBlock c);
	final void endSegment() {
		if (!codeOb.isReadable()) codeBlocks.remove(codeBlocks.size()-1);
		else {
			SolidBlock prev = (SolidBlock) codeBlocks.get(codeBlocks.size()-1);
			prev.setData(codeOb);
			offset += prev.length();
			codeOb = null;
		}
	}
}