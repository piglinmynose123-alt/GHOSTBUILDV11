package com.schematicmod;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class SchematicLoader {
	private SchematicLoader() {}

	public static LoadedSchematic load(Path path) throws IOException {
		SchematicFormats.Raw raw = SchematicFormats.parse(path);
		return bake(path.getFileName().toString(), raw);
	}

	private static LoadedSchematic bake(String name, SchematicFormats.Raw raw) {
		int n = raw.palette.length;
		BlockState[] states = new BlockState[n];
		boolean[] opaque = new boolean[n];
		int[] lum = new int[n];
		int unknown = 0, special = 0;
		Map<String, BlockState> cache = new HashMap<>();

		for (int i = 0; i < n; i++) {
			String s = raw.palette[i];
			BlockState st = cache.containsKey(s) ? cache.get(s) : parseState(s);
			cache.put(s, st);
			if (st == null) {
				if (!s.startsWith("minecraft:air") && !s.startsWith("minecraft:cave_air") && !s.startsWith("minecraft:void_air")) unknown++;
				continue;
			}
			if (st.isAir() || st.isOf(Blocks.STRUCTURE_VOID)) continue;
			lum[i] = st.getLuminance();
			if (st.getRenderType() != BlockRenderType.MODEL) { // fluids, chests, beds, signs, ...
				special++;
				continue;
			}
			states[i] = st;
			opaque[i] = st.isOpaque();
		}

		int sx = raw.sx, sy = raw.sy, sz = raw.sz;
		char[] d = raw.data;
		int layer = sx * sz;

		int count = 0;
		for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
			int i = (y * sz + z) * sx + x;
			if (visible(d, i, x, y, z, sx, sy, sz, layer, states, opaque)) count++;
		}

		// Simulated lighting (skipped for gigantic schematics to save memory)
		SchematicLight.Result lr = null;
		if ((long) sx * sy * sz <= 40_000_000L) {
			lr = SchematicLight.compute(d, sx, sy, sz, opaque, lum);
		}

		int[] xs = new int[count], ys = new int[count], zs = new int[count];
		BlockState[] out = new BlockState[count];
		int[] light = lr == null ? null : new int[count];
		int k = 0;
		for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
			int i = (y * sz + z) * sx + x;
			if (visible(d, i, x, y, z, sx, sy, sz, layer, states, opaque)) {
				xs[k] = x; ys[k] = y; zs[k] = z; out[k] = states[d[i]];
				if (lr != null) light[k] = packLight(lr, d, i, x, y, z, sx, sy, sz, layer, opaque, lum);
				k++;
			}
		}
		return new LoadedSchematic(name, xs, ys, zs, out, light, sx, sy, sz, unknown, special);
	}

	/** Lightmap coordinates for a block: its own cell if see-through, otherwise the brightest neighbouring cell. */
	private static int packLight(SchematicLight.Result lr, char[] d, int i, int x, int y, int z,
	                             int sx, int sy, int sz, int layer, boolean[] opaque, int[] lum) {
		char p = d[i];
		int sky, blk;
		if (!op(opaque, p)) {
			sky = lr.sky[i];
			blk = lr.block[i];
		} else {
			// outside the schematic: open above (15), open at the sides (14), nothing below
			sky = Math.max(x > 0 ? lr.sky[i - 1] : 14, x < sx - 1 ? lr.sky[i + 1] : 14);
			sky = Math.max(sky, Math.max(z > 0 ? lr.sky[i - sx] : 14, z < sz - 1 ? lr.sky[i + sx] : 14));
			sky = Math.max(sky, Math.max(y > 0 ? lr.sky[i - layer] : 0, y < sy - 1 ? lr.sky[i + layer] : 15));
			blk = Math.max(x > 0 ? lr.block[i - 1] : 0, x < sx - 1 ? lr.block[i + 1] : 0);
			blk = Math.max(blk, Math.max(z > 0 ? lr.block[i - sx] : 0, z < sz - 1 ? lr.block[i + sx] : 0));
			blk = Math.max(blk, Math.max(y > 0 ? lr.block[i - layer] : 0, y < sy - 1 ? lr.block[i + layer] : 0));
			blk = Math.max(blk, p < lum.length ? Math.min(15, lum[p]) : 0);
		}
		return (sky << 20) | (blk << 4);
	}

	/** A block is hidden if every neighbour is opaque, or (for see-through blocks like glass) the very same block. */
	private static boolean visible(char[] d, int i, int x, int y, int z, int sx, int sy, int sz, int layer,
	                               BlockState[] states, boolean[] opaque) {
		char p = d[i];
		if (p >= states.length || states[p] == null) return false;
		if (x > 0 && x < sx - 1 && y > 0 && y < sy - 1 && z > 0 && z < sz - 1
				&& covers(d, i - 1, p, opaque) && covers(d, i + 1, p, opaque)
				&& covers(d, i - sx, p, opaque) && covers(d, i + sx, p, opaque)
				&& covers(d, i - layer, p, opaque) && covers(d, i + layer, p, opaque)) {
			return false; // completely buried
		}
		return true;
	}

	private static boolean covers(char[] d, int ni, char p, boolean[] opaque) {
		char n = d[ni];
		return n == p || op(opaque, n);
	}

	private static boolean op(boolean[] opaque, char p) {
		return p < opaque.length && opaque[p];
	}

	/** Parses "minecraft:oak_stairs[facing=north,half=bottom]". Returns null for unknown blocks. */
	static BlockState parseState(String s) {
		String name = s;
		String props = null;
		int br = s.indexOf('[');
		if (br >= 0) {
			name = s.substring(0, br);
			int end = s.lastIndexOf(']');
			props = s.substring(br + 1, end > br ? end : s.length());
		}
		Identifier id = Identifier.tryParse(name);
		if (id == null || !Registries.BLOCK.containsId(id)) return null;
		Block block = Registries.BLOCK.get(id);
		BlockState st = block.getDefaultState();
		if (props != null && !props.isEmpty()) {
			for (String kv : props.split(",")) {
				int eq = kv.indexOf('=');
				if (eq < 0) continue;
				Property<?> p = block.getStateManager().getProperty(kv.substring(0, eq).trim());
				if (p != null) st = apply(st, p, kv.substring(eq + 1).trim());
			}
		}
		return st;
	}

	private static <T extends Comparable<T>> BlockState apply(BlockState st, Property<T> p, String value) {
		Optional<T> v = p.parse(value);
		return v.isPresent() ? st.with(p, v.get()) : st;
	}
}
