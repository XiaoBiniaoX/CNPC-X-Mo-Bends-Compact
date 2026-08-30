package bin.cnpc.mobends;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.apache.logging.log4j.Logger;

/**
 * Client-side bridge that applies Mo' Bends animations to Custom NPCs.
 *
 * <p>Purely visual, so it is registered as a client-only mod. Both Mo' Bends and
 * Custom NPCs are hard dependencies, declared in {@code dependencies} below.</p>
 */
@Mod(modid = ModStatics.MOD_ID,
     name = ModStatics.MOD_NAME,
     version = ModStatics.VERSION,
     clientSideOnly = true,
     dependencies = "required-after:" + ModStatics.MOBENDS_ID
                  + ";required-after:" + ModStatics.CUSTOMNPCS_ID,
     acceptableRemoteVersions = "*")
public class CnpcMoBends
{
    public static Logger LOG;

    @Mod.EventHandler
    @SideOnly(Side.CLIENT)
    public void preInit(FMLPreInitializationEvent event)
    {
        LOG = event.getModLog();
        CnpcBendsAddon.register();
        LOG.info("Registered the Custom NPCs entity bender with Mo' Bends.");
    }
}
