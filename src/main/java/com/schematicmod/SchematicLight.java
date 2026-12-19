package com.schematicmod;

import java.util.Arrays;

/** Small light engine for a schematic: sky light (open to the sky above/at the sides) and block light from emitters. */
public final class SchematicLight {
	private SchematicLight() {}

	public static final class Result {
		public final byte[] sky, block;
		Result(byte[] sky, byte[] block) { this.sky = sky; this.block = block; }
	}

	private static final class IntList {
		int[] a = new int[1024];
		int n;
		void add(int v) {
			if (n == a.length) a = Arrays.copyOf(a, n * 2);
			a[n++] = v;
		}
	}

	private static boolean op(boolean[] opaque, char p) {
		return p < opaque.length && opaque[p];
	}

	public static Result compute(char[] data, int sx, int sy, int sz, boolean[] opaque, int[] lum) {
		int layer = sx * sz;
		int vol = layer * sy;
		byte[] sky = new byte[vol];
		byte[] blk = new byte[vol];

		IntList[] q = new IntList[16];
		for (int i = 0; i < 16; i++) q[i] = new IntList();

		// Sky light: straight down every column until the first opaque block
		for (int z = 0; z < sz; z++) {
			for (int x = 0; x < sx; x++) {
				for (int y = sy - 1; y >= 0; y--) {
					int i = y * layer + z * sx + x;
					if (op(opaque, data[i])) break;
					sky[i] = 15;
					q[15].add(i);
				}
			}
		}
		// The world outside the sides of the schematic is assumed open
		for (int y = 0; y < sy; y++) {
			for (int z = 0; z < sz; z++) {
				for (int x = 0; x < sx; x++) {
					if (x != 0 && x != sx - 1 && z != 0 && z != sz - 1) { x = Math.max(x, sx - 2); continue; }
					int i = y * layer + z * sx + x;
					if (!op(opaque, data[i]) && sky[i] < 14) { sky[i] = 14; q[14].add(i); }
				}
			}
		}
		spread(sky, q, data, opaque, sx, sy, sz);

		// Block light from emitters
		for (int i = 0; i < vol; i++) {
			char p = data[i];
			if (p < lum.length && lum[p] > 0) {
				int l = Math.min(15, lum[p]);
				blk[i] = (byte) l;
				q[l].add(i);
			}
		}
		spread(blk, q, data, opaque, sx, sy, sz);
		return new Result(sky, blk);
	}

	private static void spread(byte[] light, IntList[] q, char[] data, boolean[] opaque, int sx, int sy, int sz) {
		int layer = sx * sz;
		for (int level = 15; level >= 2; level--) {
			IntList cur = q[level];
			for (int k = 0; k < cur.n; k++) {
				int i = cur.a[k];
				if (light[i] != level) continue;
				int x = i % sx;
				int z = (i / sx) % sz;
				int y = i / layer;
				int nl = level - 1;
				if (x > 0) try1(light, q, data, opaque, i - 1, nl);
				if (x < sx - 1) try1(light, q, data, opaque, i + 1, nl);
				if (z > 0) try1(light, q, data, opaque, i - sx, nl);
				if (z < sz - 1) try1(light, q, data, opaque, i + sx, nl);
				if (y > 0) try1(light, q, data, opaque, i - layer, nl);
				if (y < sy - 1) try1(light, q, data, opaque, i + layer, nl);
			}
			cur.n = 0;
		}
		q[1].n = 0;
	}

	private static void try1(byte[] light, IntList[] q, char[] data, boolean[] opaque, int ni, int nl) {
		if (op(opaque, data[ni]) || light[ni] >= nl) return;
		light[ni] = (byte) nl;
		q[nl].add(ni);
	}
}
