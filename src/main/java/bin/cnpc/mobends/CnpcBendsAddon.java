package bin.cnpc.mobends;

import goblinbob.mobends.core.addon.AddonAnimationRegistry;
import goblinbob.mobends.core.addon.AddonHelper;
import goblinbob.mobends.core.addon.IAddon;

import bin.cnpc.mobends.bender.NpcBender;

/**
 * Registers the NPC bender with Mo' Bends.
 *
 * <p>Registration is deferred by Mo' Bends until its client core is up, so this
 * is safe to hand over during pre-init.</p>
 */
public class CnpcBendsAddon implements IAddon
{
    static void register()
    {
        AddonHelper.registerAddon(ModStatics.MOD_ID, new CnpcBendsAddon());
    }

    @Override
    public void registerContent(AddonAnimationRegistry registry)
    {
        registry.registerEntity(new NpcBender());
    }

    @Override
    public String getDisplayName()
    {
        return ModStatics.MOD_NAME;
    }
}
