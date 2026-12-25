package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.get;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.set;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.kyori.adventure.util.TriState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 블록 효과 훑기·이름 풀이 명령 출처·가루 신호 표시·수레 마찰·폭발 수레 세기·누른 키·던진 진주 — 전체 껍데기 쪽({@link MotionFieldsShellTest}). */
public final class ShimMotionFieldsProbe {
    private static FurnaceTestServer server;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimMotionFieldsProbe() {}

    private static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        try (FurnaceTestServer s = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).start()) {
            server = s;
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Mover");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            CraftWorld world = (CraftWorld) Bukkit.getWorlds().get(0);
            ServerPlayer player = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            on(() -> {
                blocks(out, world);
                minecart(out, world);
                creakingHeart(out, world);
                newMembers(out, world, player);
                player(out, player);
                return null;
            });
        }
        return out;
    }

    private static void blocks(List<String> out, CraftWorld world) {
        ServerLevel level = world.getHandle();
        int x = at.x() + 3, y = at.y() + 1, z = at.z() + 3;
        world.getBlockAt(x, y, z).setType(Material.CACTUS, false);
        Cow cow = world.spawn(new Location(world, x + 0.5, y, z + 0.5), Cow.class);
        Entity handle = ((CraftEntity) cow).getHandle();
        double before = cow.getHealth();
        call(handle, "applyEffectsFromBlocks");
        check(out, "cactus hurts through applyEffectsFromBlocks", true, cow.getHealth() < before);
        check(out, "no movement is left", List.of(), get(handle, "Entity$movementThisTick"));
        check(out, "no block is left", Set.of(), get(handle, "Entity$blocksInside"));
        var source = (net.minecraft.commands.CommandSourceStack) call(handle, "createCommandSourceStackForNameResolution", level);
        check(out, "name resolution sender", cow, source.getBukkitSender());
        cow.remove();
        world.getBlockAt(x, y, z).setType(Material.AIR, false);

        // 가루 옆의 가루는 재는 동안 신호를 내지 않는다
        world.getBlockAt(x, y - 1, z).setType(Material.STONE, false);
        world.getBlockAt(x, y, z).setType(Material.REDSTONE_WIRE, false);
        Object wire = net.minecraft.world.level.block.Blocks.REDSTONE_WIRE;
        BlockPos pos = new BlockPos(x, y, z);
        check(out, "wire alone", 0, call(wire, "getBlockSignal", level, pos));
        world.getBlockAt(x + 1, y, z).setType(Material.REDSTONE_BLOCK, false);
        check(out, "wire next to a redstone block", 15, call(wire, "getBlockSignal", level, pos));
        check(out, "wires signal again", true, get(wire, "RedStoneWireBlock$shouldSignal"));
        world.getBlockAt(x + 1, y, z).setType(Material.AIR, false);
        world.getBlockAt(x, y, z).setType(Material.AIR, false);
    }

    private static void minecart(List<String> out, CraftWorld world) {
        ExplosiveMinecart cart = world.spawn(new Location(world, at.x() + 5.5, at.y() + 1, at.z() + 0.5), ExplosiveMinecart.class);
        Object handle = ((CraftEntity) cart).getHandle();
        Object behavior = get(handle, "AbstractMinecart$behavior");
        check(out, "friction starts unset", TriState.NOT_SET, get(handle, "AbstractMinecart$frictionState"));
        check(out, "empty cart slows down", 0.96, call(behavior, "getSlowdownFactor"));
        cart.setFrictionState(TriState.FALSE);
        check(out, "friction set by the API", TriState.FALSE, get(handle, "AbstractMinecart$frictionState"));
        check(out, "frictionless cart", 1.0, call(behavior, "getSlowdownFactor"));
        set(handle, "AbstractMinecart$frictionState", TriState.TRUE);
        check(out, "friction set by the field", TriState.TRUE, cart.getFrictionState());
        check(out, "explosion power", 4.0F, get(handle, "MinecartTNT$explosionPowerBase"));
        set(handle, "MinecartTNT$explosionPowerBase", 2.5F);
        check(out, "explosion power set", 2.5F, cart.getYield());
        cart.setIsIncendiary(true);
        check(out, "incendiary cart", true, get(handle, "MinecartTNT$isIncendiary"));
        set(handle, "MinecartTNT$isIncendiary", false);
        check(out, "incendiary unset by the field", false, cart.isIncendiary());
        cart.setYield(0.0F);
        call(handle, "explode", 0.0);
        check(out, "the cart blew up", false, cart.isValid());
        cart.remove();

        // 새 광산 수레 실험을 켠 서버: 새 움직임 부품과 그 감속 계수
        org.domi.furnace.server.data.FeatureFlags.install(Set.of("minecraft:vanilla", "minecraft:minecart_improvements"));
        try {
            ExplosiveMinecart improved = world.spawn(new Location(world, at.x() + 5.5, at.y() + 1, at.z() + 0.5), ExplosiveMinecart.class);
            Object next = get(((CraftEntity) improved).getHandle(), "AbstractMinecart$behavior");
            check(out, "improved cart behavior", "NewMinecartBehavior", next.getClass().getSimpleName());
            check(out, "improved empty cart slows down", 0.975, call(next, "getSlowdownFactor"));
            improved.setFrictionState(TriState.FALSE);
            check(out, "improved frictionless cart", 1.0, call(next, "getSlowdownFactor"));
            improved.remove();
        } finally {
            org.domi.furnace.server.data.FeatureFlags.install(org.domi.furnace.server.data.FeatureFlags.DEFAULT);
        }
    }

    /** 크리킹 심장: Paper 몸통이 서버 심장·크리킹 값 위에서 돈다. */
    private static void creakingHeart(List<String> out, CraftWorld world) {
        org.domi.furnace.server.data.FeatureFlags.install(Set.of("minecraft:vanilla", "minecraft:winter_drop"));
        try {
            BlockPos pos = new BlockPos(at.x() + 3, at.y() + 1, at.z() - 3);
            var block = world.getBlockAt(pos.getX(), pos.getY(), pos.getZ());
            block.setType(Material.CREAKING_HEART, false);
            Object heart = world.getHandle().getBlockEntity(pos);
            check(out, "heart signal", 0, call(heart, "getAnalogOutputSignal"));
            set(heart, "CreakingHeartBlockEntity$outputSignal", 7);
            check(out, "heart signal set", 7, call(heart, "getAnalogOutputSignal"));
            var target = new net.minecraft.world.phys.Vec3(1.5, 2.5, 3.5);
            set(heart, "CreakingHeartBlockEntity$emitterTarget", target);
            check(out, "heart particle target", target, get(heart, "CreakingHeartBlockEntity$emitterTarget"));

            var creaking = world.spawn(new Location(world, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5), org.bukkit.entity.CreakingTransient.class);
            Object mob = ((CraftEntity) creaking).getHandle();
            check(out, "not this heart's creaking", false, call(heart, "isProtector", mob));
            set(heart, "CreakingHeartBlockEntity$creaking", mob);
            call(mob, "bindToCreakingHeart", pos);
            check(out, "this heart's creaking", true, call(heart, "isProtector", mob));
            check(out, "creaking home", pos, get(mob, "CreakingTransient$homePos"));
            call(heart, "creakingHurt");
            check(out, "hurt call starts the emitter", 100, get(heart, "CreakingHeartBlockEntity$emitter"));
            set(mob, "Creaking$attackAnimationRemainingTicks", 9);
            check(out, "attack animation ticks", 9, get(mob, "Creaking$attackAnimationRemainingTicks"));
            call(heart, "removeProtector", new Object[] {null});
            check(out, "the heart lets go", null, get(heart, "CreakingHeartBlockEntity$creaking"));
            check(out, "the creaking is torn down", true, creaking.isDead());
            block.setType(Material.AIR, false);
        } finally {
            org.domi.furnace.server.data.FeatureFlags.install(org.domi.furnace.server.data.FeatureFlags.DEFAULT);
        }
    }

    /** 1.21.3 에 새로 생겼거나 모양이 바뀐 멤버. */
    private static void newMembers(List<String> out, CraftWorld world, ServerPlayer player) {
        var where = new Location(world, at.x() + 5.5, at.y() + 1, at.z() + 0.5);
        var display = world.spawn(where, org.bukkit.entity.BlockDisplay.class);
        Object handle = ((CraftEntity) display).getHandle();
        call(handle, "updateCulling");
        check(out, "a display without size is always drawn", false, call(handle, "affectedByCulling"));
        display.setDisplayWidth(2.0F);
        display.setDisplayHeight(3.0F);
        check(out, "a sized display is culled", true, call(handle, "affectedByCulling"));
        display.remove();

        var cat = world.spawn(where, org.bukkit.entity.Cat.class);
        check(out, "nobody sleeps next to the cat", false, call(((CraftEntity) cat).getHandle(), "isLyingOnTopOfSleepingPlayer"));
        cat.remove();

        var arrow = world.spawn(where, org.bukkit.entity.Arrow.class);
        call(((CraftEntity) arrow).getHandle(), "setOwnerThroughUUID", player.getUUID());
        check(out, "owner through its uuid", player.getBukkitEntity(), arrow.getShooter());
        arrow.remove();

        var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        var kept = new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.ResourceLocation.parse("test:kept"), 0.1,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
        speed.addPermanentModifier(kept);
        check(out, "permanent modifiers", Set.of(kept), call(speed, "getPermanentModifiers"));
        speed.removeModifier(kept.id());

        var bundle = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.ResourceLocation.parse("minecraft:white_bundle"));
        check(out, "open bundle model", "minecraft:white_bundle_open_front", call(bundle, "openFrontModel").toString());
        check(out, "use animation name", "toot_horn", call(net.minecraft.world.item.ItemUseAnimation.TOOT_HORN, "getSerializedName"));

        ServerLevel level = world.getHandle();
        var chunk = level.getChunk(at.x() >> 4, at.z() >> 4);
        var section = chunk.getSection(chunk.getSectionIndex(at.y() - 1));
        var copy = (net.minecraft.world.level.chunk.LevelChunkSection) call(section, "copy");
        int sx = at.x() & 15, sy = (at.y() - 1) & 15, sz = at.z() & 15;
        check(out, "section copy has the same block", section.getBlockState(sx, sy, sz), copy.getBlockState(sx, sy, sz));
        copy.setBlockState(sx, sy, sz, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
        check(out, "the copy stands alone", false, section.getBlockState(sx, sy, sz).is(net.minecraft.world.level.block.Blocks.GLASS));

        check(out, "loaded chunk count", level.getChunkSource().getLoadedChunksCount(), call(level.getChunkSource(), "getFullChunksCount"));
        boolean animals = world.getAllowAnimals(), monsters = world.getAllowMonsters();
        call(level.getChunkSource(), "setSpawnSettings", !monsters);
        check(out, "only monsters change", List.of(animals, !monsters), List.of(world.getAllowAnimals(), world.getAllowMonsters()));
        world.setSpawnFlags(monsters, animals);
    }

    @SuppressWarnings("unchecked")
    private static void player(List<String> out, ServerPlayer player) {
        var keys = new net.minecraft.world.entity.player.Input(true, false, true, false, false, false, true);
        call(player, "setLastClientInput", keys);
        check(out, "last client input", keys, call(player, "getLastClientInput"));
        check(out, "the API sees it", true, player.getBukkitEntity().getCurrentInput().isForward());
        check(out, "move intent points somewhere", true, ((net.minecraft.world.phys.Vec3) call(player, "getLastClientMoveIntent")).length() > 0.9);
        call(player, "setLastClientInput", new net.minecraft.world.entity.player.Input(false, false, false, false, false, false, false));
        check(out, "particle setting", net.minecraft.server.level.ParticleStatus.ALL, get(player, "ServerPlayer$particleStatus"));

        EnderPearl pearl = player.getBukkitEntity().launchProjectile(EnderPearl.class);
        Object handle = ((CraftEntity) pearl).getHandle();
        var pearls = (Set<Object>) call(player, "getEnderPearls");
        check(out, "thrown pearl is listed", List.of(handle), List.copyOf(pearls));
        call(player, "deregisterEnderPearl", handle);
        check(out, "pearl taken out", 0, pearls.size());
        call(player, "registerEnderPearl", handle);
        check(out, "pearl put back", true, pearls.contains(handle));
        pearl.remove();
        check(out, "removed pearl leaves", 0, pearls.size());
    }
}
