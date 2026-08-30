package bin.cnpc.mobends.bender;

import goblinbob.mobends.core.client.MutatedRenderer;
import goblinbob.mobends.core.data.EntityData;

import net.minecraft.client.renderer.GlStateManager;

import noppes.npcs.entity.EntityNPCInterface;

/**
 * Applies the per-frame render transform for an animated NPC.
 *
 * <p>Mirrors Mo' Bends' {@code BipedRenderer}, minus the sword trail (a
 * supporter-content feature keyed on player identity).</p>
 */
public class NpcRenderer extends MutatedRenderer<EntityNPCInterface>
{
    @Override
    protected void transformLocally(EntityNPCInterface entity, EntityData<?> data, float partialTicks)
    {
        if (!entity.isSneaking())
        {
            return;
        }
        // Counteracts the sneak offset the vanilla renderer already applied, so
        // the Mo' Bends sneak pose lands at the right height.
        GlStateManager.translate(0.0F, 0.3125F, 0.0F);
    }
}
