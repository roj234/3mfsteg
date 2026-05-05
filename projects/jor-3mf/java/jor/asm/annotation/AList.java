package jor.asm.annotation;

import jor.asm.type.Type;
import jor.config.data.CEntry;
import jor.config.data.CList;
import jor.text.CharList;

import java.util.Collections;
import java.util.List;

/**
 * @author Jor234
 * @since 2021/1/9 14:23
 */
public final class AList extends CList {
	public static final AList EMPTY = new AList(Collections.emptyList());

	public AList(List<CEntry> v) {super(v);}

	public Type getType(int i) {return ((AClass) elements.get(i)).value;}
	public String getEnumValue(int j) {return ((AEnum) elements.get(j)).field;}
	public AList getArray(int i) {return (AList) elements.get(i);}
	public Annotation getAnnotation(int i) {return (Annotation) elements.get(i);}

	public String toString() {
		CharList sb = new CharList().append('{');
		if (elements.size() > 0) {
			int i = 0;
			while (true) {
				sb.append(elements.get(i));
				if (++i == elements.size()) break;
				sb.append(", ");
			}
		}
		return sb.append('}').toStringAndFree();
	}
}