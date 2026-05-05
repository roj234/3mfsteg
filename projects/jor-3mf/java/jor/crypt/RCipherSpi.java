package jor.crypt;

import jor.util.DynByteBuf;

import javax.crypto.BadPaddingException;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.ShortBufferException;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.ProviderException;
import java.security.SecureRandom;
import java.security.spec.AlgorithmParameterSpec;

/**
 * @author Jor234
 * @since 2023/4/29 0:08
 */
public abstract class RCipherSpi {
	public static final int ENCRYPT_MODE = RCipherSpi.ENCRYPT_MODE;
	public static final int DECRYPT_MODE = RCipherSpi.DECRYPT_MODE;

	public int engineGetBlockSize() { return 0; }
	public int engineGetOutputSize(int in) { return in; }

	public void init(int mode, byte[] key) throws InvalidKeyException {
		try {
			init(mode, key, null, null);
		} catch (InvalidAlgorithmParameterException e) {
			throw new ProviderException("Unexpected error", e);
		}
	}
	public abstract void init(int mode, byte[] key, AlgorithmParameterSpec par, SecureRandom random) throws InvalidAlgorithmParameterException, InvalidKeyException;

	public void insertAAD(DynByteBuf aad) {
		throw new UnsupportedOperationException("The underlying Cipher implementation does not support this method");
	}
	public abstract void crypt(DynByteBuf in, DynByteBuf out) throws ShortBufferException;
	public void cryptOneBlock(DynByteBuf in, DynByteBuf out) {
		throw new IllegalStateException(getClass().getName() + " is not a block cipher");
	}
	public final void cryptFinal(DynByteBuf in, DynByteBuf out) throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {
		crypt(in, out);
		cryptFinal1(in, out);
	}
	protected void cryptFinal1(DynByteBuf in, DynByteBuf out) throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {}

	public int cryptInline(DynByteBuf in, int length) {
		DynByteBuf inCopy = in.slice(in.rIndex, length);

		int pos = in.wIndex();
		in.wIndex(in.rIndex);
		try {
			cryptFinal(inCopy, in);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		return in.wIndex() - pos;
	}
}