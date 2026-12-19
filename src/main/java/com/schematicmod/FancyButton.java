package com.schematicmod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;

/**
 * Flat dark button with a teal accent. Vanilla draws its own button sprite first and then calls drawIcon,
 * so we paint over the whole sprite with our own colors and draw the label ourselves.
 */
public final class FancyButton extends ButtonWidget {
	private static final int ACCENT = 0xFF4FD1C5;
	private final int style; // 0 normal, 1 primary, 2 selected list row

	public FancyButton(int x, int y, int w, int h, net.minecraft.text.Text msg, PressAction onPress, int style) {
		super(x, y, w, h, msg, onPress, DEFAULT_NARRATION_SUPPLIER);
		this.style = style;
	}

	@Override
	public void drawIcon(DrawContext c, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		boolean hov = isHovered() && active;
		int bg, edge;
		if (!active) { bg = 0xFF171C23; edge = 0xFF222A35; }
		else if (style == 1) { bg = hov ? 0xFF38B2A6 : 0xFF2A8F86; edge = 0xFF6FE6DA; }
		else if (style == 2) { bg = hov ? 0xFF2F4358 : 0xFF273A4C; edge = ACCENT; }
		else { bg = hov ? 0xFF2D3A48 : 0xFF202A35; edge = hov ? 0xFF5A7188 : 0xFF33414F; }
		c.fill(x, y, x + w, y + h, edge);
		c.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
		if (style == 2) c.fill(x + 1, y + 1, x + 3, y + h - 1, ACCENT);
		var tr = MinecraftClient.getInstance().textRenderer;
		int color = active ? 0xFFFFFFFF : 0xFF6B7685;
		c.drawCenteredTextWithShadow(tr, getMessage(), x + w / 2 + (style == 2 ? 2 : 0), y + (h - 8) / 2, color);
	}
}
