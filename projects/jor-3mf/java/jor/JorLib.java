package jor;

import jor.collect.MyHashMap;
import jor.io.source.CompositeSource;
import jor.io.source.FileSource;
import jor.io.source.Source;
import jor.util.OS;
import org.jetbrains.annotations.Contract;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author Jor233
 * @since 2021/10/15 12:57
 */
public final class JorLib {
	public static final Map<Object, Object> BLACKBOARD = new MyHashMap<>();
	/**
	 * 解析注释<b>初始化Flag</b> <br>
	 * 适用于: JSON YAML CCJSON CCYAML TOML
	 */
	public static final int COMMENT = 1;
	/**
	 * 弱化部分解析限制 <br>
	 * 适用于: YAML CCYAML TOML XML
	 */
	public static final int LENIENT = 1;
	public static final short TRUE = 9;
	public static final short FALSE = 10;
	public static final short NULL = 11;
	public static final Pattern SPLIT_ARCHIVE_PATTERN = Pattern.compile("\\.[0zZ]01$");

	/**
	 * 用于某些类加载顺序强相关的依赖注入
	 * @author Jor234
	 * @since 2024/7/22 6:49
	 */
	public static Object inject(String s) {return BLACKBOARD.get(s);}

	private static final String LibName = "libJorAnsi";
	public static final int WIN32 = 1, ANSI_READBACK = 2;
	public static boolean hasNative(int bit) {return (bits&(1L << bit)) != 0;}

	private static final long bits;

	static {
		long t = 0;
		block:
		try {
			if (!loadLibrary()) break block;
			t = init();
		} catch (Throwable e) {
			e.printStackTrace();
		}

		bits = t;
	}

	private static boolean loadLibrary() throws Exception {
		if (OS.ARCH == 64) {
			String ext = OS.CURRENT.libext();
			String hash = "v1";

			var in = JorLib.class.getClassLoader().getResourceAsStream(LibName + ext);
			if (in != null) {
				File tmp = new File(System.getProperty("java.io.tmpdir"), LibName + hash + ext);
				if (!tmp.isFile()) {
					byte[] buf = new byte[4096];
					try (var out = new FileOutputStream(tmp)) {
						do {
							int r = in.read(buf);
							if (r <= 0) break;
							out.write(buf, 0, r);
						} while (true);
						in.close();
					}
				}

				System.load(tmp.getAbsolutePath());
				return true;
			}
		}

		System.err.println("JorLib Warning: 您的平台没有可用的二进制，部分功能将不可用.");
		return false;
	}

	private static native long init();

	public static int getMin2PowerOf(int cap) {
		int n = -1 >>> Integer.numberOfLeadingZeros(cap - 1);
		return (n < 0) ? 1 : (n >= 1073741824) ? 1073741824 : n + 1;
	}

	public static long getMin2PowerOf(long cap) {
		long n = -1L >>> Long.numberOfLeadingZeros(cap - 1);
		return (n < 0) ? 1 : (n >= 4611686018427387904L) ? 4611686018427387904L : n + 1;
	}

	@Contract(pure = true)
	public static int[] unpackI(String data) {
		int length = data.length();
		int[] array = new int[(length * 7) >>> 5];
		int arrayIndex = 0;
		int bitIndex = 31;
		int buffer = 0;

		for (int i = 0; i < length; i++) {
			int value = data.charAt(i) - 1;

			for (int j = 6; j >= 0; j--) {
				buffer |= ((value>>j)&1) << bitIndex;

				if (bitIndex-- == 0) {
					array[arrayIndex++] = buffer;
					buffer = 0;
					bitIndex = 31;
				}
			}
		}

		return array;
	}

	@Contract(pure = true)
	public static byte[] unpackB(String data) {
		int length = data.length();
		byte[] array = new byte[(length * 7) >>> 3];
		int arrayIndex = 0;
		int bitIndex = 7;
		int buffer = 0;

		for (int i = 0; i < length; i++) {
			int value = data.charAt(i) - 1;

			for (int j = 6; j >= 0; j--) {
				buffer |= ((value>>j)&1) << bitIndex;

				if (bitIndex-- == 0) {
					array[arrayIndex++] = (byte) buffer;
					buffer = 0;
					bitIndex = 7;
				}
			}
		}

		return array;
	}

	public static Source tryOpenSplitArchive(File file, boolean readonly) throws IOException {
		Matcher m = SPLIT_ARCHIVE_PATTERN.matcher(file.getName());
		if (m.find()) {
			String s = file.getAbsolutePath();
			return CompositeSource.dynamic(new File(s.substring(0, s.length() + m.start() - m.end())), !readonly);
		} else {
			return new FileSource(file, !readonly);
		}
	}
}