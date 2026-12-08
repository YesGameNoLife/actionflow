package com.actionflow.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Animacion de ataque para mobs con cuerpo humanoide (zombie, esqueleto, piglin, etc.).
 *
 * Los jugadores NO pasan por aqui: los anima Player Animation Library.
 * Se agrega un golpe con preparacion, impacto y recuperacion encima de la pose normal.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {

    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;

    // require = 0: si Minecraft cambia este metodo, el mod no crashea, solo no anima mobs.
    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
            at = @At("TAIL"),
            require = 0)
    private void actionflow$mobAttack(HumanoidRenderState state, CallbackInfo ci) {
        // Saltar jugadores y maniquies: ya tienen su animacion de PAL.
        if (this.getClass().getName().contains("PlayerModel")) {
            return;
        }

        float t = com.actionflow.SwingCompat.stateSwing(state);
        if (t <= 0.0F) {
            return;
        }

        float arm;
        float twist;

        if (t < 0.3F) {
            // Preparacion: brazo hacia atras y arriba, torso gira.
            float p = t / 0.3F;
            arm = -2.4F * p;
            twist = 0.5F * p;
        } else if (t < 0.55F) {
            // Impacto: el brazo cae rapido y el torso gira al otro lado.
            float p = (t - 0.3F) / 0.25F;
            arm = -2.4F + 3.0F * p;
            twist = 0.5F - 1.1F * p;
        } else {
            // Recuperacion: vuelve a la pose normal.
            float p = (t - 0.55F) / 0.45F;
            arm = 0.6F * (1.0F - p);
            twist = -0.6F * (1.0F - p);
        }

        this.rightArm.xRot += arm;
        this.body.yRot += twist;
        this.head.yRot -= twist * 0.5F;
    }
}
