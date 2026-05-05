package jor.asm.annotation;

import jor.asm.cp.*;
import jor.asm.type.Type;
import jor.config.data.CEntry;
import jor.util.DynByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * @author Jor234
 * @since 2021/5/29 17:16
 */
public abstract class AnnVal extends CEntry {
	public static void serialize(CEntry entry, DynByteBuf w, ConstantPool pool) {
		var serializer = new ToJVMAnnotation();
		serializer.init(pool, w);
		entry.accept(serializer);
	}

	public static CEntry valueOf(Type type) {return new AClass(type);}
	public static CEntry ofEnum(String name, String name1) {return new AEnum(name, name1);}

	public static final char STRING = 's', ENUM = 'e', ANNOTATION_CLASS = 'c', ANNOTATION = '@';

	public static CEntry parse(ConstantPool pool, DynByteBuf r) {
		int type = r.readUnsignedByte();
		switch (type) {
			case Type.BOOLEAN, Type.BYTE, Type.SHORT, Type.CHAR, Type.INT:
			case Type.DOUBLE, Type.FLOAT, Type.LONG, STRING, ANNOTATION_CLASS:
				Constant c = pool.get(r);
				return switch (type) {
					case Type.BOOLEAN -> valueOf(((CstInt) c).value != 0);
					case Type.BYTE -> valueOf((byte) ((CstInt) c).value);
					case Type.SHORT -> valueOf((short) ((CstInt) c).value);
					case Type.CHAR -> valueOf((char) ((CstInt) c).value);
					case Type.INT -> valueOf(((CstInt) c).value);
					case Type.LONG -> valueOf(((CstLong) c).value);
					case Type.FLOAT -> valueOf(((CstFloat) c).value);
					case Type.DOUBLE -> valueOf(((CstDouble) c).value);
					case STRING -> valueOf(((CstUTF) c).str());
					case ANNOTATION_CLASS -> valueOf(Type.fieldDesc(((CstUTF) c).str()));
					default -> throw new IllegalStateException("Unexpected value: " + type);
				};
			case ENUM: return new AEnum(checkSemicolon(((CstUTF) pool.get(r)).str()), ((CstUTF) pool.get(r)).str());
			case ANNOTATION: return Annotation.parse(pool, r);
			case Type.ARRAY:
				int len = r.readUnsignedShort();
				List<CEntry> annos = new ArrayList<>(len);
				while (len-- > 0) annos.add(parse(pool, r));
				return new AList(annos);
		}
		throw new IllegalArgumentException("Unknown annotation value type '"+(char) type+"'");
	}

	static String checkSemicolon(String str) {
		if (!str.endsWith(";")) throw new IllegalArgumentException("无效的枚举类型:"+str);
		return str;
	}

	@Override public final jor.config.data.Type getType() {return jor.config.data.Type.OTHER;}
	@Override public abstract char dataType();
}