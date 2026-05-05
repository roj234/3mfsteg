package jor.util;

/**
 * @author Roj234
 * @since 2022/10/8 8:22
 */
public class BitBuffer {
	public DynByteBuf list;
	public BitBuffer(DynByteBuf list) { init(list); }
	public BitBuffer init(DynByteBuf buf) {
		list = buf;
		bitPos = 0;
		ob = 0;
		return this;
	}

	public byte bitPos;

	public final int readBit1() {
		byte bi = bitPos;
		int bit = ((list.get(list.rIndex) << (bi & 0x7)) >>> 7) & 0x1;

		list.rIndex += (++bi) >> 3;
		bitPos = (byte) (bi & 0x7);
		return bit;
	}

	public long ob;

	public final void writeBit(int bit, int val) {
		int len = bitPos + bit;
		// max 32+7 bits in buffer
		long buf = (ob << bit) | (val & 0xFFFFFFFFL);

		while (len > 8) {
			len -= 8;
			list.put((byte) (buf >>> len));
		}

		this.ob = buf;
		bitPos = (byte) len;
	}
	public final void endBitWrite() {
		if (bitPos > 0) {
			list.put((byte)(ob << (8 - bitPos)));
			bitPos = 0;
		}
		ob = 0;
	}
}