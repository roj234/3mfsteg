package jor.asm.frame;

import jor.asm.cp.Constant;
import jor.asm.cp.ConstantPool;
import jor.asm.insn.AbstractCodeWriter;
import jor.asm.insn.Label;
import jor.io.IOUtil;
import jor.text.CharList;
import jor.util.DynByteBuf;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static jor.asm.frame.Var2.*;

/**
 * @author Jor234
 * @since 2021/6/2 23:28
 */
public final class Frame {
	public static final byte
			same = 0, same_local_1_stack = 64, same_local_1_stack_ex = -9,
			chop = -6, chop2 = -7, chop3 = -8, same_ex = -5, append = -4, full = -1;

	public static final Var2[] NONE = new Var2[0];

	byte type;
	public int bci;
	@Nullable public Label monitoredBci;
	@NotNull public Var2[] locals = NONE, stacks = NONE;

	public static Frame fromByte(int type) {
		if ((type & 128) == 0) {
			type = (type & 64) == 0 ? same : same_local_1_stack;
		} else {
			type = switch ((byte) type) {
				case same_local_1_stack_ex, full, chop, chop2, chop3, same_ex -> type;
				case append, -3, -2 -> append;
				default -> throw new IllegalArgumentException("unknown frame type "+type);
			};
		}
		return new Frame(type);
	}

	public Frame(int type) {this.type = (byte) type;}

	public static void readFrames(List<Frame> frames, DynByteBuf r, ConstantPool cp, AbstractCodeWriter pc, String owner, int lMax, int sMax) {
		frames.clear();

		int allOffset = -1;
		int tableLen = r.readUnsignedShort();
		while (tableLen-- > 0) {
			int type = r.readUnsignedByte();
			Frame frame = fromByte(type);
			frames.add(frame);

			int off = -1;
			switch (frame.type) {
				case same -> off = type;
				// keep original chop count
				case same_ex, chop, chop2, chop3 -> off = r.readUnsignedShort();
				case same_local_1_stack -> {
					off = type - 64;
					frame.stacks = new Var2[]{getVar(cp, r, pc, owner)};
				}
				case same_local_1_stack_ex -> {
					off = r.readUnsignedShort();
					frame.stacks = new Var2[]{getVar(cp, r, pc, owner)};
				}
				case append -> {
					off = r.readUnsignedShort();
					int len = type - 251;
					frame.locals = new Var2[len];
					for (int j = 0; j < len; j++) {
						frame.locals[j] = getVar(cp, r, pc, owner);
					}
				}
				case full -> {
					off = r.readUnsignedShort();

					int len = r.readUnsignedShort();
					if (len > lMax) throw new IllegalStateException("Full帧的变量数量超过限制("+len+") > ("+lMax+")");

					frame.locals = new Var2[len];
					for (int j = 0; j < len; j++) frame.locals[j] = getVar(cp, r, pc, owner);

					len = r.readUnsignedShort();
					if (len > sMax) throw new IllegalStateException("Full帧的栈大小超过限制("+len+") > ("+sMax+")");

					frame.stacks = new Var2[len];
					for (int j = 0; j < len; j++) frame.stacks[j] = getVar(cp, r, pc, owner);
				}
			}

			allOffset += off+1;
			frame.monitoredBci = pc._monitor(allOffset);
		}
	}

	private static Var2 getVar(ConstantPool pool, DynByteBuf r, AbstractCodeWriter pc, String owner) {
		byte type = r.readByte();
		return switch (type) {
			case T_REFERENCE -> new Var2(type, pool.getRefName(r, Constant.CLASS));
			case T_UNINITIAL -> new Var2(pc._monitor(r.readUnsignedShort()));
			case T_UNINITIAL_THIS -> new Var2(type, owner);
			default -> of(type, null);
		};
	}

	@SuppressWarnings("fallthrough")
	public static void writeFrames(List<Frame> frames, DynByteBuf w, ConstantPool cp) {
		Frame prev = null;
		w.putShort(frames.size());
		for (int j = 0; j < frames.size(); j++) {
			Frame frame = frames.get(j);

			int offset = frame.bci();
			if (j > 0) offset -= prev.bci() + 1;

			if ((offset & ~0xFFFF) != 0)
				throw new IllegalArgumentException("Illegal delta "+offset+":\n frame="+frame+"\n prev="+prev);

			int type = frame.type;
			type = switch (type) {
				case same -> offset < 64 ? offset : (frame.type = same_ex);
				case same_local_1_stack -> offset < 64 ? (offset + 64) : (frame.type = same_local_1_stack_ex);
				case append -> (251 + frame.locals.length);
				default -> type;
			};
			w.put(type);
			switch (frame.type) {
				case same: break;
				case same_local_1_stack_ex:
					w.putShort(offset);
				case same_local_1_stack:
					putVar(frame.stacks[0], w, cp);
				break;
				case chop, chop2, chop3:
				case same_ex:
					w.putShort(offset);
				break;
				case append:
					w.putShort(offset);
					for (int i = frame.locals.length + 251 - type, e = frame.locals.length; i < e; i++) {
						putVar(frame.locals[i], w, cp);
					}
				break;
				case full:
					w.putShort(offset).putShort(frame.locals.length);
					for (int i = 0, e = frame.locals.length; i < e; i++) {
						putVar(frame.locals[i], w, cp);
					}

					w.putShort(frame.stacks.length);
					for (int i = 0, e = frame.stacks.length; i < e; i++) {
						putVar(frame.stacks[i], w, cp);
					}
				break;
			}

			prev = frame;
		}
	}

	private static void putVar(Var2 v, DynByteBuf w, ConstantPool cp) {
		w.put(v.type);
		switch (v.type) {
			case T_REFERENCE -> w.putShort(cp.getClassId(v.owner));
			case T_UNINITIAL -> w.putShort(v.bci());
		}
	}

	public byte type() {return type;}
	public int bci() {return monitoredBci == null ? bci : monitoredBci.getValue();}
}