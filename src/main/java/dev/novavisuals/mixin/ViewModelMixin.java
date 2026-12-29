package dev.novavisuals.mixin;

import dev.novavisuals.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;

@Mixin(HeldItemRenderer.class)
public class ViewModelMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), require = 0)
    private void nova$renderFirstPersonItemHead(CallbackInfo ci, @Local(argsOnly = true) MatrixStack matrices, @Local(argsOnly = true) Hand hand) {
        matrices.push();
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (hand == Hand.MAIN_HAND && mc.player != null && ModuleManager.enabled("SwingAnimation")
                && mc.player.getMainHandStack().isIn(net.minecraft.registry.tag.ItemTags.SWORDS)) {
            float swing = mc.player.getHandSwingProgress(mc.getRenderTickCounter().getTickProgress(false));
            float wave = (float) Math.sin(swing * Math.PI);
            matrices.translate(0.56f, -0.52f, -0.72f);
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(wave * 25f));
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(wave * -20f));
            matrices.translate(-0.56f, 0.52f, 0.72f);
        }
        if (ModuleManager.enabled("ViewModel")) matrices.translate(hand == Hand.MAIN_HAND ? 0.18f : -0.18f, -0.14f, -0.25f);
    }
    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"), require = 0)
    private void nova$renderFirstPersonItemReturn(CallbackInfo ci, @Local(argsOnly = true) MatrixStack matrices) {
        matrices.pop();
    }
}
