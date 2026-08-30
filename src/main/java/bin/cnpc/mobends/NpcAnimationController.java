package bin.cnpc.mobends;

import net.minecraft.world.entity.LivingEntity;

import goblinbob.mobends.core.animation.bit.AnimationBit;
import goblinbob.mobends.core.animation.controller.IAnimationController;
import goblinbob.mobends.core.animation.layer.HardAnimationLayer;
import goblinbob.mobends.standard.animation.bit.biped.CrawlingAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.FallingAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.JumpAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.LadderClimbAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.RidingAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.SittingAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.SneakAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.SprintAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.StandAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.SwimmingAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.TorchHoldingAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.WalkAnimationBit;
import goblinbob.mobends.standard.animation.bit.biped.item.BipedActionController;
import goblinbob.mobends.standard.data.BipedEntityData;

/**
 * Custom NPCs 专用的动画控制器。
 *
 * <p><b>为什么不直接用 Mo' Bends 的 {@code HumanoidMobController}。</b>
 * 那个 controller 是给村民 / 掠夺者 / 卫兵这类生物设计的，分支只有
 * riding / jump / fall / stand / sprint / walk —— <b>没有潜行、没有爬行、
 * 没有爬梯、没有游泳</b>（见 {@code HumanoidMobController.perform}，
 * 反编译源码第 49-68 行）。原版那些生物不做这些动作，所以作者没写。
 *
 * <p>但 CNPC 的 NPC 用玩家模型，在「移动设置」里可以配置成潜行、爬行、坐下，
 * 行为上更接近玩家。所以这里参照 {@code PlayerController} 的结构重写。
 *
 * <p><b>关键设计：潜行是独立的叠加图层</b>（{@code layerSneak}），
 * 在 base 图层之后再 {@code perform} 一次，而不是 base 图层里的互斥分支。
 * 这样「边走边潜行」才能同时表现出走路和弯腰两种姿态 —— 这也是
 * {@code PlayerController} 的做法（反编译源码第 180-189 行）。
 */
public class NpcAnimationController implements IAnimationController<NpcBendsData<?>> {

    /** 主图层：站立 / 行走 / 疾跑 / 跳跃 / 下落 / 骑乘 / 坐下 / 爬行 / 爬梯 / 游泳，互斥。 */
    protected final HardAnimationLayer<BipedEntityData<?>> layerBase = new HardAnimationLayer<>();
    /** 潜行图层：叠加在主图层之上，让「边走边潜行」能同时生效。 */
    protected final HardAnimationLayer<BipedEntityData<?>> layerSneak = new HardAnimationLayer<>();
    /** 火把图层：手持发光物时的举火把姿态。 */
    protected final HardAnimationLayer<BipedEntityData<?>> layerTorch = new HardAnimationLayer<>();

    protected final AnimationBit<BipedEntityData<?>> bitStand = new StandAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitWalk = new WalkAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitSprint = new SprintAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitJump = new JumpAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitFalling = new FallingAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitRiding = new RidingAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitSitting = new SittingAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitSneak = new SneakAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitCrawling = new CrawlingAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitLadderClimb = new LadderClimbAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitSwimming = new SwimmingAnimationBit();
    protected final AnimationBit<BipedEntityData<?>> bitTorchHolding = new TorchHoldingAnimationBit();

    protected final BipedActionController actionController = new BipedActionController();

    @Override
    public void perform(NpcBendsData<?> data) {
        LivingEntity entity = data.getEntity();
        if (entity == null) {
            return;
        }

        boolean sneaking = data.isSneaking();

        if (data.isCrawling()) {
            // CNPC 的爬行动作（currentAnimation == 7）。
            layerBase.playOrContinueBit(bitCrawling, data);
            clearOverlays();
        } else if (data.isSittingPose()) {
            // CNPC 的坐下动作（currentAnimation == 1），不是骑乘。
            layerBase.playOrContinueBit(bitSitting, data);
            clearOverlays();
        } else if (data.isRiding()) {
            layerBase.playOrContinueBit(data.isRidingLivingEntity() ? bitRiding : bitSitting, data);
            clearOverlays();
        } else if (data.isClimbing()) {
            layerBase.playOrContinueBit(bitLadderClimb, data);
            clearOverlays();
        } else if (data.isInWater() && !sneaking) {
            layerBase.playOrContinueBit(bitSwimming, data);
            clearOverlays();
        } else if (!data.isOnGround() || data.getTicksAfterTouchdown() < 1.0f) {
            if (data.getTicksFalling() > 10.0f) {
                layerBase.playOrContinueBit(bitFalling, data);
            } else {
                layerBase.playOrContinueBit(bitJump, data);
            }
            // 空中不叠加潜行，否则腿部姿态会和跳跃 / 下落打架。
            clearOverlays();
        } else {
            if (data.isStillHorizontally()) {
                layerBase.playOrContinueBit(bitStand, data);
                layerTorch.playOrContinueBit(bitTorchHolding, data);
            } else if (data.isMovingAtSprintSpeed() && !sneaking) {
                // 潜行时不该判成疾跑。
                layerBase.playOrContinueBit(bitSprint, data);
                layerTorch.clearAnimation();
            } else {
                layerBase.playOrContinueBit(bitWalk, data);
                layerTorch.playOrContinueBit(bitTorchHolding, data);
            }

            // 潜行作为独立图层叠加在走 / 站之上。
            if (sneaking) {
                layerSneak.playOrContinueBit(bitSneak, data);
            } else {
                layerSneak.clearAnimation();
            }
        }

        data.renderLeftItemRotation.orientZero();
        data.renderRightItemRotation.orientZero();

        layerBase.perform(data);
        layerSneak.perform(data);
        layerTorch.perform(data);

        actionController.perform(data, entity.getMainArm(), entity.getMainHandItem(),
                entity.getOffhandItem(), entity.getUseItem().getItem());
    }

    private void clearOverlays() {
        layerSneak.clearAnimation();
        layerTorch.clearAnimation();
    }
}
