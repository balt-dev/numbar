package xyz.numbar.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.BundleItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.ColorHelper;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import xyz.numbar.NumbarGUIHelper;
import xyz.numbar.config.NumbarConfig;
import xyz.numbar.config.TimerMode;


@Mixin(DrawContext.class)
public class DrawContextMixin {
	@Shadow @Final private MinecraftClient client;

	@ModifyExpressionValue(at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;isItemBarVisible()Z"), method = "drawItemInSlot(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V")
	private boolean drawItemBar(boolean original, @Local(argsOnly = true) TextRenderer renderer, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y) {
		NumbarConfig conf = NumbarConfig.get();
		if (conf.itemBarSettings.enabled && original) {
			// x and y are the top-left of the item in the GUI
			String progress;
			if (stack.getMaxDamage() != 0) {
				progress = String.valueOf(stack.getMaxDamage() - stack.getDamage());
			} else {
				float t = (((float) stack.getItemBarStep()) / 13.0f * 100f);
				if (stack.getItem() instanceof BundleItem) {
					t = BundleItem.getAmountFilled(stack) * 100f;
				}
				progress = "%d%%".formatted((int) t);
			}

			Vector2i offset = conf.itemBarSettings.displayCorner.getPosition(0, 0, 1, 2);
			x += offset.x;
			y += offset.y;

            //noinspection DataFlowIssue
            NumbarGUIHelper.drawAnchoredText(
					((DrawContext) (Object) this),
					renderer,
					Text.literal(progress),
					x, y,16, 16,
					ColorHelper.Argb.fullAlpha(stack.getItemBarColor()),
					conf.itemBarSettings
			);
			return false;
		}
		return original;
	}

	@ModifyVariable(at = @At("STORE"), method = "drawItemInSlot(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V")
	private float drawCooldown(float f, @Local(argsOnly = true) TextRenderer renderer, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y, @Local ClientPlayerEntity clientPlayerEntity) {

		NumbarConfig conf = NumbarConfig.get();
		if (conf.cooldownSettings.enabled && f > 0.0) {
			// We estimate the cooldown in ticks using float stuff
			float current = clientPlayerEntity.getItemCooldownManager().getCooldownProgress(stack.getItem(), this.client.getRenderTickCounter().getTickDelta(true));
			float next = clientPlayerEntity.getItemCooldownManager().getCooldownProgress(stack.getItem(), this.client.getRenderTickCounter().getTickDelta(true) + 1f);
			float delta = next - current;

			// Delta now contains how much the cooldown changes in one tick
			// We do some algebra to find how much is left
			float ticksLeft = delta == 0.0f ? 0f : current / -delta;

			// x and y are the top-left of the item in the GUI
			conf.cooldownSettings.timerMode = conf.cooldownSettings.timerMode == null ? TimerMode.SECONDS : conf.cooldownSettings.timerMode;
			String progress = conf.cooldownSettings.timerMode.formatLeft(ticksLeft);

			//noinspection DataFlowIssue
			NumbarGUIHelper.drawAnchoredText(
					((DrawContext) (Object) this),
					renderer,
					Text.literal(progress),
					x, y,300, 16, 16,
					0x80FFFFFF,
					conf.cooldownSettings.hackyCast()
			);
		}
		return f;
	}


}