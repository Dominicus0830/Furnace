// 구조물 템플릿 API 구현(W4/43번): 저장소·배치기·구조물 찾기는 구조물 블록·/place template·/locate 가 쓰는 것을 그대로 쓴다.
// 놓기·저장은 영역의 청크를 임시 티켓으로 붙잡아 모두 올린 뒤, 시작 청크를 가진 region 스레드에서 한 번에 한다.
package org.domi.furnace.server.plugin;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.structure.PlaceOptions;
import org.domi.furnace.api.structure.PlaceResult;
import org.domi.furnace.api.structure.SaveOptions;
import org.domi.furnace.api.structure.SaveResult;
import org.domi.furnace.api.structure.StructureLocation;
import org.domi.furnace.api.structure.StructureTemplateInfo;
import org.domi.furnace.api.structure.Structures;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.block.entity.StructureBlockEntity;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.LiveGrid;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.block.BlockShapes;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;
import org.domi.furnace.server.world.gen.structure.StructureRegistry;
import org.domi.furnace.server.world.gen.structure.template.BlockStateTable;
import org.domi.furnace.server.world.gen.structure.template.PlaceSettings;
import org.domi.furnace.server.world.gen.structure.template.Processor;
import org.domi.furnace.server.world.gen.structure.template.Processors;
import org.domi.furnace.server.world.gen.structure.template.StructureTemplate;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;
import org.domi.furnace.server.world.gen.structure.template.TemplatePlacer;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StructuresImpl implements Structures {

    private static final Logger log = LoggerFactory.getLogger(StructuresImpl.class);
    /** 구조물 블록과 같은 한 변 상한. */
    private static final int SAVE_MAX = StructureBlockEntity.MAX_SIZE;
    /** 영역의 청크가 한 region 에 모이기를 기다리는 시도 횟수와 간격(합쳐지기는 region 이 쉬는 동안 일어난다). */
    private static final int ATTEMPTS = 20;
    private static final long RETRY_DELAY_MS = 100;
    private static final int MAX_LOCATE_RADIUS = 100;

    private final PluginHost host;

    /** 찾기는 구조물 시작점을 여러 개 계산할 수 있어 틱 스레드 밖에서 한다(LocateCommand 와 같다). */
    private static final ExecutorService LOCATE = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "furnace-structure-locate");
        t.setDaemon(true);
        return t;
    });

    StructuresImpl(PluginHost host) { this.host = host; }

    private static World server(org.domi.furnace.api.world.World w) {
        Objects.requireNonNull(w, "world");
        if (w instanceof WorldHandle h) return h.handle();
        throw new IllegalArgumentException("not a world of this server: " + w);
    }

    private static TemplateManager manager(World w) {
        if (w.blockRegistry() == null || w.worldDir() == null) throw new IllegalStateException("a world without a block registry cannot use structure templates: " + w.dimension());
        return TemplateManager.forWorld(w.worldDir(), w.blockRegistry());
    }

    private static ResourceId idOf(String id) {
        Objects.requireNonNull(id, "id");
        return ResourceId.tryParse(id);
    }

    // ------------------------------------------------------------------ 저장소

    @Override
    public List<String> templates(org.domi.furnace.api.world.World world) {
        List<String> out = new ArrayList<>();
        for (ResourceId id : manager(server(world)).listTemplates()) out.add(id.toString());
        return out;
    }

    @Override
    public boolean hasTemplate(org.domi.furnace.api.world.World world, String id) {
        ResourceId r = idOf(id);
        return r != null && manager(server(world)).get(r).isPresent();
    }

    private Optional<StructureTemplate> template(org.domi.furnace.api.world.World world, String id) {
        ResourceId r = idOf(id);
        return r == null ? Optional.empty() : manager(server(world)).get(r);
    }

    private static StructureTemplateInfo info(TemplateManager mgr, ResourceId id, StructureTemplate t) {
        boolean onDisk;
        try {
            onDisk = Files.isRegularFile(mgr.pathOf(id));
        } catch (IllegalArgumentException e) {
            onDisk = false;
        }
        return new StructureTemplateInfo(id.toString(), t.sizeX, t.sizeY, t.sizeZ, t.palettes().size(),
                t.palettes().isEmpty() ? 0 : t.palettes().get(0).size(), t.entities().size(), t.author(), onDisk);
    }

    @Override
    public Optional<StructureTemplateInfo> templateInfo(org.domi.furnace.api.world.World world, String id) {
        ResourceId r = idOf(id);
        if (r == null) return Optional.empty();
        TemplateManager mgr = manager(server(world));
        return mgr.get(r).map(t -> info(mgr, r, t));
    }

    @Override
    public Optional<NbtCompound> exportTemplate(org.domi.furnace.api.world.World world, String id) {
        ResourceId r = idOf(id);
        if (r == null) return Optional.empty();
        TemplateManager mgr = manager(server(world));
        return mgr.get(r).map(t -> ApiNbt.toApi(t.toNbt(mgr.table())));
    }

    @Override
    public Optional<byte[]> exportTemplateFile(org.domi.furnace.api.world.World world, String id) {
        ResourceId r = idOf(id);
        if (r == null) return Optional.empty();
        TemplateManager mgr = manager(server(world));
        Optional<StructureTemplate> t = mgr.get(r);
        if (t.isEmpty()) return Optional.empty();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            NbtIo.writeGzip(out, t.get().toNbt(mgr.table()), "");
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return Optional.of(out.toByteArray());
    }

    @Override
    public boolean importTemplate(org.domi.furnace.api.world.World world, String id, NbtCompound nbt, boolean toDisk) {
        Objects.requireNonNull(nbt, "nbt");
        return define(world, id, ApiNbt.toServer(nbt), toDisk);
    }

    @Override
    public boolean importTemplateFile(org.domi.furnace.api.world.World world, String id, byte[] gzipNbt, boolean toDisk) {
        Objects.requireNonNull(gzipNbt, "gzipNbt");
        org.domi.furnace.server.net.io.nbt.NbtCompound root;
        try {
            root = NbtIo.readGzip(new ByteArrayInputStream(gzipNbt));
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("cannot read the gzip NBT: " + e, e);
        }
        return define(world, id, root, toDisk);
    }

    private boolean define(org.domi.furnace.api.world.World world, String id, org.domi.furnace.server.net.io.nbt.NbtCompound root, boolean toDisk) {
        ResourceId r = idOf(id);
        if (r == null) throw new IllegalArgumentException("invalid structure name: " + id);
        TemplateManager mgr = manager(server(world));
        mgr.define(r, root);
        return !toDisk || mgr.save(r);
    }

    @Override
    public boolean deleteTemplate(org.domi.furnace.api.world.World world, String id) {
        ResourceId r = idOf(id);
        if (r == null) return false;
        TemplateManager mgr = manager(server(world));
        boolean memory = mgr.hasInMemory(r);
        boolean file;
        try {
            file = mgr.deleteGenerated(r);
        } catch (IllegalArgumentException e) {
            return false;
        }
        mgr.remove(r);
        // 메모리에만 있던 것은 데이터 팩·내장에 같은 이름이 없을 때만 "지웠다" — 처음 읽어 메모리에 올라온 데이터 팩·내장 템플릿은 못 지운다
        boolean memoryOnly = memory && !file && mgr.get(r).isEmpty();
        return file || memoryOnly;
    }

    // ------------------------------------------------------------------ 영역 붙잡기·다시 시도

    /** 청크 범위(양 끝 포함). LiveGrid 가 정사각 격자라 {@link #radius()} 는 그 격자의 반경이다. */
    private record Cover(int minCx, int minCz, int maxCx, int maxCz) {
        int radius() {
            int cx = Math.floorDiv(minCx + maxCx, 2), cz = Math.floorDiv(minCz + maxCz, 2);
            return Math.max(Math.max(cx - minCx, maxCx - cx), Math.max(cz - minCz, maxCz - cz));
        }
    }

    /** 반복 시도의 결과: done 이 거짓이면 청크가 아직 한 region 에 모이지 못한 것이라 다시 한다. */
    private record Attempt<T>(boolean done, T value) {}

    /**
     * 영역을 임시 티켓(틱 없이 붙잡기만, 영역 직사각형 그대로)으로 올려 두고 body 를 시작 청크의 region 에서 돌린다. body 가 done=false 를
     * 돌려주면(청크가 다른 region 이거나 아직 합치는 중) 잠깐 뒤 다시 하고, 끝내 안 되면 exhausted 를 돌려준다. 티켓은 끝나면 놓는다.
     */
    private <T> CompletableFuture<T> withRegion(World w, Cover c, ChunkPos start, java.util.function.Function<RegionLevel, Attempt<T>> body, T exhausted) {
        CompletableFuture<Void> loaded = w.addPluginTicket(c.minCx, c.minCz, c.maxCx, c.maxCz, false);   // 던지지 않는다 — 실패는 Future 로
        CompletableFuture<T> result = loaded.thenCompose(v -> tryRegion(w, start, body, exhausted, ATTEMPTS));
        result.whenComplete((v, t) -> w.removePluginTicket(c.minCx, c.minCz, c.maxCx, c.maxCz, false));
        return RegionFuture.wrap(result);
    }

    private <T> CompletableFuture<T> tryRegion(World w, ChunkPos start, java.util.function.Function<RegionLevel, Attempt<T>> body, T exhausted, int left) {
        CompletableFuture<Attempt<T>> f = w.submitAtChunk(start, r -> body.apply(r.level()));
        return f.thenCompose(a -> {
            if (a.done()) return CompletableFuture.completedFuture(a.value());
            if (left <= 1) return CompletableFuture.completedFuture(exhausted);
            Supplier<CompletableFuture<T>> again = () -> tryRegion(w, start, body, exhausted, left - 1);
            return CompletableFuture.supplyAsync(again, CompletableFuture.delayedExecutor(RETRY_DELAY_MS, TimeUnit.MILLISECONDS)).thenCompose(x -> x);
        });
    }

    private static boolean allOwned(RegionLevel level, int minCx, int minCz, int maxCx, int maxCz) {
        for (int cx = minCx; cx <= maxCx; cx++) for (int cz = minCz; cz <= maxCz; cz++) if (level.listenerChunk(cx, cz) == null) return false;
        return true;
    }

    // ------------------------------------------------------------------ 놓기

    @Override
    public CompletableFuture<PlaceResult> place(org.domi.furnace.api.world.World world, String id, BlockPos origin, PlaceOptions options) {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(options, "options");
        World w = server(world);
        ResourceId rid = idOf(id);
        if (rid == null) return CompletableFuture.completedFuture(new PlaceResult(PlaceResult.Status.TEMPLATE_NOT_FOUND, null, null));
        if (outOfCoordinates(origin)) return CompletableFuture.completedFuture(new PlaceResult(PlaceResult.Status.OUT_OF_WORLD, null, null));
        TemplateManager mgr = manager(w);
        // 템플릿 읽기는 파일 입출력이라 부른 스레드(region 일 수 있다)가 아니라 비동기 실행기에서
        return RegionFuture.wrap(CompletableFuture.supplyAsync(() -> mgr.get(rid), host.asyncExecutor()).thenCompose(opt -> {
            if (opt.isEmpty()) return CompletableFuture.completedFuture(new PlaceResult(PlaceResult.Status.TEMPLATE_NOT_FOUND, null, null));
            return placeTemplate(w, mgr, opt.get(), origin, options);
        }));
    }

    private CompletableFuture<PlaceResult> placeTemplate(World w, TemplateManager mgr, StructureTemplate whole, BlockPos origin, PlaceOptions o) {
        StructureTemplate t = whole;
        if (o.palette() >= 0) {
            if (o.palette() >= whole.palettes().size()) return CompletableFuture.completedFuture(new PlaceResult(PlaceResult.Status.INVALID_PALETTE, null, null));
            t = whole.onlyPalette(o.palette());
        }
        if (t.sizeX < 1 || t.sizeY < 1 || t.sizeZ < 1 || t.palettes().isEmpty()) {
            return CompletableFuture.completedFuture(new PlaceResult(PlaceResult.Status.EMPTY_TEMPLATE, null, null));
        }
        final StructureTemplate tpl = t;
        int rotation = o.rotation().ordinal(), mirror = o.mirror().ordinal();   // 열거 순서가 BlockStateTable 번호와 같다(NONE, CW90, CW180, CCW90 / NONE, LEFT_RIGHT, FRONT_BACK)
        int ox = origin.x(), oy = origin.y(), oz = origin.z();
        int[] bb = tpl.boundingBox(ox, oy, oz, rotation, 0, 0, mirror);
        if (bb[1] < w.dimensionType().minY() || bb[4] >= w.dimensionType().maxY()) {
            return CompletableFuture.completedFuture(new PlaceResult(PlaceResult.Status.OUT_OF_WORLD, null, null));
        }
        // 가장자리 블록의 모양 갱신이 영역 바로 바깥 한 칸을 읽으므로, 그 칸의 청크까지 올라와 있어야 한다(바닐라는 그 자리에서 불러온다)
        int minCx = Math.min(ox >> 4, (bb[0] - 1) >> 4), minCz = Math.min(oz >> 4, (bb[2] - 1) >> 4);
        int maxCx = Math.max(ox >> 4, (bb[3] + 1) >> 4), maxCz = Math.max(oz >> 4, (bb[5] + 1) >> 4);
        Cover cover = new Cover(minCx, minCz, maxCx, maxCz);
        if (cover.radius() > LiveGrid.MAX_GRID_RADIUS) return CompletableFuture.completedFuture(new PlaceResult(PlaceResult.Status.TOO_LARGE, null, null));
        PlaceResult notLoaded = new PlaceResult(PlaceResult.Status.NOT_LOADED, null, null);
        BlockPos min = new BlockPos(bb[0], bb[1], bb[2]), max = new BlockPos(bb[3], bb[4], bb[5]);
        return withRegion(w, cover, new ChunkPos(ox >> 4, oz >> 4), level -> {
            if (!allOwned(level, minCx, minCz, maxCx, maxCz)) return new Attempt<>(false, notLoaded);
            PlaceSettings st = new PlaceSettings();
            st.mirror = mirror;
            st.rotation = rotation;
            st.ignoreEntities = !o.includeEntities();
            if (o.integrity() < 1.0F) {
                st.processors.clear();
                st.processors.add(new Processors.BlockRot(null, o.integrity()));
                st.random = random(o.seed());
            }
            try {
                LiveGrid grid = LiveGrid.covering(level, minCx, minCz, maxCx, maxCz, host.core().seedOf(w));
                BlockShapes shapes = BlockShapes.of(mgr.registry());
                BlockStateTable table = mgr.table();
                boolean ok = TemplatePlacer.placeInWorld(tpl, grid.view, shapes, table, new Processor.Ctx(grid.view, table),
                        ox, oy, oz, ox, oy, oz, st, random(o.seed()), 2);
                if (!ok) return new Attempt<>(true, new PlaceResult(PlaceResult.Status.FAILED, null, null));
                grid.checkComplete();
                grid.commit(2);
                return new Attempt<>(true, new PlaceResult(PlaceResult.Status.PLACED, min, max));
            } catch (LiveGrid.GridException e) {
                return new Attempt<>(true, new PlaceResult(e.tooLarge ? PlaceResult.Status.TOO_LARGE : PlaceResult.Status.FAILED, null, null));
            }
        }, notLoaded);
    }

    /** StructureBlockEntity.createRandom: 0 이면 지금 시각. */
    private static LegacyRandom random(long seed) { return StructureBlockEntity.createRandom(seed); }

    // ------------------------------------------------------------------ 저장

    @Override
    public CompletableFuture<SaveResult> save(org.domi.furnace.api.world.World world, String id, BlockPos min, int sizeX, int sizeY, int sizeZ, SaveOptions options) {
        Objects.requireNonNull(min, "min");
        Objects.requireNonNull(options, "options");
        World w = server(world);
        ResourceId rid = idOf(id);
        TemplateManager mgr = manager(w);
        if (rid == null) return CompletableFuture.completedFuture(new SaveResult(SaveResult.Status.INVALID_NAME, null));
        try {
            mgr.pathOf(rid);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(new SaveResult(SaveResult.Status.INVALID_NAME, null));
        }
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1 || sizeX > SAVE_MAX || sizeY > SAVE_MAX || sizeZ > SAVE_MAX) {
            return CompletableFuture.completedFuture(new SaveResult(SaveResult.Status.INVALID_SIZE, null));
        }
        int ox = min.x(), oy = min.y(), oz = min.z();
        if (outOfCoordinates(min) || oy < w.dimensionType().minY() || oy + sizeY - 1 >= w.dimensionType().maxY()) {
            return CompletableFuture.completedFuture(new SaveResult(SaveResult.Status.OUT_OF_WORLD, null));
        }
        int minCx = ox >> 4, minCz = oz >> 4, maxCx = (ox + sizeX - 1) >> 4, maxCz = (oz + sizeZ - 1) >> 4;
        Cover cover = new Cover(minCx, minCz, maxCx, maxCz);
        // 본문은 채운 템플릿을 region 밖으로 내보낸다(null = 청크가 한 region 에 모이지 못했다) — 저장소 갈아 끼우기·파일 쓰기·요약은 비동기 실행기에서
        return withRegion(w, cover, new ChunkPos(minCx, minCz), level -> {
            if (!allOwned(level, minCx, minCz, maxCx, maxCz)) return new Attempt<StructureTemplate>(false, null);
            StructureTemplate t = StructureBlockEntity.fillFromWorld(level, mgr.table(), ox, oy, oz, sizeX, sizeY, sizeZ, options.includeEntities());
            return t == null ? new Attempt<StructureTemplate>(false, null) : new Attempt<>(true, t);
        }, null).thenComposeAsync(t -> {
            if (t == null) return CompletableFuture.completedFuture(new SaveResult(SaveResult.Status.NOT_LOADED, null));
            t.author(options.author());
            mgr.put(rid, t);
            boolean ok = !options.toDisk() || mgr.save(rid);
            return CompletableFuture.completedFuture(new SaveResult(ok ? SaveResult.Status.SAVED : SaveResult.Status.WRITE_FAILED, info(mgr, rid, t)));
        }, host.asyncExecutor());
    }

    // ------------------------------------------------------------------ 떼어 낸 템플릿(Bukkit StructureManager·Structure)

    private static TemplateManager managerOf(org.domi.furnace.api.world.World world) { return manager(server(world)); }

    /** 이름 → 저장소 키. 올바르지 않으면 IllegalArgumentException(Paper 는 NamespacedKey 라 늘 올바르다). */
    private static ResourceId key(String id) {
        ResourceId r = idOf(id);
        if (r == null) throw new IllegalArgumentException("invalid structure name: " + id);
        return r;
    }

    private static Optional<org.domi.furnace.api.structure.Template> ref(Optional<StructureTemplate> t, TemplateManager mgr) {
        return t == null ? Optional.empty() : t.map(v -> new TemplateRef(v, mgr));
    }

    /** 서버 기본 월드(첫 월드)의 저장소 — 떼어 낸 템플릿의 블록 이름 표. */
    private TemplateManager defaultManager() { return manager(host.core().world()); }

    @Override
    public org.domi.furnace.api.structure.Template newTemplate() { return new TemplateRef(StructureTemplate.empty(), defaultManager()); }

    @Override
    public org.domi.furnace.api.structure.Template readTemplate(NbtCompound nbt) {
        Objects.requireNonNull(nbt, "nbt");
        TemplateManager mgr = defaultManager();
        try {
            return new TemplateRef(mgr.readDetached(ApiNbt.toServer(nbt)), mgr);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("cannot read the structure NBT: " + e, e);
        }
    }

    @Override
    public java.util.Map<String, org.domi.furnace.api.structure.Template> registeredTemplates(org.domi.furnace.api.world.World world) {
        TemplateManager mgr = managerOf(world);
        java.util.Map<String, org.domi.furnace.api.structure.Template> out = new java.util.LinkedHashMap<>();
        mgr.loaded().forEach((id, t) -> out.put(id.toString(), new TemplateRef(t, mgr)));
        return out;
    }

    @Override
    public Optional<org.domi.furnace.api.structure.Template> registeredTemplate(org.domi.furnace.api.world.World world, String id) {
        TemplateManager mgr = managerOf(world);
        return ref(mgr.entry(key(id)), mgr);
    }

    @Override
    public Optional<org.domi.furnace.api.structure.Template> loadTemplate(org.domi.furnace.api.world.World world, String id, boolean register) {
        TemplateManager mgr = managerOf(world);
        ResourceId r = key(id);
        Optional<StructureTemplate> t = mgr.entry(r);
        if (t == null || t.isEmpty()) t = mgr.loadUncached(r);   // Paper: 저장소 → generated → 리소스(저장소의 "없음"은 다시 찾는다)
        if (register) mgr.putEntry(r, t);
        return ref(t, mgr);
    }

    @Override
    public Optional<org.domi.furnace.api.structure.Template> registerTemplate(org.domi.furnace.api.world.World world, String id, org.domi.furnace.api.structure.Template template) {
        StructureTemplate t = TemplateRef.unwrap(template);
        TemplateManager mgr = managerOf(world);
        return ref(mgr.putEntry(key(id), Optional.of(t)), mgr);
    }

    @Override
    public Optional<org.domi.furnace.api.structure.Template> unregisterTemplate(org.domi.furnace.api.world.World world, String id) {
        TemplateManager mgr = managerOf(world);
        return ref(mgr.removeEntry(key(id)), mgr);
    }

    @Override
    public boolean saveTemplate(org.domi.furnace.api.world.World world, String id) { return managerOf(world).save(key(id)); }

    @Override
    public java.nio.file.Path templateFile(org.domi.furnace.api.world.World world, String id) { return managerOf(world).pathOf(key(id)); }

    /**
     * 청크 범위를 모두 가진 region 레벨 — 지금 스레드가 그 소유 스레드여야 한다(전역 빌림 구간·region 스레드면 빌린다).
     * 안 올라온 청크·여러 region 이면 IllegalStateException, 소유하지 못하면 ThreadOwnershipException.
     */
    private static RegionLevel ownedLevel(World w, int minCx, int minCz, int maxCx, int maxCz, String what) {
        RegionLevel level = null;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!w.isChunkLoaded(cx, cz)) {
                    throw new IllegalStateException(what + ": chunk " + cx + ", " + cz + " (" + w.dimension() + ") is not loaded (Furnace does not load chunks synchronously)");
                }
                if (!org.domi.furnace.server.world.RegionBorrow.claimChunk(w, cx, cz)) {
                    throw new org.domi.furnace.api.concurrent.ThreadOwnershipException(what + " can only be called on the thread that owns chunk " + cx + ", " + cz
                            + " (current thread: " + Thread.currentThread().getName() + ")");
                }
                var r = w.regionizer().ownerOf(cx, cz);
                RegionLevel l = r == null ? null : r.level();
                if (l == null) throw new IllegalStateException(what + ": chunk " + cx + ", " + cz + " (" + w.dimension() + ") is not loaded");
                if (level == null) level = l;
                else if (level != l) throw new IllegalStateException(what + ": the area spans more than one region - load the chunks between them first so they merge");
            }
        }
        return level;
    }

    @Override
    public void fillTemplateNow(org.domi.furnace.api.structure.Template template, org.domi.furnace.api.world.World world, BlockPos min,
                                int sizeX, int sizeY, int sizeZ, boolean includeEntities) {
        StructureTemplate t = TemplateRef.unwrap(template);
        Objects.requireNonNull(min, "min");
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1) throw new IllegalArgumentException("Size must be at least 1x1x1 but was " + sizeX + "x" + sizeY + "x" + sizeZ);
        World w = server(world);
        if (outOfCoordinates(min) || outOfCoordinates(new BlockPos(min.x() + sizeX - 1, 0, min.z() + sizeZ - 1))) {
            throw new IllegalStateException("Structure#fill: the area is outside the world border coordinates");
        }
        TemplateManager mgr = manager(w);
        RegionLevel level = ownedLevel(w, min.x() >> 4, min.z() >> 4, (min.x() + sizeX - 1) >> 4, (min.z() + sizeZ - 1) >> 4, "Structure#fill");
        StructureTemplate filled = StructureBlockEntity.fillFromWorld(level, mgr.table(), min.x(), min.y(), min.z(), sizeX, sizeY, sizeZ, includeEntities);
        if (filled == null) throw new IllegalStateException("Structure#fill: a chunk of the area is not loaded");
        t.fillWith(filled);
    }

    @Override
    public boolean placeTemplateNow(org.domi.furnace.api.structure.Template template, org.domi.furnace.api.world.World world, BlockPos origin,
                                    PlaceOptions o, java.util.Random random, org.domi.furnace.api.structure.TemplateTransform transform) {
        StructureTemplate t = TemplateRef.unwrap(template);
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(o, "options");
        Objects.requireNonNull(random, "random");
        if (t.palettes().isEmpty()) return false;   // 바닐라 placeInWorld 의 첫 검사(팔레트 번호 검사보다 먼저)
        World w = server(world);
        int ox = origin.x(), oy = origin.y(), oz = origin.z();
        int[] bb = t.boundingBox(ox, oy, oz, o.rotation().ordinal(), 0, 0, o.mirror().ordinal());
        if (outOfCoordinates(origin) || outOfCoordinates(new BlockPos(bb[3], 0, bb[5])) || outOfCoordinates(new BlockPos(bb[0], 0, bb[2]))) {
            throw new IllegalStateException("Structure#place: the area is outside the world border coordinates");
        }
        int minCx = Math.min(ox >> 4, (bb[0] - 1) >> 4), minCz = Math.min(oz >> 4, (bb[2] - 1) >> 4);
        int maxCx = Math.max(ox >> 4, (bb[3] + 1) >> 4), maxCz = Math.max(oz >> 4, (bb[5] + 1) >> 4);
        if (transform != null) {   // 변형기가 받는 영역(Paper LimitedRegion: 원점 청크 둘레)도 격자에 든다
            minCx = Math.min(minCx, (ox >> 4) - 2);
            minCz = Math.min(minCz, (oz >> 4) - 2);
            maxCx = Math.max(maxCx, (ox >> 4) + 2);
            maxCz = Math.max(maxCz, (oz >> 4) + 2);
        }
        if (new Cover(minCx, minCz, maxCx, maxCz).radius() > LiveGrid.MAX_GRID_RADIUS) {
            throw new IllegalStateException("Structure#place: the structure is too large to place at once (at most " + (2 * LiveGrid.MAX_GRID_RADIUS + 1) + " chunks across)");
        }
        RegionLevel level = ownedLevel(w, minCx, minCz, maxCx, maxCz, "Structure#place");
        org.domi.furnace.server.world.gen.carver.LegacyRandom rs = new JavaRandomSource(random);
        TemplateManager mgr = manager(w);
        LiveGrid grid = LiveGrid.covering(level, minCx, minCz, maxCx, maxCz, host.core().seedOf(w));
        org.domi.furnace.api.worldgen.DecorationRegion region = null;
        if (transform != null) {
            grid.mobsWith(rs);   // 변형기가 영역에 몹을 소환할 수 있게(Paper CraftLimitedRegion#spawn)
            region = org.domi.furnace.server.world.gen.GenHooks.regionOver(grid.view, ox >> 4, oz >> 4, w.dimension(), host.core().seedOf(w), mgr.registry(),
                    host.core().registries().entries("minecraft:worldgen/biome"));
        }
        boolean ok = place(t, grid.view, mgr, origin, o, rs, transform, region);
        if (!ok) return false;
        try {
            grid.checkComplete();
        } catch (LiveGrid.GridException e) {
            throw new IllegalStateException("Structure#place: the structure touched a chunk that is not loaded", e);
        }
        grid.commit(2);
        return true;
    }

    @Override
    public boolean placeTemplateInto(org.domi.furnace.api.structure.Template template, org.domi.furnace.api.worldgen.DecorationRegion target, BlockPos origin,
                                     PlaceOptions o, java.util.Random random, org.domi.furnace.api.structure.TemplateTransform transform) {
        StructureTemplate t = TemplateRef.unwrap(template);
        Objects.requireNonNull(target, "region");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(o, "options");
        Objects.requireNonNull(random, "random");
        org.domi.furnace.server.world.gen.feature.FeatureWorldView view = org.domi.furnace.server.world.gen.GenHooks.viewOf(target);
        if (view == null) throw new IllegalArgumentException("not a generation region of this server: " + target);
        if (t.palettes().isEmpty()) return false;
        TemplateManager mgr = manager(server(host.world(target.world())));
        org.domi.furnace.server.world.gen.carver.LegacyRandom rs = new JavaRandomSource(random);
        org.domi.furnace.api.worldgen.DecorationRegion region = transform == null ? null
                : org.domi.furnace.server.world.gen.GenHooks.regionOver(view, origin.x() >> 4, origin.z() >> 4, target.world(), target.seed(), mgr.registry(),
                        host.core().registries().entries("minecraft:worldgen/biome"));
        return place(t, view, mgr, origin, o, rs, transform, region);
    }

    /**
     * Paper CraftStructure#place 의 배치: 같은 난수가 설정 난수(팔레트·완전성)와 배치 난수(상자 전리품 시드)를 겸하고, 완전성 프로세서는 1 이어도 걸린다(flag 2).
     * 변형기가 있으면 Paper CraftStructureTransformer 처럼 칸·엔티티마다 부르고, 끝나면 영역을 닫는다(discard).
     */
    private static boolean place(StructureTemplate t, org.domi.furnace.server.world.gen.feature.FeatureWorldView view, TemplateManager mgr, BlockPos origin,
                                 PlaceOptions o, org.domi.furnace.server.world.gen.carver.LegacyRandom rs,
                                 org.domi.furnace.api.structure.TemplateTransform transform, org.domi.furnace.api.worldgen.DecorationRegion region) {
        PlaceSettings st = new PlaceSettings();
        st.mirror = o.mirror().ordinal();
        st.rotation = o.rotation().ordinal();
        st.ignoreEntities = !o.includeEntities();
        st.processors.add(new Processors.BlockRot(null, o.integrity()));
        st.random = rs;
        st.palette = o.palette();
        if (transform != null) st.hook = new TransformHook(transform, region, mgr.registry());
        BlockStateTable table = mgr.table();
        int ox = origin.x(), oy = origin.y(), oz = origin.z();
        try {
            boolean ok = TemplatePlacer.placeInWorld(t, view, BlockShapes.of(mgr.registry()), table, new Processor.Ctx(view, table), ox, oy, oz, ox, oy, oz, st, rs, 2);
            if (transform != null) transform.finish(region);
            return ok;
        } finally {
            if (region != null) org.domi.furnace.server.world.gen.GenHooks.close(region);
        }
    }

    /** API 변형기를 배치기 갈고리로. */
    private record TransformHook(org.domi.furnace.api.structure.TemplateTransform transform, org.domi.furnace.api.worldgen.DecorationRegion region,
                                 org.domi.furnace.server.world.BlockRegistry registry) implements org.domi.furnace.server.world.gen.structure.template.PlaceHook {

        @Override public boolean transformsBlocks() { return transform.transformsBlocks(); }

        @Override
        public StructureTemplate.BlockInfo block(StructureTemplate.BlockInfo c) {
            var in = new org.domi.furnace.api.structure.TemplateBlock(c.x(), c.y(), c.z(), ApiConvert.block(c.state(), registry), c.nbt() == null ? null : ApiNbt.toApi(c.nbt()));
            var out = Objects.requireNonNull(transform.block(region, in), "BlockState can't be null");
            return new StructureTemplate.BlockInfo(c.x(), c.y(), c.z(), ApiConvert.stateId(out.data(), registry), out.nbt() == null ? null : ApiNbt.toServer(out.nbt()));
        }

        @Override
        public org.domi.furnace.server.net.io.nbt.NbtCompound entity(org.domi.furnace.server.net.io.nbt.NbtCompound entity) {
            NbtCompound out = transform.entity(region, ApiNbt.toApi(entity));
            return out == null ? null : ApiNbt.toServer(out);
        }
    }

    /** 바닐라 월드 경계(±30,000,000) 밖 좌표 — 청크 계산이 넘치지 않게 먼저 거른다. */
    private static boolean outOfCoordinates(BlockPos p) {
        final int lim = 30_000_000;
        return Math.abs(p.x()) > lim || Math.abs(p.z()) > lim;
    }

    // ------------------------------------------------------------------ 찾기

    @Override
    public List<String> structureIds() { return new ArrayList<>(new TreeSet<>(StructureRegistry.structureJsons().keySet())); }

    /** 구조물 id 와 '#태그' 를 구조물 id 목록으로. 모르면 IllegalArgumentException. */
    private static List<String> resolve(Collection<String> structures) {
        if (structures.isEmpty()) throw new IllegalArgumentException("structures is empty");
        List<String> out = new ArrayList<>();
        for (String s : structures) {
            Objects.requireNonNull(s, "structure");
            boolean tag = s.startsWith("#");
            String raw = tag ? s.substring(1) : s;
            ResourceId id = ResourceId.tryParse(raw);
            if (id == null) throw new IllegalArgumentException("invalid structure name: " + s);
            if (tag) {
                List<String> members = StructureRegistry.structureTag(id.toString());
                if (members == null || members.isEmpty()) throw new IllegalArgumentException("unknown structure tag: " + s);
                out.addAll(members);
            } else {
                if (!StructureRegistry.structureJsons().containsKey(id.toString())) throw new IllegalArgumentException("unknown structure: " + s);
                out.add(id.toString());
            }
        }
        return out;
    }

    @Override
    public CompletableFuture<Optional<StructureLocation>> locate(org.domi.furnace.api.world.World world, Collection<String> structures, BlockPos from, int radius) {
        Objects.requireNonNull(from, "from");
        World w = server(world);
        List<String> ids = resolve(structures);
        int r = Math.max(1, Math.min(MAX_LOCATE_RADIUS, radius));
        NoiseWorldSource gen = NoiseWorldSource.of(w.worldSource());
        if (gen == null) return CompletableFuture.completedFuture(Optional.empty());
        return RegionFuture.wrap(CompletableFuture.supplyAsync(() -> {
            try {
                var f = gen.structureLocator().findNearest(ids, from.x(), from.y(), from.z(), r);
                return f == null ? Optional.<StructureLocation>empty() : Optional.of(new StructureLocation(f.structureId(), f.x(), f.y(), f.z()));
            } catch (RuntimeException e) {
                log.warn(Lang.t("structures.find-failed"), e);
                throw e;
            }
        }, LOCATE));
    }
}
