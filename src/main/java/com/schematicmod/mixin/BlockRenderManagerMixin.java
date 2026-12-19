package com.schematicmod.mixin;

import com.schematicmod.GhostBounds;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Skips meshing real terrain blocks that sit inside the ghost, so they look invisible. */
@Mixin(BlockRenderManager.class)
public class BlockRenderManagerMixin {
	@Inject(method = "renderBlock", at = @At("HEAD"), cancellable = true, require = 0)
	private void schematicmod$hideInsideGhost(BlockState state, BlockPos pos, BlockRenderView world,
	                                          MatrixStack matrices, VertexConsumer vertexConsumer, boolean cull,
	                                          List<?> parts, CallbackInfo ci) {
		if (GhostBounds.hides(pos.getX(), pos.getY(), pos.getZ())) ci.cancel();
	}
}
