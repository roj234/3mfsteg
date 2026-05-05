package jor.asm;

import jor.asm.cp.Constant;
import jor.asm.cp.CstTop;
import jor.asm.insn.Label;
import jor.asm.type.Type;
import jor.collect.IntMap;
import jor.collect.SimpleList;
import jor.util.ArrayCache;
import jor.util.ByteList;
import jor.util.DynByteBuf;
import jor.util.Helpers;

/**
 * @author Jor234
 * @since 2020/10/28 23:14
 */
public final class AsmCache {
	private static final ThreadLocal<AsmCache> BUFFERS = ThreadLocal.withInitial(AsmCache::new);

	public static AsmCache local() { return BUFFERS.get(); }
	@Deprecated public static void reset() { BUFFERS.remove(); }

	private ByteList buf;
	public static ByteList buf() {
		AsmCache inst = BUFFERS.get();
		var buf = inst.buf;
		if (buf == null) buf = new ByteList(4096);
		else buf.clear();
		inst.buf = null;
		return buf;
	}
	public static void buf(ByteList x) {
		var inst = BUFFERS.get();
		inst.buf = x;
	}

	private final SimpleList<Type> mp = new SimpleList<>();
	public <T> SimpleList<T> methodTypeTmp() {mp.clear(); return Helpers.cast(mp);}

	private final Object[][] cpArr = new Object[10][];
	private int cpCount;

	public void getCpWriter(SimpleList<Constant> constants) {
		if (cpCount == 10) return;
		int i = cpCount++;
		Object[] objects = cpArr[i];
		if (objects == null) objects = new Object[1024];

		if (constants.isEmpty()) {
			constants._setArray(objects);
		}
	}

	public void freeCpWriter(SimpleList<Constant> constants, boolean discard) {
		if (cpCount == 0) return;

		Object[] cpArray = constants.getInternalArray();

		if (discard) constants._setArray(null);
		else {
			if (cpArray.length == constants.size()) return;
			constants.trimToSize();
		}

		int len = constants.size();
		for (int i = len-1; i >= 0; i--) cpArray[i] = null;

		cpArr[--cpCount] = cpArray;
	}

	private final IntMap<Label> pcm = new IntMap<>();
	public IntMap<Label> getBciMap() {pcm.clear(); return pcm;}

	private byte[] xInsn_sharedSegmentData = new byte[256];
	private int xInsn_sharedSegmentUsed = 0;
	public byte[] getArray(int length) {
		int avail = xInsn_sharedSegmentData.length - xInsn_sharedSegmentUsed;
		if (avail < length) {
			if (length > 127) return new byte[length];

			xInsn_sharedSegmentData = ArrayCache.getByteArray(256,false);
			xInsn_sharedSegmentUsed = 0;
		}
		return xInsn_sharedSegmentData;
	}
	public int getOffset(byte[] array, int length) {
		if (array != xInsn_sharedSegmentData) return 0;

		int x = xInsn_sharedSegmentUsed;
		xInsn_sharedSegmentUsed = x+length;
		return x;
	}

	public final int[] xInsn_sharedRefPos = new int[512];
	public int[] getIntArray_(int len) {
		if (xInsn_sharedRefPos.length < len) return ArrayCache.getIntArray(len,0);
		return xInsn_sharedRefPos;
	}

	public final CstTop fp = new CstTop();

	@Deprecated
	public DynByteBuf copy(DynByteBuf src) {return src.slice();}
}