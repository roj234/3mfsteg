package jor;

import jor.zip.ZEntry;
import jor.zip.ZipFile;
import jor.zip.ZipFileWriter;
import jor.collect.MyHashMap;
import jor.collect.SimpleList;
import jor.config.ParseException;
import jor.config.XMLParser;
import jor.config.data.CEntry;
import jor.config.data.Document;
import jor.config.data.Element;
import jor.config.data.Node;
import jor.crypt.ChaCha;
import jor.crypt.IvParameterSpecNC;
import jor.crypt.ReedSolomonECC;
import jor.io.IOUtil;
import jor.text.CharList;
import jor.text.TextReader;
import jor.ui.*;
import jor.util.BitBuffer;
import jor.util.ByteList;
import jor.util.DynByteBuf;

import javax.crypto.Cipher;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

import static jor.ui.Interactive.*;
import static jor.ui.Text.of;

/**
 * @author Jor234-N
 * @since 2025/5/8 10:14
 */
public class ThreeMFSteg {
	private static final class Model {
		int totalBits;
		ZipFile archive;
		List<Geometry> geometries = new ArrayList<>();
	}
	private static class Geometry {
		String fileName;
		Document document;
		Element vertices, triangles;
	}
	private static final class Vertice {
		final Map<String, CEntry> attributes;
		final String refId;
		int value;

		public Vertice(Map<String, CEntry> attributes, String x, int x1) {
			this.attributes = attributes;
			this.refId = x;
			this.value = x1;
		}

		public void setValue(int value) {
			this.value = value;
			this.attributes.put(refId, CEntry.valueOf(String.valueOf(Float.intBitsToFloat(value))));
		}
	}

	public static void main(String[] args) throws Exception {
		start(of("欢迎使用3MFStenography"));

		File input = inputFile(of("请打开参考模型"));
		if (input == null) {
			end(of("未提供文件"));
			return;
		}

		int algorithm = radio(of("请选择加密方式"), new Completion(of("基于顺序的水印"), of("v1. VERTICALS + TRIANGLES")));
		if (algorithm != 0) return;

		Model reference = loadModel(input);

		var privateKey = new File(".3mfsteg.key");
		var cipher = new ChaCha();
		var random = SecureRandom.getInstanceStrong();
		byte[] key;
		if (privateKey.length() == 32) {
			key = IOUtil.read(privateKey);
		} else {
			key = random.generateSeed(32);
			try (var fos = new FileOutputStream(privateKey)) {
				fos.write(key);
			}
		}

		File output;
		boolean add = confirm(of("添加     验证"));
		if (add) {
			Vertice[] bitArray = readData(reference);
			int maxLength = bitArray.length / 8;

			stepInfo(of("能添加"+maxLength+"字节的信息\n信息使用.3mfsteg.key中的密钥加密\n额外需要2个字节表示信息长度，压缩标记，加密标记\n额外需要8个字节存储初始化向量\n如果你添加的信息少于该长度，多余的信息将被用于纠错，不过可能没用"));

			var plaintext = IOUtil.getSharedByteBuf();
			plaintext.put(0).put(input(of("隐藏的数据")).getBytes(Charset.forName("GB18030")));

			Deflater def = new Deflater(Deflater.BEST_COMPRESSION, true);
			def.setInput(plaintext.list, 1, plaintext.wIndex()-1);
			def.finish();

			byte[] tmp = new byte[plaintext.wIndex()];
			int compressedSize = def.deflate(tmp);
			if (compressedSize+1 < plaintext.wIndex()) {
				plaintext.clear();
				plaintext.put(1).put(tmp, 0, compressedSize);
			} else {
				plaintext.put(0);
			}

			byte[] iv = Arrays.copyOf(random.generateSeed(8), 12);
			cipher.init(Cipher.ENCRYPT_MODE, key, new IvParameterSpecNC(iv), null);
			var out = new ByteList().put(iv, 0, 8);
			cipher.crypt(plaintext, out);

			ByteList code = new ByteList();

			var reedSolomonECC = new ReedSolomonECC(out.readableBytes(), maxLength - out.readableBytes());
			reedSolomonECC.generateCode(out.slice(), code);

			cipher.cryptFinal(code, out);

			while (out.readableBytes() < (bitArray.length + 7) / 8)
				out.put(random.nextInt());

			int i = stepPending(of("编码"));

			mangle(out, bitArray);

			output = IOUtil.deriveOutput(input, "-steg");

			stepUndo(i);
			i = stepPending(of("保存"));

			try {
				saveModel(output, reference);
				stepUndo(i);
				stepSuccess(of("编码&保存"));
				end(of("操作成功"));
			} catch (Exception e) {
				stepUndo(i);
				stepError(of(e.toString()));
				end(of("发生了错误"));
			}
		} else {
			output = inputFile(of("被隐写的文件"));
			Model mangled = loadModel(output);
			DynByteBuf data = compare(reference, mangled);

			byte[] iv = Arrays.copyOf(data.readBytes(8), 12);
			cipher.init(Cipher.DECRYPT_MODE, key, new IvParameterSpecNC(iv), null);

			ByteList out = new ByteList();
			cipher.cryptFinal(data, out);

			boolean compressed = out.readBoolean();
			if (compressed) {
				var inf = new Inflater(true);
				inf.setInput(out.toByteArray());

				out.clear();
				out.ensureCapacity(4096);
				int uncompressedSize = inf.inflate(out.list);
				out.wIndex(uncompressedSize);
			}
			stepInfo(of("十六进制结果: ").append(of(out.hex()).color16(Terminal.WHITE)).append(Terminal.reset));
			int i = out.readZeroTerminate(out.readableBytes());
			end(of("文本结果: ").append(of(new String(out.slice(i).toByteArray(), Charset.forName("GB18030"))).color16(Terminal.WHITE)).append(Terminal.reset));
		}
	}

	private static String input(Text text) {
		int i = stepPending(text);
		String s = Terminal.readLine(new Shell(" > "), Argument.rest());
		if (s == null) {
			stepUndo(i);
			stepError(of("您取消了操作"));
		} else {
			stepUndo(1);
			Terminal.directWrite(Terminal.Screen.clearLine);
			stepUndo(i);
			stepSuccess(of(s));
		}
		return s;
	}
	private static File inputFile(Text text) {
		int i = stepPending(text);
		File file = Terminal.readLine(new Shell(" > "), Argument.file());
		if (file == null) {
			stepUndo(i);
			stepError(of("您取消了操作"));
		} else {
			stepUndo(1);
			Terminal.directWrite(Terminal.Screen.clearLine);
			stepUndo(i);
			stepSuccess(of(file.getAbsolutePath()));
		}
		return file;
	}

	private static void mangle(DynByteBuf out, Vertice[] bitArray) {
		var bitReader = new BitBuffer(out);

		// 这里可以修改
		for (int i = 0; i < bitArray.length; i++) {
			int i1 = bitReader.readBit1();
			if (i1 != 0) {
				bitArray[i].setValue(bitArray[i].value ^ 1);
			}
		}
	}
	private static DynByteBuf compare(Model reference, Model mangled) {
		Vertice[] referenceData = readData(reference);
		Vertice[] mangledData = readData(mangled);

		ByteList ob = new ByteList();
		var bb = new BitBuffer(ob);

		if (referenceData.length != mangledData.length) throw new IllegalArgumentException("文件已被修改");

		for (int i = 0; i < referenceData.length; i++) {
			int xor = referenceData[i].value ^ mangledData[i].value;
			bb.writeBit(1, xor);
		}

		bb.endBitWrite();
		return ob;
	}
	private static Vertice[] readData(Model model) {
		model.geometries.sort((o1, o2) -> o1.fileName.compareTo(o2.fileName));
		var points = new SimpleList<Vertice>();
		for (Geometry geometry : model.geometries) {
			List<Node> childNodes2 = geometry.vertices._childNodes();
			for (int i = 0; i < childNodes2.size(); i++) {
				Node node = childNodes2.get(i).asElement();
				var attributes = node.attributesForRead();
				points.add(new Vertice(attributes, "x", Float.floatToRawIntBits(attributes.get("x").asFloat())));
				points.add(new Vertice(attributes, "y", Float.floatToRawIntBits(attributes.get("y").asFloat())));
				points.add(new Vertice(attributes, "z", Float.floatToRawIntBits(attributes.get("z").asFloat())));
			}
		}
		points.sort((o1, o2) -> Integer.compareUnsigned(o1.value & ~1, o2.value & ~1));
		return points.toArray(new Vertice[points.size()]);
	}

	private static Model loadModel(File input) throws IOException, ParseException {
		var model = new Model();
		var zf = new ZipFile(input);
		int totalBits = 0;
		try {
			for (ZEntry entry : zf.entries()) {
				if (entry.getName().startsWith("3D/Objects/") && entry.getName().endsWith(".model")) {
					try (var tr = TextReader.from(zf.getStream(entry), StandardCharsets.UTF_8)) {
						Document doc = XMLParser.parses(tr);
						var info = new Geometry();
						info.fileName = entry.getName();
						info.document = doc;
						info.vertices = (Element) doc.querySelector("/model/resources/object/mesh/vertices");
						info.triangles = (Element) doc.querySelector("/model/resources/object/mesh/triangles");

						if (info.vertices == null || info.triangles == null) {
							stepWarn(of("发现空模型文件: ").append(of(entry.getName()).bgColor16(Terminal.YELLOW).color16(Terminal.BLACK)).append(Terminal.reset));
							continue;
						}

						model.geometries.add(info);
						totalBits += info.vertices._childNodes().size();
					}
				}
			}
		} catch (Exception e) {
			zf.close();
			throw e;
		}
		model.archive = zf;
		model.totalBits = totalBits;
		return model;
	}
	private static void saveModel(File output, Model mangled) throws IOException {
		Map<String, Geometry> namedResource = new MyHashMap<>();
		for (Geometry geometry : mangled.geometries) {
			namedResource.put(geometry.fileName, geometry);
		}
		ByteList byteList = IOUtil.getSharedByteBuf();
		try (var zfw = new ZipFileWriter(output)) {
			for (ZEntry entry : mangled.archive.entries()) {
				var resource = namedResource.get(entry.getName());
				if (resource != null) {
					zfw.beginEntry(entry, false);
					CharList buf = resource.document.toCompatXML();
					byteList.clear();
					byteList.putUTFData(buf).writeToStream(zfw);
					zfw.closeEntry();
				} else {
					zfw.copy(mangled.archive, entry);
				}
			}
		}
	}
}
