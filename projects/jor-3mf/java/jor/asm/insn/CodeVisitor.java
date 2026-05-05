package jor.asm.insn;

import jor.asm.AsmCache;
import jor.asm.Opcodes;
import jor.asm.cp.*;
import jor.util.DynByteBuf;

/**
 * Code attribute visitor
 *
 * @author Jor233
 * @since 2021/8/16 19:07
 */
public class CodeVisitor {
	protected int bci;

	static void checkWide(byte code) {
		switch (code) {
			case Opcodes.RET, Opcodes.IINC, Opcodes.ISTORE, Opcodes.LSTORE, Opcodes.FSTORE, Opcodes.DSTORE, Opcodes.ASTORE, Opcodes.ILOAD, Opcodes.LLOAD, Opcodes.FLOAD, Opcodes.DLOAD, Opcodes.ALOAD -> {}
			default -> throw new IllegalStateException(Opcodes.showOpcode(code)+"不支持WIDE指令");
		}
	}

	public CodeVisitor() {}

	public final void visitCopied(ConstantPool cp, DynByteBuf buf) { visit(cp, AsmCache.local().copy(buf)); }

	public void visit(ConstantPool cp, DynByteBuf r) {
		visitSize(r.readUnsignedShort(), r.readUnsignedShort());

		int len = r.readInt();
		visitBytecode(cp, r, len);

		visitExceptions();
		len = r.readUnsignedShort();
		while (len-- > 0) {
			visitException(r.readUnsignedShort(), r.readUnsignedShort(), r.readUnsignedShort(), (CstClass) cp.getNullable(r));
		}

		visitAttributes();
		len = r.readUnsignedShort();
		int wend = r.wIndex();
		while (len-- > 0) {
			String name = ((CstUTF) cp.get(r)).str();
			int length = r.readInt();
			int end = length + r.rIndex;
			r.wIndex(end);
			try {
				visitAttribute(cp, name, length, r);
				r.rIndex = end;
			} finally {
				r.wIndex(wend);
			}
		}

		visitEnd();
	}

	protected void visitBytecode(ConstantPool cp, DynByteBuf r, int len) {
		int rBegin = r.rIndex;
		len += rBegin;

		byte prev = 0, code;
		try {
			while (r.rIndex < len) {
				bci = r.rIndex - rBegin;
				code = Opcodes.validateOpcode(r.readByte());

				boolean widen = prev == Opcodes.WIDE;
				if (widen) checkWide(code);
				else _visitNodePre();

				switch (code) {
					case Opcodes.PUTFIELD, Opcodes.GETFIELD, Opcodes.PUTSTATIC, Opcodes.GETSTATIC -> field(code, cp.getRef(r, true));
					case Opcodes.INVOKEVIRTUAL, Opcodes.INVOKESPECIAL, Opcodes.INVOKESTATIC -> invoke(code, cp.getRef(r, false));
					case Opcodes.INVOKEINTERFACE -> invokeItf((CstRef.Interface) cp.get(r), r.readShort());
					case Opcodes.INVOKEDYNAMIC -> invokeDyn(cp.get(r), r.readUnsignedShort());
					case Opcodes.GOTO, Opcodes.IFEQ, Opcodes.IFNE, Opcodes.IFLT, Opcodes.IFGE, Opcodes.IFGT, Opcodes.IFLE, Opcodes.IF_icmpeq, Opcodes.IF_icmpne, Opcodes.IF_icmplt, Opcodes.IF_icmpge, Opcodes.IF_icmpgt, Opcodes.IF_icmple, Opcodes.IF_acmpeq, Opcodes.IF_acmpne, Opcodes.IFNULL, Opcodes.IFNONNULL, Opcodes.JSR -> jump(code, r.readShort());
					case Opcodes.GOTO_W, Opcodes.JSR_W -> jump(code, r.readInt());
					case Opcodes.SIPUSH -> smallNum(code, r.readShort());
					case Opcodes.RET -> ret(widen ? r.readShort() : r.readByte());
					case Opcodes.BIPUSH -> smallNum(code, r.readByte());
					case Opcodes.NEWARRAY -> newArray(r.readByte());
					case Opcodes.LDC -> ldc(Opcodes.LDC, cp.data().get(r.readUnsignedByte()-1));
					case Opcodes.LDC_W, Opcodes.LDC2_W -> ldc(code, cp.get(r));
					case Opcodes.IINC -> iinc(widen ? r.readUnsignedShort() : r.readUnsignedByte(), widen ? r.readShort() : r.readByte());
					case Opcodes.WIDE -> {}
					case Opcodes.NEW, Opcodes.ANEWARRAY, Opcodes.INSTANCEOF, Opcodes.CHECKCAST -> clazz(code, cp.get(r));
					case Opcodes.MULTIANEWARRAY -> multiArray(cp.get(r), r.readUnsignedByte());
					case Opcodes.ISTORE, Opcodes.LSTORE, Opcodes.FSTORE, Opcodes.DSTORE, Opcodes.ASTORE, Opcodes.ILOAD, Opcodes.LLOAD, Opcodes.FLOAD, Opcodes.DLOAD, Opcodes.ALOAD -> vars(code, widen ? r.readUnsignedShort() : r.readUnsignedByte());
					case Opcodes.TABLESWITCH -> {
						// align
						r.rIndex += (4 - ((r.rIndex - rBegin) & 3)) & 3;
						tableSwitch(r);
					}
					case Opcodes.LOOKUPSWITCH -> {
						r.rIndex += (4 - ((r.rIndex - rBegin) & 3)) & 3;
						lookupSwitch(r);
					}
					default -> insn(code);
				}

				prev = code;
			}
		} catch (Exception e) {
			throw new IllegalStateException("Parse failed near BCI#"+bci, e);
		}
	}

	void _visitNodePre() {}

	protected void visitSize(int stackSize, int localSize) {}

	protected final boolean decompressVar(byte code) {
		String name = Opcodes.showOpcode(code);
		// xLOAD_y
		if (name.length() == 7 && name.startsWith("Load_", 1)) {
			vars((byte) Opcodes.opcodeByName().getInt(name.substring(0,5)), name.charAt(6)-'0');
			return true;
		} else if (name.length() == 8 && name.startsWith("Store_", 1)) {
			vars((byte) Opcodes.opcodeByName().getInt(name.substring(0,6)), name.charAt(7)-'0');
			return true;
		}

		return false;
	}

	protected void newArray(byte type) {}
	protected void multiArray(CstClass clz, int dimension) {}
	protected void clazz(byte code, CstClass clz) {}
	protected void iinc(int id, int count) {}
	protected void ldc(byte code, Constant c) {}
	protected void invokeDyn(CstDynamic dyn, int type) {}
	protected void invokeItf(CstRef method, short argc) {}
	protected void invoke(byte code, CstRef method) {}
	protected void field(byte code, CstRef field) {}
	protected void jump(byte code, int offset) {}
	protected void insn(byte code) {}
	protected void smallNum(byte code, int value) {}
	protected void vars(byte code, int value) {}
	protected void ret(int value) {}
	protected void tableSwitch(DynByteBuf r) {
		r.rIndex += 4;
		int low = r.readInt();
		int hig = r.readInt();
		r.rIndex += (hig - low + 1) << 2;
	}
	protected void lookupSwitch(DynByteBuf r) {
		int def = r.readInt();
		int count = r.readInt();

		r.rIndex += count << 3;
	}

	public void visitExceptions() {}
	protected void visitException(int start, int end, int handler, CstClass type) {}

	public void visitAttributes() {}
	protected void visitAttribute(ConstantPool cp, String name, int len, DynByteBuf data) {}

	public void visitEnd() {}
}