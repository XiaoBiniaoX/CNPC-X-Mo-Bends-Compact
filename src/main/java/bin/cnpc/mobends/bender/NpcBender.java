package bin.cnpc.mobends.bender;

import javax.annotation.Nullable;

import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.bender.IPreviewer;
import goblinbob.mobends.core.data.IEntityDataFactory;
import goblinbob.mobends.core.data.LivingEntityData;
import goblinbob.mobends.core.mutators.IMutatorFactory;

import noppes.npcs.entity.EntityNPCInterface;

import bin.cnpc.mobends.ModStatics;
import bin.cnpc.mobends.data.NpcData;
import bin.cnpc.mobends.mutator.NpcMutator;

/**
 * Registers every Custom NPCs NPC with Mo' Bends under a single entry.
 *
 * <p>{@code EntityNPCInterface} is the common supertype of all NPC entities, and
 * Mo' Bends' {@code EntityBenderRegistry} falls back to an {@code isInstance}
 * check, so one registration covers {@code EntityCustomNpc},
 * {@code EntityNpcAlex}, {@code EntityNpcClassicPlayer}, {@code EntityNPC64x32},
 * {@code EntityNPCGolem} and any future subclass.</p>
 *
 * <p>Non-biped NPC types (slime, crystal, dragon, pony) also match here, but
 * {@link NpcMutator#shouldModelBeSkipped} rejects them, so mutation fails
 * cleanly and they keep rendering vanilla-style.</p>
 *
 * <p>This subclasses {@code EntityBender} directly instead of using
 * {@code DefaultEntityBender} for two reasons: the entity class is abstract, so
 * Mo' Bends cannot derive a registry key or build a preview instance from it.</p>
 */
public class NpcBender extends EntityBender<EntityNPCInterface>
{
    public static final String KEY = "npc";

    private static final String[] ALTERABLE_PARTS = {
            "head", "body",
            "leftArm", "rightArm", "leftForeArm", "rightForeArm",
            "leftLeg", "rightLeg", "leftForeLeg", "rightForeLeg"
    };

    public NpcBender()
    {
        super(ModStatics.MOD_ID, KEY, "entity." + ModStatics.MOD_ID + ".npc.name",
                EntityNPCInterface.class, new NpcRenderer());
    }

    @Override
    public String[] getAlterableParts()
    {
        return ALTERABLE_PARTS;
    }

    @Override
    public IEntityDataFactory<EntityNPCInterface> getDataFactory()
    {
        return NpcData::new;
    }

    @Override
    public IMutatorFactory<EntityNPCInterface> getMutatorFactory()
    {
        return NpcMutator::new;
    }

    @Nullable
    @Override
    public IPreviewer<?> getPreviewer()
    {
        return null;
    }

    /**
     * No preview support: the entity class is abstract, so Mo' Bends cannot
     * instantiate a stand-in NPC for its animation editor.
     */
    @Nullable
    @Override
    public LivingEntityData<?> getDataForPreview()
    {
        return null;
    }
}
