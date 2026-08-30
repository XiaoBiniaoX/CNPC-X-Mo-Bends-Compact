package bin.cnpc.mobends.mixin;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import bin.cnpc.mobends.LayerRestoreHook;

import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityCustomNpc;

/**
 * 修复「NPC 取消替身后护甲和手持物不再跟着弯折」的问题。
 *
 * <p>{@code RenderCustomNpc#render} 检测到替身被移除时会执行
 * {@code layers.clear(); layers.addAll(npclayers);}（RenderCustomNpc.java:179-180）
 * 把 layer 列表复原成构造器里记录的原始 layer。这会冲掉 Mo' Bends 通过
 * {@code Mutator#swapLayer} 原地替换进去的 {@code LayerCustomBipedArmor} /
 * {@code LayerCustomHeldItem}。
 *
 * <p>而 Mo' Bends 的 mutator 是按 renderer 实例缓存在 {@code EntityBender.mutatorMap} 里的，
 * 已存在时 {@code applyMutation} 只会走 {@code updateModel}，不会重新 {@code mutate}，
 * 于是 layer 再也换不回去 —— 表现为护甲和手持物永久停在原版姿态。
 *
 * <p>做法：在 {@code render} 入口检测「上一帧有替身」这个状态，若此刻替身已经没了，
 * 就主动让 Mo' Bends 丢弃缓存的 mutator。下一次 {@code applyMutation} 便会走完整的
 * mutate 流程并重新替换 layer。
 *
 * <p>注意目标方法的第一个参数是 {@code EntityCustomNpc}（泛型 {@code T} 的 erasure），
 * 不是 {@code LivingEntity}；且 CNPC 是发布态 jar，不参与我们的 reobf，故 {@code remap = false}。
 */
@Mixin(value = RenderCustomNpc.class, remap = false)
public abstract class RenderCustomNpcLayerFixMixin {

    @Inject(method = "render(Lnoppes/npcs/entity/EntityCustomNpc;FFLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void cnpcmobends$beforeRender(EntityCustomNpc npc,
                                          float entityYaw,
                                          float partialTicks,
                                          PoseStack poseStack,
                                          MultiBufferSource buffer,
                                          int packedLight,
                                          CallbackInfo ci) {
        // this.entity 此刻还是上一帧的值 —— CNPC 要到方法体内部才会重新赋值。
        // 上一帧没有替身的话，就不存在「刚被取消」的情况。
        if (((RenderCustomNpcAccessor) this).cnpcmobends$getDisguiseEntity() == null) {
            return;
        }
        LayerRestoreHook.onDisguiseMaybeRemoved((LivingEntityRenderer<?, ?>) (Object) this, npc);
    }
}
