package bin.cnpc.mobends;

import net.minecraft.world.entity.LivingEntity;

import goblinbob.mobends.core.animation.controller.IAnimationController;
import goblinbob.mobends.standard.data.BipedEntityData;

/**
 * Custom NPCs 的 Mo' Bends 动画数据。
 *
 * <p>相比 Mo' Bends 自带的 {@code HumanoidMobData}，这里换用了
 * {@link NpcAnimationController}（带潜行 / 爬行 / 爬梯 / 游泳图层），
 * 并额外暴露 NPC 的动作状态给 controller 读取。
 *
 * <p>为什么要自己读状态而不用原版方法：CNPC 的潜行是靠
 * {@code currentAnimation == 4} 表示的，虽然它也覆写了 {@code isShiftKeyDown()}
 * 来返回同样的结果，但替身实体（{@code EntityUtil.Copy} 复制出来的孤立实例）
 * 的这些状态不一定可靠，所以统一走 {@link NpcRules} 的判断。
 */
public class NpcBendsData<E extends LivingEntity> extends BipedEntityData<E> {

    private final NpcAnimationController controller = new NpcAnimationController();

    /** 潜行状态。可被外部覆写（供替身路径同步 NPC 本体的真实状态用）。 */
    private Boolean sneakingOverride = null;

    public NpcBendsData(E entity) {
        super(entity);
    }

    @Override
    public IAnimationController<?> getController() {
        return this.controller;
    }

    @Override
    public void onTicksRestart() {
        // 无需重置任何累积量。
    }

    /** NPC 是否正在潜行。 */
    public boolean isSneaking() {
        if (this.sneakingOverride != null) {
            return this.sneakingOverride;
        }
        return NpcRules.isSneaking(this.getEntity());
    }

    /** 强制指定潜行状态。替身路径会用 NPC 本体的真实状态覆写。 */
    public void overrideSneaking(boolean sneaking) {
        this.sneakingOverride = sneaking;
    }

    /** 取消潜行覆写，回到自动判断。 */
    public void unsetSneakingOverride() {
        this.sneakingOverride = null;
    }

    /** NPC 是否正在爬行。 */
    public boolean isCrawling() {
        return NpcRules.isCrawling(this.getEntity());
    }

    /** NPC 是否正在坐着（CNPC 的「坐下」动作，不是骑乘）。 */
    public boolean isSittingPose() {
        return NpcRules.isSitting(this.getEntity());
    }
}
