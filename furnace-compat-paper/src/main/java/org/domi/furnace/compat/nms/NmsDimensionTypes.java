package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.dimension.DimensionType;
import org.domi.furnace.api.Furnace;

/**
 * 차원 타입 레지스트리 shim(데이터 팩 레지스트리 {@code minecraft:dimension_type}). 번호 순서는 서버가 클라에 보내는 순서({@code entries}) —
 * 로그인·부활 패킷이 이 번호를 싣는다. 값은 그 타입을 쓰는 월드에서 읽는다({@link DimensionType}). 서버·항목 목록이 바뀌면 다시 만든다.
 */
public final class NmsDimensionTypes {

    private NmsDimensionTypes() {}

    private record Synced(Furnace server, List<String> ids, Registry<DimensionType> registry) {}

    private static volatile Synced cache;

    public static Registry<DimensionType> registry() {
        Furnace server = Furnace.server();
        var ids = server.gameRegistries().entries("minecraft:dimension_type");
        var c = cache;
        if (c != null && c.server() == server && c.ids().equals(ids)) return c.registry();
        synchronized (NmsDimensionTypes.class) {
            c = cache;
            if (c != null && c.server() == server && c.ids().equals(ids)) return c.registry();
            NmsMappedRegistry<DimensionType> r = new NmsMappedRegistry<>(Registries.DIMENSION_TYPE);
            for (String id : ids) r.add(ResourceLocation.parse(id), DimensionType.furnaceOf(id));
            cache = new Synced(server, ids, r);
            return r;
        }
    }

    /** 그 월드의 차원 타입 손잡이(바닐라처럼 레지스트리의 것). 레지스트리에 없는 타입이면 직접 손잡이. */
    public static net.minecraft.core.Holder<DimensionType> of(org.domi.furnace.api.world.World world) {
        var key = net.minecraft.resources.ResourceKey.create(Registries.DIMENSION_TYPE, ResourceLocation.parse(world.dimensionType()));
        var h = registry().getHolder(key);
        return h.isPresent() ? h.get() : net.minecraft.core.Holder.direct(new DimensionType(world));
    }
}
