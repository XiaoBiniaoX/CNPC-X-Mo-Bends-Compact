package bin.cnpc.mobends.anim;

import java.util.ArrayList;
import java.util.Collection;

import goblinbob.mobends.core.animation.bit.AnimationBit;
import goblinbob.mobends.core.animation.controller.IAnimationController;
import goblinbob.mobends.core.animation.layer.HardAnimationLayer;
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

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;

import noppes.npcs.api.constants.AnimationType;
import noppes.npcs.entity.EntityNPCInterface;

import bin.cnpc.mobends.data.NpcData;

/**
 * Drives the Mo' Bends biped animation set on a Custom NPCs NPC.
 *
 * <p>Mirrors Mo' Bends' own {@code PlayerController}, but reads state from the
 * NPC instead of a player. NPCs have no flight, elytra or cape, and they carry a
 * CNPC pose ({@link AnimationType}) that has to be mapped onto a Mo' Bends
 * equivalent.</p>
 *
 * <p><b>Pose policy:</b> a Mo' Bends animation is used whenever one exists for
 * the CNPC pose, so bendable limbs stay visible. Only poses with no Mo' Bends
 * counterpart are handed back to CNPC's authored animation, which needs the base
 * layer left neutral so the two do not fight over the same joints.</p>
 */
public class NpcController implements IAnimationController<NpcData>
{
    private final HardAnimationLayer<BipedEntityData<?>> layerBase = new HardAnimationLayer<BipedEntityData<?>>();
    private final HardAnimationLayer<BipedEntityData<?>> layerTorch = new HardAnimationLayer<BipedEntityData<?>>();
    private final HardAnimationLayer<BipedEntityData<?>> layerSneak = new HardAnimationLayer<BipedEntityData<?>>();

    private final AnimationBit<BipedEntityData<?>> bitStand = new StandAnimationBit<BipedEntityData<?>>();
    private final AnimationBit<BipedEntityData<?>> bitWalk = new WalkAnimationBit<BipedEntityData<?>>();
    private final AnimationBit<BipedEntityData<?>> bitSprint = new SprintAnimationBit<BipedEntityData<?>>();
    private final AnimationBit<BipedEntityData<?>> bitJump = new JumpAnimationBit<BipedEntityData<?>>();
    private final AnimationBit<BipedEntityData<?>> bitFalling = new FallingAnimationBit();
    private final AnimationBit<BipedEntityData<?>> bitSneak = new SneakAnimationBit();
    private final AnimationBit<BipedEntityData<?>> bitLadderClimb = new LadderClimbAnimationBit();
    private final AnimationBit<BipedEntityData<?>> bitSwimming = new SwimmingAnimationBit();
    private final AnimationBit<BipedEntityData<?>> bitRiding = new RidingAnimationBit();
    private final AnimationBit<BipedEntityData<?>> bitSitting = new SittingAnimationBit();
    private final AnimationBit<BipedEntityData<?>> bitTorchHolding = new TorchHoldingAnimationBit();

    private final BipedActionController actionController = new BipedActionController();

    @Override
    public Collection<String> perform(NpcData data)
    {
        final EntityNPCInterface npc = data.getEntity();
        final int pose = npc.currentAnimation;

        if (hasNoMoBendsEquivalent(pose))
        {
            // CNPC owns the pose. Clearing every layer leaves the joints at rest
            // so the authored CNPC animation is the only thing posing them.
            this.layerBase.clearAnimation();
            this.layerSneak.clearAnimation();
            this.layerTorch.clearAnimation();
        }
        else if (pose == AnimationType.SIT || pose == AnimationType.CRAWL)
        {
            // Mo' Bends has no crawl, but its sitting pose is a closer match than
            // leaving the body upright.
            this.layerBase.playOrContinueBit(this.bitSitting, data);
            this.layerSneak.clearAnimation();
            this.layerTorch.clearAnimation();
        }
        else if (npc.isRiding())
        {
            if (npc.getRidingEntity() instanceof EntityLivingBase)
            {
                this.layerBase.playOrContinueBit(this.bitRiding, data);
            }
            else
            {
                this.layerBase.playOrContinueBit(this.bitSitting, data);
            }
            this.layerSneak.clearAnimation();
            this.layerTorch.clearAnimation();
        }
        else if (data.isClimbing())
        {
            this.layerBase.playOrContinueBit(this.bitLadderClimb, data);
            this.layerSneak.clearAnimation();
            this.layerTorch.clearAnimation();
        }
        else if (npc.isInWater())
        {
            this.layerBase.playOrContinueBit(this.bitSwimming, data);
            this.layerSneak.clearAnimation();
            this.layerTorch.clearAnimation();
        }
        else if (!data.isOnGround() || data.getTicksAfterTouchdown() < 1.0F)
        {
            if (data.getTicksFalling() > 10.0F)
            {
                this.layerBase.playOrContinueBit(this.bitFalling, data);
            }
            else
            {
                this.layerBase.playOrContinueBit(this.bitJump, data);
            }
            this.layerSneak.clearAnimation();
            this.layerTorch.clearAnimation();
        }
        else
        {
            if (data.isStillHorizontally())
            {
                this.layerBase.playOrContinueBit(this.bitStand, data);
                this.layerTorch.playOrContinueBit(this.bitTorchHolding, data);
            }
            else if (npc.isSprinting())
            {
                this.layerBase.playOrContinueBit(this.bitSprint, data);
                this.layerTorch.clearAnimation();
            }
            else
            {
                this.layerBase.playOrContinueBit(this.bitWalk, data);
                this.layerTorch.playOrContinueBit(this.bitTorchHolding, data);
            }

            // Mo' Bends has a sneak animation, so it is preferred over CNPC's.
            if (npc.isSneaking() || pose == AnimationType.SNEAK)
            {
                this.layerSneak.playOrContinueBit(this.bitSneak, data);
            }
            else
            {
                this.layerSneak.clearAnimation();
            }
        }

        data.renderLeftItemRotation.orientZero();
        data.renderRightItemRotation.orientZero();

        final ArrayList<String> actions = new ArrayList<String>();
        this.layerBase.perform(data, actions);
        this.layerSneak.perform(data, actions);
        this.layerTorch.perform(data, actions);
        this.performActionAnimations(data, npc, pose);

        return actions;
    }

    private void performActionAnimations(NpcData data, EntityNPCInterface npc, int pose)
    {
        if (hasNoMoBendsEquivalent(pose))
        {
            this.actionController.clearAction();
            return;
        }

        final EnumHandSide primaryHand = npc.getPrimaryHand();
        final ItemStack heldItemMainhand = npc.getHeldItemMainhand();
        final ItemStack heldItemOffhand = npc.getHeldItemOffhand();
        final Item activeItem = npc.getActiveItemStack().getItem();

        this.actionController.perform(data, primaryHand, heldItemMainhand, heldItemOffhand, activeItem);
    }

    /**
     * CNPC poses that Mo' Bends cannot express, so CNPC keeps ownership of them.
     *
     * <p>Everything else maps onto a Mo' Bends animation:</p>
     * <ul>
     *   <li>{@code SNEAK} uses Mo' Bends' sneak bit.</li>
     *   <li>{@code AIM} falls through to the item action controller, which plays
     *       Mo' Bends' bow-draw animation.</li>
     *   <li>{@code SIT} and {@code CRAWL} use Mo' Bends' sitting bit.</li>
     *   <li>{@code SLEEP} is left to CNPC, whose renderer already lays the NPC
     *       flat and rotates it to the bed; Mo' Bends' sleeping bit is written
     *       against player-specific bed state and would fight that.</li>
     * </ul>
     *
     * <p>The rest are gestures (wave, point, bow, yes, no, dance, hug, cry) and
     * death, which are authored CNPC animations with no Mo' Bends counterpart.</p>
     */
    private static boolean hasNoMoBendsEquivalent(int pose)
    {
        switch (pose)
        {
            case AnimationType.SLEEP:
            case AnimationType.HUG:
            case AnimationType.DANCE:
            case AnimationType.POINT:
            case AnimationType.CRY:
            case AnimationType.WAVE:
            case AnimationType.BOW:
            case AnimationType.NO:
            case AnimationType.YES:
            case AnimationType.DEATH:
                return true;
            default:
                return false;
        }
    }
}
