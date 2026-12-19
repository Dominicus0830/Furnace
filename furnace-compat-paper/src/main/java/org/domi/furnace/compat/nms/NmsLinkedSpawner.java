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
    /** 월드 밖 수레의 객체 칸(처음은 Paper 기본값: 빈 스폰 데이터·빈 후보 목록). */
    private volatile net.minecraft.world.level.SpawnData localNext = emptyData();
    private volatile net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> localPotentials = net.minecraft.util.random.SimpleWeightedRandomList.empty();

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
        if (key.equals(KEY + "nextSpawnData")) return nextData();
        if (key.equals(KEY + "spawnPotentials")) return potentials();
        String k = storeKey(key);
        if (cart.furnaceSpawnerDetached()) return local.getOrDefault(k, DEFAULTS.get(k));
        return cart.furnaceSpawnerEdit(key, new OnSpawner("getInt", k, 0));
    }

    @Override
    @SuppressWarnings("unchecked")
    public void furnaceSetBoundField(String key, Object value) {
        if (key.equals(KEY + "nextSpawnData")) {
            setNextData((net.minecraft.world.level.SpawnData) value, BlockPos.ZERO);
            return;
        }
        if (key.equals(KEY + "spawnPotentials")) {
            setPotentials((net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData>) value);
            return;
        }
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

    // ------------------------------------------------------------------ 객체 칸 (nextSpawnData·spawnPotentials)

    /** Paper {@code new SpawnData()} (빈 태그·규칙 없음·장비 없음). */
    private static net.minecraft.world.level.SpawnData emptyData() {
        return new net.minecraft.world.level.SpawnData(new CompoundTag(), java.util.Optional.empty(), java.util.Optional.empty());
    }

    private CompoundTag savedTag() {
        var saved = (org.domi.furnace.api.nbt.NbtCompound) edit("save", new OnSpawner("save", null, 0));
        return CompoundTag.fromFurnace(saved);
    }

    /** 바닐라 {@code nextSpawnData}: 서버 스포너의 다음 스폰 데이터를 Paper 코덱으로 바꾼 값(없으면 빈 스폰 데이터 — Paper 의 처음 값). */
    public net.minecraft.world.level.SpawnData nextData() {
        if (cart.furnaceSpawnerDetached()) return localNext;
        CompoundTag t = savedTag();
        if (!t.contains("SpawnData", 10)) return emptyData();
        return net.minecraft.world.level.SpawnData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, t.getCompound("SpawnData")).result()
                .orElseGet(NmsLinkedSpawner::emptyData);
    }

    /** 칸 쓰기({@code spawner.nextSpawnData = data}, {@code setNextSpawnData}): 코덱으로 태그로 바꿔 서버에 넣는다. */
    public void setNextData(net.minecraft.world.level.SpawnData data, BlockPos pos) {
        var tag = net.minecraft.world.level.SpawnData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).result()
                .orElseThrow(() -> new IllegalArgumentException("spawn data cannot be encoded: " + data));
        if (cart.furnaceSpawnerDetached()) localNext = data;
        cart.furnaceSpawnerEdit(KEY + "nextSpawnData", new OnSpawner("setNext", null, 0, pos.getX(), pos.getY(), pos.getZ(), null, ((CompoundTag) tag).furnace()));
    }

    /** 바닐라 {@code spawnPotentials}: 서버 스포너의 후보 목록을 Paper 코덱으로 바꾼 값. */
    public net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> potentials() {
        if (cart.furnaceSpawnerDetached()) return localPotentials;
        CompoundTag t = savedTag();
        net.minecraft.nbt.Tag list = t.get("SpawnPotentials");
        if (list == null) return net.minecraft.util.random.SimpleWeightedRandomList.empty();
        return net.minecraft.world.level.SpawnData.LIST_CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, list).result()
                .orElseGet(net.minecraft.util.random.SimpleWeightedRandomList::empty);
    }

    public void setPotentials(net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> list) {
        var tag = net.minecraft.world.level.SpawnData.LIST_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, list).result()
                .orElseThrow(() -> new IllegalArgumentException("spawn potentials cannot be encoded"));
        if (cart.furnaceSpawnerDetached()) localPotentials = list;
        var holder = new CompoundTag();
        holder.put("SpawnPotentials", tag);
        cart.furnaceSpawnerEdit(KEY + "spawnPotentials", new OnSpawner("setPotentials", null, 0, 0, 0, 0, null, holder.furnace()));
    }

    @Override
    public void setNextSpawnData(Level level, BlockPos pos, net.minecraft.world.level.SpawnData data) { setNextData(data, pos); }
}
