package net.minecraft.world.entity.raid;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.paper.RaidRef;

/**
 * 레벨의 습격 목록 shim(Mojang 이름, 설계 docs/compat/level-shim-roots-design-2026-12-16.md 1.2). 두 가지다.
 * <ul>
 * <li>월드의 목록({@code ServerLevel.raids}, 레벨마다 하나): 서버 습격을 비추는 보기. 서버는 습격을 그 중심 칸을 가진 region 이 들므로 찾기는 칸이 있는 {@link #getNearbyRaid} 로
 * 한다(그 칸의 소유 스레드에서). 습격 시작·틱·저장은 서버의 같은 메서드로 보낸다. 같은 습격은 늘 같은 {@link Raid} 객체다.</li>
 * <li>플러그인이 Paper 생성자나 {@link #load} 로 만든 목록(12-23): 바닐라처럼 자기 표만 든다. 월드의 습격에는 아무 영향이 없다.</li>
 * </ul>
 */
class Raids {

    private final ServerLevel level;
    private final Map<Integer, Raid> furnaceViews = new java.util.concurrent.ConcurrentHashMap<>();
    /** 플러그인이 만든 목록의 표. 월드의 목록이면 null. */
    private final it.unimi.dsi.fastutil.ints.Int2ObjectMap<Raid> own;
    private int ownNextId = 1;
    private int ownTick;

    /** 호환 모듈 전용 — 그 레벨의 서버 습격 보기. Paper 생성자 Raids(ServerLevel)(빈 습격 목록)와 겹치지 않게 Furnace 형식 인자를 하나 더 받는다. */
    public Raids(ServerLevel level, org.domi.furnace.api.world.World world) {
        this.level = java.util.Objects.requireNonNull(level, "level");
        this.own = null;
    }

    /** 바닐라 생성자: 월드와 따로 노는 빈 목록. */
    public Raids(ServerLevel world) {
        this.level = world;
        this.own = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
        setDirty();
    }

    /** 바닐라 load: 저장된 목록을 따로 노는 목록으로. 습격마다 그 중심 칸의 소유 스레드여야 한다. */
    public static Raids load(ServerLevel world, net.minecraft.nbt.CompoundTag nbt) {
        Raids raids = new Raids(world);
        raids.ownNextId = nbt.getIntOr("NextAvailableID", 0);
        raids.ownTick = nbt.getIntOr("Tick", 0);
        var list = nbt.getListOrEmpty("Raids");
        for (int i = 0; i < list.size(); i++) {
            Raid raid = new Raid(world, list.getCompoundOrEmpty(i));
            raids.own.put(raid.getId(), raid);
        }
        return raids;
    }

    /** 호환 모듈 전용: 서버 습격 사본({@code Raider.raid} 가 건넨다)이 비추는 같은 습격 객체(없으면 만든다). */
    public Raid furnaceViewOf(org.domi.furnace.api.world.RaidInfo info) {
        return furnaceViews.computeIfAbsent(info.id(), id -> new Raid(new RaidRef(info), level));
    }

    /** 호환 모듈 전용(필드 {@code raidMap}): 따로 노는 목록이면 그 표 자체, 월드의 목록이면 지금 습격들의 바꿀 수 없는 사본(모든 region 에 물어 모은다). */
    public it.unimi.dsi.fastutil.ints.Int2ObjectMap<Raid> furnaceRaidMap() {
        if (own != null) return own;
        var out = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<Raid>();
        for (var r : level.getWorld().getRaids()) {
            var info = ((org.bukkit.craftbukkit.CraftRaid) r).furnaceSeen();
            out.put(info.id(), furnaceViewOf(info));
        }
        return it.unimi.dsi.fastutil.ints.Int2ObjectMaps.unmodifiable(out);
    }

    /** 바닐라: 번호의 습격(없으면 null). 월드의 목록에서 이미 비춘 것이 아니면 모든 region 에 물어 찾는다. */
    public Raid get(int id) {
        if (own != null) return own.get(id);
        Raid known = furnaceViews.get(id);
        return known != null ? known : furnaceRaidMap().get(id);
    }

    /** 바닐라 tick: 월드의 목록이면 서버 목록의 틱 한 번 더(이 스레드가 돌리는 region 의 습격만 — 다른 region 의 습격은 그 region 이 돌린다). */
    public void tick() {
        if (own == null) {
            org.domi.furnace.compat.nms.NmsChunks.bridge().raidsCallNow(level.getWorld().furnaceHandle(), "tick");
            return;
        }
        ownTick++;
        Iterator<Raid> it = own.values().iterator();
        while (it.hasNext()) {
            Raid raid = it.next();
            if (level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DISABLE_RAIDS)) raid.stop();
            if (raid.isStopped()) {
                it.remove();
                setDirty();
            } else {
                raid.tick();
            }
        }
        if (ownTick % 200 == 0) setDirty();
    }

    /** 바닐라 save. 월드의 목록이면 서버가 raids.dat 에 적는 것(다른 region 의 습격은 마지막으로 올린 모습). */
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag nbt, net.minecraft.core.HolderLookup.Provider registries) {
        if (own == null) {
            var t = net.minecraft.nbt.CompoundTag.fromFurnace((org.domi.furnace.api.nbt.NbtCompound)
                    org.domi.furnace.compat.nms.NmsChunks.bridge().raidsCallNow(level.getWorld().furnaceHandle(), "save"));
            for (String k : t.keySet()) nbt.put(k, t.get(k));
            return nbt;
        }
        nbt.putInt("NextAvailableID", ownNextId);
        nbt.putInt("Tick", ownTick);
        var list = new net.minecraft.nbt.ListTag();
        for (Raid raid : own.values()) list.add(raid.save(new net.minecraft.nbt.CompoundTag()));
        nbt.put("Raids", list);
        return nbt;
    }

    private int getUniqueId() {
        return own != null ? ++ownNextId : (Integer) org.domi.furnace.compat.nms.NmsChunks.bridge().raidsCallNow(level.getWorld().furnaceHandle(), "nextId");
    }

    /** 바닐라: 그 칸에서 거리 제곱 distSqr 안 활성 습격 중 중심이 가장 가까운 것(없으면 null). 그 칸의 소유 스레드에서. */
    public Raid getNearbyRaid(BlockPos pos, int distSqr) {
        if (own != null) {
            Raid best = null;
            double d = distSqr;
            for (Raid raid : own.values()) {
                double e = raid.getCenter().distSqr(pos);
                if (raid.isActive() && e < d) {
                    best = raid;
                    d = e;
                }
            }
            return best;
        }
        var info = org.domi.furnace.compat.nms.NmsChunks.bridge().raidNearNow(level.getWorld().furnaceHandle(), pos.getX(), pos.getY(), pos.getZ(), distSqr);
        return info == null ? null : furnaceViewOf(info);
    }

    /** 바닐라 createOrExtendRaid: 월드의 목록이면 서버의 같은 메서드(관전자·disableRaids·습격 없는 차원이면 null). 그 칸의 소유 스레드에서. */
    public Raid createOrExtendRaid(net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        java.util.Objects.requireNonNull(player, "player");
        if (own != null) return createOwn(player, pos);
        try {
            var info = org.domi.furnace.compat.nms.NmsChunks.bridge().raidStartNow(level.getWorld().furnaceHandle(), player.getUUID(),
                    new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ()));
            return info == null ? null : furnaceViewOf(info);
        } catch (IllegalStateException refused) {
            throw new UnsupportedNmsCall("Raids#createOrExtendRaid", refused.getMessage());
        }
    }

    /** 따로 노는 목록의 createOrExtendRaid(Paper 몸통과 같은 순서): 습격은 이 표에만 들어간다. */
    private Raid createOwn(net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        if (player.isSpectator() || level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DISABLE_RAIDS) || !player.level().dimensionType().hasRaids()) return null;
        int n = 0;
        double x = 0, y = 0, z = 0;
        var it = level.getPoiManager().getInRange(type -> type.is(net.minecraft.tags.PoiTypeTags.VILLAGE), pos, 64,
                net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.IS_OCCUPIED).iterator();
        while (it.hasNext()) {
            BlockPos p = it.next().getPos();
            x += p.getX();
            y += p.getY();
            z += p.getZ();
            n++;
        }
        double scale = 1.0 / n;
        Raid raid = getOrCreateRaid(player.serverLevel(), n > 0 ? BlockPos.containing(x * scale, y * scale, z * scale) : pos);
        if (!raid.isStarted() || raid.isInProgress() && raid.getRaidOmenLevel() < raid.getMaxRaidOmenLevel()) {
            if (!org.bukkit.craftbukkit.event.CraftEventFactory.callRaidTriggerEvent(raid, player)) {
                player.removeEffect(net.minecraft.world.effect.MobEffects.RAID_OMEN);
                return null;
            }
            if (!raid.isStarted()) own.putIfAbsent(raid.getId(), raid);
            raid.furnaceAbsorbOmen(player);
        }
        setDirty();
        return raid;
    }

    /** 바닐라 getOrCreateRaid(비공개): 월드의 그 칸 습격, 없으면 목록에 넣지 않은 새 습격. */
    private Raid getOrCreateRaid(ServerLevel world, BlockPos pos) {
        Raid raid = world.furnaceRaids().getNearbyRaid(pos, 9216);
        return raid != null ? raid : new Raid(getUniqueId(), world, pos);
    }
}
