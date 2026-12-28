package xyz.numbar.mixin.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.HungerManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.joml.Vector2i;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.numbar.NumbarGUIHelper;
import xyz.numbar.config.DisplaySettings;
import xyz.numbar.config.NumbarConfig;


@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
	@Shadow @Final private static Identifier FOOD_FULL_TEXTURE;
	@Shadow @Final private static Identifier FOOD_FULL_HUNGER_TEXTURE;
	@Shadow @Final private static Identifier FOOD_EMPTY_TEXTURE;
	@Shadow public abstract TextRenderer getTextRenderer();

	@Unique
	private static final int STATUS_BAR_WIDTH = 80;
	@Unique
	private static final int STATUS_BAR_HEIGHT = 9;

	@Shadow @Final private static Identifier ARMOR_FULL_TEXTURE;

	@Inject(at = @At("HEAD"), method = "renderArmor(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/entity/player/PlayerEntity;IIII)V", cancellable = true)
	private static void drawArmor(DrawContext context, PlayerEntity player, int y, int rowOffset, int lineHeight, int x, CallbackInfo ci) {
		DisplaySettings armorSettings = NumbarConfig.get().armorSettings;
		if (!armorSettings.enabled) { return; }
		ci.cancel();

		int armorPoints = player.getArmor();
		if (armorPoints > 0) {
			String formattedText = "   %d".formatted(armorPoints, 20);

			int yOffset = y - (rowOffset - 1) * lineHeight - 10;

			TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;

			NumbarGUIHelper.drawAnchoredText(
				context, textRenderer, Text.literal(formattedText), x, yOffset,
				STATUS_BAR_WIDTH, STATUS_BAR_HEIGHT, 0xFFC0C0C0, armorSettings
			);

			x += armorSettings.xOffset;
			yOffset += armorSettings.yOffset;

			int textWidth = textRenderer.getWidth(formattedText);
			int textHeight = textRenderer.fontHeight;

			Vector2i anchor = armorSettings.displayCorner.getPosition(
					x, yOffset - 1, STATUS_BAR_WIDTH - textWidth, STATUS_BAR_HEIGHT - textHeight
			);

			context.drawGuiTexture(ARMOR_FULL_TEXTURE, anchor.x, anchor.y, 9, 9);
		}
	}

	@ModifyVariable(
			method = "renderStatusBars", // The exact name of the method you provided
			at = @At(value = "STORE", opcode = Opcodes.ISTORE),
			index = 13
	)
	private int alignHearts(int originalPValue) {
		return NumbarConfig.get().healthSettings.enabled ? 1 : originalPValue;
	}

	@Inject(at = @At("HEAD"), method = "renderHealthBar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/entity/player/PlayerEntity;IIIIFIIIZ)V", cancellable = true)
	private void renderHealthBar(
			DrawContext context, PlayerEntity player, int x, int y, int lines,
			int regeneratingHeartIndex, float maxHealth, int lastHealth,
			int health, int absorption, boolean blinking, CallbackInfo ci
	) {
		DisplaySettings healthSettings = NumbarConfig.get().healthSettings;
		if (!healthSettings.enabled) { return; }
		ci.cancel();

		health = (int) player.getHealth();

		String formattedText = "   %d/%d".formatted(health, (int) maxHealth);
		Text text = Text.literal(formattedText).formatted(Formatting.RED);
		if (absorption > 0) {
			Text absText = Text.literal(" +%d".formatted(absorption)).withColor(0xFFF5C211);
			text = text.copy().append(absText);
		}

		TextRenderer textRenderer = this.getTextRenderer();

		NumbarGUIHelper.drawAnchoredText(
				context, textRenderer, text, x, y,
				STATUS_BAR_WIDTH, STATUS_BAR_HEIGHT, 0xFFFFFFFF, healthSettings
		);

		x += healthSettings.xOffset;
		y += healthSettings.yOffset;

		int textWidth = textRenderer.getWidth(text);
		int textHeight = textRenderer.fontHeight;

		InGameHud self = (InGameHud) (Object) this;

		InGameHud.HeartType heartType = InGameHud.HeartType.fromPlayerState(player);

		Vector2i anchor = healthSettings.displayCorner.getPosition(
				x, y, STATUS_BAR_WIDTH - textWidth, STATUS_BAR_HEIGHT - textHeight
		);

		if (health + absorption <= 4) {
			anchor.y += self.random.nextInt(2);
		}

		self.drawHeart(context, InGameHud.HeartType.CONTAINER, anchor.x, anchor.y - 1, player.getWorld().getLevelProperties().isHardcore(), false, false);
		self.drawHeart(context, heartType, anchor.x, anchor.y - 1, player.getWorld().getLevelProperties().isHardcore(), false, false);
	}

	@Inject(at = @At("HEAD"), method = "renderFood(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/entity/player/PlayerEntity;II)V", cancellable = true)
	private void renderHungerBar(
			DrawContext context, PlayerEntity player, int top, int right, CallbackInfo ci
	) {
		DisplaySettings hungerSettings = NumbarConfig.get().hungerSettings;
		if (!hungerSettings.enabled) { return; }
		ci.cancel();

		HungerManager hungerManager = player.getHungerManager();
		int foodLevel = hungerManager.getFoodLevel();
		Identifier drawnTexture = player.hasStatusEffect(StatusEffects.HUNGER)
				? FOOD_FULL_HUNGER_TEXTURE : FOOD_FULL_TEXTURE;

		int saturationLevel = (int) hungerManager.getSaturationLevel();

		String formattedText = "   %d/%d (%d)".formatted(foodLevel, (int) 20, saturationLevel);
		Text text = Text.literal(formattedText).formatted();

		TextRenderer textRenderer = this.getTextRenderer();

		int left = right - STATUS_BAR_WIDTH;

		NumbarGUIHelper.drawAnchoredText(
				context, textRenderer, text, left, top,
				STATUS_BAR_WIDTH, STATUS_BAR_HEIGHT, 0xFFFFFFFF, hungerSettings
		);

		int x = left + hungerSettings.xOffset;
		int y = top + hungerSettings.yOffset;

		int textWidth = textRenderer.getWidth(text);

		Vector2i anchor = hungerSettings.displayCorner.getPosition(
			x, y, STATUS_BAR_WIDTH - textWidth, STATUS_BAR_HEIGHT - textRenderer.fontHeight
		);

		context.drawGuiTexture(FOOD_EMPTY_TEXTURE, anchor.x, anchor.y, 9, 9);
		context.drawGuiTexture(drawnTexture, anchor.x, anchor.y, 9, 9);
	}

	@Shadow @Final private static Identifier AIR_TEXTURE;

	@ModifyExpressionValue(at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;isSubmergedIn(Lnet/minecraft/registry/tag/TagKey;)Z"), method = "renderStatusBars")
	private boolean renderAirBubbles(
			boolean inWater, @Local(argsOnly = true) DrawContext context, @Local(ordinal = 3) int right, @Local(ordinal = 4) int top, @Local(ordinal = 11) int maxAir, @Local(ordinal = 12) int air, @Share("cancel") LocalBooleanRef cancel
	) {
		cancel.set(false);
		DisplaySettings breathSettings = NumbarConfig.get().breathSettings;
		if (!breathSettings.enabled) { return inWater; }
		cancel.set(true);

		int clampedAir = Math.max(air, 0);

		if (inWater || clampedAir < maxAir) {
			String formattedText = "   %d/%d".formatted(clampedAir, maxAir);
			Text text = Text.literal(formattedText).formatted();

			TextRenderer textRenderer = this.getTextRenderer();

			int left = right - STATUS_BAR_WIDTH;
			top -= STATUS_BAR_HEIGHT;

			NumbarGUIHelper.drawAnchoredText(
					context, textRenderer, text, left, top - 1,
					STATUS_BAR_WIDTH, STATUS_BAR_HEIGHT, 0xFFFFFFFF, breathSettings
			);

			int textWidth = textRenderer.getWidth(text);

			Vector2i anchor = breathSettings.displayCorner.getPosition(
					left, top - 1, STATUS_BAR_WIDTH - textWidth, STATUS_BAR_HEIGHT - textRenderer.fontHeight
			);

			context.drawGuiTexture(AIR_TEXTURE, anchor.x, anchor.y, 9, 9);
		}

		return false;
	}

	@Definition(id = "u", local = @Local(type = int.class, ordinal = 11))
	@Definition(id = "v", local = @Local(type = int.class, ordinal = 12))
	@Expression("v < u")
	@ModifyExpressionValue(at = @At("MIXINEXTRAS:EXPRESSION"), method = "renderStatusBars")
	private boolean cancelAirBubbles(boolean original, @Share("cancel") LocalBooleanRef cancel) {
		return !cancel.get() && original;
	}

	@Inject(at = @At("HEAD"), method = "renderExperienceLevel(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V")
	private static void drawXPPoints(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
		int XP_BAR_WIDTH = 182;
		int XP_BAR_HEIGHT = 5;

		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (client.interactionManager.hasExperienceBar() && player.experienceLevel > 0) {
			int x = (context.getScaledWindowWidth() - (XP_BAR_WIDTH - 2)) / 2;
			int y = context.getScaledWindowHeight() - 31;

			DisplaySettings newSettings = NumbarConfig.get().xpSettings.copy();
			boolean border = newSettings.hasShadow;
			newSettings.hasShadow = false;
			String formattedText = "%d / %d".formatted((int) Math.floor(player.experienceProgress * player.getNextLevelExperience()), player.getNextLevelExperience());
			Text text = Text.literal(formattedText);
			if (border) {
				NumbarGUIHelper.drawAnchoredText(context, client.textRenderer, text, x-1, y, XP_BAR_WIDTH, XP_BAR_HEIGHT, 0xFF000000, newSettings);
				NumbarGUIHelper.drawAnchoredText(context, client.textRenderer, text, x+1, y, XP_BAR_WIDTH, XP_BAR_HEIGHT, 0xFF000000, newSettings);
				NumbarGUIHelper.drawAnchoredText(context, client.textRenderer, text, x, y-1, XP_BAR_WIDTH, XP_BAR_HEIGHT, 0xFF000000, newSettings);
				NumbarGUIHelper.drawAnchoredText(context, client.textRenderer, text, x, y+1, XP_BAR_WIDTH, XP_BAR_HEIGHT, 0xFF000000, newSettings);
			}

			NumbarGUIHelper.drawAnchoredText(
					context, client.textRenderer, text, x, y, XP_BAR_WIDTH, XP_BAR_HEIGHT, 0xFF80FF20, newSettings
			);
		}
	}
}