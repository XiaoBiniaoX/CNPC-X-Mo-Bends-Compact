package bin.cnpc.mobends.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import noppes.npcs.client.renderer.RenderCustomNpc;

/**
 * 读取 {@code RenderCustomNpc} 的私有字段 {@code entity}
 * ——「上一帧渲染的替身实体」，无替身时为 null。
 *
 * <p>{@link RenderCustomNpcLayerFixMixin} 靠它判断替身是否刚刚被取消。
 * 用 {@code @Accessor} 而不是 {@code @Shadow}，因为目标字段是 private，
 * 且 CNPC 是发布态 jar（不参与我们的 reobf），必须 {@code remap = false}。
 */
@Mixin(value = RenderCustomNpc.class, remap = false)
public interface RenderCustomNpcAccessor {

    /** CNPC 上一帧使用的替身实体，无替身则为 null。 */
    @Accessor("entity")
    LivingEntity cnpcmobends$getDisguiseEntity();
}
