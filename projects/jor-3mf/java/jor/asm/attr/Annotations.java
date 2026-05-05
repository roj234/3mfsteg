package jor.asm.attr;

import jor.asm.annotation.Annotation;
import jor.asm.cp.ConstantPool;
import jor.collect.SimpleList;
import jor.io.IOUtil;
import jor.text.CharList;
import jor.util.DynByteBuf;

import java.util.Collections;
import java.util.List;

/**
 * @author Jor234
 * @since 2021/1/1 23:12
 */
public final class Annotations extends Attribute {
	public Annotations(boolean visibleForRuntime, Annotation annotation) {
		vis = visibleForRuntime;
		annotations = Collections.singletonList(annotation);
	}

	public final boolean vis;
	public List<Annotation> annotations;

	@Override
	public boolean writeIgnore() { return annotations.isEmpty(); }

	@Override
	public String name() { return vis?"RuntimeVisibleAnnotations":"RuntimeInvisibleAnnotations"; }

	@Override
	public void toByteArrayNoHeader(DynByteBuf w, ConstantPool pool) {
		w.putShort(annotations.size());
		for (int i = 0; i < annotations.size(); i++) {
			annotations.get(i).toByteArray(w, pool);
		}
	}

	public static List<Annotation> parse(ConstantPool pool, DynByteBuf r) {
		int len = r.readUnsignedShort();
		List<Annotation> annos = new SimpleList<>(len);
		while (len-- > 0) annos.add(Annotation.parse(pool, r));
		return annos;
	}

	public final String toString() { return toString(IOUtil.getSharedCharBuf(), 0).toString(); }
	public final CharList toString(CharList sb, int prefix) {
		if (!annotations.isEmpty()) {
			for (int i = 0; i < annotations.size(); i++) {
				sb.padEnd(' ', prefix).append(annotations.get(i)).append('\n');
			}
		}
		return sb;
	}
}