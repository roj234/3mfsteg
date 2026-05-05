package jor.asm.attr;

import jor.asm.cp.ConstantPool;
import jor.util.DynByteBuf;
import jor.util.TypedKey;

/**
 * @author Jor234
 * @since 2021/5/26 23:26
 */
public abstract class Attribute {
	public static <T> TypedKey<T> createAttributeName(String name) {
		return new TypedKey<>(name);
	}

	public static final TypedKey<Annotations>
		RtAnnotations = createAttributeName("RuntimeVisibleAnnotations"),
		ClAnnotations = createAttributeName("RuntimeInvisibleAnnotations");

	public abstract String name();

	public void toByteArray(DynByteBuf w, ConstantPool pool) {
		w.putShort(pool.getUtfId(name())).putInt(0);
		int i = w.wIndex();
		toByteArrayNoHeader(w, pool);
		w.putInt(i-4, w.wIndex()-i);
	}
	public void toByteArrayNoHeader(DynByteBuf w, ConstantPool cp) { w.put(getRawData()); }

	public boolean writeIgnore() { return false; }

	public abstract String toString();

	public DynByteBuf getRawData() { throw new UnsupportedOperationException(getClass().getName()); }
}