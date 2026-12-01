package com.simibubi.create.foundation.mixin;

import com.simibubi.create.Create;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer$TrimTextureKey")
public abstract class ArmorTrimMixin {
	@Shadow @Final private ArmorTrim trim;
	@Shadow @Final private EquipmentClientInfo.LayerType layerType;
	@Shadow @Final private EquipmentClientInfo equipmentInfo;

	@Inject(method = "getOrPrepareTexture", at = @At("HEAD"), cancellable = true)
	private void create$useCardboardTrimTexture(PalettedTextureManager textures,
		CallbackInfoReturnable<PalettedTextureManager.Handle> callback) {
		boolean leggings = layerType == EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS;
		Identifier cardboard = Create.asResource(leggings ? "cardboard_leggings" : "cardboard");
		if (equipmentInfo.getLayers(layerType).stream().noneMatch(layer -> layer.textureId().equals(cardboard)))
			return;

		String pattern = trim.pattern().value().assetId().getPath();
		String palette = trim.material().value().paletteId().getPath();
		String color = palette.substring(palette.lastIndexOf('/') + 1);
		Identifier texture = Create.asResource("textures/trims/models/armor/card_" + pattern
			+ (leggings ? "_leggings" : "") + "_" + color + ".png");
		if (Minecraft.getInstance().getResourceManager().getResource(texture).isPresent())
			callback.setReturnValue(new UnpalettedTrim(texture));
	}

	private record UnpalettedTrim(Identifier textureLocation) implements PalettedTextureManager.Handle {
		@Override public float getU(float value) { return value; }
		@Override public float getV(float value) { return value; }
	}
}
