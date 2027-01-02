// 바닐라 TestInstanceBlockEntity: 시험 한 칸의 상태(시험 이름·크기·회전·진행·오류)와 구조물 놓기·울타리·저장.
// 저장 키 data { test?, size, rotation, ignore_entities, status, error_message? }. 구조물은 이 블록에서 (0,1,1) 떨어진 곳에 놓인다.
// Furnace 차이: 바닐라는 청크를 그 자리에서 올리지만 여기서는 붙잡고(setChunkForced) 한 region 에 모일 때까지 기다린 뒤 놓는다.
package org.domi.furnace.server.block.entity;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.command.EntityOps;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.gametest.TestDefinitions;
import org.domi.furnace.server.gametest.TestRegistry;
import org.domi.furnace.server.item.Codecs;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.LiveGrid;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.block.BlockShapes;
import org.domi.furnace.server.world.gen.carver.LegacyRandom;
import org.domi.furnace.server.world.gen.structure.template.BlockStateTable;
import org.domi.furnace.server.world.gen.structure.template.PlaceSettings;
import org.domi.furnace.server.world.gen.structure.template.Processor;
import org.domi.furnace.server.world.gen.structure.template.StructureTemplate;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;
import org.domi.furnace.server.world.gen.structure.template.TemplatePlacer;

@VanillaPort("net.minecraft.world.level.block.entity.TestInstanceBlockEntity")
public class TestInstanceBlockEntity extends BlockEntity {

    public enum Status {
        CLEARED("cleared"), RUNNING("running"), FINISHED("finished");

        public final String stateName;

        Status(String stateName) { this.stateName = stateName; }

        static Status byStateName(String n) {
            for (Status s : values()) if (s.stateName.equals(n)) return s;
            return CLEARED;
        }

        /** 패킷의 번호. 범위 밖은 0. */
        public static Status byId(int id) { return id >= 0 && id < values().length ? values()[id] : CLEARED; }
    }

    /** Rotation 의 직렬화 이름 — 번호는 BlockStateTable.ROT_* 와 같다. */
    public static final String[] ROTATION_NAMES = {"none", "clockwise_90", "180", "counterclockwise_90"};

    /** 블록의 상태 전체. test 는 시험 id(없으면 null), error 는 없으면 null. */
    public record Data(String test, int sizeX, int sizeY, int sizeZ, int rotation, boolean ignoreEntities, Status status, Text error) {
        public static final Data EMPTY = new Data(null, 0, 0, 0, BlockStateTable.ROT_NONE, false, Status.CLEARED, null);

        public Data withStatus(Status s) { return new Data(test, sizeX, sizeY, sizeZ, rotation, ignoreEntities, s, null); }

        public Data withError(Text e) { return new Data(test, sizeX, sizeY, sizeZ, rotation, ignoreEntities, Status.FINISHED, e); }

        public Data withSize(int x, int y, int z) { return new Data(test, x, y, z, rotation, ignoreEntities, status, error); }
    }

    private static final int BARRIER = B.id("barrier"), TEST_INSTANCE_BLOCK = B.id("test_instance_block"), AIR = B.id("air");
    private static final Text INVALID_TEST_NAME = Text.translatable("test_instance_block.invalid_test");

    private Data data = Data.EMPTY;

    public TestInstanceBlockEntity(Pos pos, int state) {
        super("minecraft:test_instance_block", pos, state);
    }

    @Override
    public boolean isValid(int state) { return B.block(state) == TEST_INSTANCE_BLOCK; }

    @Override
    public boolean hasUpdatePacket() { return true; }

    @Override
    public NbtCompound updateTag() { return saveCustomOnly(); }

    @Override
    public boolean onlyOpCanSetNbt() { return true; }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        NbtCompound d = new NbtCompound();
        if (data.test() != null) d.putString("test", data.test());
        d.putIntArray("size", new int[] {data.sizeX(), data.sizeY(), data.sizeZ()});
        d.putString("rotation", ROTATION_NAMES[data.rotation()]);
        d.putBoolean("ignore_entities", data.ignoreEntities());
        d.putString("status", data.status().stateName);
        if (data.error() != null) d.put("error_message", Codecs.textNbt(data.error()));
        tag.putCompound("data", d);
    }

    @Override
    public void load(NbtCompound tag) {
        NbtCompound d = tag.getCompound("data");
        if (!tag.contains("data")) return;
        int[] size = d.getIntArray("size");
        if (size.length != 3) return;
        int rotation = -1;
        for (int i = 0; i < ROTATION_NAMES.length; i++) if (ROTATION_NAMES[i].equals(d.getString("rotation"))) rotation = i;
        if (rotation < 0) return;
        Object error = d.tags().get("error_message");
        data = new Data(d.contains("test") ? d.getString("test") : null, size[0], size[1], size[2], rotation, d.getBoolean("ignore_entities"),
                Status.byStateName(d.getString("status")), error == null ? null : Codecs.textOrNull(error));
    }

    public Data data() { return data; }

    public String test() { return data.test(); }

    public boolean ignoreEntities() { return data.ignoreEntities(); }

    public Status status() { return data.status(); }

    public Text errorMessage() { return data.error(); }

    public Text testName() { return data.test() == null ? INVALID_TEST_NAME : Text.text(data.test()); }

    public void set(Data d, BlockLevel level) {
        data = d;
        setChanged(level);
    }

    @Override
    public void setChanged(BlockLevel level) {
        super.setChanged(level);
        level.sendBlockUpdated(pos());
    }

    public void setErrorMessage(Text t, BlockLevel level) { set(data.withError(t), level); }

    public void setSuccess(BlockLevel level) {
        set(data.withStatus(Status.FINISHED), level);
        removeBarriers(level);
    }

    public void setRunning(BlockLevel level) { set(data.withStatus(Status.RUNNING), level); }

    public TestDefinitions.Instance definition() {
        return data.test() == null ? null : TestRegistry.instance(data.test()).orElse(null);
    }

    /** 시험 정의의 회전에 이 블록의 회전을 더한다. */
    public int rotation() {
        TestDefinitions.Instance i = definition();
        int base = 0;
        if (i != null) for (int r = 0; r < ROTATION_NAMES.length; r++) if (ROTATION_NAMES[r].equals(i.rotation())) base = r;
        return (base + data.rotation()) & 3;
    }

    public Pos structurePos() { return structurePos(pos()); }

    public static Pos structurePos(Pos block) { return new Pos(block.x(), block.y() + 1, block.z() + 1); }

    private int[] transformedSize() {
        boolean swap = (rotation() & 1) != 0;
        return new int[] {swap ? data.sizeZ() : data.sizeX(), data.sizeY(), swap ? data.sizeX() : data.sizeZ()};
    }

    /** 구조물이 차지하는 칸 {minX,minY,minZ,maxX,maxY,maxZ}. BoundingBox.fromCorners 라 크기 0 이면 뒤집힌 두 칸이 된다. */
    public int[] structureBox() {
        Pos p = structurePos();
        int[] s = transformedSize();
        int x = p.x() + s[0] - 1, y = p.y() + s[1] - 1, z = p.z() + s[2] - 1;
        return new int[] {Math.min(p.x(), x), Math.min(p.y(), y), Math.min(p.z(), z), Math.max(p.x(), x), Math.max(p.y(), y), Math.max(p.z(), z)};
    }

    public AABB structureBounds() {
        int[] b = structureBox();
        return new AABB(b[0], b[1], b[2], b[3] + 1, b[4] + 1, b[5] + 1);
    }

    /** 회전해도 구조물 칸이 structurePos 에서 시작하도록 템플릿 원점을 옮긴다. */
    public Pos startCorner() {
        Pos p = structurePos();
        return switch (rotation()) {
            case BlockStateTable.ROT_CW90 -> new Pos(p.x() + data.sizeZ() - 1, p.y(), p.z());
            case BlockStateTable.ROT_CW180 -> new Pos(p.x() + data.sizeX() - 1, p.y(), p.z() + data.sizeZ() - 1);
            case BlockStateTable.ROT_CCW90 -> new Pos(p.x(), p.y(), p.z() + data.sizeX() - 1);
            default -> p;
        };
    }

    private void processBoundary(Consumer<Pos> action) {
        int[] b = structureBox();
        TestDefinitions.Instance i = definition();
        boolean ceiling = i == null || !i.skyAccess();
        int x0 = b[0] - 1, y0 = b[1] - 1, z0 = b[2] - 1, x1 = b[3] + 1, y1 = b[4] + 1, z1 = b[5] + 1;
        for (int z = z0; z <= z1; z++)
            for (int y = y0; y <= y1; y++)
                for (int x = x0; x <= x1; x++)
                    if (x == x0 || x == x1 || z == z0 || z == z1 || y == y0 || (y == y1 && ceiling)) action.accept(new Pos(x, y, z));
    }

    public void encaseStructure(BlockLevel level) {
        processBoundary(p -> {
            if (B.block(level.getBlockState(p)) != TEST_INSTANCE_BLOCK) level.setBlockAndUpdate(p, B.defaultState(BARRIER));
        });
    }

    public void removeBarriers(BlockLevel level) {
        processBoundary(p -> {
            if (B.block(level.getBlockState(p)) == BARRIER) level.setBlockAndUpdate(p, B.defaultState(AIR));
        });
    }

    private static TemplateManager manager(RegionLevel level) {
        World w = level.world();
        return TemplateManager.forWorld(w.worldDir(), w.blockRegistry());
    }

    /** 이 시험의 구조물 템플릿(시험이 없거나 파일이 없으면 null). */
    private StructureTemplate template(RegionLevel level) {
        TestDefinitions.Instance i = definition();
        ResourceId id = i == null ? null : ResourceId.tryParse(i.structure());
        return id == null ? null : manager(level).get(id).orElse(null);
    }

    /**
     * 구조물을 놓는다. 시험·템플릿이 없으면 거짓. 청크가 이미 이 region 에 있으면 바로 놓고 끝난 future 를 준다.
     * 아니면 붙잡고 모인 뒤 그 region 에서 놓는다.
     */
    public CompletableFuture<Boolean> placeStructure(RegionLevel level) {
        StructureTemplate t = template(level);
        if (t == null) return CompletableFuture.completedFuture(false);
        int[] b = structureBox();
        int minCx = (b[0] - 1) >> 4, minCz = (b[2] - 1) >> 4, maxCx = (b[3] + 1) >> 4, maxCz = (b[5] + 1) >> 4;
        World world = level.world();
        for (int cx = b[0] >> 4; cx <= b[3] >> 4; cx++)
            for (int cz = b[2] >> 4; cz <= b[5] >> 4; cz++) world.setChunkForced(cx, cz, true);
        if (loaded(level, minCx, minCz, maxCx, maxCz)) return CompletableFuture.completedFuture(place(level, t));
        return world.whenAreaTogether(minCx, minCz, maxCx, maxCz)
                .thenCompose(v -> EntityOps.atRegion(world, pos().x(), pos().z(), region -> place((RegionLevel) region.level(), t)));
    }

    private static boolean loaded(RegionLevel level, int minCx, int minCz, int maxCx, int maxCz) {
        for (int cx = minCx; cx <= maxCx; cx++)
            for (int cz = minCz; cz <= maxCz; cz++)
                if (level.listenerChunk(cx, cz) == null) return false;
        return true;
    }

    private boolean place(RegionLevel level, StructureTemplate t) {
        TemplateManager mgr = manager(level);
        PlaceSettings st = new PlaceSettings();
        st.rotation = rotation();
        st.ignoreEntities = data.ignoreEntities();
        st.knownShape = true;
        int flags = 818;
        Pos o = startCorner();
        for (Entity e : level.getEntitiesOfClass(Entity.class, structureBounds(), en -> true)) e.discard();
        int[] bb = t.boundingBox(o.x(), o.y(), o.z(), st.rotation, 0, 0, st.mirror);
        try {
            LiveGrid grid = LiveGrid.covering(level, bb[0] >> 4, bb[2] >> 4, bb[3] >> 4, bb[5] >> 4, 0L);
            BlockStateTable table = mgr.table();
            if (!TemplatePlacer.placeInWorld(t, grid.view, BlockShapes.of(mgr.registry()), table, new Processor.Ctx(grid.view, table),
                    o.x(), o.y(), o.z(), o.x(), o.y(), o.z(), st, new LegacyRandom(0L), flags)) return true;
            grid.checkComplete();
            grid.commit(flags);
        } catch (LiveGrid.GridException e) {
            return false;
        }
        return true;
    }

    /** resetTest: 울타리를 걷고 다시 놓은 뒤 지움 상태로. 끝난 future 는 이 블록의 region 에서 이어진다. */
    public CompletableFuture<Void> resetTest(RegionLevel level, Consumer<Text> feedback) {
        removeBarriers(level);
        return placeStructure(level).thenCompose(ok -> onSelf(level, l -> {
            if (ok) feedback.accept(Text.translatable("test_instance_block.reset_success", testName()).color(NamedTextColor.GREEN));
            set(data.withStatus(Status.CLEARED), l);
        }));
    }

    /** 이 블록의 주인 region 에서 이어 한다(이미 그 스레드면 바로). */
    public CompletableFuture<Void> onSelf(RegionLevel level, Consumer<RegionLevel> action) {
        return EntityOps.atRegionQuick(level.world(), pos().x(), pos().z(), region -> {
            action.accept((RegionLevel) region.level());
            return null;
        });
    }

    /** saveTest: 지금 구조물 칸을 시험 구조물 이름으로 저장한다(공기는 뺀다). 이름을 알 수 없으면 null. */
    public String saveTest(RegionLevel level, Consumer<Text> feedback) {
        TestDefinitions.Instance i = definition();
        String name = i != null ? i.structure() : data.test();
        ResourceId id = name == null ? null : ResourceId.tryParse(name);
        if (id == null) {
            feedback.accept(Text.translatable("test_instance_block.error.unable_to_save", pos().x(), pos().y(), pos().z()).color(NamedTextColor.RED));
            return null;
        }
        Pos p = structurePos();
        if (data.sizeX() >= 1 && data.sizeY() >= 1 && data.sizeZ() >= 1) {
            TemplateManager mgr = manager(level);
            StructureTemplate t = StructureBlockEntity.fillFromWorld(level, mgr.table(), p.x(), p.y(), p.z(), data.sizeX(), data.sizeY(), data.sizeZ(),
                    !data.ignoreEntities(), AIR);
            if (t != null) {
                t.author("");
                mgr.put(id, t);
                mgr.save(id);
            }
        }
        return name;
    }
}
