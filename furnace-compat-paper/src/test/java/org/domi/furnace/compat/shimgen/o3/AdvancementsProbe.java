package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.advancements.AdvancementHolder;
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

    public static List<String> run() {
        List<String> out = new ArrayList<>();
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            Path vanilla = Path.of("../tools/vanilla-data/server-" + org.domi.furnace.api.GameVersion.MINECRAFT);
            if (!Files.isDirectory(vanilla.resolve("data/minecraft/advancement"))) throw new IllegalStateException("vanilla data missing: " + vanilla.toAbsolutePath());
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
            var mineStone = new AdvancementHolder(ResourceLocation.parse("minecraft:story/mine_stone"), null);
            check(out, "award", true, adv.award(mineStone, "get_stone"));
            check(out, "award again", false, adv.award(mineStone, "get_stone"));
            check(out, "done after award", true, api.progress(tp.player(), "minecraft:story/mine_stone").isDone());
            check(out, "award unknown criterion", false, adv.award(mineStone, "nope"));
            check(out, "revoke", true, adv.revoke(mineStone, "get_stone"));
            check(out, "not done after revoke", false, api.progress(tp.player(), "minecraft:story/mine_stone").isDone());
            adv.flushDirty(sp);
            adv.setSelectedTab(new AdvancementHolder(ResourceLocation.parse("minecraft:story/root"), null));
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

            // 엔티티 인자: 주인 region 에서
            var loc = tp.player().location();
            BlockPos at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
            ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            var cow = (net.minecraft.world.entity.animal.Animal) EntityType.COW.create(level);
            cow.setPos(new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5));
            var apiAt = new org.domi.furnace.api.world.BlockPos(at.getX(), at.getY(), at.getZ());
            server.onRegion(apiAt, () -> level.addFreshEntity(cow, SpawnReason.CUSTOM));
            server.tick(2);
            server.onRegion(apiAt, () -> { trigger("TAME_ANIMAL", sp, cow); return null; });
            server.tick(2);
            check(out, "tamed", true, api.progress(tp.player(), "minecraft:husbandry/tame_an_animal").isDone());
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

    static ItemStack item(String id) { return ItemStack.fromFurnace(org.domi.furnace.api.item.ItemStack.of(id), 1); }

    /** 트리거 상수는 껍데기 jar 에만 값이 있다 — 이름으로 읽어 이름이 trigger 인 공개 메서드(인자 수가 맞는 것)를 부른다. */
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
