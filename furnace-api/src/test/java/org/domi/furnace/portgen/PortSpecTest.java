package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 이식 명세 문법·검사(설계 5·6장)와 세 생성물의 모양. */
class PortSpecTest {

    static final String HEAD = "#furnace-ports 1 1.21.1 area=1";
    static final String CROP = "class net.minecraft.world.level.block.CropBlock = block.types.CropBlock kind=block";
    static final String RANDOM_TICK = "  randomTick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V -> randomTick check=pos";

    static PortSpec spec(String... lines) {
        return PortSpec.parse(lines[0].endsWith("area=8") ? "8-server-commands-stats.ports" : lines[0].endsWith("area=3") ? "3-entity-ai.ports" : lines[0].endsWith("area=2") ? "2-entity-core.ports" : "1-block.ports", List.of(lines));
    }

    static void problem(String expect, String... lines) {
        PortSpec s = spec(lines);
        assertTrue(s.problems.stream().anyMatch(p -> p.contains(expect)), "expected a problem containing '" + expect + "', got " + s.problems);
    }

    @Test
    void goodLinesParse() {
        PortSpec s = spec(HEAD, "# 주석", CROP, RANDOM_TICK, "  static foo(IJ)Z -> foo check=pure   # 끝 주석");
        assertEquals(List.of(), s.problems);
        assertEquals("Block", s.camel());
        assertEquals(2, s.classes.get(0).members().size());
        assertTrue(s.classes.get(0).members().get(1).isStatic());
    }

    @Test
    void headerAndFileName() {
        assertTrue(PortSpec.parse("block.ports", List.of(HEAD)).problems.get(0).contains("file name"));
        problem("first line", "#furnace-ports 1 1.21.1 area=4", CROP);
        problem("first line", "#furnace-links 1 1.21.1 area=1");
    }

    @Test
    void itemReturnNeedsLiveOrCopy() {
        problem("must say live", HEAD, "class net.minecraft.world.inventory.Foo = menu.Foo kind=menu",
                "  static getItem()Lnet/minecraft/world/item/ItemStack; -> getItem check=pure");
        problem("live and copy together", HEAD, CROP, "  static a()Lnet/minecraft/world/item/ItemStack; -> a check=pure live copy");
        problem("only go on lines returning ItemStack", HEAD, CROP, "  static a()I -> a check=pure copy");
    }

    @Test
    void checkRules() {
        problem("cannot take a level argument", HEAD, CROP, "  static a(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V -> a check=pure");
        problem("needs exactly one level", HEAD, CROP, "  a(Lnet/minecraft/core/BlockPos;)V -> a check=pos");
        problem("needs exactly one level", HEAD, CROP, "  a(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V -> a check=pos");
        problem("check=menu needs an instance line on a kind=menu class", HEAD, CROP, "  a()V -> a check=menu");
        problem("unknown check", HEAD, CROP, "  a()V -> a check=owner");
        problem("needs check=", HEAD, CROP, "  a()V -> a");
    }

    @Test
    void notYetKindsAreRefusedNotGuessed() {
        problem("no port kind for argument type", HEAD, CROP, "  a(Lnet/minecraft/world/entity/ai/goal/Goal;)V -> a check=pure");
        problem("no port kind for return type", HEAD, CROP, "  a()Lnet/minecraft/world/level/material/FluidState; -> a check=pure");
        problem("instance lines on kind=menu use check=menu", HEAD, "class net.minecraft.world.inventory.AnvilMenu = menu.AnvilMenu kind=menu", "  a()V -> a check=pure");
        problem("check=menu takes only primitive and String arguments and value kinds", HEAD, "class net.minecraft.world.inventory.AnvilMenu = menu.AnvilMenu kind=menu",
                "  a(Lnet/minecraft/server/level/ServerPlayer;)V -> a check=menu");
        problem("not available yet", HEAD, CROP + " hook");
        problem("constructor lines", HEAD, CROP, "  <init>()V -> new() check=pure");
        problem("needs the number of a CompoundTag argument", HEAD, CROP, "  static a(I)V -> a check=pure inout=0");
    }

    @Test
    void namesAndDuplicates() {
        problem("duplicate line", HEAD, CROP, "  static a(I)V -> a check=pure", "  static a(I)V -> b check=pure");
        problem("clashes", HEAD, CROP, "  static a(I)V -> a check=pure", "  static b(I)V -> a check=pure");
        problem("server class must be written after", HEAD, "class net.minecraft.X = org.domi.furnace.server.X kind=block");
        problem("plain name or a #fingerprint", HEAD, CROP, "  #abc()V -> a check=pure");
        assertEquals(List.of(), spec(HEAD, CROP, "  static #0123456789(I)V -> a check=pure").problems);
    }

    @Test
    void generatedShapes() {
        PortSpec s = spec(HEAD, CROP, RANDOM_TICK, "  static #0123456789(I)I -> cost check=pure");
        Map<String, String> api = PortGen.generate("api", List.of(s));
        String iface = api.get("org/domi/furnace/api/internal/port/BlockPort.java");
        assertTrue(iface.contains("void cropBlock$randomTick(int self, int a0, org.domi.furnace.api.world.World a1, int a2x, int a2y, int a2z, org.domi.furnace.api.internal.port.PortRandom a3);"), iface);
        assertTrue(iface.contains("int cropBlock$cost(int a0);"), iface);
        Map<String, String> server = PortGen.generate("server", List.of(s));
        String impl = server.get("org/domi/furnace/server/port/gen/BlockPortImpl.java");
        assertTrue(impl.contains("org.domi.furnace.server.block.BlockLevel lv = PortGuards.ownedLevel(a1, a2x, a2z);"), impl);
        assertTrue(impl.contains("PortGuards.pure();"), impl);
        assertTrue(impl.contains("@org.domi.furnace.api.internal.port.PortGenerated(\"1-block.ports\")"), impl);
        assertEquals("org.domi.furnace.server.port.gen.BlockPortImpl\n", server.get("res:META-INF/services/org.domi.furnace.api.internal.port.BlockPort"));
        Map<String, String> compat = PortGen.generate("compat", List.of(s));
        String links = compat.get("links:1-block.ports.links");
        assertTrue(links.startsWith("#furnace-links 1 1.21.1 area=1\n"), links);
        assertTrue(links.contains("  #0123456789(I)I -> org.domi.furnace.compat.nms.port.gen.BlockPorts.CropBlock$f_0123456789 port\n"), links);
        String stubs = compat.get("org/domi/furnace/compat/nms/port/gen/BlockPorts.java");
        assertTrue(stubs.contains("@LinkTarget(check = \"port\")\n    public static void CropBlock$randomTick(Object self, Object a0, Object a1, Object a2, Object a3)"), stubs);
        assertTrue(stubs.contains("throw Peers.refused(e);"), stubs);
        // 생성물에 서버 이름은 서버 쪽에만, 호환 스텁은 서버 이름을 쓰지 않는다(어댑터 경계 ①)
        assertTrue(!stubs.contains("org.domi.furnace.server."), stubs);
        assertTrue(!iface.contains("net.minecraft") && !iface.contains("net/minecraft"), iface);
    }


    static final String BLK = "class net.minecraft.world.level.block.SlimeBlock = block.types.SlimeBlock kind=block";

    @Test
    void entityArgumentRules() {
        String h = "#furnace-ports 1 1.21.1 area=1";
        String ok = "  stepOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/Entity;)V -> stepOn check=pos";
        assertEquals(List.of(), spec(h, BLK, ok).problems);
        problem("an entity argument needs check=pos", h, BLK, "  a(Lnet/minecraft/world/entity/Entity;)V -> a check=pure");
        problem("an entity argument needs check=pos", h, BLK, "  a(Lnet/minecraft/world/entity/LivingEntity;)V -> a check=any");
    }

    static final String MOB = "class net.minecraft.world.entity.Mob = entity.Mob kind=entity";

    @Test
    void entityReceiverRules() {
        assertEquals(List.of(), spec("#furnace-ports 1 1.21.1 area=2", MOB, "  hasRestriction()Z -> hasRestriction check=entity", "  setAggressive(Z)V -> setAggressive check=entity", "  getX(Ljava/lang/String;)I -> g check=entity").problems);
        String h = "#furnace-ports 1 1.21.1 area=2";
        problem("use check=entity", h, MOB, "  a()V -> a check=pure");
        problem("needs an instance line on a kind=entity", h, MOB, "  static a()V -> a check=entity");
        problem("needs an instance line on a kind=entity", h, "class net.minecraft.world.level.block.CropBlock = block.types.CropBlock kind=block", "  a()V -> a check=entity");
        problem("takes only primitive and String arguments", h, MOB, "  a(Lnet/minecraft/world/level/Level;)V -> a check=entity");
        problem("an entity argument needs check=pos", h, MOB, "  a(Lnet/minecraft/world/entity/Entity;)V -> a check=entity");
        problem("no port kind for argument type", h, MOB, "  a(Lnet/minecraft/world/entity/ai/goal/Goal;)V -> a check=entity");
        problem("no port kind for return type", h, MOB, "  a()Lnet/minecraft/world/entity/Entity; -> a check=entity");
    }

    @Test
    void entityGeneratedShapes() {
        PortSpec s = spec("#furnace-ports 1 1.21.1 area=2", MOB, "  hasRestriction()Z -> hasRestriction check=entity", "  setAggressive(Z)V -> setAggressive check=entity");
        assertEquals(List.of(), s.problems);
        String iface = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/EntityCorePort.java");
        assertTrue(iface.contains("boolean mob$hasRestriction(org.domi.furnace.api.entity.Entity self);"), iface);
        assertTrue(iface.contains("void mob$setAggressive(org.domi.furnace.api.entity.Entity self, boolean a0);"), iface);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/EntityCorePortImpl.java");
        assertTrue(impl.contains("return PortGuards.onEntity(self, W0, e -> run$mob$hasRestriction(e));"), impl);
        assertTrue(impl.contains("PortGuards.onEntity(self, W1, e -> { run$mob$setAggressive(e, a0); return null; });"), impl);
        assertTrue(impl.contains("PortKinds.entity(e, org.domi.furnace.server.entity.Mob.class, W0).hasRestriction();"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/EntityCorePorts.java");
        assertTrue(stubs.contains("b().mob$hasRestriction(Peers.entity(self, W0));"), stubs);
        assertTrue(stubs.contains("b().mob$setAggressive(Peers.entity(self, W1), a0);"), stubs);
        assertTrue(!stubs.contains("org.domi.furnace.server."), stubs);
    }

    static final String MOVE = "class net.minecraft.world.entity.ai.control.MoveControl = entity.ai.control.MoveControl kind=child via=entity.Mob#getMoveControl";

    @Test
    void childReceiverRules() {
        String h = "#furnace-ports 1 1.21.1 area=3";
        assertEquals(List.of(), spec(h, MOVE, "  hasWanted()Z -> hasWanted check=entity", "  getWantedX()D -> getWantedX check=entity").problems);
        problem("kind=child needs via=", h, "class net.minecraft.world.entity.ai.control.MoveControl = entity.ai.control.MoveControl kind=child", "  a()V -> a check=entity");
        problem("kind=child needs via=", h, "class net.minecraft.world.entity.ai.control.MoveControl = entity.ai.control.MoveControl kind=child via=getMoveControl", "  a()V -> a check=entity");
        problem("via= is only for kind=child", h, "class net.minecraft.world.entity.Mob = entity.Mob kind=entity via=entity.Mob#getNavigation", "  a()V -> a check=entity");
        problem("use check=entity", h, MOVE, "  a()V -> a check=pure");
        problem("takes only primitive and String arguments", h, MOVE, "  a(Lnet/minecraft/world/level/Level;)V -> a check=entity");
    }

    @Test
    void childGeneratedShapes() {
        PortSpec s = spec("#furnace-ports 1 1.21.1 area=3", MOVE, "  hasWanted()Z -> hasWanted check=entity");
        assertEquals(List.of(), s.problems);
        String iface = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/EntityAiPort.java");
        assertTrue(iface.contains("boolean moveControl$hasWanted(org.domi.furnace.api.entity.Entity self);"), iface);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/EntityAiPortImpl.java");
        assertTrue(impl.contains("return PortGuards.onEntity(self, W0, e -> run$moveControl$hasWanted(e));"), impl);
        assertTrue(impl.contains("PortKinds.child(((org.domi.furnace.server.entity.Mob) PortKinds.entity(e, org.domi.furnace.server.entity.Mob.class, W0)).getMoveControl(),"
                + " org.domi.furnace.server.entity.ai.control.MoveControl.class, W0).hasWanted();"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/EntityAiPorts.java");
        assertTrue(stubs.contains("b().moveControl$hasWanted(Peers.child(self, W0));"), stubs);
        assertTrue(!stubs.contains("org.domi.furnace.server."), stubs);
    }

    static final String H5 = "#furnace-ports 1 1.21.1 area=5";
    static final String LEVEL_W = "class net.minecraft.world.level.Level = world.World kind=level";
    static final String ACCESSOR = "class net.minecraft.world.level.LevelAccessor = block.BlockLevel kind=level";
    static final String SCHEDULE = "  scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;I)V -> scheduleTick check=pos";
    static final String COMPARATOR = "class net.minecraft.world.level.block.entity.ComparatorBlockEntity = block.entity.ComparatorBlockEntity kind=blockentity";

    static PortSpec spec5(String... lines) { return PortSpec.parse("5-level-chunk-storage.ports", List.of(lines)); }

    static void problem5(String expect, String... lines) {
        PortSpec s = spec5(lines);
        assertTrue(s.problems.stream().anyMatch(p -> p.contains(expect)), "expected a problem containing '" + expect + "', got " + s.problems);
    }

    @Test
    void levelReceiverRules() {
        assertEquals(List.of(), spec5(H5, LEVEL_W, "  getGameTime()J -> gameTime check=any", ACCESSOR, SCHEDULE).problems);
        problem5("use check=", H5, LEVEL_W, "  a()V -> a check=pure");
        problem5("needs server class", H5, "class net.minecraft.world.level.Level = block.ChunkLevel kind=level", "  isRaining()Z -> isRaining check=any");
        problem5("check=any takes only primitive", H5, LEVEL_W, "  a(Lnet/minecraft/world/entity/ai/goal/Goal;)Z -> a check=any");
        problem5("check=any is only for instance lines on kind=level", H5, CROP, "  a()Z -> a check=any");
        problem5("needs a BlockPos and no other level argument", H5, ACCESSOR, "  a()V -> a check=pos");
        problem5("needs a BlockPos and no other level argument", H5, ACCESSOR, "  a(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V -> a check=pos");
    }

    @Test
    void outsideWorldFlag() {
        assertEquals(List.of(), spec5(H5, ACCESSOR, "  a(Lnet/minecraft/core/BlockPos;)I -> a check=pos outside=15").problems);
        problem5("outside=<int> only goes on check=pos lines returning int", H5, ACCESSOR, "  a(Lnet/minecraft/core/BlockPos;)Z -> a check=pos outside=1");
        problem5("outside= needs an int", H5, ACCESSOR, "  a(Lnet/minecraft/core/BlockPos;)I -> a check=pos outside=x");
    }

    @Test
    void blockEntityReceiverRules() {
        assertEquals(List.of(), spec(HEAD, COMPARATOR, "  getOutputSignal()I -> getOutputSignal check=pos", "  setOutputSignal(I)V -> setOutputSignal check=pos",
                "  a(Lnet/minecraft/core/BlockPos;)V -> a check=pos").problems);
        problem("use check=pos", HEAD, COMPARATOR, "  a()I -> a check=pure");
        problem("takes no level argument", HEAD, COMPARATOR, "  a(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V -> a check=pos");
    }

    @Test
    void levelAndBlockEntityGeneratedShapes() {
        PortSpec s = spec5(H5, LEVEL_W, "  getGameTime()J -> gameTime check=any", ACCESSOR, SCHEDULE);
        assertEquals(List.of(), s.problems);
        String iface = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/LevelChunkStoragePort.java");
        assertTrue(iface.contains("long world$gameTime(org.domi.furnace.api.world.World self);"), iface);
        assertTrue(iface.contains("void blockLevel$scheduleTick(org.domi.furnace.api.world.World self, int a0x, int a0y, int a0z, int a1, int a2);"), iface);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/LevelChunkStoragePortImpl.java");
        assertTrue(impl.contains("PortGuards.any();\n        return run$world$gameTime(self);"), impl);
        assertTrue(impl.contains("return PortKinds.serverWorld(self, W0).gameTime();"), impl);
        assertTrue(impl.contains("BlockLevel lv = PortGuards.ownedLevel(self, a0x, a0z);"), impl);
        assertTrue(impl.contains("PortKinds.level(lv, org.domi.furnace.server.block.BlockLevel.class, W1).scheduleTick(new org.domi.furnace.server.block.Pos(a0x, a0y, a0z), PortKinds.block(a1, W1), a2);"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/LevelChunkStoragePorts.java");
        assertTrue(stubs.contains("return b().world$gameTime(Peers.world(self, W0));"), stubs);
        assertTrue(stubs.contains("b().blockLevel$scheduleTick(Peers.world(self, W1), p0.getX(), p0.getY(), p0.getZ(), Peers.block(a1, W1), a2);"), stubs);

        PortSpec b = spec(HEAD, COMPARATOR, "  setOutputSignal(I)V -> setOutputSignal check=pos");
        String bi = PortGen.generate("api", List.of(b)).get("org/domi/furnace/api/internal/port/BlockPort.java");
        assertTrue(bi.contains("void comparatorBlockEntity$setOutputSignal(Object self, org.domi.furnace.api.world.World selfW, int selfX, int selfY, int selfZ, int a0);"), bi);
        String bimpl = PortGen.generate("server", List.of(b)).get("org/domi/furnace/server/port/gen/BlockPortImpl.java");
        assertTrue(bimpl.contains("BlockLevel lv = PortGuards.ownedLevel(selfW, selfX, selfZ);"), bimpl);
        assertTrue(bimpl.contains("PortKinds.blockEntity(lv, self, selfX, selfY, selfZ, org.domi.furnace.server.block.entity.ComparatorBlockEntity.class, W0).setOutputSignal(a0);"), bimpl);
        String bs = PortGen.generate("compat", List.of(b)).get("org/domi/furnace/compat/nms/port/gen/BlockPorts.java");
        assertTrue(bs.contains("Peers.BlockEntityRef self$ = Peers.blockEntity(self, W0);"), bs);
        assertTrue(bs.contains("b().comparatorBlockEntity$setOutputSignal(self$.handle(), self$.world(), self$.x(), self$.y(), self$.z(), a0);"), bs);
    }

    static final String BORDER = "class net.minecraft.world.level.border.WorldBorder = world.WorldBorder kind=value:v2";

    @Test
    void valueReceiverRules() {
        assertEquals(List.of(), spec5(H5, BORDER, "  getSize()D -> getSize check=any", "  setCenter(DD)V -> setCenter check=any").problems);
        problem5("use check=any", H5, BORDER, "  getSize()D -> getSize check=pure");
        problem5("needs a server class the bridge can find", H5, "class net.minecraft.world.level.border.WorldBorder = world.World kind=value:v2", "  a()D -> a check=any");
        problem5("check=any takes only primitive", H5, BORDER, "  a(Lnet/minecraft/world/entity/ai/goal/Goal;)Z -> a check=any");
        problem5("use check=pure", H5, "class net.minecraft.network.chat.MessageSignature = chat.MessageSignature kind=value", "  a()I -> a check=any");
    }

    static final String LINK_VALUE = "value net.minecraft.network.chat.SignedMessageLink = chat.SignedMessageLink index:int sender:UUID sessionId:UUID";
    static final String LINK_CLASS = "class net.minecraft.network.chat.SignedMessageLink = chat.SignedMessageLink kind=value";
    static final String LD = "Lnet/minecraft/network/chat/SignedMessageLink;";

    @Test
    void valueRecordV1Rules() {
        PortSpec s = spec5(H5, LINK_VALUE, LINK_CLASS, "  advance()" + LD + " -> advance check=pure",
                "  static root(Ljava/util/UUID;Ljava/util/UUID;)" + LD + " -> root check=pure");
        assertEquals(List.of(), s.problems);
        String api = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/LevelChunkStoragePort.java");
        assertTrue(api.contains("record SignedMessageLink(int index, java.util.UUID sender, java.util.UUID sessionId) {}"), api);
        assertTrue(api.contains("SignedMessageLink signedMessageLink$advance(org.domi.furnace.api.internal.port.LevelChunkStoragePort.SignedMessageLink self);"), api);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/LevelChunkStoragePortImpl.java");
        assertTrue(impl.contains("fromServer$SignedMessageLink(toServer$SignedMessageLink(self).advance())"), impl);
        assertTrue(impl.contains("new org.domi.furnace.server.chat.SignedMessageLink(n.index(), n.sender(), n.sessionId())"), impl);
        String compat = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/LevelChunkStoragePorts.java");
        assertTrue(compat.contains("neutral$SignedMessageLink(self, W0)"), compat);
        assertTrue(compat.contains("nms$SignedMessageLink(b().signedMessageLink$root(a0, a1))"), compat);
        // 바이트 배열 성분은 복사
        PortSpec bytes = spec5(H5, "value net.minecraft.network.chat.MessageSignature = chat.MessageSignature bytes:bytes", "class net.minecraft.network.chat.MessageSignature = chat.MessageSignature kind=value",
                "  static of()Lnet/minecraft/network/chat/MessageSignature; -> of check=pure");
        assertEquals(List.of(), bytes.problems);
        assertTrue(PortGen.generate("server", List.of(bytes)).get("org/domi/furnace/server/port/gen/LevelChunkStoragePortImpl.java").contains("v.bytes() == null ? null : v.bytes().clone()"));
    }

    @Test
    void nestedValueRecordsConvertThroughHelpers() {
        PortSpec s = spec5(H5, "value net.minecraft.network.chat.MessageSignature = chat.MessageSignature bytes:bytes",
                "value net.minecraft.network.chat.LastSeenMessages = chat.LastSeenMessages entries:list:net.minecraft.network.chat.MessageSignature",
                "value net.minecraft.network.chat.SignedMessageBody = chat.SignedMessageBody content:String lastSeen:value:net.minecraft.network.chat.LastSeenMessages",
                "class net.minecraft.network.chat.SignedMessageBody = chat.SignedMessageBody kind=value",
                "  static unsigned(Ljava/lang/String;)Lnet/minecraft/network/chat/SignedMessageBody; -> unsigned check=pure");
        assertEquals(List.of(), s.problems);
        String api = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/LevelChunkStoragePort.java");
        assertTrue(api.contains("java.util.List<org.domi.furnace.api.internal.port.LevelChunkStoragePort.MessageSignature> entries"), api);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/LevelChunkStoragePortImpl.java");
        assertTrue(impl.contains("n.entries().stream().map(e -> toServer$MessageSignature(e)).toList()"), impl);
        assertTrue(impl.contains("toServer$LastSeenMessages(n.lastSeen())"), impl);
        problem5("refers to value record net.minecraft.x.Gone that has no 'value' line", H5, "value net.minecraft.network.chat.LastSeenMessages = chat.LastSeenMessages entries:list:net.minecraft.x.Gone");
    }

    @Test
    void valueRecordV1Refusals() {
        problem5("need a 'value net.minecraft.network.chat.SignedMessageLink = ...' declaration", H5, LINK_CLASS, "  advance()" + LD + " -> advance check=pure");
        problem5("only passed on check=pure lines", H5, LINK_VALUE, LINK_CLASS, "  advance()" + LD + " -> advance check=pos");
        problem5("bad component", H5, "value net.minecraft.network.chat.SignedMessageLink = chat.SignedMessageLink index:Object");
        problem5("is declared as a value record of", H5, LINK_VALUE, "class net.minecraft.network.chat.SignedMessageLink = chat.Other kind=value", "  advance()" + LD + " -> advance check=pure");
    }

    @Test
    void valueGeneratedShapes() {
        PortSpec s = spec5(H5, BORDER, "  getSize()D -> getSize check=any", "  setCenter(DD)V -> setCenter check=any");
        assertEquals(List.of(), s.problems);
        String iface = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/LevelChunkStoragePort.java");
        assertTrue(iface.contains("double worldBorder$getSize(Object self);"), iface);
        assertTrue(iface.contains("void worldBorder$setCenter(Object self, double a0, double a1);"), iface);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/LevelChunkStoragePortImpl.java");
        assertTrue(impl.contains("PortGuards.any();\n        return run$worldBorder$getSize(self);"), impl);
        assertTrue(impl.contains("return PortKinds.value(self, org.domi.furnace.server.world.WorldBorder.class, W0).getSize();"), impl);
        assertTrue(impl.contains("PortKinds.value(self, org.domi.furnace.server.world.WorldBorder.class, W1).setCenter(a0, a1);"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/LevelChunkStoragePorts.java");
        assertTrue(stubs.contains("return b().worldBorder$getSize(Peers.value(self, W0));"), stubs);
        assertTrue(stubs.contains("b().worldBorder$setCenter(Peers.value(self, W1), a0, a1);"), stubs);
        assertTrue(!stubs.contains("org.domi.furnace.server."), stubs);
    }

    static final String DIR = "Lnet/minecraft/core/Direction;";
    static final String IR = "Lnet/minecraft/world/InteractionResult;";
    static final String V3 = "Lnet/minecraft/world/phys/Vec3;";
    static final String IR_ENUM = "enum net.minecraft.world.InteractionResult = block.InteractionResult";
    static final String LEVER = "class net.minecraft.world.level.block.LeverBlock = block.types.LeverBlock kind=block";
    static final String SIGNAL = "  getSignal(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;" + DIR + ")I -> getSignal check=pos";

    /** 값 kind(설계 port-kinds-batch-2026-12-05): dir·enum·vec3 인자·반환, state·pos 반환 — 어느 검사 줄에서도. */
    @Test
    void valueKindRules() {
        PortSpec s = spec(HEAD, IR_ENUM, LEVER, SIGNAL,
                "  static a(" + IR + V3 + ")" + DIR + " -> a check=pure",
                "  static b(" + DIR + ")" + IR + " -> b check=pure",
                "  static c()" + V3 + " -> c check=pure",
                "  static d(I)Lnet/minecraft/world/level/block/state/BlockState; -> d check=pure",
                "  static e()Lnet/minecraft/core/BlockPos; -> e check=pure");
        assertEquals(List.of(), s.problems);
        var m = s.classes.get(0).members();
        assertEquals(PortSpec.Kind.DIR, m.get(0).pk(3));
        assertEquals(PortSpec.Kind.ENUM, m.get(1).pk(0));
        assertEquals(PortSpec.Kind.VEC3, m.get(1).pk(1));
        assertEquals(PortSpec.Kind.ENUM, m.get(2).rk());
        // 엔티티 줄도 값 kind 인자를 받는다
        assertEquals(List.of(), spec("#furnace-ports 1 1.21.1 area=2", "class net.minecraft.world.entity.Mob = entity.Mob kind=entity",
                "  a(" + DIR + V3 + ")" + DIR + " -> a check=entity").problems);
        // 선언하지 않은 열거형은 거절, Direction 은 열거형으로 선언하지 않는다(따로 dir kind)
        problem("no port kind for argument type", HEAD, CROP, "  static a(" + IR + ")V -> a check=pure");
        problem("has its own kind", HEAD, "enum net.minecraft.core.Direction = block.Dir");
        problem("enum line must be", HEAD, "enum InteractionResult");
        problem("duplicate enum", HEAD, IR_ENUM, IR_ENUM);
    }

    @Test
    void valueKindGeneratedShapes() {
        PortSpec s = spec(HEAD, IR_ENUM, LEVER, SIGNAL,
                "  static a(" + IR + V3 + ")" + DIR + " -> a check=pure",
                "  static b(" + DIR + ")" + IR + " -> b check=pure",
                "  static c()" + V3 + " -> c check=pure",
                "  static d(I)Lnet/minecraft/world/level/block/state/BlockState; -> d check=pure",
                "  static e()Lnet/minecraft/core/BlockPos; -> e check=pure");
        String api = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/BlockPort.java");
        assertTrue(api.contains("int leverBlock$getSignal(int self, int a0, org.domi.furnace.api.world.World a1, int a2x, int a2y, int a2z, int a3);"), api);
        assertTrue(api.contains("int leverBlock$a(String a0, org.domi.furnace.api.math.Vector3d a1);"), api);
        assertTrue(api.contains("String leverBlock$b(int a0);"), api);
        assertTrue(api.contains("org.domi.furnace.api.math.Vector3d leverBlock$c();"), api);
        assertTrue(api.contains("org.domi.furnace.api.world.BlockPos leverBlock$e();"), api);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/BlockPortImpl.java");
        assertTrue(impl.contains(".getSignal(a0, lv, new org.domi.furnace.server.block.Pos(a2x, a2y, a2z), a3);"), impl);
        assertTrue(impl.contains("org.domi.furnace.server.block.types.LeverBlock.a(PortKinds.enumValue(org.domi.furnace.server.block.InteractionResult.class, a0, W1), PortKinds.vec3(a1));"), impl);
        assertTrue(impl.contains("return PortKinds.enumName(org.domi.furnace.server.block.types.LeverBlock.b(a0));"), impl);
        assertTrue(impl.contains("return PortKinds.vec3Out(org.domi.furnace.server.block.types.LeverBlock.c());"), impl);
        assertTrue(impl.contains("return PortKinds.posOut(org.domi.furnace.server.block.types.LeverBlock.e());"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/BlockPorts.java");
        assertTrue(stubs.contains("public static int LeverBlock$getSignal(Object self, Object a0, Object a1, Object a2, Object a3)"), stubs);
        assertTrue(stubs.contains("Peers.dir(a3, W0)"), stubs);
        assertTrue(stubs.contains("public static net.minecraft.core.Direction LeverBlock$a(Object a0, Object a1)"), stubs);
        assertTrue(stubs.contains("return Peers.dirOf(b().leverBlock$a(Peers.enumName(a0, net.minecraft.world.InteractionResult.class, W1), Peers.vec3(a1, W1)));"), stubs);
        assertTrue(stubs.contains("return Peers.enumOf(net.minecraft.world.InteractionResult.class, b().leverBlock$b(Peers.dir(a0, W2)), W2);"), stubs);
        assertTrue(stubs.contains("return Peers.vec3Of(b().leverBlock$c());"), stubs);
        assertTrue(stubs.contains("return Peers.stateOf(b().leverBlock$d(a0), W4);"), stubs);
        assertTrue(stubs.contains("public static net.minecraft.core.BlockPos LeverBlock$e()"), stubs);
        assertTrue(stubs.contains("return Peers.posOf(b().leverBlock$e());"), stubs);
    }

    static final String TEXT = "Lnet/minecraft/network/chat/Component;";
    static final String SOUND = "Lnet/minecraft/sounds/SoundEvent;";

    @Test
    void textAndSoundGeneratedShapes() {
        PortSpec s = spec("#furnace-ports 1 1.21.1 area=2", MOB, "  a(" + TEXT + ")" + SOUND + " -> a check=entity",
                "  b(" + SOUND + ")Lnet/minecraft/network/chat/MutableComponent; -> b check=entity");
        assertEquals(List.of(), s.problems);
        String api = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/EntityCorePort.java");
        assertTrue(api.contains("String mob$a(org.domi.furnace.api.entity.Entity self, org.domi.furnace.api.text.Text a0);"), api);
        assertTrue(api.contains("org.domi.furnace.api.text.Text mob$b(org.domi.furnace.api.entity.Entity self, String a0);"), api);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/EntityCorePortImpl.java");
        assertTrue(impl.contains("return PortKinds.entity(e, org.domi.furnace.server.entity.Mob.class, W0).a(a0);"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/EntityCorePorts.java");
        assertTrue(stubs.contains("public static net.minecraft.sounds.SoundEvent Mob$a(Object self, Object a0)"), stubs);
        assertTrue(stubs.contains("return Peers.soundOf(b().mob$a(Peers.entity(self, W0), Peers.text(a0, W0)), W0);"), stubs);
        assertTrue(stubs.contains("public static net.minecraft.network.chat.MutableComponent Mob$b(Object self, Object a0)"), stubs);
        assertTrue(stubs.contains("return Peers.textOf(b().mob$b(Peers.entity(self, W1), Peers.soundName(a0, W1)));"), stubs);
    }

    static final String SP = "class net.minecraft.server.level.ServerPlayer = entity.Player kind=player";
    static final String BPOS = "Lnet/minecraft/core/BlockPos;";

    @Test
    void playerReceiverRules() {
        String h = "#furnace-ports 1 1.21.1 area=8";
        assertEquals(List.of(), spec(h, SP, "  allowsListing()Z -> allowsListing check=entity", "  setRaidOmenPosition(" + BPOS + ")V -> setRaidOmenPosition check=entity",
                "  closeContainer()V -> closeContainer check=entity menulock").problems);
        problem("use check=entity", h, SP, "  a()V -> a check=pure");
        problem("kind=player needs server class entity.Player", h, "class net.minecraft.server.level.ServerPlayer = entity.Mob kind=player", "  a()V -> a check=entity");
        problem("menulock only goes on kind=player lines", h, MOB, "  a()V -> a check=entity menulock");
        problem("use check=entity", h, SP, "  a()V -> a check=menu");
        problem("check=entity takes only primitive", h, SP, "  a(Lnet/minecraft/world/level/Level;)V -> a check=entity menulock");
        problem("an entity argument needs check=pos", h, SP, "  a(Lnet/minecraft/world/entity/Entity;)V -> a check=entity");
    }

    @Test
    void playerGeneratedShapes() {
        PortSpec s = spec("#furnace-ports 1 1.21.1 area=8", SP, "  allowsListing()Z -> allowsListing check=entity",
                "  setRaidOmenPosition(" + BPOS + ")V -> setRaidOmenPosition check=entity", "  getRaidOmenPosition()" + BPOS + " -> raidOmenPosition check=entity",
                "  closeContainer()V -> closeContainer check=entity menulock", "  drop(Z)Z -> drop check=entity menulock");
        assertEquals(List.of(), s.problems);
        String api = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/ServerCommandsStatsPort.java");
        assertTrue(api.contains("boolean player$allowsListing(org.domi.furnace.api.entity.Player self);"), api);
        assertTrue(api.contains("void player$setRaidOmenPosition(org.domi.furnace.api.entity.Player self, int a0x, int a0y, int a0z);"), api);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/ServerCommandsStatsPortImpl.java");
        assertTrue(impl.contains("return PortGuards.onPlayer(self, W0, e -> run$player$allowsListing(e));"), impl);
        assertTrue(impl.contains("private static boolean run$player$allowsListing(org.domi.furnace.server.entity.Player e) {\n        return e.allowsListing();\n    }"), impl);
        assertTrue(impl.contains("e.setRaidOmenPosition(new org.domi.furnace.server.block.Pos(a0x, a0y, a0z));"), impl);
        assertTrue(impl.contains("return PortKinds.posOut(e.raidOmenPosition());"), impl);
        // menulock: 주인 스레드에 온 뒤(onPlayer 안) 몸통이 메뉴 잠금을 쥔다 — MenuLock 도우미로만
        assertTrue(impl.contains("PortGuards.onPlayer(self, W3, e -> { run$player$closeContainer(e); return null; });"), impl);
        assertTrue(impl.contains("        try (var held$ = e.menuLock().hold()) {\n            e.closeContainer();\n        }\n    }"), impl);
        assertTrue(impl.contains("        try (var held$ = e.menuLock().hold()) {\n            return e.drop(a0);\n        }\n    }"), impl);
        assertTrue(!impl.contains("synchronized"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/ServerCommandsStatsPorts.java");
        assertTrue(stubs.contains("b().player$allowsListing(Peers.player(self, W0))"), stubs);
    }

    static final String TAG = "Lnet/minecraft/nbt/CompoundTag;";
    static final String STACK = "Lnet/minecraft/world/item/ItemStack;";

    /** NBT·아이템 kind(K2·K3): 값 복사, NBT 써 넣는 줄은 inout=<번호>, 아이템 반환은 copy 만. */
    @Test
    void nbtAndItemRules() {
        PortSpec s = spec("#furnace-ports 1 1.21.1 area=2", MOB,
                "  addAdditionalSaveData(" + TAG + ")V -> addAdditionalSaveData check=entity inout=0",
                "  readAdditionalSaveData(" + TAG + ")V -> readAdditionalSaveData check=entity",
                "  a(" + STACK + ")" + STACK + " -> a check=entity copy",
                "  b()" + TAG + " -> b check=entity");
        assertEquals(List.of(), s.problems);
        String h = "#furnace-ports 1 1.21.1 area=2";
        problem("needs the number of a CompoundTag argument", h, MOB, "  a(I" + TAG + ")V -> a check=entity inout=0");
        problem("needs the number of a CompoundTag argument", h, MOB, "  a(" + TAG + ")V -> a check=entity inout=1");
        problem("'live' item returns are not available yet", h, MOB, "  a()" + STACK + " -> a check=entity live");
        problem("must say live", h, MOB, "  a()" + STACK + " -> a check=entity");
    }

    @Test
    void nbtAndItemGeneratedShapes() {
        PortSpec s = spec("#furnace-ports 1 1.21.1 area=2", MOB,
                "  addAdditionalSaveData(" + TAG + ")V -> addAdditionalSaveData check=entity inout=0",
                "  a(" + STACK + TAG + ")" + STACK + " -> a check=entity copy",
                "  b(" + TAG + ")" + TAG + " -> b check=entity inout=0");
        String api = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/EntityCorePort.java");
        assertTrue(api.contains("void mob$addAdditionalSaveData(org.domi.furnace.api.entity.Entity self, org.domi.furnace.api.nbt.NbtCompound a0);"), api);
        assertTrue(api.contains("org.domi.furnace.api.item.ItemStack mob$a(org.domi.furnace.api.entity.Entity self, org.domi.furnace.api.item.ItemStack a0, org.domi.furnace.api.nbt.NbtCompound a1);"), api);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/EntityCorePortImpl.java");
        assertTrue(impl.contains("        org.domi.furnace.server.net.io.nbt.NbtCompound t0 = PortKinds.nbt(a0);\n"
                + "        PortKinds.entity(e, org.domi.furnace.server.entity.Mob.class, W0).addAdditionalSaveData(t0);\n"
                + "        PortKinds.nbtBack(t0, a0);\n    }"), impl);
        assertTrue(impl.contains("return PortKinds.itemOut(PortKinds.entity(e, org.domi.furnace.server.entity.Mob.class, W1).a(PortKinds.item(a0, W1), PortKinds.nbt(a1)));"), impl);
        assertTrue(impl.contains("org.domi.furnace.api.nbt.NbtCompound r = PortKinds.nbtOut(PortKinds.entity(e, org.domi.furnace.server.entity.Mob.class, W2).b(t0));\n"
                + "        PortKinds.nbtBack(t0, a0);\n        return r;"), impl);
        String stubs = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/EntityCorePorts.java");
        assertTrue(stubs.contains("org.domi.furnace.api.nbt.NbtCompound n0 = Peers.nbt(a0, W0);\n"
                + "            b().mob$addAdditionalSaveData(Peers.entity(self, W0), n0);\n            Peers.nbtBack(n0, a0);"), stubs);
        assertTrue(stubs.contains("public static net.minecraft.world.item.ItemStack Mob$a(Object self, Object a0, Object a1)"), stubs);
        assertTrue(stubs.contains("return Peers.itemOf(b().mob$a(Peers.entity(self, W1), Peers.item(a0, W1), Peers.nbt(a1, W1)));"), stubs);
        assertTrue(stubs.contains("net.minecraft.nbt.CompoundTag r = Peers.nbtOf(b().mob$b(Peers.entity(self, W2), n0));\n"
                + "            Peers.nbtBack(n0, a0);\n            return r;"), stubs);
    }

    @Test
    void problemsStopGeneration() {
        PortSpec bad = spec(HEAD, CROP, "  a()V -> a check=menu");
        assertThrows(IllegalStateException.class, () -> PortGen.generate("api", List.of(bad)));
    }

    /** 저장소의 실제 명세가 문제 없이 읽히고 세 모드가 모두 만들어진다. */
    @Test
    void repositorySpecsAreClean() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle.kts"))) root = root.getParent();
        Path dir = root.resolve("furnace-compat-paper/src/shimspec/ports-1.21.1");
        List<PortSpec> specs = PortSpec.readDir(dir);
        assertTrue(!specs.isEmpty(), "no .ports files in " + dir);
        List<String> problems = new ArrayList<>();
        for (PortSpec s : specs) problems.addAll(s.problems);
        assertEquals(List.of(), problems);
        for (String mode : List.of("api", "server", "compat")) assertTrue(!PortGen.generate(mode, specs).isEmpty(), mode);
    }
}
