package org.domi.furnace.compat.nms;

import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatInternals;

/**
 * 손 EntityType 의 바닐라 생성자 고정 필드 리다이렉트(dimensions·spawnDimensionsScale·immuneTo·clientTrackingRange·updateInterval·requiredFeatures).
 * 값은 서버 종류 표(바닐라 jar 에서 뽑은 것). 종류마다 한 번 만들어 같은 객체를 돌려준다(바닐라 final 필드처럼).
 */
public final class NmsEntityTypeFields {
    private NmsEntityTypeFields() {}

    private record Values(Internals.EntityTypeProps props, EntityDimensions dimensions, ImmutableSet<Block> immuneTo, FeatureFlagSet features) {}

    private static final Map<ResourceLocation, Values> CACHE = new ConcurrentHashMap<>();

    private static Values values(EntityType<?> self) {
        return CACHE.computeIfAbsent(EntityType.getKey(self), NmsEntityTypeFields::build);
    }

    private static Values build(ResourceLocation key) {
        Internals.EntityTypeProps p = CompatInternals.get().entityTypeProps(key.toString());
        if (p == null) throw new IllegalStateException("no vanilla entity type values for " + key);
        // 바닐라 Builder.build: sized → (fixed) → eyeHeight → withAttachments. 붙는 점은 대체 점까지 표에 다 있어 build 가 채울 것이 없다.
        EntityDimensions d = p.fixed() ? EntityDimensions.fixed(p.width(), p.height()) : EntityDimensions.scalable(p.width(), p.height());
        EntityAttachments.Builder b = EntityAttachments.builder();
        for (EntityAttachment kind : EntityAttachment.values()) {
            List<double[]> pts = p.attachments().get(kind.name().toLowerCase(Locale.ROOT));
            if (pts == null) continue;
            for (double[] v : pts) b.attach(kind, new Vec3(v[0], v[1], v[2]));
        }
        d = d.withEyeHeight(p.eyeHeight()).withAttachments(b);
        ImmutableSet.Builder<Block> immune = ImmutableSet.builder();
        for (String name : p.immuneTo()) immune.add(BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse(name)));
        List<ResourceLocation> names = new ArrayList<>();
        for (String f : p.features()) names.add(ResourceLocation.parse(f));
        return new Values(p, d, immune.build(), FeatureFlags.REGISTRY.fromNames(names));
    }

    /** 바닐라 EntityType.dimensions. */
    public static EntityDimensions dimensions(EntityType<?> self) { return values(self).dimensions(); }

    /** 바닐라 EntityType.spawnDimensionsScale. */
    public static float spawnDimensionsScale(EntityType<?> self) { return values(self).props().spawnDimensionsScale(); }

    /** 바닐라 EntityType.immuneTo. */
    public static ImmutableSet<Block> immuneTo(EntityType<?> self) { return values(self).immuneTo(); }

    /** 바닐라 EntityType.clientTrackingRange(청크). */
    public static int clientTrackingRange(EntityType<?> self) { return values(self).props().clientTrackingRange(); }

    /** 바닐라 EntityType.updateInterval(틱). */
    public static int updateInterval(EntityType<?> self) { return values(self).props().updateInterval(); }

    /** 바닐라 EntityType.requiredFeatures. */
    public static FeatureFlagSet requiredFeatures(EntityType<?> self) { return values(self).features(); }
}
