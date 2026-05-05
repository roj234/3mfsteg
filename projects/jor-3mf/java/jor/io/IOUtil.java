package jor.io;

import jor.text.CharList;
import jor.text.FastCharset;
import jor.text.TextReader;
import jor.util.ByteList;
import jor.util.NativeMemory;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * @author Jor234
 * @since 2021/5/29 22:1
 */
public final class IOUtil {
	public static final ThreadLocal<IOUtil> SharedBuf = ThreadLocal.withInitial(IOUtil::new);

	// region ThreadLocal part
	public final CharList charBuf = new CharList(1024);
	public final ByteList byteBuf = new ByteList(1024);

	private final ByteList.Slice slice = new ByteList.Slice();

	public final StringBuilder numberHelper = new StringBuilder(32);

	public static byte[] encodeUTF8(CharSequence str) {return getSharedByteBuf().putUTFData(str).toByteArray();}
	public static String decodeUTF8(byte[] bytes) {
		var TL = SharedBuf.get();
		var sb = TL.charBuf; sb.clear();
		FastCharset.UTF8().decodeFixedIn(TL.slice.setR(bytes, 0, bytes.length), bytes.length, sb);
		return sb.toString();
	}

	@Deprecated public ByteList wrap(byte[] b) { return slice.setR(b,0,b.length); }
	@Deprecated public ByteList wrap(byte[] b, int off, int len) { return slice.setR(b,off,len); }
	// endregion

	public static ByteList getSharedByteBuf() {
		ByteList o = SharedBuf.get().byteBuf; o.clear();
		return o;
	}

	public static CharList getSharedCharBuf() {
		CharList o = SharedBuf.get().charBuf; o.clear();
		return o;
	}

	//region InputStream/TextReader
	public static byte[] getResource(String path, Class<?> caller) throws IOException {
		var in = caller.getClassLoader().getResourceAsStream(path);
		if (in == null) throw new FileNotFoundException(path+" is not in jar "+caller.getName());
		return new ByteList(Math.max(in.available(), 4096)).readStreamFully(in).toByteArrayAndFree();
	}
	public static String getTextResourceIL(String path) throws IOException { return getTextResource(path, IOUtil.class); }
	public static String getTextResource(String path, Class<?> caller) throws IOException {
		var in = caller.getClassLoader().getResourceAsStream(path);
		if (in == null) throw new FileNotFoundException(path+" is not in jar "+caller.getName());
		try (var r = TextReader.from(in, StandardCharsets.UTF_8)) {
			return new CharList(Math.max(in.available()/3, 4096)).readFully(r).toStringAndFree();
		}
	}

	public static byte[] read(File file) throws IOException {
		long len = file.length();
		if (len > Integer.MAX_VALUE) throw new IOException("file > 2GB");
		byte[] data = new byte[(int) len];
		try (FileInputStream in = new FileInputStream(file)) {
			readFully(in, data);
			return data;
		}
	}
	public static byte[] read(InputStream in) throws IOException { return getSharedByteBuf().readStreamFully(in).toByteArray(); }


	public static String readString(File f) throws IOException {
		try (var r = TextReader.auto(f)) {
			return f.length() > 1048576L ? read1(r) : read(r);
		}
	}

	public static String read(Reader r) throws IOException { return getSharedCharBuf().readFully(r).toString(); }
	private static String read1(Reader r) throws IOException { return new CharList(1048576).readFully(r).toStringAndFree(); }

	public static void readFully(InputStream in, byte[] b) throws IOException {readFully(in, b, 0, b.length);}
	public static void readFully(InputStream in, byte[] b, int off, int len) throws IOException {
		while (len > 0) {
			int r = in.read(b, off, len);
			if (r < 0) throw new EOFException();
			len -= r;
			off += r;
		}
	}

	public static long skip(InputStream in, long count) throws IOException {
		long start = count;
		for(;;) {
			long i = in.skip(count);
			if (i == 0) break;
			count -= i;
			if (count == 0) break;
		}
		return start-count;
	}
	//endregion

	public static File deriveOutput(File src, String postfix) {
		var path = src.getName();
		int i = path.lastIndexOf('.');
		if (i < 0) return new File(src.getAbsolutePath()+postfix);
		return new File(src.getParentFile(), path.substring(0, i)+postfix+path.substring(i));
	}

	public static void copyFile(File source, File target) throws IOException {
		Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);}


	public static void createSparseFile(File file, long length) throws IOException {
		// noinspection all
		if (file.length() != length) {
			// noinspection all
			if (!file.isFile() || (file.length() < length && file.delete())) {
				FileChannel fc = FileChannel.open(file.toPath(), StandardOpenOption.WRITE, StandardOpenOption.CREATE_NEW, StandardOpenOption.SPARSE)
											.position(length-1);
				fc.write(ByteBuffer.wrap(new byte[1]));
				fc.close();
			} else if (length < Integer.MAX_VALUE) {
				RandomAccessFile raf = new RandomAccessFile(file, "rw");
				raf.setLength(length); // alloc
				raf.close();
			}
		} else if (length == 0) file.createNewFile();
	}

	public static long transferFileSelf(FileChannel cf, long from, long to, long len) throws IOException {
		if (from == to || len == 0) return len;

		long pos = cf.position();
		try {
			if (from > to ? to + len <= from : from + len <= to) { // 区间不交叉
				return cf.transferTo(from, len, cf.position(to));
			}

			if (len <= 1048576) {
				ByteBuffer direct = ByteBuffer.allocateDirect((int) len);
				try {
					direct.position(0).limit((int) len);
					cf.read(direct, from);
					direct.position(0);
					return cf.position(to).write(direct);
				} finally {
					NativeMemory.freeDirectBuffer(direct);
				}
			} else {
				File tmpPath = new File(System.getProperty("java.io.tmpdir"));
				File tmpFile;
				do {
					tmpFile = new File(tmpPath, "FUT~"+(float)Math.random()+".tmp");
				} while (tmpFile.exists());

				try (FileChannel ct = FileChannel.open(tmpFile.toPath(),
					StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, StandardOpenOption.READ, StandardOpenOption.DELETE_ON_CLOSE)) {
					cf.transferTo(from, len, ct.position(0));
					return ct.transferTo(0, len, cf.position(to));
				}
			}
		} finally {
			// 还原位置
			cf.position(pos+len);
		}
	}

	public static void closeSilently(@Nullable AutoCloseable c) {
		if (c != null) try {
			c.close();
		} catch (Throwable e) {
			new UnsupportedOperationException(c.getClass()+"在关闭时抛出了异常！", e).printStackTrace();
		}
	}
}