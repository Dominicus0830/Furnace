package org.domi.furnace.compat.nms;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.MinecartSpawner;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnSpawner;

/**
 * 바닐라 {@code MinecartSpawner.getSpawner()}(2026-12-19, 설계 docs/compat/base-spawner-bridge-2026-12-19.md): 수레마다 같은 객체이고, 정수 일곱 칸
 * ({@code spawnDelay}·{@code minSpawnDelay}·…)과 공개 메서드는 서버 수레의 스포너({@code EntityEdit.OnSpawner} — 수레 주인 스레드에서 한 번에 하나)로 간다.
 * 칸은 명세 {@code => bound} 줄, 생성자는 껍데기의 Paper 몸통(여기서는 아직 묶이기 전이라 자기 칸에 쓴다).
 * 아직 월드에 없는 수레는 서버 스포너가 없어 이 보기가 칸 값을 들고(처음은 Paper 기본값) 쓴 값·메서드는 수레에 기록했다가 넣을 때 서버가 차례로 재생한다.
 * 서버가 틱마다 바꾸는 값을 사본으로 두지 않는다 — 월드에 들어간 뒤의 읽기는 늘 서버 값이다.
 */
public final class NmsLinkedSpawner extends BaseSpawner implements NmsBoundView {

    private static final String KEY = "BaseSpawner#";

    /** 바닐라 {@code BaseSpawner} 필드 초기값(Paper 1.21.1). */
    private static final java.util.Map<String, Integer> DEFAULTS = java.util.Map.of(
            "Delay", 20, "MinSpawnDelay", 200, "MaxSpawnDelay", 800, "SpawnCount", 4, "MaxNearbyEntities", 6, "RequiredPlayerRange", 16, "SpawnRange", 4);

    private final MinecartSpawner cart;
    private final ConcurrentHashMap<String, Integer> local = new ConcurrentHashMap<>();

    public NmsLinkedSpawner(MinecartSpawner cart) {
        super();
        this.cart = cart;
    }

    private static String storeKey(String key) {
        return switch (key.substring(KEY.length())) {
            case "spawnDelay" -> "Delay";
            case "minSpawnDelay" -> "MinSpawnDelay";
            case "maxSpawnDelay" -> "MaxSpawnDelay";
            case "spawnCount" -> "SpawnCount";
            case "maxNearbyEntities" -> "MaxNearbyEntities";
            case "requiredPlayerRange" -> "RequiredPlayerRange";
            case "spawnRange" -> "SpawnRange";
            default -> throw new UnsupportedNmsCall(key, "no such spawner field");
        };
    }

    @Override
    public boolean furnaceBound() { return cart != null; }

    @Override
    public Object furnaceBoundField(String key) {
        String k = storeKey(key);
        if (cart.furnaceSpawnerDetached()) return local.getOrDefault(k, DEFAULTS.get(k));
        return cart.furnaceSpawnerEdit(key, new OnSpawner("getInt", k, 0));
    }

    @Override
    public void furnaceSetBoundField(String key, Object value) {
        String k = storeKey(key);
        int v = (Integer) value;
        if (cart.furnaceSpawnerDetached()) local.put(k, v);
        cart.furnaceSpawnerEdit(key, new OnSpawner("setInt", k, v));
    }

    private Object edit(String what, OnSpawner op) { return cart.furnaceSpawnerEdit(KEY + what, op); }

    @Override
    public boolean isNearPlayer(Level level, BlockPos pos) {
        return (Boolean) edit("isNearPlayer", new OnSpawner("near", pos.getX(), pos.getY(), pos.getZ()));
    }

    /** 바닐라와 달리 난수는 수레 레벨의 것을 쓴다(후보 중 고를 때만 뽑는다 — 보통 인자도 같은 레벨 난수). */
    @Override
    public void setEntityId(EntityType<?> type, Level level, net.minecraft.util.RandomSource random, BlockPos pos) {
        edit("setEntityId", new OnSpawner("setEntityId", null, 0, pos.getX(), pos.getY(), pos.getZ(), EntityType.getKey(type).toString(), null));
    }

    @Override
    public void delay(Level level, BlockPos pos) { edit("delay", new OnSpawner("delay", pos.getX(), pos.getY(), pos.getZ())); }

    @Override
    public void serverTick(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        edit("serverTick", new OnSpawner("tick", pos.getX(), pos.getY(), pos.getZ()));
    }

    @Override
    public void broadcastEvent(Level level, BlockPos pos, int event) { edit("broadcastEvent", new OnSpawner("broadcast", null, event)); }

    @Override
    public CompoundTag save(CompoundTag tag) {
        var saved = (org.domi.furnace.api.nbt.NbtCompound) cart.furnaceSpawnerEdit(KEY + "save", new OnSpawner("save", null, 0));
        var from = CompoundTag.fromFurnace(saved);
        for (String k : from.getAllKeys()) tag.put(k, from.get(k));
        return tag;
    }

    @Override
    public void load(Level level, BlockPos pos, CompoundTag tag) {
        edit("load", new OnSpawner("load", null, 0, pos.getX(), pos.getY(), pos.getZ(), null, tag.furnace()));
    }
}
