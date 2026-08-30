package bin.cnpc.mobends;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

import goblinbob.mobends.core.bender.EntityBender;

import noppes.npcs.entity.EntityNPCInterface;

/**
 * 让 Mo' Bends 在 CNPC 重建 layer 列表之后重新换一次 layer。
 *
 * <p>被 {@link bin.cnpc.mobends.mixin.RenderCustomNpcLayerFixMixin} 调用。
 * 独立成一个普通类，避免在 mixin 类里直接引用大量 Mo' Bends 内部类
 * （mixin 类会被 ASM 处理，依赖越少越稳）。
 */
public final class LayerRestoreHook {

    private LayerRestoreHook() {
    }

    /**
     * 检测到「NPC 上一帧有替身、这一帧可能已经取消了替身」时调用。
     *
     * <p>如果替身确实已经没了，就让 Mo' Bends 丢弃缓存在这个 renderer 上的 mutator，
     * 迫使下一帧重新走完整的 mutate 流程（重建骨骼 + 重新替换 layer）。
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onDisguiseMaybeRemoved(LivingEntityRenderer<?, ?> renderer, LivingEntity npc) {
        try {
            if (!(npc instanceof EntityNPCInterface npcInterface)) {
                return;
            }
            // 替身还在，什么都不用做。
            if (NpcRules.hasDisguise(npcInterface)) {
                return;
            }
            EntityBender bender = NpcBendsAddon.findEnabledBender(npc);
            if (bender == null) {
                return;
            }
            // deapplyMutation 会先 demutate（还原 layer + 还原原版骨骼状态）再从
            // mutatorMap 里移除。下一次 applyMutation 就会重建。
            //
            // 注意 NpcMutator.shouldModelBeSkipped 对代理壳返回 true，而此刻 CNPC 已经
            // 把 model 换回真 PlayerModel 了，所以 demutate 能正常执行。
            bender.deapplyMutation((LivingEntityRenderer) renderer, npc);
        } catch (Throwable t) {
            CnpcMoBends.LOGGER.debug("替身移除后重建 layer 失败", t);
        }
    }
}
