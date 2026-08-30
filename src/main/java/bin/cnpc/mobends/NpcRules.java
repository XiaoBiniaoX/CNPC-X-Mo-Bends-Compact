package bin.cnpc.mobends;

import net.minecraft.world.entity.LivingEntity;

import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;

/**
 * 判断 NPC 的动画该由谁接管。
 *
 * <p><b>总原则：优先用 Mo' Bends 的动画；Mo' Bends 没有对应动画时，才让行给 Custom NPCs。</b>
 *
 * <p>CNPC 用一个整数 {@code currentAnimation} 表示当前动作，取值含义来自
 * {@code AnimationHandler} 的静态注册表（反编译源码第 120-136 行）。
 * 逐一对照 Mo' Bends 的 {@code standard/animation/bit/biped/} 之后，归属如下：
 *
 * <table border="1">
 *   <caption>动画归属</caption>
 *   <tr><th>ID</th><th>CNPC 动作</th><th>Mo' Bends 对应</th><th>归属</th></tr>
 *   <tr><td>0</td><td>无</td><td>Stand/Walk/Sprint/Jump/Fall</td><td>Mo' Bends</td></tr>
 *   <tr><td>1</td><td>坐下</td><td>SittingAnimationBit</td><td>Mo' Bends</td></tr>
 *   <tr><td>4</td><td>潜行</td><td>SneakAnimationBit</td><td>Mo' Bends</td></tr>
 *   <tr><td>6</td><td>瞄准（弓）</td><td>BipedActionController 的弓姿态</td><td>Mo' Bends</td></tr>
 *   <tr><td>7</td><td>爬行</td><td>CrawlingAnimationBit</td><td>Mo' Bends</td></tr>
 *   <tr><td>2</td><td>躺下 / 死亡</td><td>—</td><td>CNPC</td></tr>
 *   <tr><td>3</td><td>拥抱</td><td>—</td><td>CNPC</td></tr>
 *   <tr><td>5</td><td>跳舞</td><td>—</td><td>CNPC</td></tr>
 *   <tr><td>8</td><td>指向</td><td>—</td><td>CNPC</td></tr>
 *   <tr><td>9</td><td>木偶（JobPuppet）</td><td>—</td><td>CNPC</td></tr>
 *   <tr><td>10-13</td><td>招手 / 鞠躬 / 摇头 / 点头</td><td>—</td><td>CNPC</td></tr>
 *   <tr><td>14</td><td>空白</td><td>Stand 等</td><td>Mo' Bends</td></tr>
 * </table>
 *
 * <p>补一条重要事实：CNPC 的潜行（ID 4）在 {@code AnimationHandler$3} 里<b>只做一件事</b>
 * —— {@code model.crouching = true}，是纯粹的原版姿态标记，没有任何自定义骨骼写入。
 * 所以交给 Mo' Bends 完全没有冲突，反而能拿到真正的弯腰动画。
 * 同理 ID 6（{@code AniAim}）只设 {@code ArmPose.BOW_AND_ARROW}。
 */
public final class NpcRules {

    /** CNPC 的木偶职业（JobPuppet），会逐骨骼硬写旋转角。 */
    private static final int JOB_TYPE_PUPPET = 9;

    // ---- CNPC 动画 ID（来自 AnimationHandler 静态注册表）----
    /** 无特殊动作。 */
    public static final int ANIM_NONE = 0;
    /** 坐下。 */
    public static final int ANIM_SITTING = 1;
    /** 躺下 / 装死。 */
    public static final int ANIM_LYING = 2;
    /** 潜行。CNPC 的 {@code isShiftKeyDown()} 就是判断这个值。 */
    public static final int ANIM_SNEAKING = 4;
    /** 瞄准（拉弓）。 */
    public static final int ANIM_AIMING = 6;
    /** 爬行。 */
    public static final int ANIM_CRAWLING = 7;
    /** 空白占位，行为等同于无动作。 */
    public static final int ANIM_BLANK = 14;

    /**
     * Mo' Bends 有对应实现、应当由它接管的 CNPC 动画 ID。
     * 不在这张表里的 ID 一律让行给 CNPC。
     */
    private static final boolean[] HANDLED_BY_MOBENDS = new boolean[16];

    static {
        HANDLED_BY_MOBENDS[ANIM_NONE] = true;      // → Stand / Walk / Sprint / Jump / Fall
        HANDLED_BY_MOBENDS[ANIM_SITTING] = true;   // → SittingAnimationBit
        HANDLED_BY_MOBENDS[ANIM_SNEAKING] = true;  // → SneakAnimationBit
        HANDLED_BY_MOBENDS[ANIM_AIMING] = true;    // → BipedActionController 弓姿态
        HANDLED_BY_MOBENDS[ANIM_CRAWLING] = true;  // → CrawlingAnimationBit
        HANDLED_BY_MOBENDS[ANIM_BLANK] = true;     // → 同 ANIM_NONE
    }

    private NpcRules() {
    }

    /**
     * Mo' Bends 是否应该完全跳过这个实体。
     *
     * <p>返回 true 的两种情形：
     * <ol>
     *   <li>NPC 设了替身模型 —— 此时 NPC 本体的 {@code PlayerModel} 根本不会被绘制，
     *       让 Mo' Bends 按 Steve 几何去 mutate 只会污染 layers 列表。
     *       替身自己的动画由 {@link DisguiseBendsHandler} 单独驱动。</li>
     *   <li>NPC 正在播放一个 Mo' Bends 没有对应实现的 CNPC 动作
     *       （跳舞、鞠躬、招手、木偶 ...）。</li>
     * </ol>
     */
    public static boolean shouldDeferToCnpc(LivingEntity entity) {
        if (!(entity instanceof EntityNPCInterface npc)) {
            return false;
        }
        if (hasDisguise(npc)) {
            return true;
        }
        return isPosedByCnpc(npc);
    }

    /**
     * NPC 当前的动作是否只有 CNPC 能演（Mo' Bends 没有对应动画）。
     *
     * <p>木偶职业单独判断：它不体现在 {@code currentAnimation} 上，
     * 而是在 {@code BipedBodyMixin} 里逐骨骼硬写。
     */
    public static boolean isPosedByCnpc(EntityNPCInterface npc) {
        if (isPuppet(npc)) {
            return true;
        }
        return !isAnimationHandledByMoBends(npc.currentAnimation);
    }

    /** 某个 CNPC 动画 ID 是否有 Mo' Bends 的对应实现。 */
    public static boolean isAnimationHandledByMoBends(int animationId) {
        if (animationId < 0 || animationId >= HANDLED_BY_MOBENDS.length) {
            return false;
        }
        return HANDLED_BY_MOBENDS[animationId];
    }

    /** NPC 是否正在潜行。CNPC 用 {@code currentAnimation == 4} 表示潜行。 */
    public static boolean isSneaking(LivingEntity entity) {
        if (entity instanceof EntityNPCInterface npc) {
            return npc.currentAnimation == ANIM_SNEAKING;
        }
        // 替身实体或普通生物走原版判断。
        return entity != null && entity.isShiftKeyDown();
    }

    /** NPC 是否正在爬行。 */
    public static boolean isCrawling(LivingEntity entity) {
        return entity instanceof EntityNPCInterface npc && npc.currentAnimation == ANIM_CRAWLING;
    }

    /** NPC 是否正在坐着。 */
    public static boolean isSitting(LivingEntity entity) {
        return entity instanceof EntityNPCInterface npc && npc.currentAnimation == ANIM_SITTING;
    }

    /** NPC 是否是正在生效的木偶职业。 */
    public static boolean isPuppet(EntityNPCInterface npc) {
        try {
            if (npc.job == null || npc.job.getType() != JOB_TYPE_PUPPET) {
                return false;
            }
            // isActive() 只声明在 JobPuppet 上，不在 JobInterface / INPCJob 接口里。
            return !(npc.job instanceof noppes.npcs.roles.JobPuppet puppet) || puppet.isActive();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** NPC 是否配置了替身模型（僵尸 / 骷髅 / 铁傀儡 ...）。 */
    public static boolean hasDisguise(EntityNPCInterface npc) {
        if (!(npc instanceof EntityCustomNpc customNpc)) {
            return false;
        }
        return customNpc.modelData != null && customNpc.modelData.hasEntity();
    }

    /**
     * 取出 NPC 的替身实体，没有替身则返回 null。
     *
     * <p>注意这个实体是 {@code EntityType#create} 造出来的、<b>从不加入世界</b>的孤立实例，
     * 由 {@code EntityCustomNpc#tick} 每 tick 用 {@code EntityUtil.Copy} 同步动画输入量。
     */
    public static LivingEntity getDisguise(EntityNPCInterface npc) {
        if (!(npc instanceof EntityCustomNpc customNpc) || customNpc.modelData == null) {
            return null;
        }
        try {
            return customNpc.modelData.getEntity(npc);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
