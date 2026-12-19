package com.schematicmod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class SchematicScreen extends Screen {
	private static final int PER_PAGE = 7;
	private static final int ACCENT = 0xFF4FD1C5;
	private static final int PANEL = 0xF2121820;
	private static final int PANEL_EDGE = 0xFF2B3948;
	private static final int DIM = 0xAA05080C;

	private static int page = 0;
	private static String selected = null;

	private final Screen parent;
	private List<String> files;
	private int px, py, pw, ph, lx, rx, rw, y0;

	public SchematicScreen(Screen parent) {
		super(Text.literal("Schematics"));
		this.parent = parent;
	}

	private void btn(String label, int x, int y, int w, int h, int style, ButtonWidget.PressAction action) {
		addDrawableChild(new FancyButton(x, y, w, h, Text.literal(label), action, style));
	}

	private void reopen() {
		this.client.setScreen(new SchematicScreen(parent));
	}

	private String fit(String s, int maxW) {
		if (this.textRenderer.getWidth(s) <= maxW) return s;
		while (s.length() > 4 && this.textRenderer.getWidth(s + "...") > maxW) s = s.substring(0, s.length() - 1);
		return s + "...";
	}

	@Override
	protected void init() {
		files = SchematicManager.listFiles();
		int pages = Math.max(1, (files.size() + PER_PAGE - 1) / PER_PAGE);
		if (page >= pages) page = pages - 1;

		pw = Math.min(this.width - 16, 460);
		ph = Math.min(this.height - 8, 276);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;
		lx = px + 10;
		rx = px + 222;
		rw = pw - 232;
		y0 = py + 34;

		// ----- library (left) -----
		int ly = y0 + 12;
		for (int i = 0; i < PER_PAGE; i++) {
			int idx = page * PER_PAGE + i;
			if (idx >= files.size()) break;
			String f = files.get(idx);
			btn(fit(f, 180), lx, ly + i * 20, 200, 18, f.equals(selected) ? 2 : 0, b -> { selected = f; reopen(); });
		}
		int pagerY = ly + PER_PAGE * 20 + 2;
		btn("<", lx, pagerY, 24, 16, 0, b -> { if (page > 0) { page--; reopen(); } });
		btn(">", lx + 176, pagerY, 24, 16, 0, b -> { if (page < pages - 1) { page++; reopen(); } });
		btn("Upload file(s)...", lx, pagerY + 22, 200, 18, 0, b -> {
			for (String p : SchematicManager.browse()) importOne(Paths.get(p));
			reopen();
		});

		// ----- placement (right) -----
		int ry = y0 + 12;
		int half = (rw - 4) / 2;
		btn("Load at my position", rx, ry, rw, 18, 1, b -> {
			if (selected == null) SchematicManager.status = "Pick a schematic from the list first.";
			else SchematicManager.loadAtPlayer(selected);
			reopen();
		});
		btn("Unload", rx, ry + 22, half, 16, 0, b -> { SchematicManager.unload(); reopen(); });
		btn(SchematicManager.visible ? "Hide" : "Show", rx + half + 4, ry + 22, half, 16, 0, b -> { SchematicManager.toggleVisible(); reopen(); });

		btn("X -", rx, ry + 44, half, 16, 0, b -> { SchematicManager.move(-step(), 0, 0); reopen(); });
		btn("X +", rx + half + 4, ry + 44, half, 16, 0, b -> { SchematicManager.move(step(), 0, 0); reopen(); });
		btn("Y -", rx, ry + 62, half, 16, 0, b -> { SchematicManager.move(0, -step(), 0); reopen(); });
		btn("Y +", rx + half + 4, ry + 62, half, 16, 0, b -> { SchematicManager.move(0, step(), 0); reopen(); });
		btn("Z -", rx, ry + 80, half, 16, 0, b -> { SchematicManager.move(0, 0, -step()); reopen(); });
		btn("Z +", rx + half + 4, ry + 80, half, 16, 0, b -> { SchematicManager.move(0, 0, step()); reopen(); });

		btn("Move to me", rx, ry + 102, half, 16, 0, b -> { SchematicManager.moveToPlayer(); reopen(); });
		btn("Rotate 90\u00b0", rx + half + 4, ry + 102, half, 16, 0, b -> { SchematicManager.rotate(); reopen(); });

		// ----- display -----
		int dy = ry + 136;
		btn("Dist: " + SchematicManager.renderDistance, rx, dy, half, 16, 0, b -> { SchematicManager.cycleDistance(); reopen(); });
		btn("Quality: " + SchematicManager.QUALITY_NAMES[SchematicManager.quality], rx + half + 4, dy, half, 16, 0, b -> { SchematicManager.cycleQuality(); reopen(); });
		btn("Light: " + SchematicManager.lightLabel(), rx, dy + 18, half, 16, 0, b -> { SchematicManager.cycleLight(); reopen(); });
		btn("Hide terrain: " + (SchematicManager.hideTerrain ? "ON" : "OFF"), rx + half + 4, dy + 18, half, 16, 0, b -> { SchematicManager.toggleHideTerrain(); reopen(); });

		btn("Done", px + pw - 90, py + ph - 30, 80, 18, 1, b -> close());
	}

	private static int step() {
		long w = GLFW.glfwGetCurrentContext();
		boolean shift = w != 0 && (GLFW.glfwGetKey(w, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
				|| GLFW.glfwGetKey(w, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS);
		return shift ? 10 : 1;
	}

	private void importOne(Path p) {
		try {
			String n = SchematicManager.importFile(p);
			if (n == null) SchematicManager.status = "Unsupported file type: " + p.getFileName();
			else { selected = n; SchematicManager.status = "Added " + n + " - press Load to place it."; }
		} catch (Exception e) {
			SchematicManager.status = "Couldn't add " + p.getFileName() + ": " + e.getMessage();
		}
	}

	@Override
	public void onFilesDropped(List<Path> paths) {
		for (Path p : paths) importOne(p);
		reopen();
	}

	/** Replaces the vanilla blurred background with our own panel. */
	@Override
	public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
		c.fill(0, 0, this.width, this.height, DIM);
		// panel
		c.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, PANEL_EDGE);
		c.fill(px, py, px + pw, py + ph, PANEL);
		// header
		c.fillGradient(px, py, px + pw, py + 24, 0xFF22313D, 0xFF161E26);
		c.fill(px, py + 24, px + pw, py + 25, ACCENT);
		// column cards
		c.fill(lx - 4, y0 - 4, lx + 204, py + ph - 38, 0x55000000);
		c.fill(rx - 4, y0 - 4, rx + rw + 4, py + ph - 38, 0x55000000);
		// footer divider
		c.fill(px + 8, py + ph - 36, px + pw - 8, py + ph - 35, 0xFF2B3948);
	}

	@Override
	public void render(DrawContext c, int mouseX, int mouseY, float delta) {
		super.render(c, mouseX, mouseY, delta);

		// header
		c.drawTextWithShadow(this.textRenderer, Text.literal("SCHEMATICS").formatted(Formatting.BOLD), px + 12, py + 8, ACCENT);
		String hint = keyName(SchematicModClient.openKey) + " menu   " + keyName(SchematicModClient.toggleKey) + " hide/show";
		c.drawTextWithShadow(this.textRenderer, Text.literal(hint), px + pw - 12 - this.textRenderer.getWidth(hint), py + 8, 0xFF8FA3B5);

		// section labels
		c.drawTextWithShadow(this.textRenderer, Text.literal("LIBRARY"), lx, y0, 0xFF8FA3B5);
		c.drawTextWithShadow(this.textRenderer, Text.literal("PLACEMENT"), rx, y0, 0xFF8FA3B5);
		String sh = "Shift = x10";
		c.drawTextWithShadow(this.textRenderer, Text.literal(sh), rx + rw - this.textRenderer.getWidth(sh), y0, 0xFF5E7184);
		c.drawTextWithShadow(this.textRenderer, Text.literal("DISPLAY"), rx, y0 + 12 + 124, 0xFF8FA3B5);

		int pages = Math.max(1, (files.size() + PER_PAGE - 1) / PER_PAGE);
		String pg = (page + 1) + " / " + pages;
		c.drawCenteredTextWithShadow(this.textRenderer, Text.literal(pg), lx + 100, y0 + 12 + PER_PAGE * 20 + 6, 0xFFAAB7C4);
		if (files.isEmpty()) {
			c.drawCenteredTextWithShadow(this.textRenderer, Text.literal("No schematics yet"), lx + 100, y0 + 40, 0xFFAAB7C4);
			c.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Drop files here or press Upload"), lx + 100, y0 + 54, 0xFF70808F);
		}

		// footer
		int maxW = pw - 120;
		String active = SchematicManager.activeFile == null
				? "Nothing loaded"
				: "Active: " + SchematicManager.activeFile + "  @ " + SchematicManager.ox + ", " + SchematicManager.oy + ", " + SchematicManager.oz
				+ (SchematicManager.rotation != 0 ? "  rot " + SchematicManager.rotation * 90 + "\u00b0" : "")
				+ (SchematicManager.visible ? "" : "  (hidden)");
		c.drawTextWithShadow(this.textRenderer, Text.literal(fit(active, maxW)), px + 12, py + ph - 30, 0xFFFFFFFF);
		String st = SchematicManager.status;
		if (st != null && !st.isEmpty()) {
			c.drawTextWithShadow(this.textRenderer, Text.literal(fit(st, maxW)), px + 12, py + ph - 18, 0xFFFFDD66);
		}
	}

	private static String keyName(net.minecraft.client.option.KeyBinding k) {
		return k == null ? "?" : "[" + k.getBoundKeyLocalizedText().getString() + "]";
	}

	@Override
	public void close() {
		this.client.setScreen(parent);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
