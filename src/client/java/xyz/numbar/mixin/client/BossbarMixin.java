package xyz.numbar.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.numbar.NumbarGUIHelper;
import xyz.numbar.config.NumbarConfig;


@Mixin(BossBarHud.class)
public class BossbarMixin {
	@Shadow @Final private static int WIDTH;
	@Shadow @Final private static int HEIGHT;
	@Shadow @Final private MinecraftClient client;

	@Inject(at = @At("TAIL"), method = "renderBossBar(Lnet/minecraft/client/gui/DrawContext;IILnet/minecraft/entity/boss/BossBar;)V")
	private void drawBossbar(DrawContext context, int x, int y, BossBar bossBar, CallbackInfo ci) {
		NumbarGUIHelper.drawAnchoredText(
			context,
			this.client.textRenderer,
			Text.literal("%d%%".formatted((int) Math.ceil(bossBar.getPercent() * 100))),
			x, y, WIDTH, HEIGHT,
			0xFFFFFFFF,
			NumbarConfig.get().bossbarSettings
		);
	}
}