package org.bukkit.craftbukkit.block;

import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.bukkit.craftbukkit.inventory.CraftInventory;

/**
 * Paper CraftBlockEntityState: 블록 엔티티가 있는 블록의 상태. 만들 때 블록 엔티티 NBT 사본(스냅숏)을 떠 두고, 하위 클래스(표지판 등)는
 * 그 사본을 읽고 고친다. {@link #update} 가 블록을 쓴 뒤 같은 종류의 블록 엔티티가 그 칸에 있으면 사본을 통째로 싣는다(Paper applyTo·setChanged).
 * 놓이지 않은 상태와 블록 엔티티가 없는 칸은 id 만 든 사본(나머지는 바닐라 기본값으로 읽힌다)에서 시작한다 — Paper 는 새 블록 엔티티의
 * 전체 NBT 를 준다({@link #getSnapshotNBT} 는 그 꼴로 돌려준다).
 */
public abstract class CraftBlockEntityState extends CraftBlockState implements org.bukkit.block.TileState {

    private final NbtCompound snapshot;

    protected CraftBlockEntityState(String dimension, BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
        this.tileEntity = ADOPTED.get();
        ADOPTED.remove();
        NbtCompound n = tileEntity != null ? tileEntity.furnaceSaveForLoot() : GIVEN.get()[0];
        if (n == null && dimension != null && !FRESH.get()[0]) n = Compat.furnace().world(dimension).blockEntityNbtNow(pos).orElse(null);
        if (n == null) {
            n = new NbtCompound();
            String id = Compat.furnace().gameRegistries().blockEntityType(((org.bukkit.craftbukkit.block.data.CraftBlockData) data).furnace().type());
            if (id != null) n.putString("id", id);   // Paper createTileEntity 자리: update 때 새로 생긴 같은 종류 블록 엔티티에 실린다
        }
        this.snapshot = n;
    }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태(플러그인이 하위 클래스를 만들거나 바로 부른다). */
    public CraftBlockEntityState(org.bukkit.World world, net.minecraft.world.level.block.entity.BlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    /** Paper 생성자로 받은 블록 엔티티(그 밖의 길로 만든 상태면 null). */
    private net.minecraft.world.level.block.entity.BlockEntity tileEntity;

    /** Paper 생성자가 받은 블록 엔티티를 이 클래스 생성자까지 나른다 — 하위 클래스들이 Furnace 생성자 하나로 만들어지게. 받는 쪽이 바로 비운다. */
    private static final ThreadLocal<net.minecraft.world.level.block.entity.BlockEntity> ADOPTED = new ThreadLocal<>();

    static String dimensionOf(org.bukkit.World world) { return world == null ? null : ((org.bukkit.craftbukkit.CraftWorld) world).furnaceHandle().dimension(); }

    static BlockPos positionOf(net.minecraft.world.level.block.entity.BlockEntity te) {
        var p = te.getBlockPos();
        return new BlockPos(p.getX(), p.getY(), p.getZ());
    }

    /** 생성자 인자의 맨 끝에서 부른다(뒤에 다른 인자가 있으면 그것이 던질 때 남는다). */
    static org.bukkit.block.data.BlockData adopt(net.minecraft.world.level.block.entity.BlockEntity te) {
        var data = org.bukkit.craftbukkit.block.data.CraftBlockData.fromData(te.getBlockState());
        ADOPTED.set(te);
        return data;
    }

    /** {@link #furnaceFresh} 안에서 만드는 중인가(생성자 인자 대신 — 생성된 하위 클래스들의 생성자 모양을 바꾸지 않으려고). */
    private static final ThreadLocal<boolean[]> FRESH = ThreadLocal.withInitial(() -> new boolean[1]);

    /**
     * 호환 모듈 전용(T-211): 월드의 블록 엔티티를 읽지 않고 새 블록 엔티티(id 만 든 사본)로 시작하는 상태를 만든다 — Paper BlockStateListPopulator 가
     * {@code newBlockEntity} 로 만든 빈 블록 엔티티의 상태 자리. 이 스레드에서 make 가 만드는 상태에만 적용된다.
     */
    public static <T> T furnaceFresh(java.util.function.Supplier<T> make) {
        boolean[] f = FRESH.get();
        boolean was = f[0];
        f[0] = true;
        try {
            return make.get();
        } finally {
            f[0] = was;
        }
    }

    /** {@link #furnaceWith} 안에서 만드는 상태가 시작할 NBT(없으면 null). */
    private static final ThreadLocal<NbtCompound[]> GIVEN = ThreadLocal.withInitial(() -> new NbtCompound[1]);

    /**
     * 호환 모듈 전용: 월드를 읽지 않고 블록 엔티티 NBT tag 로 시작하는 상태를 만든다(Paper CraftBlockStates.getBlockState(…, tag) 의 BlockEntity.loadStatic).
     * 하위 클래스는 생성자에서 사본을 읽으므로 만든 뒤에 싣지 않고 여기서 넘긴다.
     */
    public static <T> T furnaceWith(NbtCompound tag, java.util.function.Supplier<T> make) {
        NbtCompound[] g = GIVEN.get();
        NbtCompound was = g[0];
        g[0] = tag;
        try {
            return make.get();
        } finally {
            g[0] = was;
        }
    }

    /**
     * Paper getTileEntity: 이 상태를 떠 온 블록 엔티티. 놓인 상태면 그 칸의 지금 블록 엔티티(고치면 월드에 바로 닿는다)이고, 놓이지 않은 상태나 그 칸의 소유 스레드가 아닌 곳,
     * 그 칸이 다른 종류로 바뀐 뒤에는 레벨에 놓이지 않은 사본이다(부를 때마다 새 객체). 블록 엔티티를 만들지 않는 블록이면 null.
     */
    public net.minecraft.world.level.block.entity.BlockEntity getTileEntity() {
        if (tileEntity != null) return tileEntity;
        var made = getSnapshot();
        if (made == null || !isPlaced() || !org.bukkit.Bukkit.isOwnedByCurrentRegion(getLocation())) return made;
        var now = getWorldHandle().getBlockEntity(getPosition());
        return now != null && now.getClass() == made.getClass() ? now : made;
    }

    /** Paper getSnapshot: 지금 사본을 실은, 레벨에 놓이지 않은 블록 엔티티. 차이: 부를 때마다 새 객체라 고쳐도 이 상태에 남지 않는다. */
    protected net.minecraft.world.level.block.entity.BlockEntity getSnapshot() {
        var pos = position();
        return made(new net.minecraft.core.BlockPos(pos.x(), pos.y(), pos.z()));
    }

    /** 바닐라 BlockEntity.loadStatic: 이 상태의 종류로 만들어 사본의 NBT 를 읽힌 것. */
    private net.minecraft.world.level.block.entity.BlockEntity made(net.minecraft.core.BlockPos pos) {
        var state = ((org.bukkit.craftbukkit.block.data.CraftBlockData) getBlockData()).getState();
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock eb)) return null;
        var be = eb.newBlockEntity(pos, state);
        if (be != null) be.loadWithComponents(snapshotTag(), null);
        return be;
    }

    /** Paper getTileEntityFromWorld: 그 칸의 지금 블록 엔티티(놓이지 않은 상태면 IllegalStateException). */
    protected net.minecraft.world.level.block.entity.BlockEntity getTileEntityFromWorld() {
        requirePlaced();
        return getWorldHandle().getBlockEntity(getPosition());
    }

    /** Paper isApplicable: 이 상태가 떠 온 것과 같은 종류의 블록 엔티티인가. */
    protected boolean isApplicable(net.minecraft.world.level.block.entity.BlockEntity other) {
        return other != null && getTileEntity().getClass() == other.getClass();
    }

    /** Paper getUpdatePacket: 이 사본을 location 의 블록 엔티티로 보이는 패킷(Player#sendBlockUpdate). */
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket(org.bukkit.Location location) {
        var be = made(org.bukkit.craftbukkit.util.CraftLocation.toBlockPosition(location));
        var update = org.domi.furnace.compat.nms.NmsChunks.bridge().detachedBlockEntityUpdateTag(
                ((org.bukkit.craftbukkit.block.data.CraftBlockData) getBlockData()).getState().furnaceStateId(), furnaceSnapshotCopy());
        var tag = update != null ? (net.minecraft.nbt.CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(update) : new net.minecraft.nbt.CompoundTag();
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(be, (b, registries) -> tag);
    }

    /** 사본: 월드를 다시 읽지 않고 이 스냅숏의 NBT 를 그대로 옮긴다. */
    @Override
    protected CraftBlockState copyTo(String dim, org.domi.furnace.api.world.BlockPos p) {
        CraftBlockEntityState c = (CraftBlockEntityState) furnaceFresh(() -> super.copyTo(dim, p));
        c.furnaceLoadNbt(furnaceSnapshotCopy());
        return c;
    }

    /** 블록 엔티티 NBT 사본(바꾸면 update 때 싣는다). */
    protected final NbtCompound snapshotNbt() { return snapshot; }

    /** 호환 계층 도우미용: 사본 NBT 를 그대로 돌려준다(손대면 update 때 블록 엔티티에 실린다). */
    public final NbtCompound furnaceSnapshotNbt() { return snapshot; }

    /**
     * 호환 모듈 전용: 블록 엔티티 NBT 를 사본에 싣는다(Paper CraftBlockStates.getBlockState(…, tag) 의 loadWithComponents — 명령 블록 상태 인자).
     * 종류(id)는 이 상태의 것을 그대로 둔다.
     */
    public final void furnaceLoadNbt(NbtCompound tag) {
        String id = snapshot.contains("id") ? snapshot.getString("id") : null;
        snapshot.merge(tag);
        if (id != null) snapshot.putString("id", id);
    }

    /** 하위 클래스가 미뤄 둔 값(표지판 글 등)을 사본에 적는다(Paper applyTo 의 앞부분). */
    protected void applyToSnapshot() {}

    /** Paper getSnapshotNBT: 지금 사본(미뤄 둔 값까지 적은 것)을 바닐라 saveWithFullMetadata 꼴로 — 기본값 칸과 id·x·y·z 가 있고 블록 엔티티가 모르는 칸은 없다. */
    public net.minecraft.nbt.CompoundTag getSnapshotNBT() {
        NbtCompound tag = furnaceSnapshotCopy();
        if (!(tag.get("id") instanceof String id)) return (net.minecraft.nbt.CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(tag);
        var pos = position();
        int state = Compat.furnace().blockTypes().stateId(((org.domi.furnace.compat.paper.CompatBlockData) getBlockData()).furnace());
        NbtCompound full = org.domi.furnace.compat.nms.NmsChunks.bridge().blockEntityFullNbt(id, state, pos.x(), pos.y(), pos.z(), tag);
        // Paper 가 늘 적는 자기 칸은 서버가 기본값이면 빼므로 여기서 채운다
        if (id.equals("minecraft:furnace") || id.equals("minecraft:blast_furnace") || id.equals("minecraft:smoker")) {
            if (!full.contains("Paper.CookSpeedMultiplier")) full.putDouble("Paper.CookSpeedMultiplier", 1.0);
        } else if (id.equals("minecraft:beacon") && !full.contains("Paper.Range")) {
            full.putDouble("Paper.Range", -1.0);
        } else if (id.equals("minecraft:campfire") && !full.contains("Paper.StopCooking")) {
            full.putByteArray("Paper.StopCooking", new byte[4]);
        }
        return (net.minecraft.nbt.CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(full);
    }

    /** 지금 사본 그대로의 NMS 꼴(블록 엔티티에 싣는 내부 길). */
    private net.minecraft.nbt.CompoundTag snapshotTag() {
        return (net.minecraft.nbt.CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(furnaceSnapshotCopy());
    }

    /** 지금 사본(미뤄 둔 값까지 적은 것)의 복사본 — 서버 NBT 형. */
    public NbtCompound furnaceSnapshotCopy() {
        applyAll();
        return snapshot.copy();
    }

    /** 하위 클래스 값과 영속 데이터를 사본에 적는다. 스냅숏이 아닌 상태는 영속 데이터를 지금 블록 엔티티 값으로 맞춘다(그쪽이 원본). */
    private void applyAll() {
        applyToSnapshot();
        // 사본 인벤토리를 고쳤으면 Items 로(전리품 표가 있으면 바닐라 trySaveLootTable 처럼 아이템은 쓰지 않는다)
        if (snapshotInventory != null && !snapshot.contains("LootTable")) {
            snapshot.putList("Items", org.domi.furnace.compat.paper.BlockInventories.itemsNbt(snapshotInventory));
        }
        if (live) {
            var now = Compat.furnace().world(dimension()).blockEntityNbtNow(position());
            if (now.isPresent() && now.get().get(PUBLIC_BUKKIT_VALUES) instanceof NbtCompound v) snapshot.putCompound(PUBLIC_BUKKIT_VALUES, v.copy());
            else snapshot.remove(PUBLIC_BUKKIT_VALUES);
        } else if (pdc != null) {
            NbtCompound v = org.domi.furnace.compat.paper.TileStatePdc.toNbt(pdc);
            if (v.isEmpty()) snapshot.remove(PUBLIC_BUKKIT_VALUES);
            else snapshot.putCompound(PUBLIC_BUKKIT_VALUES, v);
        }
    }

    // ------------------------------------------------------------------ 영속 데이터(TileState)·이름(Nameable)

    /** CraftBukkit 이 블록 엔티티 영속 데이터를 두는 NBT 키(저장·/data 에는 있고 클라이언트로는 안 간다). */
    private static final String PUBLIC_BUKKIT_VALUES = "PublicBukkitValues";

    private org.bukkit.persistence.PersistentDataContainer pdc;

    /** Block#getState(false) 로 만든 상태: 영속 데이터가 살아 있는 블록 엔티티의 것(Paper API-to-get-a-BlockState-without-a-snapshot). */
    private boolean live;

    /**
     * 스냅숏이 아닌 상태로 바꾼다(놓인 상태만). 영속 데이터는 고치는 즉시 블록 엔티티에 반영되고, 다른 값(이름·표지판 글 등)은 지금처럼
     * {@link #update} 때 실린다 — Paper 는 그것들도 곧바로 블록 엔티티를 고치지만 Furnace 상태는 NBT 사본 위라 update 가 필요하다.
     */
    public final void makeLive() {
        if (!isPlaced()) return;
        live = true;
        liveType = ((org.bukkit.craftbukkit.block.data.CraftBlockData) getBlockData()).furnace().type();
    }

    /** 살아 있는 상태를 만들 때 그 칸의 블록 종류(그 칸이 다른 블록으로 바뀌면 영속 데이터가 떨어져 나간 것으로 본다). */
    private String liveType;

    /**
     * Paper: 이 상태의 영속 데이터. 스냅숏이면 바꾼 것이 {@link #update} 때 블록 엔티티에 실리고, getState(false) 로 만든 상태면
     * 그 칸 블록 엔티티의 것을 곧바로 읽고 쓴다.
     */
    @Override
    public org.bukkit.persistence.PersistentDataContainer getPersistentDataContainer() {
        if (pdc == null) {
            pdc = live ? org.domi.furnace.compat.paper.PdcViews.craft(new org.domi.furnace.compat.paper.BlockEntityPdc(dimension(), position(), liveType))
                    : org.domi.furnace.compat.paper.TileStatePdc.of(snapshot.getCompound(PUBLIC_BUKKIT_VALUES));
        }
        return pdc;
    }

    @Override
    public boolean isSnapshot() { return !live; }

    /**
     * Nameable#getCustomName 의 몸(이름을 가진 형 — 용기·신호기·현수막·마법 부여대 — 만 그 인터페이스를 단다): 사본 CustomName(JSON) 을 § 레거시로.
     * Paper CraftChatMessage.fromComponent.
     */
    public String getCustomName() {
        if (!(snapshot.get("CustomName") instanceof String json)) return null;
        try {
            return org.domi.furnace.api.text.serializer.LegacyTextSerializer.section()
                    .serialize(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json));
        } catch (RuntimeException badJson) {
            return null;   // 바닐라도 읽지 못한 이름은 버린다(parseCustomNameSafe)
        }
    }

    /** Nameable#setCustomName 의 몸: null·빈 문자열이면 뗀다(Paper CraftChatMessage.fromStringOrNull). update 때 실린다. */
    public void setCustomName(String name) {
        if (live) {
            org.domi.furnace.compat.nms.NmsCaller.warnOnce("TileState.live.setCustomName", "compat.tilestate-live-name");
        }
        if (name == null || name.isEmpty()) {
            snapshot.remove("CustomName");
            return;
        }
        snapshot.putString("CustomName", org.domi.furnace.api.text.serializer.JsonTextSerializer.json()
                .serialize(org.domi.furnace.api.text.serializer.LegacyTextSerializer.section().deserialize(name)));
    }

    /** Nameable#customName() 의 몸: 사본 CustomName(JSON) 을 Adventure 글로(읽지 못한 이름은 null). */
    public net.kyori.adventure.text.Component customName() {
        if (!(snapshot.get("CustomName") instanceof String json)) return null;
        try {
            return org.domi.furnace.compat.paper.AdventureBridge.component(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json));
        } catch (RuntimeException badJson) {
            return null;
        }
    }

    /** Nameable#customName(Component) 의 몸: null 이면 뗀다. update 때 실린다. */
    public void customName(net.kyori.adventure.text.Component customName) {
        if (live) {
            org.domi.furnace.compat.nms.NmsCaller.warnOnce("TileState.live.setCustomName", "compat.tilestate-live-name");
        }
        if (customName == null) {
            snapshot.remove("CustomName");
            return;
        }
        snapshot.putString("CustomName", org.domi.furnace.api.text.serializer.JsonTextSerializer.json()
                .serialize(org.domi.furnace.compat.paper.AdventureBridge.text(customName)));
    }

    /** Lockable#isLocked 의 몸(용기·신호기만 그 인터페이스를 단다). Paper CraftContainer: lockKey != NO_LOCK. */
    public boolean isLocked() { return snapshot.get("lock") instanceof NbtCompound; }

    /** Lockable#getLock 의 몸: 열쇠 조건에 적힌 아이템 이름(옛 색 글자 꼴). 잠기지 않았거나 이름이 아닌 조건이면 빈 문자열. */
    public String getLock() {
        if (!(snapshot.get("lock") instanceof NbtCompound lock) || !(lock.get("components") instanceof NbtCompound c)
                || !(c.get("minecraft:custom_name") instanceof String name)) return "";
        return Compat.legacy(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(name));
    }

    /** Lockable#setLock 의 몸: 이름이 그것인 아이템만 여는 조건(ItemMeta#setDisplayName 과 같은 이름). null·빈 문자열이면 뗀다. update 때 실린다. */
    public void setLock(String key) {
        if (key == null || key.isEmpty()) {
            snapshot.remove("lock");
            return;
        }
        snapshot.putCompound("lock", new NbtCompound().putCompound("components",
                new NbtCompound().putString("minecraft:custom_name", Compat.text(key).toJson())));
    }

    /** Lockable#setLockItem 의 몸: Paper asCriterionConditionItem — 아이템 종류 하나와 덧붙인 구성 요소가 모두 같아야 연다. */
    public void setLockItem(org.bukkit.inventory.ItemStack key) {
        if (key == null) {
            snapshot.remove("lock");
            return;
        }
        org.domi.furnace.api.item.ItemStack item = org.domi.furnace.compat.paper.CompatItems.toFurnace(key);
        NbtCompound components = new NbtCompound();
        item.components().forEach((name, value) -> components.put(name, org.domi.furnace.api.nbt.Snbt.parse(value)));
        NbtCompound lock = new NbtCompound();
        lock.putString("items", item.type());
        if (!item.components().isEmpty()) lock.putCompound("components", components);
        snapshot.putCompound("lock", lock);
    }

    /**
     * TileStateInventoryHolder#getInventory 의 몸(용기 형만 그 인터페이스를 단다). Paper: 놓인 상태면 그 칸 블록 엔티티의 살아 있는 인벤토리,
     * 놓이지 않았으면(또는 블록 엔티티가 없어졌으면) 스냅숏 인벤토리.
     */
    public org.bukkit.inventory.Inventory getInventory() {
        if (region() != null) {   // 생성 중 영역: 사본 인벤토리를 주고, populate 가 끝날 때 영역에 싣는다
            org.bukkit.inventory.Inventory held = getSnapshotInventory();
            region().furnaceHold(this);
            return held;
        }
        if (!isPlaced()) return getSnapshotInventory();
        org.bukkit.inventory.Inventory live = org.domi.furnace.compat.paper.BlockInventories.live(dimension(), position());
        return live != null ? live : getSnapshotInventory();   // 칸의 블록 엔티티가 없어졌으면 Paper 처럼 이 상태의 것
    }

    /** 사본 NBT 의 Items 로 칸을 들고 있는 블록 엔티티 종류(Paper getSnapshotInventory 가 있는 것). */
    private static final java.util.Set<String> ITEMS_CONTAINERS = java.util.Set.of(
            "minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel", "minecraft:shulker_box", "minecraft:hopper",
            "minecraft:dispenser", "minecraft:dropper", "minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker",
            "minecraft:brewing_stand", "minecraft:crafter", "minecraft:chiseled_bookshelf");

    private org.bukkit.inventory.Inventory snapshotInventory;

    /**
     * Paper: 이 상태의 사본 인벤토리(CraftInventory(스냅숏 블록 엔티티)) — 사본 NBT Items 를 메모리 칸으로 들고, 고친 것은 {@link #update} 때 실린다.
     * 주인(getHolder)·위치(getLocation)는 Paper 의 스냅숏 블록 엔티티처럼 없다(null — 레벨이 없는 사본).
     */
    public org.bukkit.inventory.Inventory getSnapshotInventory() {
        if (snapshotInventory == null) {
            String id = snapshot.getString("id");
            if (!ITEMS_CONTAINERS.contains(id)) {
                throw new org.domi.furnace.compat.paper.UnsupportedFeature(getClass().getSimpleName() + "#getSnapshotInventory", "there is no snapshot inventory for " + id + " yet");
            }
            snapshotInventory = org.domi.furnace.compat.paper.BlockInventories.snapshot(id, snapshot, () -> null, null);   // Paper: 사본 블록 엔티티는 레벨이 없어 위치도 null
        }
        return snapshotInventory;
    }

    /** Paper loadData: 블록 엔티티 NBT 를 사본에 싣는다. */
    public void loadData(net.minecraft.nbt.CompoundTag tag) { furnaceLoadNbt(tag.furnace()); }

    @Override
    protected boolean updateInto(net.minecraft.world.level.LevelAccessor level, boolean force, boolean applyPhysics) {
        if (!super.updateInto(level, force, applyPhysics)) return false;
        var be = level.getBlockEntity(getPosition());
        if (be != null) be.loadWithComponents(snapshotTag(), level.registryAccess());
        return true;
    }

    @Override
    public boolean update(boolean force, boolean applyPhysics) {
        boolean result = super.update(force, applyPhysics);
        if (region() != null) return result;
        if (result && isPlaced() && !(getWorldHandle() instanceof net.minecraft.world.level.Level)) return true;   // updateInto 가 블록 엔티티까지 썼다
        if (result && isPlaced()) {
            applyAll();
            var world = Compat.furnace().world(dimension());
            var live = world.blockEntityNbtNow(position());
            // Paper isApplicable: 그 칸의 블록 엔티티가 같은 종류일 때만
            if (live.isPresent() && live.get().getString("id").equals(snapshot.getString("id"))) {
                world.setBlockEntityNbtNow(position(), snapshot.copy());
            } else if (live.isEmpty()) {
                // 블록을 쓴 뒤에도 블록 엔티티가 없다 = Furnace 가 아직 이 종류의 블록 엔티티를 만들지 않는다(마법 부여대 등)
                org.domi.furnace.compat.nms.NmsCaller.warnOnce("TileState.update.noBlockEntity." + snapshot.getString("id"),
                        "compat.tilestate-no-block-entity", snapshot.getString("id"));
            }
        }
        return result;
    }
}
