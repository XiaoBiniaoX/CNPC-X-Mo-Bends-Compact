package bin.cnpc.mobends.mutator;

import goblinbob.mobends.core.client.model.IModelPart;
import goblinbob.mobends.core.data.IEntityDataFactory;
import goblinbob.mobends.standard.mutators.BipedMutator;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;

import noppes.npcs.entity.EntityNPCInterface;

import bin.cnpc.mobends.data.NpcData;

/**
 * Rebuilds a Custom NPCs biped model with Mo' Bends' bendable limbs.
 *
 * <p>CNPC swaps every {@code ModelBiped} part for a {@code ModelScaleRenderer}
 * so it can apply per-part scaling from the NPC editor. Mo' Bends replaces the
 * same fields with its own {@code ModelPart} instances, which means the CNPC
 * scaling is lost for the main biped parts. That trade-off is accepted: bendable
 * limbs are the point of this bridge, and the NPC's overall size
 * ({@code display.getSize()}) still applies because it is a GL scale applied by
 * the renderer, not a per-part one.</p>
 *
 * <p>{@code ModelPlayer}'s second-layer parts (bodywear, arm/leg wear) are
 * hidden rather than rebuilt. Rebuilding them the way Mo' Bends' PlayerMutator
 * does relies on a fixed 64x64 player-skin UV layout, which NPC skins are not
 * guaranteed to follow.</p>
 */
public class NpcMutator extends BipedMutator<NpcData, EntityNPCInterface, ModelBiped>
{
    private ModelRenderer vanillaBodywear;
    private ModelRenderer vanillaLeftArmwear;
    private ModelRenderer vanillaRightArmwear;
    private ModelRenderer vanillaLeftLegwear;
    private ModelRenderer vanillaRightLegwear;

    public NpcMutator(IEntityDataFactory<EntityNPCInterface> dataFactory)
    {
        super(dataFactory);
    }

    @Override
    public void storeVanillaModel(ModelBiped model)
    {
        // A fresh instance is used as the backup store, so demutating restores
        // a working vanilla-shaped model even if CNPC mutated it first.
        if (model instanceof ModelPlayer)
        {
            final ModelPlayer player = (ModelPlayer) model;
            this.vanillaModel = new ModelPlayer(0.0F, isSmallArms(player));

            this.vanillaBodywear = player.bipedBodyWear;
            this.vanillaLeftArmwear = player.bipedLeftArmwear;
            this.vanillaRightArmwear = player.bipedRightArmwear;
            this.vanillaLeftLegwear = player.bipedLeftLegwear;
            this.vanillaRightLegwear = player.bipedRightLegwear;
        }
        else
        {
            this.vanillaModel = new ModelBiped(0.0F);
        }

        super.storeVanillaModel(model);
    }

    @Override
    public void applyVanillaModel(ModelBiped model)
    {
        super.applyVanillaModel(model);

        if (model instanceof ModelPlayer && this.vanillaBodywear != null)
        {
            final ModelPlayer player = (ModelPlayer) model;
            player.bipedBodyWear = this.vanillaBodywear;
            player.bipedLeftArmwear = this.vanillaLeftArmwear;
            player.bipedRightArmwear = this.vanillaRightArmwear;
            player.bipedLeftLegwear = this.vanillaLeftLegwear;
            player.bipedRightLegwear = this.vanillaRightLegwear;

            setShown(player.bipedBodyWear, true);
            setShown(player.bipedLeftArmwear, true);
            setShown(player.bipedRightArmwear, true);
            setShown(player.bipedLeftLegwear, true);
            setShown(player.bipedRightLegwear, true);
        }
    }

    @Override
    public boolean createParts(ModelBiped original, float scaleFactor)
    {
        if (!super.createParts(original, scaleFactor))
        {
            return false;
        }

        if (original instanceof ModelPlayer)
        {
            final ModelPlayer player = (ModelPlayer) original;

            // Parent the second skin layer to the new bendable parts so nothing
            // renders detached, then hide it (see the class comment).
            reparent(player.bipedBodyWear, this.body);
            reparent(player.bipedLeftArmwear, this.leftArm);
            reparent(player.bipedRightArmwear, this.rightArm);
            reparent(player.bipedLeftLegwear, this.leftLeg);
            reparent(player.bipedRightLegwear, this.rightLeg);

            setShown(player.bipedBodyWear, false);
            setShown(player.bipedLeftArmwear, false);
            setShown(player.bipedRightArmwear, false);
            setShown(player.bipedLeftLegwear, false);
            setShown(player.bipedRightLegwear, false);
        }

        return true;
    }

    @Override
    public boolean isModelVanilla(ModelBiped model)
    {
        return !(model.bipedBody instanceof IModelPart);
    }

    @Override
    public boolean shouldModelBeSkipped(ModelBase model)
    {
        // Any biped-shaped NPC model works; non-biped NPCs (slime, crystal,
        // dragon, pony) have no matching Mo' Bends skeleton and are skipped.
        return !(model instanceof ModelBiped);
    }

    private static void reparent(ModelRenderer part, ModelRenderer newParent)
    {
        if (part == null || newParent == null)
        {
            return;
        }
        newParent.addChild(part);
    }

    private static void setShown(ModelRenderer part, boolean shown)
    {
        if (part == null)
        {
            return;
        }
        part.showModel = shown;
    }

    /**
     * {@code ModelPlayer} does not expose its small-arms flag, so it is inferred
     * from the arm box width (3px for Alex-style, 4px for Steve-style).
     */
    private static boolean isSmallArms(ModelPlayer model)
    {
        if (model.bipedLeftArm == null || model.bipedLeftArm.cubeList.isEmpty())
        {
            return false;
        }
        final net.minecraft.client.model.ModelBox box = model.bipedLeftArm.cubeList.get(0);
        return (box.posX2 - box.posX1) < 3.5F;
    }
}
