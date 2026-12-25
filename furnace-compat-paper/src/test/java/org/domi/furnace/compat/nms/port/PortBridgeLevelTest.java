package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.port.gen.BlockPorts;
import org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.ComparatorBlockEntity;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 이식 다리 P3a: 받는 쪽 kind=level(check=pos·any)과 kind=blockentity(check=pos), 인자 kind Block. 호환 스텁으로 부른 값·쓰기가 같은 세계의 서버 객체를
 * 직접 부른 것과 같은가, 스레드 규칙(주인·틱 스레드 아님·다른 region 틱 스레드), 정직한 거절(월드 밖 블록 엔티티·다른 종류·월드 레벨 아님).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeLevelTest {

    FurnaceTestServer server;
    ServerLevel level;
    int baseX, baseZ;
    static final int Y = 150;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("LevelPorter");
        server.tick(3);
        var loc = tp.player().location();
        baseX = Math.floorDiv((int) Math.floor(loc.x()), 16) * 16;
        baseZ = Math.floorDiv((int) Math.floor(loc.z()), 16) * 16;
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        server.execute("forceload add " + baseX + " " + baseZ + " " + (baseX + 15) + " " + (baseZ + 15));
        server.tick(5);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(BlockPos p, Supplier<T> task) { return server.onRegion(new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()), task); }

    void run(BlockPos p, Runnable task) { on(p, () -> { task.run(); return null; }); }

    org.domi.furnace.server.world.RegionLevel serverLevel(BlockPos p) {
        return server.internals().world().regionizer().ownerOf(p.getX() >> 4, p.getZ() >> 4).level();
    }

    static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }

    // ───────────── kind=level, check=any ─────────────

    @Test
    void gameTimeFromAnyThreadIsTheWorldClock() {
        long direct = server.internals().world().gameTime();
        long viaPort = LevelChunkStoragePorts.Level$getGameTime(level);
        assertTrue(viaPort >= direct && viaPort - direct < 5, "port " + viaPort + " vs world clock " + direct);
        long onGlobal = server.onGlobal(() -> LevelChunkStoragePorts.Level$getGameTime(level));   // 전역 틱 스레드도 기다림 없이 읽는다
        long now = server.internals().world().gameTime();
        assertTrue(onGlobal <= now && now - onGlobal < 5, "global " + onGlobal + " vs " + now);
        BlockPos p = new BlockPos(baseX + 1, Y, baseZ + 1);
        long[] both = on(p, () -> new long[] {LevelChunkStoragePorts.Level$getGameTime(level), serverLevel(p).gameTime()});
        assertEquals(both[1], both[0], "a region thread sees the same clock as its region level");
    }

    @Test
    void levelReceiverMustBeAWorldLevel() {
        assertThrows(UnsupportedNmsCall.class, () -> LevelChunkStoragePorts.Level$getGameTime(new Object()));
        assertThrows(NullPointerException.class, () -> LevelChunkStoragePorts.Level$getGameTime(null));
    }

    // ───────────── kind=value:v2, check=any (P4a 월드 경계) ─────────────

    @Test
    void worldBorderReachesTheServerBorderFromAnyThread() {
        var border = level.getWorldBorder();
        org.domi.furnace.server.world.WorldBorder srv = server.internals().world().border();
        try {
            border.setDamagePerBlock(0.75);   // 테스트 스레드(틱 아님)
            assertEquals(0.75, srv.getDamagePerBlock(), "write reaches the server object");
            server.onGlobal(() -> { border.setWarningBlocks(11); return null; });   // 전역 틱 스레드도 기다림 없이
            assertEquals(11, srv.getWarningBlocks());
            BlockPos p = new BlockPos(baseX + 3, Y, baseZ + 3);
            double[] both = on(p, () -> new double[] {border.getSize(), srv.getSize(), border.getWarningBlocks()});   // region 스레드
            assertEquals(both[1], both[0]);
            assertEquals(11.0, both[2]);
            assertEquals(srv.getMinX(), LevelChunkStoragePorts.WorldBorder$getMinX(border));
            assertEquals(srv.isWithinBounds(1.0, 2.0, 3.0), LevelChunkStoragePorts.WorldBorder$isWithinBounds$2(border, 1.0, 2.0, 3.0));
            assertEquals(srv.isBlockInBounds(5, -7), LevelChunkStoragePorts.WorldBorder$isBlockInBounds(border, 5, -7));
            assertEquals(srv.isChunkInBounds(3, 4), LevelChunkStoragePorts.WorldBorder$isChunkInBounds(border, 3, 4));
            assertFalse(LevelChunkStoragePorts.WorldBorder$isChunkInBounds(border, 3_000_000, 0));   // 블록 4800만 — 기본 경계(±3천만) 밖
        } finally {
            srv.setDamagePerBlock(org.domi.furnace.server.world.WorldBorder.DEFAULT_SETTINGS.damagePerBlock());
            srv.setWarningBlocks(org.domi.furnace.server.world.WorldBorder.DEFAULT_SETTINGS.warningBlocks());
        }
    }

    @Test
    void valueReceiverMustBeServerBacked() {
        UnsupportedNmsCall e = assertThrows(UnsupportedNmsCall.class, () -> LevelChunkStoragePorts.WorldBorder$getSize(new Object()));
        assertTrue(e.getMessage().contains("WorldBorder#getSize"), e.getMessage());
        assertThrows(NullPointerException.class, () -> LevelChunkStoragePorts.WorldBorder$getSize(null));
        // 남의 월드 손잡이(이 서버의 것이 아님)는 서버가 거절한다
        PortPeer stranger = () -> new Object();
        assertThrows(UnsupportedNmsCall.class, () -> LevelChunkStoragePorts.WorldBorder$getSize(stranger));
    }

    // ───────────── kind=level, check=pos + Block 인자 ─────────────

    @Test
    void scheduleTickReachesTheOwningRegionWithTheServerBlockNumber() {
        BlockPos p = new BlockPos(baseX + 3, Y, baseZ + 3);
        int stone = org.domi.furnace.server.block.Blocks.get().blockOf(Blocks.STONE.furnaceBaseStateId());
        assertFalse(on(p, () -> serverLevel(p).hasScheduledTick(pos(p), stone)));
        run(p, () -> LevelChunkStoragePorts.ScheduledTickAccess$scheduleTick(level, p, Blocks.STONE, 40));
        assertTrue(on(p, () -> serverLevel(p).hasScheduledTick(pos(p), stone)), "scheduled on the owner thread");
        BlockPos q = new BlockPos(baseX + 5, Y, baseZ + 3);
        LevelChunkStoragePorts.ScheduledTickAccess$scheduleTick(level, q, Blocks.STONE, 40);   // 시험 스레드(틱 스레드 아님): 주인에게 넘겨 기다린다
        assertTrue(on(q, () -> serverLevel(q).hasScheduledTick(pos(q), stone)), "scheduled after waiting for the owner");
    }

    @Test
    void scheduleTickFromAnotherTickThreadIsRefused() {
        BlockPos p = new BlockPos(baseX + 7, Y, baseZ + 3);
        RuntimeException e = server.onGlobal(() -> {
            try {
                LevelChunkStoragePorts.ScheduledTickAccess$scheduleTick(level, p, Blocks.STONE, 40);
                return null;
            } catch (RuntimeException x) {
                return x;
            }
        });
        assertTrue(e instanceof ThreadOwnershipException, "expected ThreadOwnershipException, got " + e);
    }

    @Test
    void blockArgumentMustBeABlock() {
        BlockPos p = new BlockPos(baseX + 9, Y, baseZ + 3);
        assertThrows(UnsupportedNmsCall.class, () -> run(p, () -> LevelChunkStoragePorts.ScheduledTickAccess$scheduleTick(level, p, new Object(), 1)));
        assertThrows(NullPointerException.class, () -> run(p, () -> LevelChunkStoragePorts.ScheduledTickAccess$scheduleTick(level, p, (Block) null, 1)));
    }

    // ───────────── kind=blockentity, check=pos ─────────────

    BlockEntity comparator(BlockPos p) {
        run(p, () -> level.setBlock(p, Blocks.COMPARATOR.defaultBlockState(), 2 | 16));
        BlockEntity be = on(p, () -> level.getBlockEntity(p));
        assertTrue(be != null && be.furnaceIsView(), "comparator view at " + p + ": " + be);
        return be;
    }

    /** 주인 region 스레드에서 부른다. */
    ComparatorBlockEntity serverComparator(BlockPos p) { return (ComparatorBlockEntity) serverLevel(p).getBlockEntity(pos(p)); }

    @Test
    void blockEntityReadAndWriteReachTheServerObject() {
        BlockPos p = new BlockPos(baseX + 2, Y, baseZ + 8);
        BlockEntity be = comparator(p);
        run(p, () -> serverComparator(p).setOutputSignal(7));
        assertEquals(7, (int) on(p, () -> BlockPorts.ComparatorBlockEntity$getOutputSignal(be)));
        run(p, () -> BlockPorts.ComparatorBlockEntity$setOutputSignal(be, 11));
        assertEquals(11, (int) on(p, () -> serverComparator(p).getOutputSignal()));
        assertEquals(11, BlockPorts.ComparatorBlockEntity$getOutputSignal(be), "test thread waits for the owner");
    }

    @Test
    void blockEntityFieldRedirectReadsAndWritesTheServerField() {
        // 필드 리다이렉트(=> server port): 플러그인의 GETFIELD/PUTFIELD 가 가는 접근자가 서버 블록 엔티티의 같은 이름 필드를 읽고 쓴다(2026-12-19)
        BlockPos p = new BlockPos(baseX + 12, Y, baseZ + 8);
        BlockEntity be = comparator(p);
        run(p, () -> serverComparator(p).setOutputSignal(9));
        assertEquals(9, (int) on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$ComparatorBlockEntity$output((net.minecraft.world.level.block.entity.ComparatorBlockEntity) be)));
        run(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$ComparatorBlockEntity$output((net.minecraft.world.level.block.entity.ComparatorBlockEntity) be, 4));
        assertEquals(4, (int) on(p, () -> serverComparator(p).getOutputSignal()));
    }

    @Test
    void blockEntityPersistentDataContainerFieldIsLiveAndStable() {
        // 필드 리다이렉트: Paper BlockEntity.persistentDataContainer — 월드의 보기는 그 칸의 살아 있는 영속 데이터, 읽을 때마다 같은 객체
        BlockPos p = new BlockPos(baseX + 14, Y, baseZ + 8);
        BlockEntity be = comparator(p);
        var key = new org.bukkit.NamespacedKey("furnacetest", "v");
        var pdc = org.domi.furnace.compat.nms.gen.FieldRedirects.get$BlockEntity$persistentDataContainer(be);
        assertTrue(pdc == org.domi.furnace.compat.nms.gen.FieldRedirects.get$BlockEntity$persistentDataContainer(be), "same object each read");
        run(p, () -> pdc.set(key, org.bukkit.persistence.PersistentDataType.STRING, "hello"));
        assertEquals("hello", on(p, () -> pdc.get(key, org.bukkit.persistence.PersistentDataType.STRING)));
        assertTrue(on(p, () -> serverComparator(p).bukkitValues(false)) != null, "stored on the server block entity");
    }

    @Test
    void detachedBlockEntityPersistentDataContainerIsSavedWithItsContent() {
        BlockPos p = new BlockPos(baseX + 16, Y, baseZ + 8);
        var detached = new net.minecraft.world.level.block.entity.ComparatorBlockEntity(p, Blocks.COMPARATOR.defaultBlockState());
        var key = new org.bukkit.NamespacedKey("furnacetest", "v");
        var pdc = org.domi.furnace.compat.nms.gen.FieldRedirects.get$BlockEntity$persistentDataContainer(detached);
        pdc.set(key, org.bukkit.persistence.PersistentDataType.INTEGER, 7);
        assertTrue(detached.furnaceDetachedSave().getCompound("PublicBukkitValues").size() > 0, "saved form carries the container");
        assertEquals(7, pdc.get(key, org.bukkit.persistence.PersistentDataType.INTEGER));
    }

    @Test
    void structureBlockValueFieldsReachTheServerObject() {
        BlockPos p = new BlockPos(baseX + 18, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.STRUCTURE_BLOCK.defaultBlockState(), 2 | 16));
        var be = (net.minecraft.world.level.block.entity.StructureBlockEntity) on(p, () -> level.getBlockEntity(p));
        run(p, () -> {
            org.domi.furnace.compat.nms.gen.FieldRedirects.set$StructureBlockEntity$structureSize(be, new net.minecraft.core.Vec3i(3, 4, 5));
            org.domi.furnace.compat.nms.gen.FieldRedirects.set$StructureBlockEntity$structureName(be, net.minecraft.resources.ResourceLocation.parse("test:house"));
            org.domi.furnace.compat.nms.gen.FieldRedirects.set$StructureBlockEntity$author(be, "me");
            org.domi.furnace.compat.nms.gen.FieldRedirects.set$StructureBlockEntity$mode(be, net.minecraft.world.level.block.state.properties.StructureMode.SAVE);
            org.domi.furnace.compat.nms.gen.FieldRedirects.set$StructureBlockEntity$rotation(be, net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
        });
        var server = (org.domi.furnace.server.block.entity.StructureBlockEntity) on(p, () -> serverLevel(p).getBlockEntity(pos(p)));
        assertEquals(java.util.List.of(3, 4, 5), on(p, () -> java.util.List.of(server.structureSize()[0], server.structureSize()[1], server.structureSize()[2])));
        assertEquals("test:house", on(p, () -> server.getStructureName()));
        assertEquals("me", on(p, () -> server.author()));
        assertEquals(org.domi.furnace.server.block.entity.StructureBlockEntity.Mode.SAVE, on(p, () -> server.mode()));
        assertEquals(1, (int) on(p, () -> server.rotation()));
        assertEquals(new net.minecraft.core.Vec3i(3, 4, 5), on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$StructureBlockEntity$structureSize(be)));
        assertEquals("test:house", on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$StructureBlockEntity$structureName(be)).toString());
        assertEquals(net.minecraft.world.level.block.Rotation.CLOCKWISE_90, on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$StructureBlockEntity$rotation(be)));
    }

    @Test
    void containerItemsFieldIsALiveSlotList() {
        BlockPos p = new BlockPos(baseX + 20, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.CHEST.defaultBlockState(), 2 | 16));
        var be = (net.minecraft.world.level.block.entity.ChestBlockEntity) on(p, () -> level.getBlockEntity(p));
        net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> items = on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$ChestBlockEntity$items(be));
        assertTrue(items == on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$ChestBlockEntity$items(be)), "same list each read");
        assertEquals(27, items.size());
        run(p, () -> items.set(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 5)));
        assertEquals(5, (int) on(p, () -> be.getItem(3).getCount()));
        assertEquals(net.minecraft.world.item.Items.DIAMOND, on(p, () -> items.get(3).getItem()));
    }

    @Test
    void lecternBookFieldReadsTheServerBook() {
        // 서버 독서대의 한 칸 인벤토리(CraftBukkit LecternInventory: setBook + has_book 상태)와 Lectern.book 필드 읽기
        BlockPos p = new BlockPos(baseX + 22, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.LECTERN.defaultBlockState(), 2 | 16));
        var be = (net.minecraft.world.level.block.entity.LecternBlockEntity) on(p, () -> level.getBlockEntity(p));
        assertTrue(on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$LecternBlockEntity$book(be).isEmpty()), "no book yet");
        on(p, () -> be.furnaceViewChunk().furnaceBlockInventory(be, "test", inv -> inv.set(0, org.domi.furnace.api.item.ItemStack.of("minecraft:writable_book")).join()));
        assertEquals(net.minecraft.world.item.Items.WRITABLE_BOOK, on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$LecternBlockEntity$book(be).getItem()));
        var server = (org.domi.furnace.server.block.entity.LecternBlockEntity) serverLevel(p).getBlockEntity(pos(p));
        assertTrue(on(p, () -> server.hasBook()), "server lectern holds the book");
        assertTrue(on(p, () -> org.domi.furnace.server.block.B.prop("has_book").is(serverLevel(p).getBlockState(pos(p)))), "has_book state follows setItem");
    }

    /** 1.21.2: 열쇠는 이름 글자가 아니라 아이템 조건이다. */
    private static net.minecraft.advancements.critereon.ItemPredicate tripwireHookKey() {
        return new net.minecraft.advancements.critereon.ItemPredicate(java.util.Optional.of(net.minecraft.core.HolderSet.direct(
                net.minecraft.world.item.Items.TRIPWIRE_HOOK.builtInRegistryHolder())), net.minecraft.advancements.critereon.MinMaxBounds.Ints.ANY,
                net.minecraft.core.component.DataComponentPredicate.EMPTY, java.util.Map.of());
    }

    @Test
    void containerNameAndLockKeyFieldsReachTheServerContainer() {
        BlockPos p = new BlockPos(baseX + 24, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.CHEST.defaultBlockState(), 2 | 16));
        var be = (net.minecraft.world.level.block.entity.ChestBlockEntity) on(p, () -> level.getBlockEntity(p));
        var server = (org.domi.furnace.server.block.entity.ContainerBlockEntity) serverLevel(p).getBlockEntity(pos(p));
        assertEquals(null, on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$BaseContainerBlockEntity$name(be)), "no custom name");
        assertEquals(net.minecraft.world.LockCode.NO_LOCK, on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$BaseContainerBlockEntity$lockKey(be)), "no lock");
        run(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$BaseContainerBlockEntity$lockKey(be, new net.minecraft.world.LockCode(tripwireHookKey())));
        assertTrue(on(p, () -> server.lock) != null, "server lock follows the field write");
        assertEquals(new net.minecraft.world.LockCode(tripwireHookKey()), on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$BaseContainerBlockEntity$lockKey(be)));
        run(p, () -> server.customName = "{\"text\":\"Vault\"}");
        assertEquals("Vault", on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$BaseContainerBlockEntity$name(be).getString()));
        run(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$BaseContainerBlockEntity$name(be, net.minecraft.network.chat.Component.literal("Other")));
        assertTrue(on(p, () -> server.customName).contains("Other"), "server custom name follows the field write");
        run(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$BaseContainerBlockEntity$name(be, null));
        assertEquals(null, on(p, () -> server.customName));
        run(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$BaseContainerBlockEntity$lockKey(be, net.minecraft.world.LockCode.NO_LOCK));
        assertEquals(null, on(p, () -> server.lock));
    }

    @Test
    void bannerBeaconSkullNameFieldsReachTheServerBlockEntity() {
        BlockPos p = new BlockPos(baseX + 28, Y, baseZ + 8);
        BlockPos q = new BlockPos(baseX + 30, Y, baseZ + 8);
        BlockPos r = new BlockPos(baseX + 32, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.WHITE_BANNER.defaultBlockState(), 2 | 16));
        run(q, () -> level.setBlock(q, Blocks.BEACON.defaultBlockState(), 2 | 16));
        run(r, () -> level.setBlock(r, Blocks.SKELETON_SKULL.defaultBlockState(), 2 | 16));
        var banner = (net.minecraft.world.level.block.entity.BannerBlockEntity) on(p, () -> level.getBlockEntity(p));
        var beacon = (net.minecraft.world.level.block.entity.BeaconBlockEntity) on(q, () -> level.getBlockEntity(q));
        var skull = (net.minecraft.world.level.block.entity.SkullBlockEntity) on(r, () -> level.getBlockEntity(r));
        var sBanner = (org.domi.furnace.server.block.entity.BannerBlockEntity) serverLevel(p).getBlockEntity(pos(p));
        var sBeacon = (org.domi.furnace.server.block.entity.BeaconBlockEntity) serverLevel(q).getBlockEntity(pos(q));
        assertEquals(null, on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$BannerBlockEntity$name(banner)), "no banner name");
        run(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$BannerBlockEntity$name(banner, net.minecraft.network.chat.Component.literal("Flag")));
        assertTrue(on(p, () -> sBanner.customName).contains("Flag"), "server banner name follows the field write");
        run(q, () -> sBeacon.customName = "{\"text\":\"Lamp\"}");
        assertEquals("Lamp", on(q, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$BeaconBlockEntity$name(beacon).getString()));
        run(q, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$BeaconBlockEntity$lockKey(beacon, new net.minecraft.world.LockCode(tripwireHookKey())));
        assertTrue(on(q, () -> sBeacon.lock) != null, "server beacon lock follows the field write");
        run(r, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$SkullBlockEntity$customName(skull, net.minecraft.network.chat.Component.literal("Head")));
        assertEquals("Head", on(r, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$SkullBlockEntity$customName(skull).getString()));
    }

    @Test
    void intFieldsFollowTheServerBlockEntity() {
        BlockPos p = new BlockPos(baseX + 34, Y, baseZ + 8);
        BlockPos q = new BlockPos(baseX + 36, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.HOPPER.defaultBlockState(), 2 | 16));
        run(q, () -> level.setBlock(q, Blocks.CRAFTER.defaultBlockState(), 2 | 16));
        var hopper = (net.minecraft.world.level.block.entity.HopperBlockEntity) on(p, () -> level.getBlockEntity(p));
        var crafter = (net.minecraft.world.level.block.entity.CrafterBlockEntity) on(q, () -> level.getBlockEntity(q));
        var sHopper = (org.domi.furnace.server.block.entity.HopperBlockEntity) serverLevel(p).getBlockEntity(pos(p));
        assertEquals(-1, on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$HopperBlockEntity$cooldownTime(hopper)));
        run(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$HopperBlockEntity$cooldownTime(hopper, 5));
        assertEquals(5, on(p, () -> sHopper.cooldownTime), "server hopper follows the field write");
        run(p, () -> sHopper.cooldownTime = 3);
        assertEquals(3, on(p, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$HopperBlockEntity$cooldownTime(hopper)));
        assertEquals(0, on(q, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$CrafterBlockEntity$craftingTicksRemaining(crafter)));
        run(q, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.set$CrafterBlockEntity$craftingTicksRemaining(crafter, 6));
        assertEquals(6, on(q, () -> org.domi.furnace.compat.nms.gen.FieldRedirects.get$CrafterBlockEntity$craftingTicksRemaining(crafter)));
        var d = new net.minecraft.world.level.block.entity.HopperBlockEntity(new BlockPos(baseX + 38, Y, baseZ + 8), Blocks.HOPPER.defaultBlockState());
        assertEquals(-1, org.domi.furnace.compat.nms.NmsBlockEntityInts.hopperCooldown(d));
        org.domi.furnace.compat.nms.NmsBlockEntityInts.hopperCooldown(d, 7);
        assertEquals(7, org.domi.furnace.compat.nms.NmsBlockEntityInts.hopperCooldown(d));
    }

    @Test
    void valueFieldsFollowTheServerBlockEntity() {
        BlockPos p = new BlockPos(baseX + 40, Y, baseZ + 8);
        BlockPos q = new BlockPos(baseX + 42, Y, baseZ + 8);
        BlockPos r = new BlockPos(baseX + 44, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.SHULKER_BOX.defaultBlockState(), 2 | 16));
        run(q, () -> level.setBlock(q, Blocks.COMMAND_BLOCK.defaultBlockState(), 2 | 16));
        run(r, () -> level.setBlock(r, Blocks.CONDUIT.defaultBlockState(), 2 | 16));
        var shulker = (net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity) on(p, () -> level.getBlockEntity(p));
        var command = (net.minecraft.world.level.block.entity.CommandBlockEntity) on(q, () -> level.getBlockEntity(q));
        var conduit = (net.minecraft.world.level.block.entity.ConduitBlockEntity) on(r, () -> level.getBlockEntity(r));
        assertEquals(0f, (float) on(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerProgress(shulker)));
        run(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerProgress(shulker, 0.5f));
        assertEquals(0.5f, (float) on(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerProgress(shulker)));
        assertFalse(on(q, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.commandBlockAuto(command)));
        run(q, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.commandBlockAuto(command, true));
        assertTrue(on(q, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.commandBlockAuto(command)));
        run(r, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitTickCount(conduit, 9));
        assertEquals(9, on(r, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.conduitTickCount(conduit)));
        var d = new net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity(new BlockPos(baseX + 46, Y, baseZ + 8), Blocks.SHULKER_BOX.defaultBlockState());
        assertEquals(0, org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerOpenCount(d));   // 월드 밖 객체는 제 칸을 든다(2026-12-22 NmsDetachedFields)
        org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerOpenCount(d, 2);
        assertEquals(2, org.domi.furnace.compat.nms.NmsBlockEntityValues.shulkerOpenCount(d));
    }

    @Test
    void directionAndStateFieldsFollowTheServerBlockEntity() {
        BlockPos p = new BlockPos(baseX + 48, Y, baseZ + 8);
        BlockPos q = new BlockPos(baseX + 50, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.BELL.defaultBlockState(), 2 | 16));
        run(q, () -> level.setBlock(q, Blocks.SUSPICIOUS_SAND.defaultBlockState(), 2 | 16));
        var bell = (net.minecraft.world.level.block.entity.BellBlockEntity) on(p, () -> level.getBlockEntity(p));
        var brushable = (net.minecraft.world.level.block.entity.BrushableBlockEntity) on(q, () -> level.getBlockEntity(q));
        assertEquals(null, on(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.bellClickDirection(bell)));
        run(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.bellClickDirection(bell, net.minecraft.core.Direction.EAST));
        assertEquals(net.minecraft.core.Direction.EAST, on(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.bellClickDirection(bell)));
        assertEquals(null, on(q, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableHitDirection(brushable)));
        run(q, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableHitDirection(brushable, net.minecraft.core.Direction.WEST));
        assertEquals(net.minecraft.core.Direction.WEST, on(q, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.brushableHitDirection(brushable)));
    }

    @Test
    void sculkRangeAndCrafterDataFollowTheServerBlockEntity() {
        BlockPos p = new BlockPos(baseX + 52, Y, baseZ + 8);
        BlockPos q = new BlockPos(baseX + 54, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.SCULK_SENSOR.defaultBlockState(), 2 | 16));
        run(q, () -> level.setBlock(q, Blocks.CRAFTER.defaultBlockState(), 2 | 16));
        var sensor = (net.minecraft.world.level.block.entity.SculkSensorBlockEntity) on(p, () -> level.getBlockEntity(p));
        var crafter = (net.minecraft.world.level.block.entity.CrafterBlockEntity) on(q, () -> level.getBlockEntity(q));
        assertEquals(null, on(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.sculkRangeOverride(sensor)));
        run(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.sculkRangeOverride(sensor, 3));
        assertEquals(Integer.valueOf(3), on(p, () -> org.domi.furnace.compat.nms.NmsBlockEntityValues.sculkRangeOverride(sensor)));
        var data = org.domi.furnace.compat.nms.NmsBlockEntityValues.crafterData(crafter);
        assertEquals(10, data.getCount());
        run(q, () -> { data.set(4, 1); data.set(9, 1); });
        assertEquals(1, (int) on(q, () -> data.get(4)));
        assertEquals(1, (int) on(q, () -> data.get(9)));
        assertEquals(0, (int) on(q, () -> data.get(0)));
    }

    @Test
    void detachedContainerNameAndLockKeyAreKeptInItsSavedForm() {
        BlockPos p = new BlockPos(baseX + 26, Y, baseZ + 8);
        var d = new net.minecraft.world.level.block.entity.ChestBlockEntity(p, Blocks.CHEST.defaultBlockState());
        org.domi.furnace.compat.nms.NmsContainerNameLock.name(d, net.minecraft.network.chat.Component.literal("Box"));
        org.domi.furnace.compat.nms.NmsContainerNameLock.lockKey(d, new net.minecraft.world.LockCode(tripwireHookKey()));
        assertEquals("Box", org.domi.furnace.compat.nms.NmsContainerNameLock.name(d).getString());
        assertEquals(new net.minecraft.world.LockCode(tripwireHookKey()), org.domi.furnace.compat.nms.NmsContainerNameLock.lockKey(d));
        assertTrue(d.furnaceDetachedSave().contains("lock"), "saved as an item predicate under \"lock\"");
    }

    @Test
    void removedBlockEntityKeepsItsOwnObjectAndCreatesNothing() {
        BlockPos p = new BlockPos(baseX + 10, Y, baseZ + 8);
        BlockEntity be = comparator(p);
        run(p, () -> serverComparator(p).setOutputSignal(5));
        run(p, () -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 2 | 16));
        // Paper: 플러그인이 든 지워진 객체의 필드를 읽는다 — 그 자리에 새 블록 엔티티를 만들거나 찾지 않는다(PR #694 검토)
        assertEquals(5, (int) on(p, () -> BlockPorts.ComparatorBlockEntity$getOutputSignal(be)));
        assertEquals(null, on(p, () -> serverLevel(p).getBlockEntityIfPresent(pos(p))), "no block entity was created at " + p);
    }

    @Test
    void blockEntityFromAnotherTickThreadIsRefused() {
        BlockPos p = new BlockPos(baseX + 4, Y, baseZ + 8);
        BlockEntity be = comparator(p);
        RuntimeException e = server.onGlobal(() -> {
            try {
                BlockPorts.ComparatorBlockEntity$getOutputSignal(be);
                return null;
            } catch (RuntimeException x) {
                return x;
            }
        });
        assertTrue(e instanceof ThreadOwnershipException, "expected ThreadOwnershipException, got " + e);
    }

    @Test
    void otherBlockEntityKindIsALoudError() {
        BlockPos p = new BlockPos(baseX + 6, Y, baseZ + 8);
        run(p, () -> level.setBlock(p, Blocks.CHEST.defaultBlockState(), 2 | 16));
        BlockEntity chest = on(p, () -> level.getBlockEntity(p));
        UnsupportedNmsCall e = assertThrows(UnsupportedNmsCall.class, () -> on(p, () -> BlockPorts.ComparatorBlockEntity$getOutputSignal(chest)));
        assertTrue(e.getMessage().contains("ComparatorBlockEntity#getOutputSignal"), e.getMessage());
    }

    @Test
    void detachedBlockEntityIsALoudError() {
        BlockPos p = new BlockPos(baseX + 8, Y, baseZ + 8);
        var detached = new net.minecraft.world.level.block.entity.ComparatorBlockEntity(p, Blocks.COMPARATOR.defaultBlockState());
        UnsupportedNmsCall e = assertThrows(UnsupportedNmsCall.class, () -> BlockPorts.ComparatorBlockEntity$getOutputSignal(detached));
        assertTrue(e.getMessage().contains("not in a world"), e.getMessage());
        assertThrows(UnsupportedNmsCall.class, () -> BlockPorts.ComparatorBlockEntity$getOutputSignal(new Object()));
    }
}
