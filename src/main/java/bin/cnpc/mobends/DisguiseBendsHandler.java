package bin.cnpc.mobends;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.client.MoBendsRenderContext;
import goblinbob.mobends.core.data.LivingEntityData;
import goblinbob.mobends.core.mutators.Mutator;
import goblinbob.mobends.standard.mutators.BipedMutator;

import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * 驱动「NPC 替身模型」的 Mo' Bends 动画。
 *
 * <p><b>问题背景。</b>当 NPC 被配置成僵尸 / 骷髅 / 铁傀儡等其它实体外观时，
 * {@code RenderCustomNpc} 有两条互斥的渲染路径：
 *
 * <ul>
 *   <li><b>simpleRender = true</b>：直接调用替身实体自己的原版 renderer。
 *       此时 Forge 的 {@code RenderLivingEvent} 会正常派发，Mo'Bends 自动接管，
 *       这里不需要做任何事。</li>
 *   <li><b>普通替身模式</b>：CNPC 把自己的 model 换成一个代理壳、layer 换成一个代理 layer，
 *       替身实体的真实 renderer <b>从来不会被 Forge 的事件系统看到</b>，
 *       只是被借用了它的 model 和 layers。Mo'Bends 因此完全不知道有个替身在渲染。</li>
 * </ul>
 *
 * <p><b>本类的做法。</b>只处理第二条路径：在 NPC 的 {@code RenderLivingEvent.Pre} 里，
 * 用<b>替身实体</b>和<b>替身的真实 renderer</b> 去跑 Mo'Bends 的 {@code applyMutation}，
 * 再把结果填进 {@code MoBendsRenderContext}。之后 CNPC 的代理壳把 {@code renderToBuffer}
 * 转发给替身的真实模型时，Mo'Bends 打在 {@code AgeableListModel} / {@code HierarchicalModel}
 * 上的 mixin 就会命中，取消原版绘制并画出 Mo'Bends 的骨骼网格。
 *
 * <p>NPC 本体这边靠 {@code MoBendsAnimationControl.registerAnimationDeferral}
 * （见 {@link NpcRules#shouldDeferToCnpc}）让 Mo'Bends 提前 return，
 * 保证不会有两套上下文互相覆盖，也不会有多余的矩阵栈 push。
 */
public class DisguiseBendsHandler {

    /** 本帧接管的替身实体，Post 阶段据此决定要不要收尾。null 表示没接管。 */
    private LivingEntity activeDisguise;
    private EntityBender<LivingEntity> activeBender;
    private LivingEntityData<LivingEntity> activeData;
    /** 是否为了 {@code beforeRender} 压过矩阵栈，Post 必须严格配对弹出。 */
    private boolean pushedPose;

    /**
     * 在 NPC 渲染前，为它的替身实体准备 Mo' Bends 动画。
     *
     * <p>用 LOWEST 优先级，和 Mo'Bends 自己的 {@code beforeLivingRender} 保持一致，
     * 确保跑在其它 mod 的姿态修改之后。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void beforeNpcRender(RenderLivingEvent.Pre<?, ?> event) {
        reset();
        try {
            prepareDisguise(event);
        } catch (Throwable t) {
            // 渲染路径上绝不能让异常逃出去，否则会连带崩掉整个世界渲染。
            abort(event.getPoseStack());
            CnpcMoBends.LOGGER.debug("替身动画准备失败", t);
        }
    }

    /** NPC 渲染完成后清理 ThreadLocal 上下文、归还矩阵栈。 */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void afterNpcRender(RenderLivingEvent.Post<?, ?> event) {
        if (activeDisguise == null) {
            return;
        }
        try {
            clearContext();
            if (activeBender != null && activeData != null) {
                activeBender.afterRender(activeDisguise, event.getPartialTick(), event.getPoseStack());
            }
        } catch (Throwable t) {
            CnpcMoBends.LOGGER.debug("替身动画收尾失败", t);
        } finally {
            if (pushedPose) {
                try {
                    event.getPoseStack().popPose();
                } catch (Throwable ignored) {
                    // ignore
                }
            }
            reset();
        }
    }

    // ---------------------------------------------------------------- 内部实现

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void prepareDisguise(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof EntityNPCInterface npc)) {
            return;
        }
        // NPC 自己在演动作（跳舞 / 木偶 ...）时不插手。
        if (NpcRules.isPosedByCnpc(npc)) {
            return;
        }
        if (!(event.getRenderer() instanceof RenderCustomNpc<?, ?> npcRenderer)) {
            return;
        }

        // 只处理「普通替身模式」。判据是 CNPC 已经把模型换成了代理壳：
        //   无替身        → model 是真 PlayerModel（Mo'Bends 走 addon 注册的正常路径）
        //   simpleRender  → CNPC 直接调替身 renderer，事件会正常派发，Mo'Bends 自己能处理
        //   普通替身      → model 是代理壳，替身 renderer 从不被 Forge 看到 ← 只有这种要接管
        EntityModel<?> proxyModel = npcRenderer.getModel();
        if (!NpcMutator.isDisguiseProxyModel(proxyModel)) {
            return;
        }

        LivingEntity disguise = NpcRules.getDisguise(npc);
        if (disguise == null) {
            return;
        }

        // 取替身自己的 renderer。Mo'Bends 的 mutatorMap 按 renderer 实例缓存，
        // 必须用替身的真实 renderer，才能和代理壳最终转发到的那个模型对上。
        EntityRenderer<?> raw = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(disguise);
        if (!(raw instanceof LivingEntityRenderer<?, ?>)) {
            return;
        }
        // NPC 套 NPC 的情况：替身的 renderer 也是 RenderCustomNpc，它的 model 可能又是代理壳，
        // 递归接管没有意义，直接放弃。
        if (raw instanceof RenderCustomNpc) {
            return;
        }
        LivingEntityRenderer disguiseRenderer = (LivingEntityRenderer) raw;

        EntityBender bender = NpcBendsAddon.findEnabledBender(disguise);
        if (bender == null) {
            return;
        }

        float partialTicks = event.getPartialTick();

        // 跑 mutation：建骨骼、换 layer、算动画、写回姿态。
        if (!bender.applyMutation(disguiseRenderer, disguise, partialTicks)) {
            return;
        }
        Mutator<?, ?, ?> mutator = bender.getMutator(disguiseRenderer);
        if (mutator == null) {
            return;
        }

        LivingEntityData data = (LivingEntityData) ((Mutator) mutator).getData(disguise);
        if (data == null) {
            return;
        }

        // 修正 detached 状态。替身实体从不加入世界，Mo'Bends 的 EntityDatabase 会把它标成
        // detached，而 detached 让 calcOnGround() 恒定返回 true —— 跳跃和下落动画就丢了。
        // NPC 本体的 onGround 是真实的，直接借过来。
        data.overrideOnGroundState(npc.onGround());

        // 潜行状态同步。
        //
        // 注意一个固有限制：替身若是原版生物（僵尸 / 骷髅 / 铁傀儡 ...），它的 data 是
        // Mo' Bends 自带的 ZombieData / SkeletonData 等，对应的 controller 里
        // 根本没有潜行分支 —— 全部 controller 中只有 PlayerController 和
        // McaVillagerController 实现了潜行（原版那些生物不会潜行，作者没写）。
        // 所以替身模式下潜行只能表现为原版的 crouching 姿态（由 CNPC 的
        // AnimationHandler 设置 model.crouching），拿不到 Mo' Bends 的弯腰动画。
        //
        // 这里仍然做覆写尝试：如果替身恰好也是个 CNPC 的 NPC（NPC 套 NPC 已在上面被排除，
        // 但用户可能把替身设成其它带 NpcBendsData 的实体），就能生效。
        if (data instanceof NpcBendsData<?> npcData) {
            npcData.overrideSneaking(NpcRules.isSneaking(npc));
        }

        // 填渲染上下文。Mo'Bends 的模型 mixin 靠这些 ThreadLocal 判断要不要接管绘制。
        MoBendsRenderContext.setCurrentEntity(disguise);
        if (mutator instanceof BipedMutator bipedMutator) {
            MoBendsRenderContext.setCurrentBipedMutator(bipedMutator);
            MoBendsRenderContext.beginMainModelRender();
            // 把骨骼姿态同步回替身的原版 HumanoidModel，让护甲 / 头饰 layer 跟着弯。
            HumanoidModel<?> vanillaView = bipedMutator.humanoidViewOf(disguiseRenderer.getModel());
            if (vanillaView != null) {
                MoBendsRenderContext.setCurrentVanillaModel(vanillaView);
                bipedMutator.syncPosesToVanillaModel(vanillaView);
            }
        } else {
            // 蜘蛛 / 鱿鱼 / 狼这些非人形替身走各自的 mutator 通道。
            if (!setupNonBipedContext(mutator)) {
                clearContext();
                return;
            }
        }
        MoBendsRenderContext.setCurrentRenderBuffers(event.getMultiBufferSource(), event.getPackedLight());

        activeDisguise = disguise;
        activeBender = bender;
        activeData = data;

        // 应用全局位移 / 旋转 / 剑气拖尾。和 Post 里的 popPose 严格配对。
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        pushedPose = true;
        try {
            bender.beforeRender(data, disguise, partialTicks, poseStack);
        } catch (Throwable t) {
            CnpcMoBends.LOGGER.debug("替身 beforeRender 失败", t);
        }
    }

    /** 为非人形替身（蜘蛛 / 鱿鱼 / 狼）设置对应的 mutator 上下文。 */
    private static boolean setupNonBipedContext(Mutator<?, ?, ?> mutator) {
        if (mutator instanceof goblinbob.mobends.standard.mutators.SpiderMutator spider) {
            MoBendsRenderContext.setCurrentSpiderMutator(spider);
        } else if (mutator instanceof goblinbob.mobends.standard.mutators.SquidMutator squid) {
            MoBendsRenderContext.setCurrentSquidMutator(squid);
        } else if (mutator instanceof goblinbob.mobends.standard.mutators.WolfMutator wolf) {
            MoBendsRenderContext.setCurrentWolfMutator(wolf);
        } else {
            return false;
        }
        MoBendsRenderContext.beginMainModelRender();
        return true;
    }

    private void abort(PoseStack poseStack) {
        clearContext();
        if (pushedPose && poseStack != null) {
            try {
                poseStack.popPose();
            } catch (Throwable ignored) {
                // ignore
            }
        }
        reset();
    }

    private void reset() {
        activeDisguise = null;
        activeBender = null;
        activeData = null;
        pushedPose = false;
    }

    private static void clearContext() {
        try {
            MoBendsRenderContext.clear();
        } catch (Throwable ignored) {
            // ignore
        }
    }
}
