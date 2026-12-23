package net.minecraft.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtBridge;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.compat.nms.NmsBlockStates;
import org.domi.furnace.compat.nms.NmsChunks;

/**
 * 블록 엔티티(Mojang 이름 shim, N2b-6·T-198). 두 가지가 있다.
 * <ul>
 * <li><b>떨어진</b> 블록 엔티티 — 플러그인이 만든 것({@code EntityBlock.newBlockEntity}·생성자). 자기 내용을 스스로 든다: 처음엔 그 상태의 갓 만든 바닐라
 *     블록 엔티티와 같은 NBT, {@link #loadWithComponents} 하면 서버가 바닐라처럼 읽고 다시 쓴 꼴. {@link #setLevel} 해도 월드의 것이 되지 않는다(바닐라 그대로).</li>
 * <li><b>월드의</b> 블록 엔티티 보기 — 청크 shim 이 준 것({@code LevelChunk#getBlockEntity}·{@code getBlockEntities}·{@code Level#getBlockEntity}).
 *     서버 블록 엔티티 객체 하나에 묶이고(바닐라: 그 객체 자체), 같은 청크 shim 에서는 같은 칸·같은 서버 객체면 같은 보기다. 저장·싣기·setChanged 는 그 칸의
 *     주인 region 스레드에서 서버 객체에 하고, 다른 스레드의 싣기·setChanged 는 거울 일지로 주인이 재생한다(N2b-4). 지워진 뒤에도 그 객체의 마지막 내용을 저장한다
 *     (FAWE 가 지운 상자를 되돌리기 기록에 남긴다).</li>
 * </ul>
 * 종류별 필드·메서드(컨테이너·틱·컴포넌트 등)는 두지 않았다.
 */
class BlockEntity {

    private final BlockEntityType<?> type;
    protected Level level;
    protected final BlockPos worldPosition;
    /** 바닐라 필드(지움 표시) — FAWE 는 리플렉션으로 직접 세운다. */
    protected boolean remove;
    private BlockState blockState;
    /** Paper: 깔때기가 칸을 넣는 동안만 true(껍데기의 setChanged 는 보지 않는다). */
    public static boolean ignoreTileUpdates;

    // ---- 월드의 보기(T-198)
    /** 이 보기를 준 청크 shim(떨어진 블록 엔티티는 null). */
    private volatile ChunkAccess furnaceChunk;
    /** 묶인 서버 블록 엔티티 손잡이(ChunkInternals). 다른 스레드가 만든 보기는 주인이 처음 볼 때 묶는다. */
    private volatile Object furnaceHandle;
    /** 떨어진 블록 엔티티의 내용(saveWithoutMetadata 꼴, id 포함). null 이면 그 상태의 갓 만든 모습. */
    private volatile NbtCompound furnaceData;
    /** 월드의 보기: 다른 스레드가 지운 서버 블록 엔티티를 주인이 지우기 직전에 저장한 꼴(saveWithFullMetadata). 지운 객체는 더 바뀌지 않아 다른 스레드가 기다리지 않고 쓴다. */
    private volatile NbtCompound furnaceSnapshot;

    /**
     * 이 객체에 딸린 값(2026-12-22): 서버가 쓰지 않는 칸(클라이언트 움직임 등), 저장되지 않아 월드 밖에서는 이 객체만 아는 값, 늘 같은 객체를 주어야 하는 보기.
     * {@link org.domi.furnace.compat.nms.NmsDetachedPart} 는 월드 밖 블록 엔티티의 저장·싣기에도 낀다.
     */
    private volatile java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<Object>> furnaceOwn;

    /** 호환 모듈 전용: 딸린 값(없으면 first 로 만들어 둔다). first 안에서 다른 딸린 값을 만들지 않는다. */
    public final Object furnaceOwn(String key, java.util.function.Supplier<?> first) {
        return own().computeIfAbsent(key, k -> java.util.Optional.ofNullable(first.get())).orElse(null);
    }

    /** 호환 모듈 전용: 딸린 값을 바꾼다. */
    public final void furnaceSetOwn(String key, Object value) { own().put(key, java.util.Optional.ofNullable(value)); }

    private java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<Object>> own() {
        var m = furnaceOwn;
        if (m != null) return m;
        synchronized (this) {
            if (furnaceOwn == null) furnaceOwn = new java.util.concurrent.ConcurrentHashMap<>();
            return furnaceOwn;
        }
    }

    private void parts(java.util.function.Consumer<org.domi.furnace.compat.nms.NmsDetachedPart> op) {
        var m = furnaceOwn;
        if (m == null) return;
        for (var v : m.values()) if (v.orElse(null) instanceof org.domi.furnace.compat.nms.NmsDetachedPart p) op.accept(p);
    }

    /** Paper 필드: 이 블록 엔티티의 틱을 재는 것(꺼진 시간 측정). */
    public co.aikar.timings.Timing tickTimer = co.aikar.timings.MinecraftTimings.getTileEntityTimings(null);

    public BlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        this.type = type;
        this.worldPosition = pos.immutable();
        this.blockState = state;
    }

    /** 바닐라: 저장 꼴의 x·y·z(없는 키는 0). */
    public static net.minecraft.core.BlockPos getPosFromTag(net.minecraft.nbt.CompoundTag tag) {
        return new net.minecraft.core.BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
    }

    /**
     * 호환 모듈 전용 - 청크 shim 의 블록 엔티티 보기(그 상태의 블록이 블록 엔티티를 만들지 않으면 null). handle 이 null 이면 주인이 처음 볼 때 묶는다.
     */
    public static BlockEntity furnaceView(ChunkAccess chunk, BlockPos pos, BlockState state, Object handle) {
        if (state == null || !(state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock eb)) return null;
        BlockEntity be = eb.newBlockEntity(pos, state);
        if (be == null) return null;
        be.level = chunk instanceof net.minecraft.world.level.chunk.LevelChunk lc ? lc.getLevel() : null;
        be.furnaceChunk = chunk;
        be.furnaceHandle = handle;
        return be;
    }

    /** 호환 모듈 전용: 월드의 보기인가(청크 shim 이 준 것). */
    public final boolean furnaceIsView() { return furnaceChunk != null; }

    /** 호환 모듈 전용: 필드 리다이렉트 {@code => server}(NmsBlockEntityFields) — 서버 블록 엔티티의 같은 이름 필드 값. */
    public final Object furnaceNamedField(String what, String key) {
        ChunkAccess c = furnaceChunk;
        if (c == null) return org.domi.furnace.compat.nms.NmsDetachedFields.read(this, key);
        return c.furnaceBlockEntityNamedField(this, what, key);
    }

    /** 호환 모듈 전용: {@link #furnaceNamedField} 의 쓰기(값만 바꾼다 — 바닐라 필드 대입). */
    public final void furnaceSetNamedField(String what, String key, Object value) {
        ChunkAccess c = furnaceChunk;
        if (c == null) {
            org.domi.furnace.compat.nms.NmsDetachedFields.write(this, key, value);
            return;
        }
        c.furnaceBlockEntitySetNamedField(this, what, key, value);
    }

    /** 떨어진 블록 엔티티가 받아 둔 컴포넌트(이름 → SNBT). 월드의 보기는 서버 블록 엔티티가 가진다. */
    private volatile java.util.Map<String, String> furnaceComponents = java.util.Map.of();

    /**
     * 바닐라 components(): 아이템에서 받았으나 이 종류가 읽지 않은 컴포넌트의 읽기 전용 지도. 월드의 보기는 서버 블록 엔티티의 것을 부를 때마다 읽는다
     * (바닐라는 이 객체 자체를 쥐지만 DataComponentMap 은 읽기 전용이라 값으로는 같다).
     */
    public net.minecraft.core.component.DataComponentMap components() {
        return org.domi.furnace.compat.nms.NmsBlockEntityComponents.of(this);
    }

    /** 바닐라 setComponents: 통째로 바꾼다(저장 표시·패킷 없음). */
    public void setComponents(net.minecraft.core.component.DataComponentMap map) {
        furnaceSetComponentSnbt(org.domi.furnace.compat.nms.NmsBlockEntityComponents.snbtOf(map));
    }

    /** 호환 모듈 전용: 받아 둔 컴포넌트(이름 → SNBT). */
    public final java.util.Map<String, String> furnaceComponentSnbt() {
        ChunkAccess c = furnaceChunk;
        return c == null ? furnaceComponents : c.furnaceBlockEntityComponents(this, "BlockEntity#components");
    }

    /** 호환 모듈 전용: {@link #furnaceComponentSnbt} 의 쓰기. */
    public final void furnaceSetComponentSnbt(java.util.Map<String, String> snbt) {
        ChunkAccess c = furnaceChunk;
        if (c == null) furnaceComponents = java.util.Map.copyOf(snbt);
        else c.furnaceBlockEntitySetComponents(this, "BlockEntity#components", snbt);
    }

    /** 호환 모듈 전용: 묶인 서버 손잡이(없으면 null). */
    public final Object furnaceHandle() { return furnaceHandle; }

    /** 호환 모듈 전용: 지운 뒤의 저장 꼴(없으면 null — 복사하지 않은 그 객체). */
    public final NbtCompound furnaceSnapshot() { return furnaceSnapshot; }

    /** 호환 모듈 전용(주인 스레드): 지운 뒤의 저장 꼴을 둔다. */
    public final void furnaceSnapshot(NbtCompound saved) { furnaceSnapshot = saved; }

    /** 호환 모듈 전용(주인 스레드): 아직 묶이지 않았으면 묶는다. */
    public final void furnaceBind(Object handle) {
        if (furnaceHandle == null) furnaceHandle = handle;
    }

    /** 호환 모듈 전용(주인 스레드, 만들기 재생): 지워진 옛 객체에 묶여 있으면 새로 만든 객체로 바꿔 묶는다(검토 R5). */
    public final void furnaceRebindIfRemoved(Object handle) {
        Object h = furnaceHandle;
        if (h == null || (h != handle && NmsChunks.bridge().blockEntityRemoved(h))) furnaceHandle = handle;
    }

    public Level getLevel() { return level; }

    public void setLevel(Level level) { this.level = level; }

    public boolean hasLevel() { return level != null; }

    public BlockPos getBlockPos() { return worldPosition; }

    public BlockState getBlockState() { return blockState; }

    /**
     * 바닐라 setBlockState: 이 종류가 받을 수 있는 상태인지 보고(아니면 IllegalStateException — 바닐라 validateBlockState) 든 상태를 바꾼다. 칸의 블록은
     * 그대로다. 월드의 보기는 서버 블록 엔티티가 든 상태도 바꾼다(주인은 바로, 다른 스레드는 거울 일지 — NMS shim 5d, Axiom 이 섹션에 직접 쓴 뒤 맞춘다).
     */
    public void setBlockState(BlockState state) {
        if (!isValidBlockState(state)) {
            throw new IllegalStateException("Invalid block entity " + BlockEntityType.getKey(type) + " // " + getClass().getCanonicalName() + " state at "
                    + worldPosition + ", got " + state);
        }
        this.blockState = state;
        if (furnaceChunk != null) furnaceChunk.furnaceBlockEntityState(this, state);
    }

    /** 바닐라 isValidBlockState: 이 종류가 그 상태의 블록에 붙을 수 있는가. */
    public boolean isValidBlockState(BlockState state) { return type.isValid(state); }

    /** 호환 모듈 전용 — 떨어진 블록 엔티티가 든 내용(실은 적이 없으면 null — 그 상태의 갓 만든 모습). 월드의 보기는 null. */
    public final NbtCompound furnaceDetachedData() {
        if (furnaceChunk != null) return null;
        return furnaceData == null && furnacePdc == null && furnaceOwn == null ? null : base();
    }

    /** 호환 모듈 전용(NMS shim 5d, LevelChunk#addAndRegisterBlockEntity) — 떨어진 블록 엔티티를 그 청크의 보기로 바꾼다. handle 이 null 이면 주인이 묶는다. */
    public final void furnaceAttach(ChunkAccess chunk, Object handle) {
        this.furnaceChunk = chunk;
        this.furnaceHandle = handle;
        this.furnaceData = null;
        this.furnaceSnapshot = null;
        this.furnaceOwn = null;   // 이제 값은 서버 블록 엔티티가 가진다
        this.furnacePdc = null;
        if (chunk instanceof net.minecraft.world.level.chunk.LevelChunk lc) this.level = lc.getLevel();
    }

    public BlockEntityType<?> getType() { return type; }

    /** 바닐라 isRemoved. 월드의 보기는 묶인 서버 블록 엔티티가 지워졌어도 참(게임이 부순 상자 등). */
    public boolean isRemoved() {
        if (remove) return true;
        Object h = furnaceHandle;
        return h != null && NmsChunks.bridge().blockEntityRemoved(h);
    }

    public void setRemoved() { remove = true; }

    public void clearRemoved() { remove = false; }

    /**
     * 바닐라 loadWithComponents: 종류별 필드·영속 데이터·컴포넌트를 싣는다(저장 표시·패킷·이웃 알림 없음 — 바닐라 그대로). 월드의 보기는 서버 블록 엔티티에
     * (다른 스레드면 거울 일지로 주인이 재생), 떨어진 것은 자기 내용에.
     */
    public final void loadWithComponents(CompoundTag tag, HolderLookup.Provider registries) {
        NbtCompound n = (NbtCompound) NbtBridge.toFurnace(tag);
        if (furnaceChunk != null) {
            furnaceSnapshot = null;   // 지운 객체에도 실을 수 있다(바닐라) — 그 뒤 저장은 객체에서
            furnaceChunk.furnaceBlockEntityLoad(this, n);
            return;
        }
        NbtCompound out = NmsChunks.bridge().normalizeBlockEntityNbt(blockState.furnaceStateId(), n);
        if (out == null) throw new IllegalStateException("block state that has no block entity: " + blockState);
        furnaceData = out;
        furnacePdc = null;
        parts(p -> p.load(out));
    }

    /** 호환 모듈 전용 — 떨어진 블록 엔티티의 저장 꼴 사본(id 없음, 안 실었으면 그 상태의 갓 만든 모습). 월드의 보기는 쓰지 않는다. */
    public final NbtCompound furnaceDetachedSave() {
        if (furnaceChunk != null) throw new IllegalStateException("not a detached block entity");
        return base();
    }

    /** 호환 모듈 전용 — 떨어진 블록 엔티티의 내용을 saveWithoutMetadata 꼴 n 으로 바꾼다(loadWithComponents 와 같은 정규화). */
    public final void furnaceDetachedLoad(NbtCompound n) {
        if (furnaceChunk != null) throw new IllegalStateException("not a detached block entity");
        NbtCompound out = NmsChunks.bridge().normalizeBlockEntityNbt(blockState.furnaceStateId(), n);
        if (out == null) throw new IllegalStateException("block state that has no block entity: " + blockState);
        furnaceData = out;
        furnacePdc = null;
        parts(p -> p.load(out));
    }

    /** Paper 필드 persistentDataContainer 의 몸(리다이렉트 읽기가 처음 부를 때 만든다). 월드의 보기는 그 칸의 살아 있는 영속 데이터, 떨어진 것은 자기 내용의 메모리 사본. */
    private volatile org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer furnacePdc;

    /**
     * 호환 모듈 전용: 필드 리다이렉트 {@code persistentDataContainer} 읽기(Paper 는 생성자에서 한 번 만든 같은 객체를 늘 준다). 월드의 보기는 TileState 의
     * getState(false) 와 같은 살아 있는 몸(호출마다 주인 region 에서 읽고 씀), 떨어진 블록 엔티티는 PublicBukkitValues 사본을 든 메모리 몸 —
     * 저장({@link #base})이 그 내용을 싣는다.
     */
    public final org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer furnacePersistentDataContainer() {
        org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer c = furnacePdc;
        if (c != null) return c;
        synchronized (this) {
            c = furnacePdc;
            if (c != null) return c;
            if (furnaceChunk != null) {
                if (level == null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("BlockEntity#persistentDataContainer", "block entity view without a level");
                String type = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(blockState.getBlock()).toString();
                c = org.domi.furnace.compat.paper.PdcViews.craft(new org.domi.furnace.compat.paper.BlockEntityPdc(level.dimension().location().toString(),
                        new org.domi.furnace.api.world.BlockPos(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()), type));
            } else {
                c = (org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer) org.domi.furnace.compat.paper.TileStatePdc.of(base().getCompound("PublicBukkitValues"));
            }
            furnacePdc = c;
            return c;
        }
    }

    /** 호환 모듈 전용 — 월드의 보기를 준 청크(떨어진 것은 null). */
    public final ChunkAccess furnaceViewChunk() { return furnaceChunk; }

    /**
     * 호환 모듈 전용 — 바닐라 clearContent(T-211 3단계, {@link net.minecraft.world.Clearable} 인 종류가 부른다). 월드의 보기는 서버 블록 엔티티를 바닐라처럼
     * 비운다(주크박스는 재생을 멈추고 장식 단지는 전리품을 먼저 푼다). 떨어진 블록 엔티티는 내용을 NBT 로만 들고 있어 레벨 동작을 같게 낼 수 없다 — UnsupportedNmsCall.
     */
    protected final void furnaceClearContent() {
        if (furnaceChunk == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("Clearable#clearContent",
                    "clearing a block entity that is not in a world (" + this + ") is not supported - it keeps its contents only as NBT");
        }
        furnaceChunk.furnaceBlockEntityClear(this);
    }

    /** 바닐라 setChanged: 레벨이 있으면 {@link #setChanged(Level, BlockPos, BlockState)}. */
    public void setChanged() {
        if (level != null) setChanged(level, worldPosition, blockState);
    }

    /**
     * 바닐라 정적 setChanged: 그 칸 청크 저장 표시, 블록이 공기가 아니면 비교기 쪽 알림(updateNeighbourForOutputSignal). 그 칸의 주인 스레드면 바로, 다른
     * 스레드면 거울 일지로 주인이 재생한다. 청크가 로드돼 있지 않으면 아무것도 하지 않는다(바닐라 blockEntityChanged 와 같다).
     */
    protected static void setChanged(Level level, BlockPos pos, BlockState state) {
        level.furnaceBlockEntityChanged(pos);
    }

    /**
     * 바닐라 getUpdatePacket: 갱신 패킷을 보내는 종류(표지판·현수막·머리·생성기 등 — 서버가 block_entity_data 를 보내는 종류)면 그 칸·종류와 갱신 태그를
     * 실은 패킷, 아니면(상자 등) null. 바닐라는 종류별 하위 클래스가 고르지만 이 shim 은 종류별 클래스를 두지 않아 서버 블록 엔티티에 묻는다.
     * 월드의 보기는 그 칸의 주인 스레드에서 읽는다(저장과 같은 규칙).
     */
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        NbtCompound t = furnaceChunk != null ? furnaceChunk.furnaceBlockEntityUpdateTag(this)
                : NmsChunks.bridge().detachedBlockEntityUpdateTag(blockState.furnaceStateId(), base());
        if (t == null) return null;
        CompoundTag tag = (CompoundTag) NbtBridge.fromFurnace(t);
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this, (be, registries) -> tag);
    }

    /** Paper sanitizeSentNbt: 클라이언트로 나가는 태그에서 영속 데이터(PublicBukkitValues)를 뺀다(넘긴 태그를 고쳐 돌려준다). */
    public CompoundTag sanitizeSentNbt(CompoundTag tag) {
        tag.remove("PublicBukkitValues");
        return tag;
    }

    /** 바닐라 saveWithoutMetadata: 종류별 필드(+ 남은 컴포넌트)만, id·좌표 없음. */
    public final CompoundTag saveWithoutMetadata(HolderLookup.Provider registries) {
        NbtCompound c = base();
        c.remove("id");
        c.remove("x");
        c.remove("y");
        c.remove("z");
        return (CompoundTag) NbtBridge.fromFurnace(c);
    }

    /** 바닐라 saveWithId: saveWithoutMetadata + "id". */
    public final CompoundTag saveWithId(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putString("id", BlockEntityType.getKey(type).toString());
        return tag;
    }

    /** 바닐라 saveWithFullMetadata: saveWithoutMetadata + id + x·y·z. */
    public final CompoundTag saveWithFullMetadata(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithId(registries);
        tag.putInt("x", worldPosition.getX());
        tag.putInt("y", worldPosition.getY());
        tag.putInt("z", worldPosition.getZ());
        return tag;
    }

    /** 호환 모듈 전용: 저장 꼴(saveWithFullMetadata 와 같은 내용)을 API 값으로. 스레드 규칙은 save* 와 같다. */
    public final NbtCompound furnaceSaveForLoot() { return base(); }

    /** 저장 꼴(복사본). 월드의 보기는 묶인 서버 블록 엔티티(지워졌으면 그 마지막 내용), 떨어진 것은 자기 내용. */
    private NbtCompound base() {
        if (furnaceChunk != null) return furnaceChunk.furnaceBlockEntitySave(this);
        NbtCompound d = furnaceData;
        NbtCompound n = d != null ? d.copy() : NmsBlockStates.bridge().defaultBlockEntityNbt(blockState.furnaceStateId());
        if (n == null) throw new IllegalStateException("block state that has no block entity: " + blockState);
        parts(p -> p.save(n));
        org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer pdc = furnacePdc;
        if (pdc != null) {   // 떨어진 것의 영속 데이터 몸: 고친 내용이 저장 꼴에 실린다
            NbtCompound v = org.domi.furnace.compat.paper.TileStatePdc.toNbt(pdc);
            if (v.isEmpty()) n.remove("PublicBukkitValues");
            else n.putCompound("PublicBukkitValues", v);
        }
        return n;
    }

    @Override
    public String toString() { return getClass().getSimpleName() + "{" + BlockEntityType.getKey(type) + "@" + worldPosition + "}"; }

    /**
     * 바닐라: 아이템의 컴포넌트(이름·잠금·내용물 등 종류별)를 이 블록 엔티티가 받는다(NMS shim 5d — Axiom 블록 놓기). 월드의 보기면 그 칸 서버 블록 엔티티가
     * 서버의 같은 코드로 받는다({@link org.domi.furnace.compat.nms.NmsOwner} 규칙). 월드 밖 블록 엔티티는 종류별 컴포넌트 읽기가 서버에만 있어 UnsupportedNmsCall.
     */
    public void applyComponentsFromItemStack(net.minecraft.world.item.ItemStack stack) {
        if (furnaceChunk == null || level == null) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("BlockEntity#applyComponentsFromItemStack",
                    "reading item components into a block entity outside the world");
        }
        org.domi.furnace.compat.nms.NmsEffects.place(level, worldPosition, org.domi.furnace.api.internal.ChunkInternals.PLACE_APPLY_COMPONENTS, 0, null,
                (stack == null ? net.minecraft.world.item.ItemStack.EMPTY : stack).furnaceValue(), false, "BlockEntity#applyComponentsFromItemStack");
    }
}
