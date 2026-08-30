package bin.cnpc.mobends;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import goblinbob.mobends.api.addon.AddonHelper;
import goblinbob.mobends.api.animation.MoBendsAnimationControl;

/**
 * CNPC Mo' Bends —— 把「更多弯曲」的动画应用到 Custom NPCs 的 NPC 身上。
 *
 * <p>纯客户端 mod。整体分三条路径：
 * <ol>
 *   <li><b>无替身的人形 NPC</b>：通过 Mo'Bends 官方 addon API 注册 bender，
 *       Mo'Bends 自己的渲染注入（{@code RenderLivingEvent} + {@code EntityModel#renderToBuffer} mixin）
 *       就会自动接管。见 {@link NpcBendsAddon}。</li>
 *   <li><b>替身 + simpleRender</b>：CNPC 直接调用替身实体自己的原版 renderer，
 *       Forge 事件照常派发，Mo'Bends 按替身自己的 bender 处理，无需干预。</li>
 *   <li><b>替身 + 代理渲染</b>：CNPC 把模型换成内部代理壳，替身的 renderer 从不被直接调用。
 *       这条路径由 {@link DisguiseBendsHandler} 手工驱动。</li>
 * </ol>
 */
@Mod(CnpcMoBends.MODID)
public final class CnpcMoBends {

    public static final String MODID = "cnpcmobends";
    public static final Logger LOGGER = LoggerFactory.getLogger("CnpcMoBends");

    /**
     * Forge 1.20.1（47.x）只会查找<b>无参</b>构造器。
     * 带 {@code IEventBus} 参数的形式是 1.21+ 才支持的，在这里会导致
     * {@code NoSuchMethodException: <init>()} 并让 mod 加载失败。
     *
     * <p>{@code FMLJavaModLoadingContext.get()} 虽然被标记为 deprecated for removal，
     * 但在 1.20.1 上就是正确且唯一的用法，这个警告应当忽略。
     */
    @SuppressWarnings("removal")
    public CnpcMoBends() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::clientSetup);
    }

    private void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(CnpcMoBends::setupClient);
    }

    private static void setupClient() {
        if (Minecraft.getInstance() == null) {
            return;
        }

        // 1) 把 NPC 本体注册进 Mo'Bends，让它按人形生物动画。
        AddonHelper.registerAddon(MODID, new NpcBendsAddon());

        // 2) 告诉 Mo'Bends 在特定场景下完全让行：
        //    - NPC 正在用替身的代理渲染（我们自己驱动替身的动画，见 DisguiseBendsHandler）
        //    - NPC 正在播放 CNPC 自己的动作（跳舞 / 鞠躬 / 爬行 / 木偶职业 ...）
        //    deferral 让 Mo'Bends 的 Pre 处理器提前 return，既不填渲染上下文也不动矩阵栈，
        //    是唯一能做到「干净退出」的公开开关。
        MoBendsAnimationControl.registerAnimationDeferral(MODID, NpcRules::shouldDeferToCnpc);

        // 3) 接管替身的代理渲染路径。
        MinecraftForge.EVENT_BUS.register(new DisguiseBendsHandler());

        LOGGER.info("CNPC Mo' Bends 已启用：NPC 与 NPC 替身模型将使用 Mo' Bends 动画。");
    }

    /** 仅在客户端可用，用于早期防御性检查。 */
    public static boolean isClient() {
        return net.minecraftforge.fml.loading.FMLEnvironment.dist == Dist.CLIENT;
    }
}
