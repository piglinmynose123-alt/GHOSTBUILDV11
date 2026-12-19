package com.schematicmod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class SchematicModClient implements ClientModInitializer {
	public static KeyBinding openKey;
	public static KeyBinding toggleKey;

	@Override
	public void onInitializeClient() {
		SchematicManager.init();

		KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("schematicmod", "main"));
		openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.schematicmod.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.schematicmod.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			SchematicManager.tick(client);
			while (openKey.wasPressed()) {
				if (client.world != null && client.currentScreen == null) {
					client.setScreen(new SchematicScreen(null));
				}
			}
			while (toggleKey.wasPressed()) {
				if (client.world == null || client.player == null) continue;
				if (SchematicManager.current == null) {
					client.player.sendMessage(Text.literal("No schematic loaded"), true);
				} else {
					SchematicManager.toggleVisible();
					client.player.sendMessage(Text.literal("Schematic " + (SchematicManager.visible ? "shown" : "hidden")), true);
				}
			}
		});

		WorldRenderEvents.AFTER_ENTITIES.register(SchematicRenderer::render);
	}
}
