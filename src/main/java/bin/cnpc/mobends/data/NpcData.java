package bin.cnpc.mobends.data;

import goblinbob.mobends.core.animation.controller.IAnimationController;
import goblinbob.mobends.standard.data.BipedEntityData;

import noppes.npcs.entity.EntityNPCInterface;

import bin.cnpc.mobends.anim.NpcController;

/**
 * Mo' Bends animation data for a Custom NPCs humanoid NPC.
 *
 * <p>The NPC's own biped model uses this. Disguised NPCs (a NPC wearing another
 * entity as its "model") get the data of that entity type instead, driven from
 * {@link bin.cnpc.mobends.bender.DisguiseAnimator}.</p>
 */
public class NpcData extends BipedEntityData<EntityNPCInterface>
{
    private final NpcController controller = new NpcController();

    public NpcData(EntityNPCInterface entity)
    {
        super(entity);
    }

    @Override
    public IAnimationController<NpcData> getController()
    {
        return this.controller;
    }

    @Override
    public void onTicksRestart()
    {
    }
}
