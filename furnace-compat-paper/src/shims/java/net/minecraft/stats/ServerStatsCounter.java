package net.minecraft.stats;

import java.util.UUID;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;

/**
 * 플레이어 통계 보기(Mojang 이름 shim, 12-17): 값은 서버 통계(world/stats/&lt;uuid&gt;.json 의 {@code PlayerStats})가 가진다 — 읽기·쓰기를 그 길로 보낸다.
 * 서버가 값을 저장하므로 {@code save()} 는 할 일이 없고, 바닐라의 {@code stats} 맵은 쓰지 않는다. 통계 이름은 서버 이름 그대로다:
 * 사용자 통계(custom)는 {@code minecraft:<이름>}, 나머지는 {@code minecraft:<종류>:<값 키>}.
 * <p>Paper 와 다른 점: 파일 읽기({@code parseLocal})·클라이언트로 보내기({@code sendStats})·변경 표시({@code markAllDirty})는 아직 없다(던진다).
 */
class ServerStatsCounter {

    private final UUID owner;
    private final org.domi.furnace.compat.nms.NmsStatsMap view;
    private final org.domi.furnace.compat.nms.NmsStatsDirtySet dirtyView;

    /** 바닐라 생성자: 파일 이름이 {@code <uuid>.json} 이다(Paper 가 만드는 이름). */
    public ServerStatsCounter(net.minecraft.server.MinecraftServer server, java.io.File file) {
        super(org.domi.furnace.compat.nms.ShimCtor.TAG);
        String name = file.getName();
        this.owner = UUID.fromString(name.endsWith(".json") ? name.substring(0, name.length() - 5) : name);
        this.view = new org.domi.furnace.compat.nms.NmsStatsMap(this.owner);
        this.dirtyView = new org.domi.furnace.compat.nms.NmsStatsDirtySet(this.owner);
    }

    /** 호환 모듈 전용. */
    public ServerStatsCounter(UUID owner) { super(org.domi.furnace.compat.nms.ShimCtor.TAG); this.owner = java.util.Objects.requireNonNull(owner, "owner"); this.view = new org.domi.furnace.compat.nms.NmsStatsMap(owner); this.dirtyView = new org.domi.furnace.compat.nms.NmsStatsDirtySet(owner); }

    /** 호환 모듈 전용: 이 통계 보기의 주인. */
    public UUID furnaceOwner() { return owner; }

    /** 호환 모듈 전용: {@code dirty} 리다이렉트가 돌려주는 서버 바뀐 표시 보기. */
    public java.util.Set<Stat<?>> furnaceDirtyView() { return dirtyView; }

    /** 호환 모듈 전용: {@code StatsCounter.stats} 리다이렉트가 돌려주는 서버 통계 보기. */
    public it.unimi.dsi.fastutil.objects.Object2IntMap<Stat<?>> furnaceStatsView() { return view; }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ResourceLocation statValueKey(Stat<?> stat) { return (ResourceLocation) ((net.minecraft.core.Registry) stat.getType().getRegistry()).getKey(stat.getValue()); }

    private static boolean isCustom(Stat<?> stat) {
        net.minecraft.core.Registry statTypes = RegistryAccess.SERVER.registryOrThrow(Registries.STAT_TYPE);
        return "minecraft:custom".equals(String.valueOf(statTypes.getKey(stat.getType())));
    }

    /** 호환 모듈 전용: 서버가 쓰는 통계 이름. */
    public static String furnaceName(Stat<?> stat) { return serverName(stat); }

    private static String serverName(Stat<?> stat) {
        net.minecraft.core.Registry statTypes = RegistryAccess.SERVER.registryOrThrow(Registries.STAT_TYPE);
        ResourceLocation typeKey = statTypes.getKey(stat.getType());
        ResourceLocation valueKey = (ResourceLocation) statValueKey(stat);
        return "minecraft:custom".equals(typeKey.toString()) ? valueKey.toString() : typeKey + ":" + valueKey;
    }

    public int getValue(Stat<?> stat) { return org.domi.furnace.compat.CompatInternals.get().stats().get(owner, serverName(stat)); }

    public void setValue(net.minecraft.world.entity.player.Player player, Stat<?> stat, int value) {
        if (org.spigotmc.SpigotConfig.disableStatSaving) return;
        if (isCustom(stat) && stat.getValue() instanceof ResourceLocation id && org.spigotmc.SpigotConfig.forcedStats.get(id) != null) return;
        org.domi.furnace.compat.CompatInternals.get().stats().setValue(owner, serverName(stat), value);
    }

    /** 서버가 통계를 스스로 저장한다. */
    public void save() { }
}
