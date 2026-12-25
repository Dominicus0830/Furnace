// 공개 API CustomBlocks: 종류 키 → 건 플러그인·명세·동작. 처음 등록 때 서버 입구(CustomBlockHooks)에 끼우고, 다 지우면 뺀다.
// 칸의 동작은 칸에 묶인 Bound(BlockBehavior)로 갈아 끼운다 — 바탕 상태의 바닐라 반응 대신 플러그인 동작, 충돌·빛·신호는 바탕 상태 그대로.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockFace;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;
import org.domi.furnace.api.world.custom.CustomBlock;
import org.domi.furnace.api.world.custom.CustomBlockBehavior;
import org.domi.furnace.api.world.custom.CustomBlockInventory;
import org.domi.furnace.api.world.custom.CustomBlockSpec;
import org.domi.furnace.api.world.custom.CustomBlockType;
import org.domi.furnace.api.world.custom.CustomBlocks;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.CollisionContext;
import org.domi.furnace.server.block.CustomBlockEntry;
import org.domi.furnace.server.block.CustomBlockHooks;
import org.domi.furnace.server.block.CustomBlockLogic;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.ItemInteractionResult;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.Shape;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.CustomContainerBlockEntity;
import org.domi.furnace.server.block.entity.CustomTickingBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkPos;
import org.slf4j.LoggerFactory;

final class CustomBlocksImpl implements CustomBlocks, CustomBlockHooks.Handler {

    /** 등록 하나: 바탕 상태·흉내 상태는 서버 상태 번호로 풀어 둔다. item 은 사용자 아이템 키를 단 서버 스택(없으면 null). */
    private record Reg(FurnacePlugin plugin, CustomBlockType type, int carrier, int appearance, int breakAs, ItemStack item) {
        CustomBlockInventory inventory() { return type.spec().inventory(); }

        /** 칸마다 블록 엔티티가 있는 종류인가. */
        boolean hasEntity() { return inventory() != null || type.spec().ticking(); }
    }

    private static final Pattern NAME = Pattern.compile("[a-z0-9_./-]+");

    private final PluginHost host;
    private final Map<String, Reg> regs = new ConcurrentHashMap<>();
    /** 상태 번호 → 등록된 종류의 바탕 상태인가. 등록이 바뀔 때마다 새 배열로 갈아 끼운다. */
    private volatile boolean[] carriers = new boolean[0];
    /** 무작위 틱 받는 종류가 있는가. */
    private volatile boolean anyRandomTicking;
    /** 클라이언트에 바탕 상태와 다른 모양으로 보이는 종류가 있는가. */
    private volatile boolean anyAppearance;
    /** 종류 키 → 보이는 상태(지난 rebuild 때). 바뀐 키의 불러온 칸을 클라이언트에 다시 보낸다. */
    private Map<String, Integer> shownLooks = Map.of();
    /** 그냥 놓인 바닐라 블록의 보이는 상태(상태 → 정한 플러그인·보일 상태). 이 객체의 락 안에서만. */
    private final Map<Integer, Look> vanilla = new java.util.HashMap<>();
    /** 지난 rebuild 때 블록 엔티티를 가진 등록. 바뀌면 불러온 칸의 블록 엔티티를 다시 맞춘다. */
    private java.util.Set<Reg> entityRegs = java.util.Set.of();
    /** 틱마다 불리는 걸개의 예외 경고는 동작마다 한 번만. */
    private final java.util.Set<CustomBlockBehavior> tickFailed = ConcurrentHashMap.newKeySet();

    private record Look(FurnacePlugin plugin, int shown) {}

    CustomBlocksImpl(PluginHost host) { this.host = host; }

    // ------------------------------------------------------------------ 등록

    @Override
    public synchronized CustomBlockType register(FurnacePlugin plugin, String name, CustomBlockSpec spec, CustomBlockBehavior behavior) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(spec, "spec");
        Objects.requireNonNull(behavior, "behavior");
        if (!NAME.matcher(name).matches()) throw new IllegalArgumentException("invalid custom block name: " + name);
        String key = plugin.description().namespace() + ":" + name;
        if (regs.containsKey(key)) throw new IllegalArgumentException("custom block type already registered: " + key);
        host.customItems().checkBlockItem(key, new CustomBlockType(key, spec, behavior).item());
        var blocks = host.core().world().blockRegistry();
        int carrier = ApiConvert.stateId(spec.carrier(), blocks);   // 모르는 블록·속성이면 IllegalArgumentException
        int breakAs = ApiConvert.stateId(spec.breakAs(), blocks);
        int appearance = ApiConvert.stateId(spec.appearance(), blocks);
        BlockInfo info = BlockInfo.get();
        if (info.isAir(carrier)) throw new IllegalArgumentException("carrier must not be air: " + spec.carrier());
        if (info.hasBlockEntity(carrier)) throw new IllegalArgumentException("carrier must not have a block entity: " + spec.carrier());
        if (!Fluids.isEmpty(BlockBehaviors.of(carrier).getFluidState(carrier))) throw new IllegalArgumentException("carrier must not hold a fluid: " + spec.carrier());
        if (info.replaceable(carrier)) throw new IllegalArgumentException("carrier must not be replaceable: " + spec.carrier());
        if (appearance != carrier) {
            String why = appearanceMismatch(carrier, appearance, hardnessOf(spec, breakAs));
            if (why != null) throw new IllegalArgumentException("appearance " + spec.appearance() + " differs from carrier " + spec.carrier() + ": " + why);
        }
        CustomBlockType type = new CustomBlockType(key, spec, behavior);
        var apiItem = type.item();
        ItemStack item = apiItem == null ? null : ApiConvert.item(apiItem, host.core().world().itemRegistry());
        regs.put(key, new Reg(plugin, type, carrier, appearance, breakAs, item));
        rebuild();
        forEachLoaded((level, col, cx, cz) -> { if (col.hasCustomBlocks()) level.notifyGeneratedCustomBlocks(col, cx, cz); });   // 등록 전에 생성된 칸
        return type;
    }

    @Override
    public synchronized boolean unregister(FurnacePlugin plugin, String name) {
        String key = name.indexOf(':') < 0 ? plugin.description().namespace() + ":" + name : name;
        Reg r = regs.get(key);
        if (r == null || r.plugin() != plugin) return false;
        regs.remove(key);
        rebuild();
        return true;
    }

    synchronized void removeAll(FurnacePlugin plugin) {
        boolean any = regs.values().removeIf(r -> r.plugin() == plugin);
        if (any) rebuild();
        clearVanillaLooks(plugin);
    }

    private void rebuild() {
        host.customItems().changed();   // 이 블록의 아이템도 키로 꺼낼 수 있다
        boolean[] t = new boolean[org.domi.furnace.server.block.Blocks.get().stateCount()];
        boolean ticking = false, looks = false;
        Map<String, Integer> shown = new java.util.HashMap<>();
        for (Reg r : regs.values()) {
            t[r.carrier()] = true;
            ticking |= r.type().spec().randomlyTicking();
            looks |= r.appearance() != r.carrier();
            if (r.appearance() != r.carrier()) shown.put(r.type().key(), r.appearance());
        }
        carriers = t;
        anyRandomTicking = ticking;
        anyAppearance = looks;
        if (regs.isEmpty()) CustomBlockHooks.uninstall(this);
        else CustomBlockHooks.install(this);
        // 보이는 상태가 바뀐 종류: 본문 캐시를 버리고(세대) 이미 보낸 칸은 다시 보낸다
        int[] natural = CustomBlockHooks.vanillaLooks();
        if (natural != null) for (Reg r : regs.values()) if (natural[r.carrier()] != r.carrier()) shown.put(r.type().key(), r.appearance());   // 등록되면 바닐라 덮개를 벗는다
        java.util.Set<String> changed = new java.util.HashSet<>();
        for (var e : shown.entrySet()) if (!e.getValue().equals(shownLooks.get(e.getKey()))) changed.add(e.getKey());
        for (String k : shownLooks.keySet()) if (!shown.containsKey(k)) changed.add(k);
        shownLooks = Map.copyOf(shown);
        if (!changed.isEmpty()) {
            CustomBlockHooks.bumpEpoch();
            forEachLoaded((level, col, cx, cz) -> col.forEachCustomBlock((lx, y, lz, e) -> {
                if (changed.contains(e.key())) level.sendBlockUpdated(new Pos(cx << 4 | lx, y, cz << 4 | lz));   // 그 청크를 받은 플레이어에게 틱 끝 변경 방송으로
            }));
        }
        java.util.Set<Reg> entities = new java.util.HashSet<>();
        for (Reg r : regs.values()) if (r.hasEntity()) entities.add(r);
        if (!entities.equals(entityRegs)) {
            entityRegs = java.util.Set.copyOf(entities);
            forEachLoaded((level, col, cx, cz) -> level.syncCustomBlockEntities(col, cx, cz, CustomBlockHooks.get()));
        }
    }

    @FunctionalInterface
    private interface LoadedChunk {
        void visit(ChunkLevel level, ChunkColumn col, int cx, int cz);
    }

    /** 불러온 청크마다 그 region 스레드에서(지금 region 스레드 밖이면 나중에). */
    private void forEachLoaded(LoadedChunk visit) {
        var core = host.core();
        if (core == null) return;
        for (var w : core.worlds()) {
            w.forEachRegion(r -> {
                int[] coords = w.loadedChunkCoords();
                for (int i = 0; i < coords.length; i += 2) {
                    int cx = coords[i], cz = coords[i + 1];
                    if (!r.ownsChunk(cx, cz)) continue;
                    ChunkColumn col = w.loadedChunkColumn(cx, cz);
                    if (col != null) visit.visit(r.level(), col, cx, cz);
                }
            });
        }
    }

    /** 실제 단단함(명세 값, NaN 이면 breakAs 의 것). */
    private static float hardnessOf(CustomBlockSpec spec, int breakAs) {
        return Float.isNaN(spec.hardness()) ? BlockInfo.get().destroyTime(B.block(breakAs)) : spec.hardness();
    }

    /**
     * 보이는 상태가 바탕 상태와 클라이언트 예측이 어긋나는 성질이 있으면 그 까닭, 없으면 null. 클라이언트는 보이는 상태로 충돌·높이 지도·빛·미끄러짐·오르기를
     * 스스로 계산하므로 이것들이 같아야 플레이어가 튕기거나 빛이 갈라지지 않는다. 캐기 속도는 서버가 맞춰 주지만(block_break_speed) 못 캐는 것·즉시 캐지는 것은 맞출 수 없다.
     */
    static String appearanceMismatch(int carrier, int shown, float hardness) {
        BlockInfo info = BlockInfo.get();
        if (info.isAir(shown)) return "air";
        if (info.hasBlockEntity(shown)) return "block entity";
        if (!Fluids.isEmpty(BlockBehaviors.of(shown).getFluidState(shown))) return "fluid";
        if (overridesCollision(carrier) || overridesCollision(shown)) return "position-dependent collision shape";
        if (Shape.differs(info.collisionShape(carrier), info.collisionShape(shown))) return "collision shape";
        if (info.blocksMotion(carrier) != info.blocksMotion(shown)) return "blocks motion";
        if (org.domi.furnace.server.light.LightTables.lightBlock(carrier) != org.domi.furnace.server.light.LightTables.lightBlock(shown)
                || info.lightEmission(carrier) != info.lightEmission(shown)) return "light";
        boolean useShape = org.domi.furnace.server.light.LightTables.useShapeForLightOcclusion(carrier);
        if (useShape != org.domi.furnace.server.light.LightTables.useShapeForLightOcclusion(shown)) return "light occlusion";
        if (useShape) {
            for (int d = 0; d < 6; d++) {
                if (!java.util.Arrays.equals(org.domi.furnace.server.light.LightTables.faceShape(carrier, d), org.domi.furnace.server.light.LightTables.faceShape(shown, d))) return "light occlusion";
            }
        }
        int cb = B.block(carrier), sb = B.block(shown);
        if (info.friction(cb) != info.friction(sb) || info.speedFactor(cb) != info.speedFactor(sb) || info.jumpFactor(cb) != info.jumpFactor(sb)) return "movement factors";
        if (B.isTag(carrier, "minecraft:climbable") != B.isTag(shown, "minecraft:climbable")) return "climbable";
        float shownHardness = info.destroyTime(sb);
        if ((hardness == -1.0F) != (shownHardness == -1.0F)) return "unbreakable on one side";
        if ((hardness == 0.0F) != (shownHardness == 0.0F)) return "instant break on one side";
        return null;
    }

    private static boolean overridesCollision(int state) {
        try {
            return BlockBehaviors.of(state).getClass().getMethod("getCollisionShape", int.class, BlockLevel.class, Pos.class, CollisionContext.class)
                    .getDeclaringClass() != BlockBehavior.class;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ 그냥 놓인 바닐라 블록의 보이는 상태

    @Override
    public synchronized void showVanillaAs(FurnacePlugin plugin, Map<BlockData, BlockData> looks) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(looks, "looks");
        var blocks = host.core().world().blockRegistry();
        BlockInfo info = BlockInfo.get();
        Map<Integer, Integer> add = new java.util.HashMap<>();
        for (var e : looks.entrySet()) {   // 모두 검사한 뒤에 바꾼다
            int from = ApiConvert.stateId(Objects.requireNonNull(e.getKey(), "state"), blocks), to = ApiConvert.stateId(Objects.requireNonNull(e.getValue(), "shown state"), blocks);
            Look other = vanilla.get(from);
            if (other != null && other.plugin() != plugin) throw new IllegalArgumentException(e.getKey() + " is already shown differently by " + other.plugin().name());
            String why = info.isAir(from) ? "air" : info.hasBlockEntity(from) ? "block entity"
                    : !Fluids.isEmpty(BlockBehaviors.of(from).getFluidState(from)) ? "fluid"
                    : from == to ? null : appearanceMismatch(from, to, info.destroyTime(B.block(from)));
            if (why != null) throw new IllegalArgumentException("cannot show " + e.getKey() + " as " + e.getValue() + ": " + why);
            Integer twice = add.put(from, to);
            if (twice != null && twice != to) throw new IllegalArgumentException(e.getKey() + " is given twice with different shown states");
        }
        add.forEach((from, to) -> {
            if (from.equals(to)) vanilla.remove(from);
            else vanilla.put(from, new Look(plugin, to));
        });
        applyVanillaLooks();
    }

    @Override
    public synchronized void clearVanillaLooks(FurnacePlugin plugin) {
        if (vanilla.values().removeIf(l -> l.plugin() == plugin)) applyVanillaLooks();
    }

    @Override
    public BlockData vanillaLook(BlockData state) {
        var blocks = host.core().world().blockRegistry();
        return ApiConvert.block(CustomBlockHooks.vanillaLook(ApiConvert.stateId(state, blocks)), blocks);
    }

    /** 표를 새로 끼우고, 보이는 상태가 달라진 칸을 다시 보낸다. */
    private void applyVanillaLooks() {
        int count = org.domi.furnace.server.block.Blocks.get().stateCount();
        int[] old = CustomBlockHooks.vanillaLooks(), now = null;
        if (!vanilla.isEmpty()) {
            now = new int[count];
            for (int i = 0; i < count; i++) now[i] = i;
            for (var e : vanilla.entrySet()) now[e.getKey()] = e.getValue().shown();
        }
        boolean[] changed = new boolean[count];
        boolean any = false;
        for (int i = 0; i < count; i++) any |= changed[i] = (old == null ? i : old[i]) != (now == null ? i : now[i]);
        if (!any) return;
        CustomBlockHooks.vanillaLooks(now);
        CustomBlockHooks.bumpEpoch();
        forEachLoaded((level, col, cx, cz) -> col.forEachBlock(s -> changed[s], (lx, y, lz) -> level.sendBlockUpdated(new Pos(cx << 4 | lx, y, cz << 4 | lz))));
    }

    @Override
    public Optional<CustomBlockType> type(String key) {
        Reg r = regs.get(Objects.requireNonNull(key, "key"));
        return r == null ? Optional.empty() : Optional.of(r.type());
    }

    @Override
    public Collection<CustomBlockType> types() {
        List<CustomBlockType> out = new ArrayList<>(regs.size());
        for (Reg r : regs.values()) out.add(r.type());
        return out;
    }

    /** 키의 블록을 놓는 서버 아이템 하나, 없으면 null. */
    ItemStack itemOf(String key) {
        Reg r = regs.get(key);
        return r == null ? null : r.item();
    }

    /** 놓는 아이템이 있는 종류의 키. */
    List<String> itemKeys() {
        List<String> out = new ArrayList<>();
        for (Reg r : regs.values()) if (r.item() != null) out.add(r.type().key());
        return out;
    }

    private Reg reg(CustomBlockType type) {
        Reg r = regs.get(Objects.requireNonNull(type, "type").key());
        if (r == null || r.type() != type) throw new IllegalArgumentException("custom block type is not registered: " + type.key());
        return r;
    }

    // ------------------------------------------------------------------ 놓기·찾기(공개 API)

    @Override
    public CompletableFuture<Boolean> place(World world, BlockPos pos, CustomBlockType type, org.domi.furnace.api.nbt.NbtCompound data, Player placer) {
        Reg r = reg(type);
        var w = handle(world).handle();
        return w.submitAtChunk(ChunkPos.ofBlock(pos.x(), pos.z()), region -> placeIn(region.level(), toPos(pos), r, data, placer));
    }

    @Override
    public boolean placeNow(World world, BlockPos pos, CustomBlockType type, org.domi.furnace.api.nbt.NbtCompound data, Player placer) {
        Reg r = reg(type);
        var region = handle(world).ownedRegion(pos, "placeNow");
        return region != null && placeIn(region.level(), toPos(pos), r, data, placer);
    }

    private boolean placeIn(ChunkLevel level, Pos pos, Reg r, org.domi.furnace.api.nbt.NbtCompound data, Player placer) {
        if (level.isOutsideBuildHeight(pos.y()) || !level.hasChunkAt(pos)) return false;
        var entry = new CustomBlockEntry(r.type().key(), data == null ? null : ApiNbt.toServer(data));
        if (!level.setCustomBlock(pos, r.carrier(), entry, BlockLevel.UPDATE_ALL)) return false;
        var h = new Handle(r, level, pos, entry, null);
        call(r, "placed", () -> r.type().behavior().placed(h, placer));
        return true;
    }

    @Override
    public Optional<CustomBlock> atNow(World world, BlockPos pos) {
        var region = handle(world).ownedRegion(pos, "atNow");
        if (region == null) return Optional.empty();
        var level = region.level();
        Pos p = toPos(pos);
        CustomBlockEntry e = level.customBlockAt(p);
        if (e == null) return Optional.empty();
        Reg r = regs.get(e.key());
        if (r == null || level.getBlockState(p) != r.carrier()) return Optional.empty();
        return Optional.of(new Handle(r, level, p, e, null));
    }

    @Override
    public Optional<String> keyAtNow(World world, BlockPos pos) {
        var region = handle(world).ownedRegion(pos, "keyAtNow");
        if (region == null) return Optional.empty();
        CustomBlockEntry e = region.level().customBlockAt(toPos(pos));
        return e == null ? Optional.empty() : Optional.of(e.key());
    }

    private WorldHandle handle(World world) {
        Objects.requireNonNull(world, "world");
        return world instanceof WorldHandle wh ? wh : host.worldHandle(world.dimension());
    }

    private static Pos toPos(BlockPos p) { return new Pos(p.x(), p.y(), p.z()); }

    // ------------------------------------------------------------------ 서버 입구

    @Override
    public boolean carrier(int state) {
        boolean[] t = carriers;
        return state >= 0 && state < t.length && t[state];
    }

    @Override
    public boolean anyAppearance() { return anyAppearance; }

    @Override
    public int appearance(CustomBlockEntry entry, int state) {
        Reg r = regs.get(entry.key());
        return r == null || r.carrier() != state ? -1 : r.appearance();
    }

    @Override
    public BlockBehavior behavior(CustomBlockEntry entry, int state) {
        Reg r = regs.get(entry.key());
        return r == null || r.carrier() != state ? null : new Bound(r, entry);
    }

    @Override
    public boolean removed(BlockLevel level, Pos pos, CustomBlockEntry entry, int oldState) {
        Reg r = regs.get(entry.key());
        if (r == null || r.carrier() != oldState) return false;
        var h = new Handle(r, level, pos, entry, null);
        call(r, "removed", () -> r.type().behavior().removed(h));
        // 바닐라 용기의 onRemove: 내용물 쏟기 → 비교기 갱신
        ItemStack[] left = null;
        if (entry.cell().entity() instanceof CustomContainerBlockEntity c) {
            if (c.lootTable != null) level.unpackContainerLoot(c);
            left = c.takeAll();
        } else if (entry.cell().stored() != null) {   // 지금 판의 종류에는 아이템 칸이 없지만 전에 담아 둔 것이 있다
            left = CustomContainerBlockEntity.storedItems(pos, oldState, entry.cell().stored());
        }
        if (left != null && (r.inventory() == null || r.inventory().dropOnRemove())) {
            for (ItemStack s : left) if (s != null && !s.isEmpty()) level.dropItemStack(pos.x(), pos.y(), pos.z(), s);
        }
        if (r.inventory() != null) level.updateNeighbourForOutputSignal(pos, B.block(oldState));
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(CustomBlockEntry entry, Pos pos, int state) {
        Reg r = regs.get(entry.key());
        if (r == null || r.carrier() != state || !r.hasEntity()) return null;
        var logic = new Logic(r);
        return r.inventory() != null ? new CustomContainerBlockEntity(pos, state, r.inventory().size(), logic) : new CustomTickingBlockEntity(pos, state, logic);
    }

    @Override
    public boolean current(CustomBlockEntry entry, CustomBlockLogic logic) { return logic instanceof Logic l && l.reg == regs.get(entry.key()); }

    @Override
    public void copied(BlockLevel level, Pos pos, CustomBlockEntry entry) {
        Reg r = regs.get(entry.key());
        if (r == null) return;
        var h = new Handle(r, level, pos, entry, null);
        call(r, "copied", () -> r.type().behavior().copied(h));
    }

    @Override
    public boolean playerStepOn(BlockLevel level, Pos pos, CustomBlockEntry entry, int state, org.domi.furnace.server.entity.Player player) {
        Reg r = regs.get(entry.key());
        if (r == null || r.carrier() != state) return false;
        var h = new Handle(r, level, pos, entry, null);
        var api = host.player(player);
        callTick(r, () -> r.type().behavior().stepOn(h, api));
        return true;
    }

    @Override
    public InteractionResult place(BlockLevel level, BlockActor actor, int hand, ItemStack stack, Hit hit) {
        String key = ItemBehaviorsImpl.customKey(stack);
        Reg r = key == null ? null : regs.get(key);
        if (r == null || r.item() == null) return null;
        return placeFromItem(r, new PlaceContext(level, actor, hand, stack, hit));
    }

    /** BlockItem.place 와 같은 차례: 놓을 자리 → 막힘·생존 → BlockPlaceEvent → 쓰기(표시 먼저) → placed → 발전 과제 → 소리 → 게임 이벤트 → 하나 줄이기. */
    private InteractionResult placeFromItem(Reg r, PlaceContext ctx) {
        if (!ctx.canPlace()) return InteractionResult.FAIL;
        BlockLevel level = ctx.level();
        Pos pos = ctx.clickedPos();
        BlockActor player = ctx.player();
        int s = r.carrier();
        var entry = new CustomBlockEntry(r.type().key(), null);
        var probe = new Handle(r, level, pos, entry, player);
        boolean survives = call(r, "canSurvive", () -> r.type().behavior().canSurvive(probe), true);
        if (!survives || !level.isUnobstructed(s, pos, player)) return InteractionResult.FAIL;
        if (player != null && !player.allowPlace(pos, s, ctx.hit().pos())) return InteractionResult.FAIL;
        if (!level.setCustomBlock(pos, s, entry, BlockLevel.UPDATE_ALL_IMMEDIATE)) return InteractionResult.FAIL;
        ItemStack stack = ctx.itemInHand();
        var h = new Handle(r, level, pos, entry, player);
        Player api = apiPlayer(player);
        call(r, "placed", () -> r.type().behavior().placed(h, api));
        if (player != null) player.trigger("minecraft:placed_block", pos, stack);
        int pb = B.block(s);
        BlockInfo info = BlockInfo.get();
        level.playSound(player, pos, info.placeSound(pb), "blocks", (info.soundVolume(pb) + 1.0F) / 2.0F, info.soundPitch(pb) * 0.8F);
        level.gameEvent("minecraft:block_place", pos, player, s);
        if (player != null && !player.instabuild()) {
            ItemStack cur = player.itemInHand(ctx.hand());
            player.setItemInHand(ctx.hand(), cur.withCount(cur.count() - 1));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void randomTicks(ChunkLevel level, ChunkColumn col, int x0, int z0, int randomTickSpeed) {
        if (!anyRandomTicking) return;
        col.forEachCustomBlock((lx, y, lz, e) -> {
            Reg r = regs.get(e.key());
            if (r == null || !r.type().spec().randomlyTicking()) return;
            Pos pos = new Pos(x0 + lx, y, z0 + lz);
            // 바닐라: 구역마다 randomTickSpeed 번 4096 칸 중 하나를 고른다 — 한 칸은 시도마다 1/4096(같은 틱에 두 번도 된다)
            var rnd = ThreadLocalRandom.current();
            for (int n = 0; n < randomTickSpeed; n++) {
                if (rnd.nextInt(4096) != 0) continue;
                CustomBlockEntry now = level.customBlockAt(pos);   // 앞 칸의 걸개가 데이터를 바꿨을 수 있다
                if (!e.samePlacement(now) || level.getBlockState(pos) != r.carrier()) return;
                var h = new Handle(r, level, pos, now, null);
                callTick(r, () -> r.type().behavior().randomTick(h));
            }
        });
    }

    // ------------------------------------------------------------------ 동작 부르기

    private void failed(Reg r, String where, Throwable t) {
        LoggerFactory.getLogger(CustomBlocksImpl.class).warn(Lang.t("plugin.custom-block-threw", r.plugin().name(), r.type().key(), where), t);
    }

    private void call(Reg r, String where, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | LinkageError e) {
            failed(r, where, e);
        }
    }

    private <T> T call(Reg r, String where, Supplier<T> body, T fallback) {
        try {
            T v = body.get();
            return v == null ? fallback : v;
        } catch (RuntimeException | LinkageError e) {
            failed(r, where, e);
            return fallback;
        }
    }

    /** 틱·디딤처럼 자주 불리는 걸개: 경고는 동작마다 한 번. */
    private void callTick(Reg r, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | LinkageError e) {
            if (tickFailed.add(r.type().behavior())) failed(r, "tick", e);
        }
    }

    /** {@link #callTick} 의 값 있는 판. */
    private <T> T callTick(Reg r, Supplier<T> body, T fallback) {
        try {
            return body.get();
        } catch (RuntimeException | LinkageError e) {
            if (tickFailed.add(r.type().behavior())) failed(r, "tick", e);
            return fallback;
        }
    }

    /** 블록 엔티티가 플러그인 동작에 묻는 입구. 등록이 빠졌으면(블록 엔티티를 내리기 전 짧은 틈) 아무것도 하지 않고 넣고 빼기를 막는다. */
    private final class Logic implements CustomBlockLogic {
        private final Reg reg;

        Logic(Reg reg) { this.reg = reg; }

        /** 그 칸의 손잡이, 등록이나 표시가 빠졌으면 null. */
        private Handle at(BlockLevel level, Pos pos) {
            if (regs.get(reg.type().key()) != reg) return null;
            CustomBlockEntry e = level.customBlockAt(pos);
            return e == null || !e.key().equals(reg.type().key()) ? null : new Handle(reg, level, pos, e, null);
        }

        @Override public boolean ticking() { return reg.type().spec().ticking(); }

        @Override
        public void blockTick(BlockLevel level, Pos pos) {
            var h = at(level, pos);
            if (h != null) callTick(reg, () -> reg.type().behavior().blockTick(h));
        }

        @Override
        public boolean canInsert(BlockLevel level, Pos pos, int slot, ItemStack stack, int face) {
            var h = at(level, pos);
            return h != null && callTick(reg, () -> reg.type().behavior().canInsert(h, slot, apiItem(stack), side(face)), false);
        }

        @Override
        public boolean canExtract(BlockLevel level, Pos pos, int slot, ItemStack stack, int face) {
            var h = at(level, pos);
            return h != null && callTick(reg, () -> reg.type().behavior().canExtract(h, slot, apiItem(stack), side(face)), false);
        }

        @Override
        public void inventoryChanged(BlockLevel level, Pos pos) {
            var h = at(level, pos);
            if (h != null) callTick(reg, () -> reg.type().behavior().inventoryChanged(h));
        }

        private static BlockFace side(int face) { return face == NO_FACE ? null : BlockFace.values()[face]; }

        @Override public String menuType() { return reg.inventory().shape().key(); }

        @Override public org.domi.furnace.api.text.Text title() { return reg.inventory().title(); }

        @Override public boolean openOnUse() { return reg.inventory().openOnUse(); }
    }

    private org.domi.furnace.api.item.ItemStack apiItem(ItemStack s) { return ApiConvert.item(s, host.core().world().itemRegistry()); }

    private Player apiPlayer(BlockActor actor) {
        return actor instanceof PlayerActor pa && pa.player() != null ? host.player(pa.player()) : null;
    }

    private org.domi.furnace.api.entity.Entity apiEntity(org.domi.furnace.server.entity.Entity e) {
        return e == null ? null : EntityHandle.of(host, e);
    }

    /** 드롭(동작이 정함). 예외면 없음. */
    private List<ItemStack> drops(Reg r, Handle h, BlockActor player, ItemStack tool, Float radius) {
        var items = host.core().world().itemRegistry();
        List<org.domi.furnace.api.item.ItemStack> api = call(r, "drops",
                () -> r.type().behavior().drops(h, apiPlayer(player), ApiConvert.item(tool == null ? ItemStack.EMPTY : tool, items), radius), List.of());
        if (api.isEmpty()) return List.of();
        List<ItemStack> out = new ArrayList<>(api.size());
        for (var s : api) if (s != null && !s.isEmpty()) out.add(ApiConvert.item(s, items));
        return out;
    }

    // ------------------------------------------------------------------ 손잡이

    /** 칸 하나의 손잡이. entry 는 마지막으로 본 표시 — 칸에 아직 같은 놓임의 표시가 있으면 살아 있다. actor 는 부수는·놓는 행위자(전리품 문맥), 없으면 null. */
    private final class Handle implements CustomBlock {
        private final Reg reg;
        private final BlockLevel level;
        private final Pos pos;
        private CustomBlockEntry entry;
        private final BlockActor actor;

        Handle(Reg reg, BlockLevel level, Pos pos, CustomBlockEntry entry, BlockActor actor) {
            this.reg = reg;
            this.level = level;
            this.pos = pos;
            this.entry = entry;
            this.actor = actor;
        }

        @Override public CustomBlockType type() { return reg.type(); }

        @Override public World world() { return host.worldHandle(level.dimension()); }

        @Override public BlockPos pos() { return new BlockPos(pos.x(), pos.y(), pos.z()); }

        @Override
        public org.domi.furnace.api.nbt.NbtCompound data() {
            isPresent();   // 다른 손잡이가 바꾼 데이터를 따라간다
            return ApiNbt.toApi(entry.data().copy());
        }

        @Override
        public void setData(org.domi.furnace.api.nbt.NbtCompound data) {
            if (!isPresent()) return;
            var next = entry.withData(data == null ? null : ApiNbt.toServer(data));
            if (level.setCustomBlock(pos, reg.carrier(), next, BlockLevel.UPDATE_ALL)) entry = next;
        }

        @Override
        public boolean isPresent() {
            CustomBlockEntry now = level.customBlockAt(pos);
            if (!entry.samePlacement(now)) return false;
            entry = now;
            return true;
        }

        /** 아이템 칸(블록이 빠진 뒤에도 쏟기 전까지 내용이 있다), 아직 놓이지 않았거나 등록이 빠졌으면 null. */
        private CustomContainerBlockEntity container(int slot) {
            CustomBlockInventory inv = reg.inventory();
            if (inv == null) throw new IllegalStateException("custom block type has no inventory: " + reg.type().key());
            Objects.checkIndex(slot, inv.size());
            return entry.cell().entity() instanceof CustomContainerBlockEntity c ? c : null;
        }

        @Override
        public org.domi.furnace.api.item.ItemStack item(int slot) {
            var c = container(slot);
            return apiItem(c == null ? ItemStack.EMPTY : c.items[slot]);
        }

        @Override
        public void setItem(int slot, org.domi.furnace.api.item.ItemStack stack) {
            var c = container(slot);
            if (c == null) return;
            c.items[slot] = stack == null || stack.isEmpty() ? ItemStack.EMPTY : ApiConvert.item(stack, host.core().world().itemRegistry());
            if (isPresent()) c.setChanged(level);
        }

        @Override
        public Optional<org.domi.furnace.api.inventory.Inventory> inventory() {
            return reg.inventory() == null || !isPresent() ? Optional.empty() : host.worldHandle(level.dimension()).inventoryAtNow(pos());
        }

        @Override
        public boolean openInventory(Player player) {
            if (!(Objects.requireNonNull(player, "player") instanceof PlayerHandle ph)) throw new IllegalArgumentException("not a server player: " + player);
            if (reg.inventory() == null || !isPresent()) return false;
            var inv = ph.handle().inventoryHost();
            if (inv == null) return false;
            inv.openContainerAt(pos.x(), pos.y(), pos.z());
            return true;
        }

        @Override
        public void scheduleTick(int delay) {
            if (isPresent()) level.scheduleTick(pos, B.block(reg.carrier()), delay);
        }

        @Override
        public boolean destroy(boolean drop) { return isPresent() && level.destroyBlock(pos, drop); }

        @Override
        public List<org.domi.furnace.api.item.ItemStack> defaultDrops(Player player, org.domi.furnace.api.item.ItemStack tool, Float explosionRadius) {
            var spec = reg.type().spec();
            var items = host.core().world().itemRegistry();
            if (spec.lootTable() != null) {
                ItemStack serverTool = tool == null ? ItemStack.EMPTY : ApiConvert.item(tool, items);
                List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>();
                for (ItemStack s : level.lootDrops(spec.lootTable(), reg.carrier(), pos, actor, serverTool, explosionRadius, null)) out.add(ApiConvert.item(s, items));
                return out;
            }
            if (reg.item() == null) return List.of();
            // 바닐라 블록 전리품 표의 survives_explosion 조건: 폭발이면 1/반경 확률로만 남는다(레벨 난수)
            if (explosionRadius != null && level.random().nextFloat() > 1.0F / explosionRadius) return List.of();
            return List.of(ApiConvert.item(reg.item(), items));
        }
    }

    // ------------------------------------------------------------------ 칸에 묶인 동작

    /**
     * 사용자 블록 칸 하나에 묶인 동작. 상호작용·이웃·틱·부수기·드롭은 플러그인 동작으로, 모양·충돌·유체·레드스톤은 바탕 상태의 바닐라 동작으로 넘긴다.
     * 부를 때마다 새로 만든다(칸이 빠진 뒤의 드롭도 그 표시의 데이터를 읽게).
     */
    private final class Bound extends BlockBehavior implements CustomBlockHooks.Bound {
        private final Reg reg;
        private final CustomBlockEntry entry;
        private final BlockBehavior vanilla;

        Bound(Reg reg, CustomBlockEntry entry) {
            super(B.block(reg.carrier()));
            this.reg = reg;
            this.entry = entry;
            this.vanilla = BlockBehaviors.of(reg.carrier());
        }

        private Handle handle(BlockLevel level, Pos pos, BlockActor actor) { return new Handle(reg, level, pos, entry, actor); }

        private CustomBlockBehavior behavior() { return reg.type().behavior(); }

        // ---- 놓기·이웃

        @Override public int getStateForPlacement(PlaceContext ctx) { return -1; }

        @Override public boolean canBeReplaced(int state, PlaceContext ctx) { return false; }

        @Override public boolean canBeReplaced(int state, int fluidType) { return false; }

        @Override
        public boolean canSurvive(int state, BlockLevel level, Pos pos) {
            var h = handle(level, pos, null);
            return call(reg, "canSurvive", () -> behavior().canSurvive(h), true);
        }

        @Override
        public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
            return canSurvive(state, level, pos) ? state : B.defaultState("minecraft:air");
        }

        @Override public void updateIndirectNeighbourShapes(int state, BlockLevel level, Pos pos, int flags, int recursionLeft) {}

        @Override
        public void neighborChanged(int state, BlockLevel level, Pos pos, int sourceBlock, org.domi.furnace.server.block.Orientation orientation, boolean moved) {
            neighborChangedFrom(state, level, pos, sourceBlock, orientation, moved, pos);
        }

        @Override
        public void neighborChangedFrom(int state, BlockLevel level, Pos pos, int sourceBlock, org.domi.furnace.server.block.Orientation orientation, boolean moved, Pos sourcePos) {
            var h = handle(level, pos, null);
            call(reg, "neighborChanged", () -> behavior().neighborChanged(h, new BlockPos(sourcePos.x(), sourcePos.y(), sourcePos.z())));
        }

        @Override public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {}

        @Override public void onRemove(int state, BlockLevel level, Pos pos, int newState, boolean moved) {}

        @Override public void setPlacedBy(BlockLevel level, Pos pos, int state, BlockActor placer, ItemStack stack) {}

        @Override public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(Pos pos, int state) { return null; }

        @Override public void onProjectileHit(BlockLevel level, int state, org.domi.furnace.server.entity.Projectile.Hit hit,
                                              org.domi.furnace.server.entity.Projectile projectile) {}

        // ---- 부수기·드롭

        private float hardness() {
            float h = reg.type().spec().hardness();
            return Float.isNaN(h) ? BlockInfo.get().destroyTime(B.block(reg.breakAs())) : h;
        }

        @Override
        public float getDestroyProgress(int state, BlockActor player, BlockLevel level, Pos pos) {
            float hardness = hardness();
            if (hardness == -1.0F) return 0.0F;
            int div = player.hasCorrectToolForDrops(reg.breakAs()) ? 30 : 100;
            return player.destroySpeed(reg.breakAs()) / hardness / (float) div;
        }

        @Override public boolean correctToolForDrops(BlockActor player, int state) { return player.hasCorrectToolForDrops(reg.breakAs()); }

        @Override
        public void playerDestroy(BlockLevel level, BlockActor player, Pos pos, int state, Object blockEntity, ItemStack tool, boolean includeDrops, boolean includeExp) {
            player.causeFoodExhaustion(0.005F);   // 바닐라 playerDestroy 의 허기(통계 mined 는 바탕 블록 것이라 올리지 않는다)
            if (includeDrops) for (ItemStack s : drops(reg, handle(level, pos, player), player, tool, null)) level.popResource(pos, s);
        }

        @Override
        public List<ItemStack> getDrops(int state, BlockLevel level, Pos pos, Object blockEntity, BlockActor entity, ItemStack tool, Float explosionRadius) {
            return drops(reg, handle(level, pos, entity), entity, tool, explosionRadius);
        }

        @Override public boolean dropFromExplosion() { return true; }

        @Override public void spawnAfterBreak(int state, BlockLevel level, Pos pos, ItemStack tool, boolean dropExperience) {}

        @Override public int expDrop(int state, BlockLevel level, Pos pos, ItemStack tool) { return 0; }

        @Override public void destroy(BlockLevel level, Pos pos, int state) {}

        @Override public void onExplosionHit(int state, BlockLevel level, Pos pos, org.domi.furnace.server.block.Explosion explosion) {}

        @Override public void wasExploded(BlockLevel level, Pos pos, org.domi.furnace.server.block.Explosion explosion) {}

        @Override public void handlePrecipitation(int state, BlockLevel level, Pos pos, String precipitation) {}

        // ---- 틱·상호작용

        @Override
        public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
            var h = handle(level, pos, null);
            callTick(reg, () -> behavior().tick(h));
        }

        @Override public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) {}

        @Override public boolean isRandomlyTicking(int state) { return false; }

        @Override
        public ItemInteractionResult useItemOn(ItemStack stack, int state, BlockLevel level, Pos pos, BlockActor player, int hand, Hit hit) {
            Player api = apiPlayer(player);
            if (api == null) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            boolean opens = reg.inventory() != null && reg.inventory().openOnUse();
            var items = host.core().world().itemRegistry();
            var ctx = new ItemUseContext(api, host.worldHandle(level.dimension()), ApiConvert.item(stack, items), hand == BlockActor.MAIN_HAND,
                    new BlockPos(pos.x(), pos.y(), pos.z()), BlockFace.values()[hit.face()]);
            var h = handle(level, pos, player);
            ItemUseResult r = call(reg, "use", () -> behavior().use(h, ctx), ItemUseResult.PASS);
            if (ctx.replacement() != null) player.setItemInHand(hand, ApiConvert.item(ctx.replacement(), items));
            return switch (r) {
                case PASS -> opens ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION   // 아이템 칸 열기(useWithoutItem)로
                        : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;   // 손에 든 아이템 사용으로
                case SUCCESS -> ItemInteractionResult.SUCCESS;
                case CONSUME -> ItemInteractionResult.CONSUME;
                case FAIL -> ItemInteractionResult.FAIL;
            };
        }

        @Override
        public InteractionResult useWithoutItem(int state, BlockLevel level, Pos pos, BlockActor player, Hit hit) {
            if (reg.inventory() == null || !reg.inventory().openOnUse() || !(level.getBlockEntity(pos) instanceof CustomContainerBlockEntity)) return InteractionResult.PASS;
            player.openContainer(pos);
            return InteractionResult.CONSUME;
        }

        @Override
        public void attack(int state, BlockLevel level, Pos pos, BlockActor player) {
            Player api = apiPlayer(player);
            if (api == null) return;
            var h = handle(level, pos, player);
            call(reg, "attack", () -> behavior().attack(h, api));
        }

        @Override public boolean triggerEvent(int state, BlockLevel level, Pos pos, int type, int data) { return false; }

        @Override
        public void stepOn(BlockLevel level, Pos pos, int state, org.domi.furnace.server.entity.Entity entity) {
            var e = apiEntity(entity);
            if (e == null) return;
            var h = handle(level, pos, null);
            callTick(reg, () -> behavior().stepOn(h, e));
        }

        @Override public void entityInside(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Entity entity) {}

        // ---- 비교기: 아이템 칸이 있으면 바닐라 용기처럼 찬 정도

        @Override public boolean hasAnalogOutputSignal(int state) { return reg.inventory() != null || vanilla.hasAnalogOutputSignal(state); }

        @Override
        public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos) {
            if (reg.inventory() == null) return vanilla.getAnalogOutputSignal(state, level, pos);
            return level.getBlockEntity(pos) instanceof CustomContainerBlockEntity c
                    ? org.domi.furnace.server.block.types.ChestBlock.redstoneSignalFromContainer(List.<ItemStack[]>of(c.items)) : 0;
        }

        // ---- 바탕 상태 그대로(상태만으로 정해지는 것)

        @Override public int getFluidState(int state) { return vanilla.getFluidState(state); }

        @Override public boolean isLiquidContainer(int state) { return false; }

        @Override public boolean canPlaceLiquid(BlockActor player, BlockLevel level, Pos pos, int state, int fluidType) { return false; }

        @Override public boolean placeLiquid(BlockLevel level, Pos pos, int state, int fluidState) { return false; }

        @Override public boolean isSignalSource(int state) { return vanilla.isSignalSource(state); }

        @Override public int getSignal(int state, BlockLevel level, Pos pos, int dir) { return vanilla.getSignal(state, level, pos, dir); }

        @Override public int getDirectSignal(int state, BlockLevel level, Pos pos, int dir) { return vanilla.getDirectSignal(state, level, pos, dir); }


        @Override public Shape getShape(int state, BlockLevel level, Pos pos) { return vanilla.getShape(state, level, pos); }

        @Override public Shape getVisualShape(int state, BlockLevel level, Pos pos, CollisionContext ctx) { return vanilla.getVisualShape(state, level, pos, ctx); }

        @Override public Shape getCollisionShape(int state, BlockLevel level, Pos pos, CollisionContext ctx) { return vanilla.getCollisionShape(state, level, pos, ctx); }

        @Override public boolean isFaceSturdy(int state, BlockLevel level, Pos pos, int dir, int supportType) { return vanilla.isFaceSturdy(state, level, pos, dir, supportType); }

        @Override public String toString() { return "CustomBlock(" + reg.type().key() + " on " + name() + ")"; }
    }
}
