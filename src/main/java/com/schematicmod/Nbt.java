package com.schematicmod;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Tiny dependency-free NBT reader: compounds -> Map, lists -> List, arrays -> primitive arrays. */
public final class Nbt {
	private Nbt() {}

	public static Map<String, Object> read(Path file) throws IOException {
		byte[] raw = Files.readAllBytes(file);
		InputStream in = new ByteArrayInputStream(raw);
		if (raw.length > 2 && (raw[0] & 0xFF) == 0x1f && (raw[1] & 0xFF) == 0x8b) {
			in = new GZIPInputStream(in, 1 << 16);
		}
		try (DataInputStream d = new DataInputStream(new BufferedInputStream(in, 1 << 16))) {
			int type = d.readUnsignedByte();
			if (type != 10) throw new IOException("Not an NBT file (root is not a compound)");
			d.readUTF();
			return readCompound(d);
		}
	}

	private static Map<String, Object> readCompound(DataInputStream d) throws IOException {
		Map<String, Object> map = new LinkedHashMap<>();
		while (true) {
			int t = d.readUnsignedByte();
			if (t == 0) break;
			String name = d.readUTF();
			map.put(name, readPayload(d, t));
		}
		return map;
	}

	private static Object readPayload(DataInputStream d, int type) throws IOException {
		switch (type) {
			case 1: return d.readByte();
			case 2: return d.readShort();
			case 3: return d.readInt();
			case 4: return d.readLong();
			case 5: return d.readFloat();
			case 6: return d.readDouble();
			case 7: {
				int n = d.readInt();
				byte[] a = new byte[n];
				d.readFully(a);
				return a;
			}
			case 8: return d.readUTF();
			case 9: {
				int et = d.readUnsignedByte();
				int n = d.readInt();
				List<Object> l = new ArrayList<>(Math.min(Math.max(n, 0), 1 << 16));
				for (int i = 0; i < n; i++) l.add(readPayload(d, et));
				return l;
			}
			case 10: return readCompound(d);
			case 11: {
				int n = d.readInt();
				int[] a = new int[n];
				for (int i = 0; i < n; i++) a[i] = d.readInt();
				return a;
			}
			case 12: {
				int n = d.readInt();
				long[] a = new long[n];
				for (int i = 0; i < n; i++) a[i] = d.readLong();
				return a;
			}
			default: throw new IOException("Unknown NBT tag type " + type);
		}
	}

	@SuppressWarnings("unchecked")
	public static Map<String, Object> map(Object o) {
		return o instanceof Map ? (Map<String, Object>) o : Collections.<String, Object>emptyMap();
	}

	@SuppressWarnings("unchecked")
	public static List<Object> list(Object o) {
		return o instanceof List ? (List<Object>) o : Collections.<Object>emptyList();
	}

	public static int i(Object o) {
		return o instanceof Number ? ((Number) o).intValue() : 0;
	}

	public static String s(Object o) {
		return o instanceof String ? (String) o : "";
	}
}
