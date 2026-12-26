// 바닐라 BlockEntity: 칸 하나에 붙는 상태(종류·위치·블록 상태) + NBT 저장/로드 + 틱(BlockEntityTicker 자리).
// 종류 id 는 block_entity_type 레지스트리 순서(1.21.1)와 같다 — 청크 패킷·block_entity_data 패킷에 그 번호가 실린다.
package org.domi.furnace.server.block.entity;

import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.level.block.entity.BlockEntity")
public abstract class BlockEntity {

    /** block_entity_type 프로토콜 순서(1.21.1 registries.json). */
    public static final String[] TYPES = {
            "minecraft:furnace", "minecraft:chest", "minecraft:trapped_chest", "minecraft:ender_chest", "minecraft:jukebox",
            "minecraft:dispenser", "minecraft:dropper", "minecraft:sign", "minecraft:hanging_sign", "minecraft:mob_spawner",
            "minecraft:piston", "minecraft:brewing_stand", "minecraft:enchanting_table", "minecraft:end_portal", "minecraft:beacon",
            "minecraft:skull", "minecraft:daylight_detector", "minecraft:hopper", "minecraft:comparator", "minecraft:banner",
            "minecraft:structure_block", "minecraft:end_gateway", "minecraft:command_block", "minecraft:shulker_box", "minecraft:bed",
            "minecraft:conduit", "minecraft:barrel", "minecraft:smoker", "minecraft:blast_furnace", "minecraft:lectern",
            "minecraft:bell", "minecraft:jigsaw", "minecraft:campfire", "minecraft:beehive", "minecraft:sculk_sensor",
            "minecraft:calibrated_sculk_sensor", "minecraft:sculk_catalyst", "minecraft:sculk_shrieker", "minecraft:chiseled_bookshelf",
            "minecraft:brushable_block", "minecraft:decorated_pot", "minecraft:crafter", "minecraft:trial_spawner", "minecraft:vault"};
    private static final Map<String, Integer> TYPE_IDS = new HashMap<>();

    static {
        for (int i = 0; i < TYPES.length; i++) TYPE_IDS.put(TYPES[i], i);
    }

    /** 종류 이름 → 프로토콜 id(모르면 -1). */
    public static int typeId(String type) { return TYPE_IDS.getOrDefault(type, -1); }

    protected final String type;
    protected final Pos pos;
    protected int blockState;
    private volatile boolean removed;

    protected BlockEntity(String type, Pos pos, int blockState) {
        this.type = type;
        this.pos = pos;
        this.blockState = blockState;
    }

    public String type() { return type; }

    public int typeId() { return typeId(type); }

    public Pos pos() { return pos; }

    public int blockState() { return blockState; }

    /** setBlockState — 같은 블록의 다른 상태로 바뀌면 블록 엔티티는 그대로 두고 상태만 바꾼다. */
    public void setBlockState(int state) { this.blockState = state; }

    /** 레벨에 올라갈 때 불린다(제거 때 레벨이 필요한 종류만 받아 둔다 — 비콘의 BeaconDeactivatedEvent·소리). */
    public void attachLevel(BlockLevel level) {}

    public boolean isRemoved() { return removed; }

    public void setRemoved() { removed = true; }

    public void clearRemoved() { removed = false; }

    /** loadAdditional: 종류별 필드 읽기. */
    public void load(NbtCompound tag) {}

    /** CraftBukkit 블록 엔티티 영속 데이터(Bukkit TileState#getPersistentDataContainer)의 NBT 키. */
    public static final String BUKKIT_VALUES = "PublicBukkitValues";

    /** 플러그인 영속 데이터(비었으면 null). 저장·/data 에는 실리고 클라이언트에는 보내지 않는다(Paper Sanitize-sent-BlockEntity-NBT). */
    private NbtCompound bukkitValues;

    /** CraftBukkit loadAdditional 의 영속 데이터 부분: 비우고 PublicBukkitValues 를 읽는다. */
    public final void readBukkitValues(NbtCompound tag) {
        bukkitValues = tag.tags().get(BUKKIT_VALUES) instanceof NbtCompound c && !c.tags().isEmpty() ? c.copy() : null;
    }

    /** {@link #load} + 영속 데이터(CraftBukkit 은 기본 loadAdditional 에서 읽는다 — 종류별 load 가 super 를 부르지 않아도 되게 여기서). */
    public final void loadWithBukkitValues(NbtCompound tag) {
        load(tag);
        readBukkitValues(tag);
    }

    /**
     * 살아 있는 영속 데이터 compound(Paper: 블록 엔티티의 persistentDataContainer). create 면 없을 때 빈 것을 만든다.
     * 소유 region 스레드에서만. 고친 뒤 {@link #settleBukkitValues} 를 부른다.
     */
    public final NbtCompound bukkitValues(boolean create) {
        if (bukkitValues == null && create) bukkitValues = new NbtCompound();
        return bukkitValues;
    }

    /**
     * 영속 데이터를 고친 뒤: 비었으면 떼고(저장 꼴에 빈 키를 쓰지 않게) changed 면 청크를 저장 대상으로 표시한다. 비교기 갱신·클라이언트 전송은
     * 하지 않는다(영속 데이터는 둘 다에 안 보인다).
     */
    public final void settleBukkitValues(org.domi.furnace.server.block.BlockLevel level, boolean changed) {
        if (bukkitValues != null && bukkitValues.tags().isEmpty()) bukkitValues = null;
        if (changed) level.blockEntityChanged(pos);
    }

    /** 저장 꼴에 영속 데이터를 붙인다(있을 때만). */
    public final void writeBukkitValues(NbtCompound tag) {
        NbtCompound v = bukkitValues;
        if (v != null) tag.putCompound(BUKKIT_VALUES, v.copy());
    }

    /** 클라이언트로 보내는 갱신 태그(청크 패킷·block_entity_data): {@link #updateTag} 에서 영속 데이터를 뺀다. */
    public final NbtCompound sentUpdateTag() {
        return sanitizeSentNbt(updateTag());
    }

    /**
     * Paper sanitizeSentNbt: 클라이언트로 나가는 블록 엔티티 태그에서 영속 데이터를 뺀다. 블록 엔티티 태그를 보내는 곳(청크 패킷·
     * block_entity_data·명령 블록 화면)은 모두 이것을 거친다. 넘긴 태그를 바꾸지 않고, 뺄 것이 있으면 사본을 돌려준다.
     */
    public static NbtCompound sanitizeSentNbt(NbtCompound t) {
        if (t != null && t.contains(BUKKIT_VALUES)) {
            t = t.copy();
            t.tags().remove(BUKKIT_VALUES);
        }
        return t;
    }

    /** saveAdditional: 종류별 필드 쓰기. */
    protected void saveAdditional(NbtCompound tag) {}

    /** saveWithFullMetadata: id·x·y·z + 종류별 필드(청크 저장 꼴). */
    public NbtCompound saveWithFullMetadata() {
        NbtCompound tag = saveWithoutMetadata();
        tag.putString("id", type);
        tag.putInt("x", pos.x());
        tag.putInt("y", pos.y());
        tag.putInt("z", pos.z());
        return tag;
    }

    /** saveWithoutMetadata: 종류별 필드. */
    public NbtCompound saveWithoutMetadata() { return saveCustomOnly(); }

    /** 종류별 필드와 영속 데이터. */
    public NbtCompound saveCustomOnly() {
        NbtCompound tag = new NbtCompound();
        saveAdditional(tag);
        writeBukkitValues(tag);   // CraftBukkit saveWithoutMetadata 가 싣는다
        return tag;
    }

    /** saveToItem: 저장 꼴을 아이템의 BlockEntityTag 로 싣는다. */
    public org.domi.furnace.server.entity.ItemStack saveToItem(org.domi.furnace.server.entity.ItemStack stack) {
        return org.domi.furnace.server.item.ItemTools.withBlockEntityTag(stack, type, saveWithoutMetadata());
    }

    /** 블록 setPlacedBy 의 블록 엔티티 몫: 놓은 아이템의 이름(머리는 소유자)을 받는다. */
    public void placedFrom(org.domi.furnace.server.entity.ItemStack stack) {
        String name = org.domi.furnace.server.item.ItemTools.customName(stack);
        if (name != null) setPlacedName(name);
    }

    /** 이름 붙은 아이템으로 놓았을 때 그 이름(JSON)을 받는다. 바닐라 1.20.1 에서 블록의 setPlacedBy 가 setCustomName 을 부르는 종류만 재정의한다. */
    public void setPlacedName(String json) { }

    /** getUpdateTag — 청크 패킷에 싣는 내용(바닐라 기본은 빈 태그 → 패킷에는 null). */
    public NbtCompound updateTag() { return new NbtCompound(); }

    /** getUpdatePacket 이 null 이 아닌가(블록 갱신 방송 때 block_entity_data 를 함께 보낸다). 이식한 종류만 켠다. */
    public boolean hasUpdatePacket() { return false; }

    /** setChanged(level, pos, state): 청크를 저장 대상으로, 블록이 공기가 아니면 비교기 쪽에 알린다. */
    public void setChanged(BlockLevel level) {
        level.blockEntityChanged(pos);
        int state = level.getBlockState(pos);
        if (!B.isAir(state)) level.updateNeighbourForOutputSignal(pos, B.block(state));
    }

    /** 이 종류가 틱을 받는가(블록의 getTicker 가 null 이 아님). */
    public boolean ticking() { return false; }

    /** BlockEntityTicker.tick(level, pos, state, this) — 칸의 상태가 이 종류에 맞을 때만 불린다. */
    public void tick(BlockLevel level) {}

    /** triggerEvent(type, data) — 블록 이벤트를 블록 엔티티가 받는다(기본 false). */
    public boolean triggerEvent(int type, int data) { return false; }

    /** 레벨이 필요한 블록 엔티티(장식 단지의 흔든 시각)가 덮어쓴다. */
    public boolean triggerEvent(org.domi.furnace.server.block.BlockLevel level, int type, int data) { return triggerEvent(type, data); }

    /** onlyOpCanSetNbt: 아이템의 BlockEntityTag 를 관리자만 적용할 수 있는 종류(스포너·표지판 등). */
    public boolean onlyOpCanSetNbt() { return false; }

    /** BlockItem.updateCustomBlockEntityTag: 저장 꼴에 data 를 합쳐 달라졌으면 읽고 setChanged. 달라졌으면 true. */
    public final boolean loadCustomDataInto(BlockLevel level, NbtCompound data) {
        NbtCompound saved = saveCustomOnly();
        NbtCompound before = saved.copy();
        org.domi.furnace.server.net.io.nbt.NbtTags.merge(saved, data);
        if (org.domi.furnace.server.net.io.nbt.NbtTags.equal(saved, before)) return false;
        loadWithBukkitValues(saved);
        afterLoad(level);
        onAddedToLevel(level);
        setChanged(level);
        return true;
    }

    /**
     * 레벨에 놓인 뒤 NBT 를 읽은 경우의 후처리(바닐라 loadAdditional 안의 level != null 분기 — 구조물 블록의 블록 상태 맞추기, 표지판 글의 선택자·점수 풀기).
     * 청크를 읽을 때(레벨 없이 loadStatic)는 불리지 않는다.
     */
    public void afterLoad(BlockLevel level) {}

    /**
     * 이 블록 엔티티가 레벨에 놓였다 — 청크와 함께 불러와졌거나, 놓여서 NBT 를 읽은 뒤. 레벨이 있어야 시작할 수 있는 일(머리 프로필·든 머리 아이템의 스킨 확인,
     * 바닐라가 SkullBlockEntity.setOwner·ItemStack 생성 때 하는 일)을 여기서 시작한다. 기본은 없다. region 스레드.
     */
    public void onAddedToLevel(BlockLevel level) {}

    /**
     * 레벨에 놓인 블록 엔티티의 load(/data merge block, /setblock·/fill 의 NBT, /clone): load → afterLoad.
     * setChanged·블록 갱신 방송은 부르는 쪽이 정한다.
     */
    public final void loadInLevel(BlockLevel level, NbtCompound tag) {
        loadWithBukkitValues(tag);
        afterLoad(level);
        onAddedToLevel(level);
    }

    /**
     * 플러그인 API 가 블록 엔티티 사본을 통째로 실을 때({@code World.setBlockEntityNbtNow}) 읽기 직전에 부른다. 바닐라 load 는 NBT 에 없는 값을 옛 값 그대로 두지만,
     * Paper 의 블록 상태 적용(CraftBlockEntityState.applyTo)은 종류에 따라 사본에 없는 값을 비운다(머리의 소유자) — 그런 종류만 재정의한다.
     * /data 쓰기에는 부르지 않는다(바닐라 그대로).
     */
    public void beforeSnapshotLoad(NbtCompound tag) {}

    /** BlockEntityType.isValid(state): 이 종류가 그 블록 상태에 붙을 수 있는가. */
    public boolean isValid(int state) { return true; }
}
