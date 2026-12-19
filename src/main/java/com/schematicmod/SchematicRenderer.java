package com.schematicmod;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;

public final class SchematicRenderer {
	private SchematicRenderer() {}

	private static final int FULL_BRIGHT = 0xF000F0;
	private static long[] order = new long[0];

	public static void render(WorldRenderContext ctx) {
		LoadedSchematic s = SchematicManager.current;
		if (s == null || !SchematicManager.isDrawn()) return;

		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || mc.gameRenderer == null) return;
		if (!SchematicManager.dimensionMatches(mc.world)) return;

		MatrixStack m = ctx.matrices();
		VertexConsumerProvider vc = ctx.consumers();
		if (m == null || vc == null) return;

		Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
		double rd = SchematicManager.renderDistance;
		double rd2 = rd * rd;
		int ox = SchematicManager.ox, oy = SchematicManager.oy, oz = SchematicManager.oz;

		// Whole schematic out of range?
		double bx = Math.max(Math.max(ox - cam.x, cam.x - (ox + s.sx)), 0);
		double by = Math.max(Math.max(oy - cam.y, cam.y - (oy + s.sy)), 0);
		double bz = Math.max(Math.max(oz - cam.z, cam.z - (oz + s.sz)), 0);
		if (bx * bx + by * by + bz * bz > rd2) return;

		// View cone (cheap stand-in for a frustum), used to skip whole sections behind / beside the camera
		boolean cull = false;
		double fx = 0, fy = 0, fz = 0, limit = 0;
		if (mc.player != null) {
			double yaw = Math.toRadians(mc.player.getYaw());
			double pitch = Math.toRadians(mc.player.getPitch());
			fx = -Math.sin(yaw) * Math.cos(pitch);
			fy = -Math.sin(pitch);
			fz = Math.cos(yaw) * Math.cos(pitch);
			if (mc.options.getPerspective().isFrontView()) { fx = -fx; fy = -fy; fz = -fz; }
			double fov = Math.toRadians(mc.options.getFov().getValue());
			double aspect = (double) mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());
			double halfDiag = Math.atan(Math.tan(fov / 2) * Math.sqrt(1 + aspect * aspect));
			limit = halfDiag + Math.toRadians(14);
			cull = limit < Math.toRadians(170);
		}

		// Pick visible sections, nearest first
		int nSec = s.secStart.length - 1;
		if (order.length < nSec) order = new long[nSec];
		int nVis = 0;
		int per = s.secY * s.secZ;
		for (int k = 0; k < nSec; k++) {
			if (s.secStart[k] == s.secStart[k + 1]) continue;
			int kx = k / per, rem = k % per, ky = rem / s.secZ, kz = rem % s.secZ;
			int wx = Math.min(16, s.sx - kx * 16), wy = Math.min(16, s.sy - ky * 16), wz = Math.min(16, s.sz - kz * 16);
			double cx = ox + kx * 16 + wx * 0.5 - cam.x;
			double cy = oy + ky * 16 + wy * 0.5 - cam.y;
			double cz = oz + kz * 16 + wz * 0.5 - cam.z;
			double r = 0.5 * Math.sqrt(wx * wx + wy * wy + wz * wz);
			double dist = Math.sqrt(cx * cx + cy * cy + cz * cz);
			if (dist - r > rd) continue;
			if (cull && dist > r + 3) {
				double cosA = (fx * cx + fy * cy + fz * cz) / dist;
				double ang = Math.acos(Math.max(-1, Math.min(1, cosA)));
				double margin = Math.asin(Math.min(1, r / dist));
				if (ang > limit + margin) continue;
			}
			order[nVis++] = (((long) (dist * 64)) << 32) | k;
		}
		Arrays.sort(order, 0, nVis);

		// Lighting source
		int[] lights = null;
		if (SchematicManager.lightMode == 0) lights = s.light;
		else if (SchematicManager.lightMode == 1) lights = s.worldLight != null ? s.worldLight : s.light;

		// Spawn / despawn animation
		long now = System.nanoTime();
		boolean anim = now < SchematicManager.animEndNanos;
		double t = (now - SchematicManager.animStartNanos) / 1e9;
		boolean rev = SchematicManager.animReverse;
		double wave = SchematicManager.waveSeconds(s);

		int budget = SchematicManager.BUDGETS[SchematicManager.quality];
		int drawn = 0;
		BlockRenderManager brm = mc.getBlockRenderManager();

		for (int v = 0; v < nVis; v++) {
			int k = (int) (order[v] & 0xFFFFFFFFL);
			int a = s.secStart[k], b = s.secStart[k + 1];
			if (v > 0 && drawn + (b - a) > budget) break;
			drawn += b - a;
			for (int i = a; i < b; i++) {
				double dx = ox + s.xs[i] - cam.x;
				double dy = oy + s.ys[i] - cam.y;
				double dz = oz + s.zs[i] - cam.z;
				double ex = dx + 0.5, ey = dy + 0.5, ez = dz + 0.5;
				if (ex * ex + ey * ey + ez * ez > rd2) continue;
				int light = lights == null ? FULL_BRIGHT : lights[i];

				if (anim) {
					double p = progress(s, i, t, wave, rev);
					if (p <= 0) continue;
					if (p < 1) {
						float sc = (float) Math.max(0.0, easeOutBack(p));
						m.push();
						m.translate(ex, ey - (1 - p) * 0.8, ez);
						m.scale(sc, sc, sc);
						m.translate(-0.5, -0.5, -0.5);
						brm.renderBlockAsEntity(s.states[i], m, vc, FULL_BRIGHT, OverlayTexture.DEFAULT_UV);
						m.pop();
						continue;
					}
				}
				m.push();
				m.translate(dx, dy, dz);
				brm.renderBlockAsEntity(s.states[i], m, vc, light, OverlayTexture.DEFAULT_UV);
				m.pop();
			}
		}
	}

	/** 0 = not there yet, 1 = fully formed. Builds from the bottom up with a swirl from the middle outward. */
	private static double progress(LoadedSchematic s, int i, double t, double wave, boolean rev) {
		double ny = s.ys[i] / (double) Math.max(1, s.sy - 1);
		double rx = (s.xs[i] - (s.sx - 1) * 0.5) / Math.max(1.0, s.sx * 0.5);
		double rz = (s.zs[i] - (s.sz - 1) * 0.5) / Math.max(1.0, s.sz * 0.5);
		double rad = Math.min(1.0, Math.sqrt(rx * rx + rz * rz) / 1.4142);
		double jitter = ((i * 0x9E3779B1) >>> 24) / 255.0 * 0.1;
		double norm = 0.7 * ny + 0.3 * rad + jitter;
		if (rev) norm = 1.1 - norm;
		double p = (t - norm * wave) / SchematicManager.POP;
		p = p < 0 ? 0 : (p > 1 ? 1 : p);
		return rev ? 1 - p : p;
	}

	private static double easeOutBack(double p) {
		double c1 = 1.70158, c3 = c1 + 1;
		double q = p - 1;
		return 1 + c3 * q * q * q + c1 * q * q;
	}
}
