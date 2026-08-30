package bin.cnpc.mobends.bender;

import java.util.ArrayList;
import java.util.List;

import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.bender.EntityBenderRegistry;
import goblinbob.mobends.core.bender.PreviewHelper;
import goblinbob.mobends.core.data.EntityData;
import goblinbob.mobends.core.data.LivingEntityData;
import goblinbob.mobends.core.mutators.Mutator;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;

import noppes.npcs.entity.EntityNPCInterface;

/**
 * Applies Mo' Bends animations to a Custom NPCs "model" entity (a disguise).
 *
 * <p>An NPC can be configured to render as another entity. CNPC does this by
 * instantiating a real entity ({@code ModelData#getEntity}) and rendering it with
 * that entity's own renderer, bypassing the NPC's biped model entirely. Because
 * that instance is never ticked nor added to the world, its motion, rotation and
 * swing fields stay frozen at their defaults, so Mo' Bends would see a
 * permanently idle entity.</p>
 *
 * <p>This class closes the gap: before the disguise is rendered it copies the
 * NPC's live state onto the disguise instance, then runs Mo' Bends' mutation and
 * pre-render transform manually, since Forge's {@code RenderLivingEvent} only
 * fires for the NPC itself and never for the disguise.</p>
 *
 * <p>Disguises without a registered Mo' Bends bender (iron golem, creeper, and
 * every modded entity) are left untouched and render vanilla-style.</p>
 */
public final class DisguiseAnimator
{
    /**
     * Next id to hand out to a disguise. Mo' Bends keys its animation data by
     * entity id, and a disguise is constructed client-side so its id comes from
     * the client's own counter and can collide with a real world entity's. Ids
     * are handed out descending from -1 because the server only ever assigns
     * positive ids, which makes a collision impossible.
     */
    private static int nextDisguiseId = -1;

    /**
     * Disguises already prepared for animation, compared by identity.
     *
     * <p>A hash-based collection cannot be used here: {@code Entity#hashCode}
     * returns the entity id, and {@link #prepare} reassigns that id, which would
     * strand the entry in the wrong bucket and make every lookup miss. A missed
     * lookup means a fresh id every frame, which makes Mo' Bends treat the
     * disguise as a brand new entity each frame and restart its interpolation -
     * the visible symptom being an NPC that intermittently spins.</p>
     *
     * <p>A plain list is fine because the entry count is bounded by the number of
     * distinct disguise instances on screen, which CNPC caches one per NPC.</p>
     */
    private static final List<EntityLivingBase> prepared = new ArrayList<EntityLivingBase>();

    /** State of the render currently in progress, or {@code null} if none. */
    private static EntityBender<?> activeBender;
    private static EntityLivingBase activeDisguise;
    private static float activePartialTicks;

    private DisguiseAnimator()
    {
    }

    /**
     * Mutates the disguise's model and applies the Mo' Bends transform.
     *
     * <p>{@link #after} must always be called afterwards to balance the GL
     * matrix stack, regardless of the return value.</p>
     *
     * @return {@code true} if Mo' Bends took over this render.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean before(EntityNPCInterface npc, EntityLivingBase disguise,
                                 RenderLivingBase<?> disguiseRenderer, float partialTicks)
    {
        reset();

        if (npc == null || disguise == null || disguiseRenderer == null)
        {
            return false;
        }

        final EntityBender bender = EntityBenderRegistry.instance.getForEntity(disguise);
        if (bender == null || !bender.isAnimated())
        {
            return false;
        }

        prepare(disguise);

        // The disguise is a detached instance; give it the NPC's live state so
        // Mo' Bends derives the right animation from it.
        syncState(npc, disguise);

        GlStateManager.pushMatrix();
        activeBender = bender;
        activeDisguise = disguise;
        activePartialTicks = partialTicks;

        try
        {
            // applyMutation also creates the animation data, runs the animation
            // controller and syncs the model parts to the result. The per-tick
            // clock advance is handled by Mo' Bends' own tick handlers, because
            // the data lives in the shared EntityDatabase.
            if (!bender.applyMutation(disguiseRenderer, disguise, partialTicks))
            {
                return abort();
            }

            final Mutator mutator = bender.getMutator(disguiseRenderer);
            if (mutator == null)
            {
                return abort();
            }

            final LivingEntityData data = mutator.getData(disguise);
            if (data == null || data.getEntity() != disguise)
            {
                return abort();
            }

            bender.beforeRender((EntityData) data, disguise, partialTicks);
        }
        catch (RuntimeException ex)
        {
            abort();
            throw ex;
        }

        return true;
    }

    /** Finishes the render started by {@link #before}. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void after()
    {
        if (activeBender == null)
        {
            return;
        }

        final EntityBender bender = activeBender;
        final EntityLivingBase disguise = activeDisguise;
        final float partialTicks = activePartialTicks;
        reset();

        try
        {
            bender.afterRender(disguise, partialTicks);
        }
        finally
        {
            GlStateManager.popMatrix();
        }
    }

    private static boolean abort()
    {
        reset();
        GlStateManager.popMatrix();
        return false;
    }

    private static void reset()
    {
        activeBender = null;
        activeDisguise = null;
        activePartialTicks = 0.0F;
    }

    /** One-time setup so the disguise can hold Mo' Bends animation state. */
    private static void prepare(EntityLivingBase disguise)
    {
        if (isPrepared(disguise))
        {
            return;
        }

        // Move the disguise to a negative id so its animation data can never be
        // confused with a real world entity's (see nextDisguiseId).
        disguise.setEntityId(nextDisguiseId--);

        // Mo' Bends discards animation data for any entity it cannot find in the
        // world, which would reset the disguise's animation every client tick and
        // leave it visibly stuck. Flagging it as a preview entity is the same
        // escape hatch Mo' Bends uses for its own off-world entities.
        //
        // Mo' Bends never removes entries from that set, so this costs one
        // permanent reference per disguise instance for the session, bounded by
        // the number of NPCs actually rendered.
        PreviewHelper.registerPreviewEntity(disguise);

        prepared.add(disguise);
    }

    private static boolean isPrepared(EntityLivingBase disguise)
    {
        // Identity comparison on purpose; see the field comment.
        for (int i = 0; i < prepared.size(); ++i)
        {
            if (prepared.get(i) == disguise)
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Mirrors the NPC's animation-relevant state onto the disguise instance.
     *
     * <p>Only fields Mo' Bends actually reads are copied. Position and previous
     * position matter because {@code EntityData} derives motion (and therefore
     * walk vs. stand) by differencing them across client ticks.</p>
     */
    private static void syncState(EntityNPCInterface npc, EntityLivingBase disguise)
    {
        disguise.world = npc.world;

        disguise.posX = npc.posX;
        disguise.posY = npc.posY;
        disguise.posZ = npc.posZ;
        disguise.lastTickPosX = disguise.prevPosX = npc.prevPosX;
        disguise.lastTickPosY = disguise.prevPosY = npc.prevPosY;
        disguise.lastTickPosZ = disguise.prevPosZ = npc.prevPosZ;

        disguise.motionX = npc.motionX;
        disguise.motionY = npc.motionY;
        disguise.motionZ = npc.motionZ;

        disguise.rotationYaw = npc.rotationYaw;
        disguise.prevRotationYaw = npc.prevRotationYaw;
        disguise.rotationPitch = npc.rotationPitch;
        disguise.prevRotationPitch = npc.prevRotationPitch;
        disguise.rotationYawHead = npc.rotationYawHead;
        disguise.prevRotationYawHead = npc.prevRotationYawHead;
        disguise.renderYawOffset = npc.renderYawOffset;
        disguise.prevRenderYawOffset = npc.prevRenderYawOffset;

        disguise.limbSwing = npc.limbSwing;
        disguise.limbSwingAmount = npc.limbSwingAmount;
        disguise.prevLimbSwingAmount = npc.prevLimbSwingAmount;

        disguise.swingProgress = npc.swingProgress;
        disguise.prevSwingProgress = npc.prevSwingProgress;
        disguise.swingProgressInt = npc.swingProgressInt;
        disguise.isSwingInProgress = npc.isSwingInProgress;
        disguise.swingingHand = npc.swingingHand;

        disguise.onGround = npc.onGround;
        disguise.ticksExisted = npc.ticksExisted;
        disguise.hurtTime = npc.hurtTime;
        disguise.maxHurtTime = npc.maxHurtTime;

        // deathTime is deliberately not copied. RenderLivingBase#applyRotations
        // spins the model around the Z axis while it is above zero, and CNPC
        // drives NPC death through its own pose instead, so forwarding it would
        // add a rotation the NPC itself never shows.
        disguise.deathTime = 0;

        disguise.setSneaking(npc.isSneaking());
        disguise.setSprinting(npc.isSprinting());

        // Held and worn items drive the attack and item-use animation bits.
        for (EntityEquipmentSlot slot : EntityEquipmentSlot.values())
        {
            final ItemStack stack = npc.getItemStackFromSlot(slot);
            if (disguise.getItemStackFromSlot(slot) != stack)
            {
                disguise.setItemStackToSlot(slot, stack);
            }
        }

        final Entity mount = npc.getRidingEntity();
        if (disguise.getRidingEntity() != mount)
        {
            disguise.dismountRidingEntity();
            if (mount != null)
            {
                disguise.startRiding(mount, true);
            }
        }
    }
}
