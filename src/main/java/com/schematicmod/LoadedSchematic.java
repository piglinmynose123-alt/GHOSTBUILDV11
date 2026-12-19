package com.schematicmod;

import net.minecraft.block.BlockState;
import net.minecraft.util.BlockRotation;

/**
 * A schematic baked down to just the blocks that need drawing (fully buried blocks are dropped).
 * Blocks are stored grouped by 16x16x16 section so whole sections can be culled cheaply.
 */
public final class LoadedSchematic {
	public final String name;
	public final int count;
	public final int[] xs, ys, zs;
	public final BlockState[] states;
	/** Packed lightmap coordinates from the simulated lighting, or null if the schematic was too big to light. */
	public final int[] light;
	public final int sx, sy, sz;
	public final int unknownTypes;
	public final int skippedSpecial;

	/** Section grid: key = (kx * secY + ky) * secZ + kz; blocks of section k are [secStart[k], secStart[k+1]). */
	public final int secX, secY, secZ;
	public final int[] secStart;

	/** Light sampled from the real world (filled in gradually by SchematicManager when that mode is on). */
	public int[] worldLight;
	public int worldCursor;

	public LoadedSchematic(String name, int[] xs0, int[] ys0, int[] zs0, BlockState[] st0, int[] light0,
	                       int sx, int sy, int sz, int unknownTypes, int skippedSpecial) {
		this.name = name;
		this.count = st0.length;
		this.sx = sx; this.sy = sy; this.sz = sz;
		this.unknownTypes = unknownTypes;
		this.skippedSpecial = skippedSpecial;

		this.secX = (sx + 15) >> 4;
		this.secY = (sy + 15) >> 4;
		this.secZ = (sz + 15) >> 4;
		int nSec = secX * secY * secZ;
		int n = count;

		int[] key = new int[n];
		int[] start = new int[nSec + 1];
		for (int i = 0; i < n; i++) {
			int k = (((xs0[i] >> 4) * secY) + (ys0[i] >> 4)) * secZ + (zs0[i] >> 4);
			key[i] = k;
			start[k + 1]++;
		}
		for (int k = 0; k < nSec; k++) start[k + 1] += start[k];
		int[] fill = new int[nSec];
		System.arraycopy(start, 0, fill, 0, nSec);

		int[] nx = new int[n], ny = new int[n], nz = new int[n];
		BlockState[] ns = new BlockState[n];
		int[] nl = light0 == null ? null : new int[n];
		for (int i = 0; i < n; i++) {
			int d = fill[key[i]]++;
			nx[d] = xs0[i]; ny[d] = ys0[i]; nz[d] = zs0[i]; ns[d] = st0[i];
			if (nl != null) nl[d] = light0[i];
		}
		this.xs = nx; this.ys = ny; this.zs = nz; this.states = ns; this.light = nl;
		this.secStart = start;
	}

	/** Rotate 90 degrees clockwise (seen from above) around the schematic's own corner, keeping min corner at 0. */
	public LoadedSchematic rotate90() {
		int[] nx = new int[count];
		int[] nz = new int[count];
		BlockState[] ns = new BlockState[count];
		for (int i = 0; i < count; i++) {
			nx[i] = (sz - 1) - zs[i];
			nz[i] = xs[i];
			ns[i] = states[i].rotate(BlockRotation.CLOCKWISE_90);
		}
		return new LoadedSchematic(name, nx, ys, nz, ns, light, sz, sy, sx, unknownTypes, skippedSpecial);
	}
}
