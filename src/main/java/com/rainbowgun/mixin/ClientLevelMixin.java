package com.rainbowgun.mixin;

import com.rainbowgun.client.FinaleCinematic;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds a layer on top of the vanilla sky/fog/star attributes so the finale can brighten the sky
 * (night -> clear day -> night), the same way vanilla brightens the sky during a lightning flash.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "addEnvironmentAttributeLayers", at = @At("RETURN"))
    private void rainbowgun$finaleSky(EnvironmentAttributeSystem.Builder builder, CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> cir) {
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR, (value, tick) -> FinaleCinematic.skyColor(value));
        builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (value, tick) -> FinaleCinematic.fogColor(value));
        builder.addTimeBasedLayer(EnvironmentAttributes.CLOUD_COLOR, (value, tick) -> FinaleCinematic.cloudColor(value));
        builder.addTimeBasedLayer(EnvironmentAttributes.STAR_BRIGHTNESS, (value, tick) -> FinaleCinematic.starBrightness(value));
        builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_FACTOR, (value, tick) -> FinaleCinematic.skyLight(value));
    }
}
