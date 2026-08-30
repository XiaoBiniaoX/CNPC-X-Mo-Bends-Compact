package bin.cnpc.mobends;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

import goblinbob.mobends.core.data.IEntityDataFactory;
import goblinbob.mobends.standard.mutators.HumanoidMobMutator;

import noppes.npcs.client.renderer.RenderCustomNpc;

/**
 * Custom NPCs 专用的人形 mutator。
 *
 * <p>直接复用 Mo' Bends 的 {@link HumanoidMobMutator}（它已经实现了「模型换了就重建骨骼」
 * 和自适应几何提取），只额外收紧一件事：<b>拒绝 CNPC 的替身代理模型</b>。
 *
 * <p>为什么必须收紧：NPC 一旦配置了替身（僵尸 / 骷髅 / 铁傀儡 ...），
 * {@code RenderCustomNpc} 会把自己的 {@code model} 字段换成一个匿名内部类代理壳
 * （{@code RenderCustomNpc$2 extends HumanoidModel}），它的 {@code renderToBuffer} /
 * {@code setupAnim} 全部转发给替身实体的真实模型。这个壳本身的 ModelPart 是空的、
 * 尺寸也不对，如果让 Mo'Bends 拿它去 {@code createParts}，会得到一副错误的骨架，
 * 并且 {@code swapLayer} 会去改一个 CNPC 每帧都在重建的 layers 列表。
 *
 * <p>另外它 {@code instanceof HumanoidModel} 为真，所以 Mo'Bends 默认的单行判断
 * （{@code !(model instanceof HumanoidModel)}）拦不住它，必须在这里补一刀。
 */
public class NpcMutator<E extends LivingEntity> extends HumanoidMobMutator<E> {

    public NpcMutator(IEntityDataFactory<E> dataFactory) {
        super(dataFactory);
    }

    @Override
    public boolean shouldModelBeSkipped(EntityModel<?> model) {
        if (super.shouldModelBeSkipped(model)) {
            return true;
        }
        return isDisguiseProxyModel(model);
    }

    @Override
    public void updateModel(E entity, LivingEntityRenderer<E, HumanoidModel<E>> renderer, float partialTicks) {
        // 替身代理壳出现时直接不动。父类会尝试 restoreVanillaPivots + createParts，
        // 那会把代理壳当成一个真模型来处理。
        if (renderer != null && isDisguiseProxyModel(renderer.getModel())) {
            return;
        }
        super.updateModel(entity, renderer, partialTicks);
    }

    /**
     * 判断一个模型是否是 {@code RenderCustomNpc} 的替身代理壳。
     *
     * <p>用 {@code getEnclosingClass()} 判定：代理壳是 {@code RenderCustomNpc} 的匿名内部类，
     * 所以它的 enclosing class 就是 {@code RenderCustomNpc} 本身。这比按混淆后的
     * {@code RenderCustomNpc$2} 类名硬匹配稳得多（CNPC 改动内部类顺序也不会失效）。
     */
    public static boolean isDisguiseProxyModel(EntityModel<?> model) {
        if (model == null) {
            return false;
        }
        Class<?> enclosing = model.getClass().getEnclosingClass();
        return enclosing != null && RenderCustomNpc.class.isAssignableFrom(enclosing);
    }
}
