package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * ServerPlayer.advancements 와 트리거 연결 줄(2026-12-18) — 전체 껍데기 로더에서({@link AdvancementsShellTest}). 바닐라 데이터 팩을 읽은 서버에
 * 플레이어를 넣고, NMS 로 달성·취소하면 서버 진행이 바뀌는지, {@code CriteriaTriggers.<트리거>.trigger} 가 서버 판정으로 바닐라 과제를 이루는지
 * (조건이 맞는 기준만), 엔티티 인자 트리거를 그 region 에서 부르면 되는지 본다.
 */
public final class AdvancementsProbe {
    private AdvancementsProbe() {}

    static org.domi.furnace.server.data.DataPackManager packs;
    static FurnaceTestServer server;

    static void commands(List<String> out, org.domi.furnace.api.advancement.Advancements api, org.domi.furnace.api.entity.Player player, ServerPlayer sp) throws Exception {
        var commands = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        ShimBlockComponentsProbe.call(Class.forName("net.minecraft.server.commands.AdvancementCommands"), "register", commands);
        var source = ((net.minecraft.commands.CommandSourceStack) ShimBlockComponentsProbe.call(sp, "createCommandSourceStack")).withPermission(2);
        check(out, "command grant", 1, commands.execute("advancement grant @s only minecraft:story/mine_stone", source));
        check(out, "done after the command", true, api.progress(player, "minecraft:story/mine_stone").isDone());
        check(out, "command revoke", 1, commands.execute("advancement revoke @s only minecraft:story/mine_stone", source));
        check(out, "not done after the command", false, api.progress(player, "minecraft:story/mine_stone").isDone());
        check(out, "command grant one criterion", 1, commands.execute("advancement grant @s only minecraft:husbandry/balanced_diet carrot", source));
        check(out, "criterion after the command", true, api.progress(player, "minecraft:husbandry/balanced_diet").awardedCriteria().contains("carrot"));
        check(out, "command revoke one criterion", 1, commands.execute("advancement revoke @s only minecraft:husbandry/balanced_diet carrot", source));
        // 권한 단계가 모자라면 명령이 보이지 않고, 위치를 바꾼 출처도 정한 단계를 지킨다
        for (var low : List.of(source.withPermission(0), source.withPermission(1).withPosition(net.minecraft.world.phys.Vec3.ZERO))) {
            try {
                commands.execute("advancement grant @s only minecraft:story/mine_stone", low);
                out.add("a source below level 2 must not run the command");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) {
                // 모르는 명령
            }
        }
        try {
            commands.execute("advancement revoke @s only minecraft:husbandry/balanced_diet carrot", source);
            out.add("revoking a criterion the player does not have must fail");
        } catch (RuntimeException expected) {
            // 바닐라 commands.advancement.revoke.criterion.to.one.failure — 1.20.1 은 CommandRuntimeException
            if (!expected.getClass().getName().equals("net.minecraft.commands.CommandRuntimeException")) throw expected;
        }
    }

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            Path vanilla = Path.of("../tools/vanilla-data/server-" + org.domi.furnace.api.GameVersion.MINECRAFT);
            if (!Files.isDirectory(vanilla.resolve("data/minecraft/advancements"))) throw new IllegalStateException("vanilla data missing: " + vanilla.toAbsolutePath());
            var tmp = Files.createTempDirectory("adv-probe");
            var ld = org.domi.furnace.server.world.storage.LevelData.create("world", 1234L, true, false, org.domi.furnace.server.world.GameMode.SURVIVAL, false,
                    org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of());
            packs = org.domi.furnace.server.data.DataPackManager.start(vanilla, tmp, ld,
                    org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
            server.internals().dataPacks(packs);
            var tp = server.join("AdvProbe");
            server.tick(3);
            var api = Furnace.server().advancements();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();

            // 손잡이: 리다이렉트와 Paper getAdvancements 몸통이 같은 객체
            PlayerAdvancements adv = FieldRedirects.get$ServerPlayer$advancements(sp);
            if (adv == null) throw new IllegalStateException("no advancements view");
            check(out, "same view", true, adv == FieldRedirects.get$ServerPlayer$advancements(sp));
            check(out, "getAdvancements body", true, adv == (PlayerAdvancements) java.lang.invoke.MethodHandles.publicLookup()   // getMethod 는 모든 서술자를 풀어 Paper 전용 형식에서 넘어진다
                    .findVirtual(ServerPlayer.class, "getAdvancements", java.lang.invoke.MethodType.methodType(PlayerAdvancements.class)).invoke(sp));

            // 달성·취소 → 서버 진행
            var mineStone = advancement("minecraft:story/mine_stone");
            check(out, "award", true, adv.award(mineStone, "get_stone"));
            check(out, "award again", false, adv.award(mineStone, "get_stone"));
            check(out, "done after award", true, api.progress(tp.player(), "minecraft:story/mine_stone").isDone());
            check(out, "award unknown criterion", false, adv.award(mineStone, "nope"));
            check(out, "revoke", true, adv.revoke(mineStone, "get_stone"));
            check(out, "not done after revoke", false, api.progress(tp.player(), "minecraft:story/mine_stone").isDone());
            // 진행 객체: 같은 과제면 같은 객체, 서버 진행이 바로 보인다
            var prog = adv.getOrStartProgress(mineStone);
            check(out, "same progress", true, prog == adv.getOrStartProgress(mineStone));
            check(out, "progress not done", false, prog.isDone());
            check(out, "progress text single requirement", null, prog.getProgressText());
            check(out, "progress toString", "AdvancementProgress{criteria={get_stone=CriterionProgress{obtained=false}}, requirements=[[get_stone]]}", prog.toString());
            check(out, "grantProgress", true, prog.grantProgress("get_stone"));
            check(out, "server sees grant", true, api.progress(tp.player(), "minecraft:story/mine_stone").isDone());
            check(out, "progress live done", true, prog.isDone());
            check(out, "progress has progress", true, prog.hasProgress());
            check(out, "progress percent", 1.0F, prog.getPercent());
            check(out, "criterion done", true, prog.getCriterion("get_stone").isDone());
            check(out, "criterion date", java.util.Date.from(api.progress(tp.player(), "minecraft:story/mine_stone").dateAwarded("get_stone")), prog.getCriterion("get_stone").getObtained());
            check(out, "first date", java.util.Date.from(api.progress(tp.player(), "minecraft:story/mine_stone").dateAwarded("get_stone")), prog.getFirstProgressDate());
            check(out, "completed", List.of("get_stone"), list(prog.getCompletedCriteria()));
            check(out, "unknown criterion", null, prog.getCriterion("nope"));
            check(out, "revokeProgress", true, prog.revokeProgress("get_stone"));
            check(out, "progress live undone", false, prog.isDone());
            check(out, "remaining", List.of("get_stone"), list(prog.getRemainingCriteria()));
            var unknown = adv.getOrStartProgress(Advancement.class.getConstructor(ResourceLocation.class, Advancement.class, net.minecraft.advancements.DisplayInfo.class,
                    net.minecraft.advancements.AdvancementRewards.class, java.util.Map.class, String[][].class, boolean.class)
                    .newInstance(new ResourceLocation("furnace:none"), null, null,
                            net.minecraft.advancements.AdvancementRewards.class.getField("EMPTY").get(null), java.util.Map.of(), new String[0][], false));
            check(out, "unknown advancement empty", java.util.Arrays.asList(false, 0.0F, null), java.util.Arrays.asList(unknown.isDone(), unknown.getPercent(), unknown.getProgressText()));
            check(out, "listener table empty", true, adv.criterionData.isEmpty());

            adv.flushDirty(sp);
            adv.setSelectedTab(advancement("minecraft:story/root"));
            adv.save();

            // 트리거(시험 스레드 — 판정은 플레이어 다음 틱)
            trigger("CONSUME_ITEM", sp, item("minecraft:apple"));
            trigger("CHANGED_DIMENSION", sp, Level.OVERWORLD, Level.END);
            trigger("SLEPT_IN_BED", sp);
            trigger("LOCATION", sp);   // 같은 PlayerTrigger 클래스의 다른 이름 — sleep_in_bed 를 이루면 안 된다(아래에서 따로 본다)
            server.tick(2);
            var diet = api.progress(tp.player(), "minecraft:husbandry/balanced_diet");
            check(out, "consume apple", true, diet.awardedCriteria().contains("apple"));
            check(out, "consume apple only", List.of("apple"), diet.awardedCriteria());
            check(out, "changed dimension to end", true, api.progress(tp.player(), "minecraft:end/root").isDone());
            check(out, "slept in bed", true, api.progress(tp.player(), "minecraft:adventure/sleep_in_bed").isDone());
            check(out, "end trip does not meet the nether condition", false, api.progress(tp.player(), "minecraft:story/enter_the_nether").isDone());
            trigger("CHANGED_DIMENSION", sp, Level.OVERWORLD, Level.NETHER);
            server.tick(2);
            check(out, "entered nether", true, api.progress(tp.player(), "minecraft:story/enter_the_nether").isDone());

            // 여러 요구사항 과제의 진행 글·비율(바닐라 advancements.progress)
            var dietHolder = advancement("minecraft:husbandry/balanced_diet");
            var dietProg = adv.getOrStartProgress(dietHolder);
            int groups = api.progress(tp.player(), "minecraft:husbandry/balanced_diet").snapshot().requirements().size();
            check(out, "diet percent", 1.0F / groups, dietProg.getPercent());
            check(out, "diet text", "1/" + groups, dietProg.getProgressText());

            // 리스너 떼기 → 트리거가 안 먹는다, 다시 읽기 → 저장한 진행으로 돌아가고 다시 먹는다
            adv.save();
            adv.stopListening();
            trigger("CONSUME_ITEM", sp, item("minecraft:bread"));
            server.tick(2);
            check(out, "no trigger after stopListening", false, api.progress(tp.player(), "minecraft:husbandry/balanced_diet").awardedCriteria().contains("bread"));
            adv.reload(null);
            server.tick(1);
            check(out, "reload keeps saved", true, api.progress(tp.player(), "minecraft:husbandry/balanced_diet").awardedCriteria().contains("apple"));
            trigger("CONSUME_ITEM", sp, item("minecraft:bread"));
            server.tick(2);
            check(out, "trigger after reload", true, api.progress(tp.player(), "minecraft:husbandry/balanced_diet").awardedCriteria().contains("bread"));

            // 엔티티 인자: 주인 region 에서
            var loc = tp.player().location();
            BlockPos at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
            ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            var cow = (net.minecraft.world.entity.animal.Animal) EntityType.COW.create(level);
            cow.setPos(new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5));
            var apiAt = new org.domi.furnace.api.world.BlockPos(at.getX(), at.getY(), at.getZ());
            // 바닐라 /advancement 명령(상수마다 몸통이 있는 열거형 Action.GRANT·REVOKE 가 실제로 일한다, 2026-12-22)
            server.awaitPlayersTicking();
            server.onRegion(new org.domi.furnace.api.world.BlockPos((int) Math.floor(sp.getX()), (int) sp.getY(), (int) Math.floor(sp.getZ())), () -> {
                ShimBlockEntityStateProbe.part(out, "commands", () -> commands(out, api, tp.player(), sp));
                return null;
            });
            server.onRegion(apiAt, () -> level.addFreshEntity(cow, SpawnReason.CUSTOM));
            server.tick(2);
            server.onRegion(apiAt, () -> { trigger("TAME_ANIMAL", sp, cow); return null; });
            server.tick(2);
            check(out, "tamed", true, api.progress(tp.player(), "minecraft:husbandry/tame_an_animal").isDone());

            server.onRegion(apiAt, () -> {
                ShimBlockEntityStateProbe.part(out, "plugin calls", () -> pluginCalls(out, sp, level, cow, at));
                return null;
            });
            server.tick(1);
        } catch (Throwable t) {
            out.add("probe threw: " + t);
            java.io.StringWriter sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add(sw.toString());
        } finally {
            if (server != null) server.close();
            server = null;
            if (packs != null) packs.close();   // 자원 관리자를 닫아야 격리 로더가 풀린다(전체 껍데기 시험은 한 JVM 에서 차례로 돈다)
            packs = null;
        }
        return out;
    }

    /** 표본 플러그인이 부르는 모양 그대로(2026-12-23): DiscordSRV·GSit·ImageFrame·AxGraves·FancyHolograms·Dynmap·LagFixer. */
    static void pluginCalls(List<String> out, ServerPlayer sp, ServerLevel level, net.minecraft.world.entity.animal.Animal cow, BlockPos at) throws Exception {
        // DiscordSRV: CraftAdvancement#getHandle 을 반사로 → getDisplay() 의 제목
        var bukkit = Bukkit.getAdvancement(org.bukkit.NamespacedKey.minecraft("story/mine_stone"));
        var handle = (Advancement) bukkit.getClass().getMethod("getHandle").invoke(bukkit);
        Object table = ShimBlockComponentsProbe.call(ShimBlockComponentsProbe.call(sp, "getServer"), "getAdvancements");
        check(out, "getHandle is the server advancement", true, handle == ShimBlockComponentsProbe.call(table, "getAdvancement", handle.getId()));
        Object display = handle.getDisplay();
        check(out, "title", "Stone Age", ((net.minecraft.network.chat.Component) ShimBlockComponentsProbe.call(display, "getTitle")).getString());
        check(out, "bukkit field", bukkit, Advancement.class.getField("bukkit").get(handle));

        // GSit: ServerPlayer.activeEffects 필드를 직접 읽는다
        @SuppressWarnings("unchecked")
        var effects = (java.util.Map<Object, Object>) (java.util.Map<?, ?>) FieldRedirects.get$LivingEntity$activeEffects(sp);   // 플러그인 GETFIELD 가 바뀌는 접근자
        var invisibility = net.minecraft.world.effect.MobEffects.INVISIBILITY;
        check(out, "no effect yet", false, effects.containsKey(invisibility));
        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(invisibility, 200));
        check(out, "live effect", true, effects.containsKey(invisibility));
        check(out, "effect count", 1, effects.size());
        try {
            effects.clear();
            out.add("writing the effect map must be refused");
        } catch (UnsupportedOperationException expected) {
            // 속성·패킷을 건너뛰는 직접 쓰기
        }
        sp.removeEffect(invisibility);
        check(out, "removed", false, effects.containsKey(invisibility));

        // AxGraves·WolfyUtils: 잘못된 SNBT 는 CommandSyntaxException 으로 잡는다
        check(out, "parseTag", 3, net.minecraft.nbt.TagParser.parseTag(" {a:3} ").getInt("a"));
        for (String bad : List.of("{a:", "{a:1} x")) {
            try {
                net.minecraft.nbt.TagParser.parseTag(bad);
                out.add("parseTag must fail for " + bad);
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) {
                check(out, "error marks the place: " + bad, true, expected.getMessage().contains("<--[HERE]"));
            }
        }

        // FancyHolograms: invokeinterface Tag#toString
        net.minecraft.nbt.Tag number = net.minecraft.nbt.IntTag.valueOf(3);
        check(out, "Tag#toString", "3", number.toString());

        // GSit: Level 로 보고 부른 getEntities
        Object lookup = Level.class.getMethod("getEntities").invoke(level);
        check(out, "Level#getEntities", true, cow == ShimBlockComponentsProbe.call(lookup, "get", cow.getId()));

        // Dynmap: ChunkMap 이 물려받은 ChunkStorage#read
        Object chunkMap = ServerLevel.class.getMethod("getChunkSource").invoke(level);
        chunkMap = chunkMap.getClass().getField("chunkMap").get(chunkMap);
        Object read = ShimBlockComponentsProbe.call(chunkMap.getClass().getSuperclass().getMethod("read", net.minecraft.world.level.ChunkPos.class), "invoke", chunkMap,
                new Object[] {new net.minecraft.world.level.ChunkPos(at.getX() >> 4, at.getZ() >> 4)});
        check(out, "ChunkMap#read", true, ((java.util.concurrent.CompletableFuture<?>) read).join() instanceof java.util.Optional<?>);

        // ImageFrame: MapItemSavedData.bannerMarkers 필드
        var world = level.getWorld();
        var view = Bukkit.createMap(world);
        var mapData = level.getMapData("map_" + view.getId());
        var field = mapData.getClass().getDeclaredField("bannerMarkers");
        field.setAccessible(true);
        Object markers = field.get(mapData);
        check(out, "no banners", 0, ((java.util.Map<?, ?>) markers).size());
        var spot = world.getBlockAt(at.getX() + 1, at.getY(), at.getZ());
        spot.setType(org.bukkit.Material.RED_BANNER);
        BlockPos banner = new BlockPos(spot.getX(), spot.getY(), spot.getZ());
        check(out, "banner added", true, mapData.toggleBanner(level, banner));
        check(out, "bannerMarkers", java.util.Set.of("banner-" + banner.getX() + "," + banner.getY() + "," + banner.getZ()), ((java.util.Map<?, ?>) markers).keySet());

        // LagFixer: 상자 수레 getItem·setItem(전리품 다시 채우기 기록을 거친다)
        var cart = (net.minecraft.world.Container) EntityType.CHEST_MINECART.create(level);
        ((net.minecraft.world.entity.Entity) cart).setPos(new Vec3(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5));
        level.addFreshEntity((net.minecraft.world.entity.Entity) cart, SpawnReason.CUSTOM);
        cart.setItem(0, item("minecraft:apple"));
        check(out, "minecart item", true, cart.getItem(0).is(net.minecraft.world.item.Items.APPLE));
    }

    /** 서버 목록의 과제(1.20.1 은 {@code AdvancementHolder} 없이 {@code Advancement} 자체가 열쇠다). */
    static Advancement advancement(String id) throws Exception {
        Object table = ShimBlockComponentsProbe.call(net.minecraft.server.MinecraftServer.getServer(), "getAdvancements");
        return (Advancement) ShimBlockComponentsProbe.call(table, "getAdvancement", new ResourceLocation(id));
    }

    static ItemStack item(String id) { return ItemStack.fromFurnace(org.domi.furnace.api.item.ItemStack.of(id), 1); }

    /** 트리거 상수는 껍데기 jar 에만 값이 있다 — 이름으로 읽어 이름이 trigger 인 공개 메서드(인자 수가 맞는 것)를 부른다. */
    static List<String> list(Iterable<String> it) {
        List<String> l = new ArrayList<>();
        it.forEach(l::add);
        return l;
    }

    static void trigger(String field, Object... args) {
        try {
            Object t = Class.forName("net.minecraft.advancements.CriteriaTriggers").getField(field).get(null);
            if (t == null) throw new IllegalStateException("CriteriaTriggers." + field + " has no value");
            for (var m : t.getClass().getMethods()) {
                if (m.getName().equals("trigger") && m.getParameterCount() == args.length && java.lang.reflect.Modifier.isPublic(m.getModifiers())) {
                    m.invoke(t, args);
                    return;
                }
            }
            throw new IllegalStateException("no trigger method on " + t.getClass().getName());
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new IllegalStateException(field + ".trigger threw", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(field, e);
        }
    }

    static void check(List<String> out, String what, Object want, Object got) {
        if (!Objects.equals(want, got)) out.add(what + ": want " + want + " got " + got);
    }
}
