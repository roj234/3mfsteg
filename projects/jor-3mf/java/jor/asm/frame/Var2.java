package jor.asm.frame;

import jor.asm.cp.Constant;
import jor.asm.insn.Label;
import jor.asm.type.Type;

import java.util.Objects;

/**
 * @author Jor234
 * @since 2021/6/2 23:28
 */
public final class Var2 {
	public static final byte T_TOP = 0, T_INT = 1, T_FLOAT = 2, T_DOUBLE = 3, T_LONG = 4, T_NULL = 5, T_UNINITIAL_THIS = 6, T_REFERENCE = 7, T_UNINITIAL = 8, T_ANY = 11, T_ANY2 = 12, T_INITIALIZED_THIS = 13;

	public byte type;
	public String owner;
	public int bci;
	public Label monitor_bci;
	public Constant value;

	public static final Var2
		TOP = new Var2(T_TOP),
		INT = new Var2(T_INT),
		FLOAT = new Var2(T_FLOAT),
		DOUBLE = new Var2(T_DOUBLE),
		LONG = new Var2(T_LONG);

	public static Var2 of(Type type) {
		return switch (type.getActualType()) {
			case Type.VOID -> null;
			case Type.BOOLEAN, Type.BYTE, Type.CHAR, Type.SHORT, Type.INT -> INT;
			case Type.FLOAT -> FLOAT;
			case Type.DOUBLE -> DOUBLE;
			case Type.LONG -> LONG;
			case Type.CLASS -> new Var2(T_REFERENCE, type.getActualClass());
			default -> throw new IllegalStateException("Unexpected type: "+type);
		};
	}
	public static Var2 of(byte type, CharSequence klass) {
		return switch (type) {
			case T_TOP -> TOP;
			case T_INT -> INT;
			case T_FLOAT -> FLOAT;
			case T_DOUBLE -> DOUBLE;
			case T_LONG -> LONG;
			case T_NULL -> new Var2(T_NULL);
			case T_REFERENCE, T_UNINITIAL, T_UNINITIAL_THIS -> new Var2(type, klass.toString());
			default -> throw new IllegalStateException("Unexpected type: "+type);
		};
	}

	public Var2(byte type) {this.type = type;}
	public Var2(byte type, String owner) {
		this.type = type;
		this.owner = Objects.requireNonNull(owner, "owner");
	}
	public Var2(Label init_bci) {
		this.type = T_UNINITIAL;
		this.monitor_bci = init_bci;
	}

	public int bci() {return monitor_bci == null ? bci : monitor_bci.getValue();}

	public Var2 copy() {
		if (type <= 5) return this;

		Var2 c = new Var2(type);
		c.bci = bci;
		c.monitor_bci = monitor_bci;
		c.owner = owner;
		return c;
	}
}