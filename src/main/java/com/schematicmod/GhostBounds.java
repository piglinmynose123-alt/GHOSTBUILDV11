package com.schematicmod;

/** Box (minX,minY,minZ,maxX,maxY,maxZ) in which real blocks are not drawn. Read from chunk-building threads. */
public final class GhostBounds {
	private GhostBounds() {}

	public static volatile int[] box;

	public static boolean hides(int x, int y, int z) {
		int[] b = box;
		return b != null && x >= b[0] && x <= b[3] && y >= b[1] && y <= b[4] && z >= b[2] && z <= b[5];
	}
}
