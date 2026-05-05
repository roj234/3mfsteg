package jor.crypt;

import jor.reflect.Bypass;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import static jor.reflect.Unaligned.U;

/**
 * s is either software or stream
 * @author Jor233
 * @since 2024/3/19 14:08
 */
public class CRC32 {
	public static final int[] crcTab = new int[256];
	static {
		int poly = Integer.reverse(0x04C11DB7);
		for (int i = 255; i >= 0; i--) {
			int c = i;
			for (int bit = 7; bit >= 0; bit--) {
				c = (c & 1) != 0 ? (c >>> 1) ^ poly : (c >>> 1);
			}
			crcTab[i] = c;
		}
	}

	@Contract(pure = true)
	public static int crc32(@NotNull byte[] b, int off, int count) { return retVal(update(initial, b, off, count)); }
	@Contract(pure = true)
	public static int crc32(long address, int count) { return retVal(update(initial, address, count)); }

	@Contract(pure = true)
	public static int update(int crc, long off, int len) {
		if (HWAC != null) return HWAC.updateByteBuffer(crc, off, 0, len);

		while (len-- > 0) crc = (crc >>> 8) ^ crcTab[(crc ^ (U.getByte(off++) & 0xFF)) & 0xFF];
		return crc;
	}

	@Contract(pure = true)
	public static int update(int crc, @NotNull byte[] b, int off, int len) {
		if (HWAC != null) return HWAC.updateBytes(crc, b, off, len);

		while (len-- > 0) crc = (crc >>> 8) ^ crcTab[(crc ^ (b[off++] & 0xFF)) & 0xFF];
		return crc;
	}

	@Contract(pure = true)
	public static int update(int crc, int b) { return HWAC != null ? HWAC.update(crc, b) : updateS(crc, b); }

	public static int updateS(int crc, int b) { return (crc >>> 8) ^ crcTab[(crc ^ (b & 0xFF)) & 0xFF]; }

	public static int retVal(int crc) { return HWAC != null ? crc : ~crc; }

	private interface CRC32h {
		int update(int crc, int b);
		int updateBytes(int crc, byte[] b, int off, int len);
		int updateByteBuffer(int alder, long addr, int off, int len);
	}
	private static final CRC32h HWAC;
	static {
		CRC32h hwac;
		try {
			hwac = Bypass.builder(CRC32h.class).inline().delegate(java.util.zip.CRC32.class, "update", "updateBytes", "updateByteBuffer").build();
		} catch (Exception e) {
			e.printStackTrace();
			hwac = null;
		}
		HWAC = hwac;
	}

	public static final int initial = HWAC != null ? 0 : -1;
}