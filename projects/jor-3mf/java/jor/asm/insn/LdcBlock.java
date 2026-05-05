package jor.asm.insn;

import jor.asm.Opcodes;
import jor.asm.cp.Constant;
import jor.util.DynByteBuf;

/**
 * @author Jor234
 * @since 2023/10/1 23:07
 */
final class LdcBlock extends CodeBlock {
	byte code;
	Constant c;

	LdcBlock(byte code, Constant c) {
		this.code = code;
		this.c = c;
	}

	@Override
	public boolean put(CodeWriter to, int segmentId) {
		int prevCode = code;

		DynByteBuf o = to.bw;
		int index = to.cpw.fit(c);
		if (index <= 255) {
			o.put(code = Opcodes.LDC).put(index);
		} else {
			o.put(code = Opcodes.LDC_W).putShort(index);
		}

		return code != prevCode;
	}

	@Override public int length() { return code-0x10; } // LDC=0x12, LDC_W=0x13
	@Override public CodeBlock move(AbstractCodeWriter to, int blockMoved, boolean clone) { return clone?new LdcBlock(code,c.clone()):this; }
	@Override public String toString() { return Opcodes.showOpcode(code)+"("+c.toString()+")"; }

	@Override public boolean equals(Object o) {
		if (this == o) return true;
		if (o == null || getClass() != o.getClass()) return false;

		LdcBlock segment = (LdcBlock) o;

		return c.equals(segment.c);
	}
	@Override public int hashCode() { return c.hashCode(); }
}