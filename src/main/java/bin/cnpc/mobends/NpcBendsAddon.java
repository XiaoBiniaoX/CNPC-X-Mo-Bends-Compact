package bin.cnpc.mobends;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.entity.LivingEntity;

import goblinbob.mobends.api.addon.AddonAnimationRegistry;
import goblinbob.mobends.api.addon.IAddon;
import goblinbob.mobends.core.bender.EntityBender;
import goblinbob.mobends.core.bender.EntityBenderRegistry;
import goblinbob.mobends.core.client.MutatedRenderer;
import goblinbob.mobends.core.configuration.CoreClientConfig;
import goblinbob.mobends.standard.client.renderer.entity.mutated.BipedRenderer;
import goblinbob.mobends.standard.previewer.BipedPreviewer;

import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPC64x32;
import noppes.npcs.entity.EntityNpcAlex;
import noppes.npcs.entity.EntityNpcClassicPlayer;

/**
 * 把 Custom NPCs 的人形 NPC 注册进 Mo' Bends。
 *
 * <p>注册后 Mo'Bends 自身的渲染流程（{@code RenderLivingEvent.Pre/Post} +
 * {@code AgeableListModel#renderToBuffer} 的 mixin）就会自动接管这些实体，
 * 我们不需要替换任何 renderer。这能成立是因为 CNPC 的人形 NPC 用的正是原版
 * {@code PlayerModel}，而 Mo'Bends 的模型拦截 mixin 打在 {@code AgeableListModel} 上。
 *
 * <p>四个类都要单独注册：{@code EntityBenderRegistry.resolveBenderFor} 优先做精确
 * class 匹配，虽然找不到精确匹配时会退化成 {@code isInstance} 继承匹配，
 * 但显式注册能避免依赖那个 fallback，也让 Mo'Bends 的配置界面里每种 NPC 都能单独开关。
 */
public class NpcBendsAddon implements IAddon {

    /**
     * 支持的动画集，决定 Mo' Bends 配置界面里能预览哪些动作。
     *
     * <p>比 Mo' Bends 自带的人形生物多了 {@code sneak} / {@code climb} / {@code swim}
     * —— CNPC 的 NPC 在「移动设置」里可以被配置成潜行，也会爬梯子和游泳。
     * 对应的动画实现见 {@link NpcAnimationController}。
     */
    private static final String[] ANIMATIONS = {
            "walk", "sprint", "sneak", "jump", "fall", "climb", "swim", "attack", "ride"
    };

    /** Mo'Bends GUI 里可调的骨骼名。和 Mo'Bends 自己的人形生物保持一致。 */
    private static final String[] PARTS = {
            "head", "body",
            "leftArm", "rightArm", "leftForeArm", "rightForeArm",
            "leftLeg", "rightLeg", "leftForeLeg", "rightForeLeg"
    };

    /** 需要注册的 NPC 类 → (bender key, 显示名 key)。 */
    private static final Object[][] NPC_TYPES = {
            {EntityCustomNpc.class, "customnpcs:customnpc", "entity.customnpcs.customnpc"},
            {EntityNpcAlex.class, "customnpcs:customnpcalex", "entity.customnpcs.customnpcalex"},
            {EntityNPC64x32.class, "customnpcs:customnpc64x32", "entity.customnpcs.customnpc64x32"},
            {EntityNpcClassicPlayer.class, "customnpcs:customnpcclassic", "entity.customnpcs.customnpcclassic"},
    };

    @Override
    public String getDisplayName() {
        return "CNPC Mo' Bends";
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerContent(AddonAnimationRegistry registry) {
        List<String> keys = new ArrayList<>();

        for (Object[] entry : NPC_TYPES) {
            Class<? extends LivingEntity> entityClass = (Class<? extends LivingEntity>) entry[0];
            String key = (String) entry[1];
            String unlocalizedName = (String) entry[2];

            try {
                // 必须显式传 key：不传 key 时 Mo'Bends 会用 entityClass.getSimpleName()
                // 去反查 EntityType，而 EntityCustomNpc 的注册名是 "customnpc"，匹配不上，
                // 构造器会直接抛 RuntimeException。
                MutatedRenderer<LivingEntity> renderer = new BipedRenderer<>();
                String registered = registry.registerNewEntity(
                        key,
                        unlocalizedName,
                        (Class) entityClass,
                        // 用自己的 Data 而不是 Mo' Bends 的 HumanoidMobData：
                        // 后者的 controller 没有潜行 / 爬行 / 爬梯 / 游泳分支。
                        NpcBendsData::new,
                        NpcMutator::new,
                        renderer,
                        new BipedPreviewer<>(),
                        ANIMATIONS,
                        PARTS
                );
                keys.add(registered);
            } catch (Throwable t) {
                CnpcMoBends.LOGGER.warn("无法为 {} 注册 Mo' Bends 动画", entityClass.getName(), t);
            }
        }

        // EntityBender.animate 默认是 false，而点亮它的 applyConfigurationToEntityBenders()
        // 在 Mo'Bends 自己的 clientSetup 里只跑一次。我们的注册可能在那之后落地
        // （Forge 不保证 mod 间的 setup 顺序），所以照 Mo'Bends 内部 BenderDiscovery 的做法
        // 自己补一次读配置 + setAnimate。缺少配置项时 isEntityAnimated 返回 true（默认启用）。
        CoreClientConfig config = CoreClientConfig.getInstance();
        for (String key : keys) {
            boolean animate = config == null || config.isEntityAnimated(key);
            EntityBenderRegistry.instance.setAnimateForKey(key, animate);
        }
        EntityBenderRegistry.instance.clearCache();

        CnpcMoBends.LOGGER.info("已为 {} 个 Custom NPCs 实体类型注册 Mo' Bends 动画。", keys.size());
    }

    /**
     * 找出某个实体对应的、已启用的 bender。
     *
     * <p>供 {@link DisguiseBendsHandler} 用来查替身实体的 bender。
     */
    public static EntityBender<LivingEntity> findEnabledBender(LivingEntity entity) {
        if (entity == null) {
            return null;
        }
        EntityBender<LivingEntity> bender = EntityBenderRegistry.instance.getForEntity(entity);
        if (bender == null || !bender.isAnimated()) {
            return null;
        }
        return bender;
    }
}
