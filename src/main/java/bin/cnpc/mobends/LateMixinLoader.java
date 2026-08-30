package bin.cnpc.mobends;

import java.util.Collections;
import java.util.List;

import zone.rong.mixinbooter.ILateMixinLoader;
import zone.rong.mixinbooter.MixinLoader;

/**
 * Hands this mod's mixin config to MixinBooter.
 *
 * <p>Registering as a late loader (rather than shipping a Mixin tweaker in the
 * jar manifest) keeps this a plain Forge mod and lets MixinBooter own the Mixin
 * library version. Late is the correct phase here because the only mixin target
 * belongs to another mod, not to Minecraft itself.</p>
 */
@MixinLoader
public class LateMixinLoader implements ILateMixinLoader
{
    @Override
    public List<String> getMixinConfigs()
    {
        return Collections.singletonList("mixins." + ModStatics.MOD_ID + ".json");
    }

    @Override
    public boolean shouldMixinConfigQueue(String mixinConfig)
    {
        // The mixin targets Custom NPCs' renderer, so it is pointless (and a
        // guaranteed apply failure) without Custom NPCs present.
        return net.minecraftforge.fml.common.Loader.isModLoaded(ModStatics.CUSTOMNPCS_ID);
    }
}
