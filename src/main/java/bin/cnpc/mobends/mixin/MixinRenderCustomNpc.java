package bin.cnpc.mobends.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;

import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityCustomNpc;

import bin.cnpc.mobends.bender.DisguiseAnimator;

/**
 * Routes Custom NPCs "model" entities (disguises) through Mo' Bends.
 *
 * <p>When an NPC is configured to render as another entity, {@link RenderCustomNpc}
 * draws that entity's model and layers instead of the NPC's own biped model.
 * Forge's {@code RenderLivingEvent}, the hook Mo' Bends uses, only fires for the
 * NPC entity and never for the disguise instance, so a disguise would always
 * render unanimated.</p>
 *
 * <p>The injection wraps the {@code super.doRender} call rather than
 * {@code renderModel}, because that is the same GL frame in which
 * {@code RenderLivingEvent.Pre} would fire, and it spans both the model draw and
 * the layer draws (armour, held items) which need the identical transform.</p>
 *
 * <p>Disguises with no registered Mo' Bends bender (iron golem, creeper, modded
 * entities) fall through untouched.</p>
 */
@Mixin(value = RenderCustomNpc.class, remap = false)
public abstract class MixinRenderCustomNpc
{
    private static final String SUPER_DO_RENDER =
            "Lnoppes/npcs/client/renderer/RenderNPCInterface;doRender(Lnoppes/npcs/entity/EntityNPCInterface;DDDFF)V";

    @Shadow
    private EntityLivingBase entity;

    @Shadow
    private RenderLivingBase renderEntity;

    @Shadow
    private float partialTicks;

    @Inject(method = "doRender(Lnoppes/npcs/entity/EntityCustomNpc;DDDFF)V",
            at = @At(value = "INVOKE", target = SUPER_DO_RENDER))
    private void cnpcmobends$beforeDisguiseRender(EntityCustomNpc npc, double x, double y, double z,
                                                  float entityYaw, float partialTicks, CallbackInfo ci)
    {
        if (this.entity == null || this.renderEntity == null)
        {
            // No disguise set: the NPC's own biped model is drawn, and the
            // regular Mo' Bends event path already covers it.
            return;
        }
        DisguiseAnimator.before(npc, this.entity, this.renderEntity, this.partialTicks);
    }

    @Inject(method = "doRender(Lnoppes/npcs/entity/EntityCustomNpc;DDDFF)V",
            at = @At(value = "INVOKE", target = SUPER_DO_RENDER, shift = At.Shift.AFTER))
    private void cnpcmobends$afterDisguiseRender(EntityCustomNpc npc, double x, double y, double z,
                                                 float entityYaw, float partialTicks, CallbackInfo ci)
    {
        DisguiseAnimator.after();
    }
}
