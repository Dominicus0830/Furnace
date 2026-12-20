package org.domi.furnace.compat.nms;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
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

    /** 이 스포너를 가진 쪽(수레·스포너 블록 엔티티)이 하는 일. */
    public interface Host {
        /** 서버 스포너가 아직 없어(월드 밖 수레) 이 보기가 칸 값을 들고 조작을 기록하는가. */
        boolean detached();

        /** 스포너 조작 하나(op 는 EntityEdit.OnSpawner). */
        Object edit(String what, OnSpawner op);
    }

    public static NmsLinkedSpawner of(java.util.function.BooleanSupplier detached, java.util.function.BiFunction<String, OnSpawner, Object> edit) {
        return new NmsLinkedSpawner(new Host() {
            @Override public boolean detached() { return detached.getAsBoolean(); }

            @Override public Object edit(String what, OnSpawner op) { return edit.apply(what, op); }
        });
    }

    /** 떨어진 스포너 블록 엔티티 저장 꼴의 정수 칸 기본값(저장 키 → Paper 초기값). */
    static int defaultOf(String storeKey) { return DEFAULTS.get(storeKey); }

    private final Host cart;
    private final ConcurrentHashMap<String, Integer> local = new ConcurrentHashMap<>();

    private NmsLinkedSpawner(Host cart) {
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
    public boolean furnaceBound() { return true; }

    @Override
    public Object furnaceBoundField(String key) {
        if (key.equals(KEY + "nextSpawnData")) return nextData();
        if (key.equals(KEY + "spawnPotentials")) return potentials();
        String k = storeKey(key);
        if (cart.detached()) return local.getOrDefault(k, DEFAULTS.get(k));
        return cart.edit(key, new OnSpawner("getInt", k, 0));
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
        if (cart.detached()) local.put(k, v);
        cart.edit(key, new OnSpawner("setInt", k, v));
    }

    private Object edit(String what, OnSpawner op) { return cart.edit(KEY + what, op); }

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
        var saved = (org.domi.furnace.api.nbt.NbtCompound) cart.edit(KEY + "save", new OnSpawner("save", null, 0));
        var from = CompoundTag.fromFurnace(saved);
        for (String k : from.getAllKeys()) tag.put(k, from.get(k));
        return tag;
    }

    @Override
    public void load(Level level, BlockPos pos, CompoundTag tag) {
        edit("load", new OnSpawner("load", null, 0, pos.getX(), pos.getY(), pos.getZ(), null, tag.furnace()));
    }

    // ------------------------------------------------------------------ 객체 칸 (nextSpawnData·spawnPotentials)
    // 바닐라는 스포너가 SpawnData 객체를 그대로 쥐고 있어 플러그인이 받은 entityToSpawn 태그를 고치면 스포너가 바뀐다.
    // 여기서는 받은 객체를 한 번 만들어 두고(서버 값이 그대로면 같은 객체) 그 태그를 쓰기 통과 태그(NmsWatchedTags)로 만들어,
    // 고칠 때마다 서버 스포너에 통째로 되쓴다. 객체가 더는 현재 값이 아니면(바꿔 끼워졌거나 서버가 새로 뽑았으면) 끊어진 사본이라 되쓰지 않는다.

    /** Paper {@code new SpawnData()} (빈 태그·규칙 없음·장비 없음). */
    private static net.minecraft.world.level.SpawnData emptyData() {
        return new net.minecraft.world.level.SpawnData(new CompoundTag(), java.util.Optional.empty(), java.util.Optional.empty());
    }

    private CompoundTag savedTag() {
        var saved = (org.domi.furnace.api.nbt.NbtCompound) edit("save", new OnSpawner("save", null, 0));
        return CompoundTag.fromFurnace(saved);
    }

    /** 현재 값으로 내준 스폰 데이터(월드 안이면 서버 값과 같은 동안, 월드 밖이면 칸 값) — 쓰기 통과 태그를 가진다. */
    private net.minecraft.world.level.SpawnData curNext;
    /** {@link #curNext} 를 만들 때(또는 마지막으로 되썼을 때) 서버 스포너가 가진 SpawnData 태그(없으면 null). */
    private net.minecraft.nbt.Tag curNextTag;
    private net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> curPotentials;
    private net.minecraft.nbt.Tag curPotentialsTag;

    private net.minecraft.nbt.Tag serverNextTag() {
        CompoundTag t = savedTag();
        return t.contains("SpawnData", 10) ? t.get("SpawnData") : null;
    }

    private net.minecraft.nbt.Tag serverPotentialsTag() { return savedTag().get("SpawnPotentials"); }

    /** 스폰 데이터의 태그를 쓰기 통과 태그로 바꾼 새 스폰 데이터(고치면 {@code onChange}). */
    private static net.minecraft.world.level.SpawnData watched(net.minecraft.world.level.SpawnData d, java.util.function.Consumer<net.minecraft.world.level.SpawnData> onChange) {
        var self = new net.minecraft.world.level.SpawnData[1];
        self[0] = new net.minecraft.world.level.SpawnData(NmsWatchedTags.watch(d.entityToSpawn(), () -> { if (self[0] != null) onChange.accept(self[0]); }), d.customSpawnRules(), d.equipment());
        return self[0];
    }

    private net.minecraft.world.level.SpawnData watchedNext(net.minecraft.world.level.SpawnData d) {
        return watched(d, self -> {
            synchronized (this) {
                if (curNext != self) return;
            }
            pushNext(self);
        });
    }

    /** 바닐라 {@code nextSpawnData}: 서버 스포너의 다음 스폰 데이터를 Paper 코덱으로 바꾼 값(없으면 빈 스폰 데이터 — Paper 의 처음 값). 서버 값이 그대로면 같은 객체. */
    public synchronized net.minecraft.world.level.SpawnData nextData() {
        if (cart.detached()) {
            if (curNext == null) curNext = watchedNext(emptyData());
            return curNext;
        }
        var cur = serverNextTag();
        if (curNext != null && java.util.Objects.equals(cur, curNextTag)) return curNext;
        var parsed = cur == null ? emptyData() : NmsSpawnCodecs.parseData(cur).orElseGet(NmsLinkedSpawner::emptyData);
        curNext = watchedNext(parsed);
        curNextTag = cur;
        return curNext;
    }

    /** 칸 쓰기({@code spawner.nextSpawnData = data}, {@code setNextSpawnData}): 코덱으로 태그로 바꿔 서버에 넣는다. */
    public void setNextData(net.minecraft.world.level.SpawnData data, BlockPos pos) {
        var tag = NmsSpawnCodecs.encodeData(data)
                .orElseThrow(() -> new IllegalArgumentException("spawn data cannot be encoded: " + data));
        var w = watchedNext(data);
        synchronized (this) { curNext = w; }
        cart.edit(KEY + "nextSpawnData", new OnSpawner("setNext", null, 0, pos.getX(), pos.getY(), pos.getZ(), null, ((CompoundTag) tag).furnace()));
        refreshNextTag();
    }

    /** 쓰기 통과 태그가 바뀌었을 때: 지금 모양을 서버에 되쓴다(월드 밖이면 기록 — 마지막 것이 이긴다). */
    private void pushNext(net.minecraft.world.level.SpawnData data) {
        var tag = NmsSpawnCodecs.encodeData(data).orElse(null);
        if (tag == null) return;
        cart.edit(KEY + "nextSpawnData", new OnSpawner("setNext", null, 0, 0, 0, 0, null, ((CompoundTag) tag).furnace()));
        refreshNextTag();
    }

    private void refreshNextTag() {
        if (cart.detached()) return;
        var cur = serverNextTag();
        synchronized (this) { curNextTag = cur; }
    }

    /** 바닐라 {@code spawnPotentials}: 서버 스포너의 후보 목록을 Paper 코덱으로 바꾼 값. 서버 값이 그대로면 같은 객체. */
    public synchronized net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> potentials() {
        if (cart.detached()) {
            if (curPotentials == null) curPotentials = net.minecraft.util.random.SimpleWeightedRandomList.empty();
            return curPotentials;
        }
        var cur = serverPotentialsTag();
        if (curPotentials != null && java.util.Objects.equals(cur, curPotentialsTag)) return curPotentials;
        var parsed = cur == null ? net.minecraft.util.random.SimpleWeightedRandomList.<net.minecraft.world.level.SpawnData>empty()
                : NmsSpawnCodecs.parseList(cur).orElseGet(net.minecraft.util.random.SimpleWeightedRandomList::empty);
        curPotentials = watchedList(parsed);
        curPotentialsTag = cur;
        return curPotentials;
    }

    /** 후보 목록의 각 스폰 데이터 태그를 쓰기 통과 태그로 바꾼 새 목록(어느 것을 고쳐도 목록 전체를 되쓴다). */
    @SuppressWarnings("unchecked")
    private net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> watchedList(
            net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> list) {
        var result = new net.minecraft.util.random.SimpleWeightedRandomList[1];
        var builder = net.minecraft.util.random.SimpleWeightedRandomList.<net.minecraft.world.level.SpawnData>builder();
        for (Object o : list.unwrap()) {
            var e = (net.minecraft.util.random.WeightedEntry.Wrapper<?>) o;
            var w = watched((net.minecraft.world.level.SpawnData) e.data(), d -> {
                synchronized (this) {
                    if (curPotentials != result[0]) return;
                }
                pushPotentials((net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData>) result[0]);
            });
            builder.add(w, e.getWeight().asInt());
        }
        result[0] = builder.build();
        return (net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData>) result[0];
    }

    public void setPotentials(net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> list) {
        var tag = NmsSpawnCodecs.encodeList(list)
                .orElseThrow(() -> new IllegalArgumentException("spawn potentials cannot be encoded"));
        var w = watchedList(list);
        synchronized (this) { curPotentials = w; }
        sendPotentials(tag);
        refreshPotentialsTag();
    }

    private void pushPotentials(net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> list) {
        var tag = NmsSpawnCodecs.encodeList(list).orElse(null);
        if (tag == null) return;
        sendPotentials(tag);
        refreshPotentialsTag();
    }

    private void sendPotentials(net.minecraft.nbt.Tag tag) {
        var holder = new CompoundTag();
        holder.put("SpawnPotentials", tag);
        cart.edit(KEY + "spawnPotentials", new OnSpawner("setPotentials", null, 0, 0, 0, 0, null, holder.furnace()));
    }

    private void refreshPotentialsTag() {
        if (cart.detached()) return;
        var cur = serverPotentialsTag();
        synchronized (this) { curPotentialsTag = cur; }
    }

    @Override
    public void setNextSpawnData(Level level, BlockPos pos, net.minecraft.world.level.SpawnData data) { setNextData(data, pos); }
}
