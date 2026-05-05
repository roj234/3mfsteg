package jor.asm.insn;

import jor.asm.Opcodes;
import jor.util.DynByteBuf;

/**
 * @author Jor234
 * @since 2022/11/17 12:53
 */
public class JumpBlock extends CodeBlock {
	public byte code;
	public Label target;

	public int fv_bci;

	public JumpBlock(byte code, Label target) {
		this.code = code;
		this.target = target;
		assert target != null;
	}

	@Override
	@SuppressWarnings("fallthrough")
	public boolean put(CodeWriter to, int segmentId) {
		if (!target.isValid()) throw new IllegalStateException("target label is not valid: "+target);

		DynByteBuf o = to.bw;
		int off = target.getValue() - to.bci;

		fv_bci = to.bci;

		int len = 3;
		int newLen = length();

		switch (code) {
			case Opcodes.JSR: case Opcodes.JSR_W:
				if (((short) off) != off) {
					o.put(code = Opcodes.JSR_W).putInt(off);
					len = 5;
				} else {
					o.put(code = Opcodes.JSR).putShort(off);
				}
			break;
			case Opcodes.GOTO: case Opcodes.GOTO_W:
				if (((short) off) != off) {
					o.put(code = Opcodes.GOTO_W).putInt(off);
					len = 5;
				} else {
					o.put(code = Opcodes.GOTO).putShort(off);
				}
			break;
			default:
				if (((short) off) != off) throw new IllegalStateException("offset too large");
				o.put(code).putShort(off);
			break;
		}

		return len != newLen;
	}

	@Override public int length() { return Opcodes.showOpcode(code).endsWith("_W")?5:3; }
	@Override public final boolean isTerminate() { return code == Opcodes.GOTO || code == Opcodes.GOTO_W; }
	@Override public final boolean willJumpTo(int block, int offset) { return (offset == -1 || target.offset == offset) && target.getBlock() == block; }

	@Override public CodeBlock move(AbstractCodeWriter to, int blockMoved, boolean clone) {
		Label rx = copyLabel(target, to, blockMoved, clone);
		return clone?new JumpBlock(code,rx):this;
	}

	@Override public final String toString() { return Opcodes.showOpcode(code)+"("+target+")"; }
}