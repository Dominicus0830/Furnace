package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** ServerPlayer 필드 리다이렉트(ServerPlayer server·camera·chatVisibility·language, MinecraftServer onlineMode) — 전체 껍데기 로더에서({@link PlayerFieldsShimTest}). */
public final class PlayerFieldsProbe {
    private PlayerFieldsProbe() {}

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("FieldsProbe");
            server.tick(3);
            ServerPlayer sp = ((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(tp.player())).getHandle();
            if (FieldRedirects.get$ServerPlayer$server(sp) != MinecraftServer.getServer()) out.add("server field");
            if (FieldRedirects.get$ServerPlayer$camera(sp) != sp) out.add("camera must be the player itself when not spectating");
            check(out, "chatVisibility", "FULL", String.valueOf(FieldRedirects.get$ServerPlayer$chatVisibility(sp)));
            check(out, "onlineMode", Compat.furnace().onlineMode(), FieldRedirects.get$MinecraftServer$onlineMode(MinecraftServer.getServer()));
            check(out, "singleplayerProfile", null, MinecraftServer.class.getMethod("getSingleplayerProfile").invoke(MinecraftServer.getServer()));
            // Player.sleepCounter·LivingEntity.frictionState: 서버 플레이어의 값(자는 틱 수·마찰 상태)
            check(out, "sleepCounter default", 0, FieldRedirects.get$Player$sleepCounter(sp));
            FieldRedirects.set$Player$sleepCounter(sp, 7);
            check(out, "sleepCounter set", 7, FieldRedirects.get$Player$sleepCounter(sp));
            FieldRedirects.set$Player$sleepCounter(sp, 0);
            // ServerPlayer.gameProfile(공개 필드, 플러그인이 대입)·listName(서버 탭 이름)
            check(out, "gameProfile name", tp.player().name(), sp.gameProfile.getName());
            var swapped = new com.mojang.authlib.GameProfile(sp.gameProfile.getId(), "SwappedName");
            sp.gameProfile = swapped;
            if (sp.getGameProfile() != swapped) out.add("gameProfile assignment must stay until the server profile changes");
            check(out, "listName default", null, FieldRedirects.get$ServerPlayer$listName(sp));
            FieldRedirects.set$ServerPlayer$listName(sp, net.minecraft.network.chat.Component.literal("Tab Name"));
            check(out, "listName set", "Tab Name", FieldRedirects.get$ServerPlayer$listName(sp).getString());
            FieldRedirects.set$ServerPlayer$listName(sp, null);
            check(out, "frictionState default", net.kyori.adventure.util.TriState.NOT_SET, FieldRedirects.get$LivingEntity$frictionState(sp));
            FieldRedirects.set$LivingEntity$frictionState(sp, net.kyori.adventure.util.TriState.TRUE);
            check(out, "frictionState set", net.kyori.adventure.util.TriState.TRUE, FieldRedirects.get$LivingEntity$frictionState(sp));
            FieldRedirects.set$LivingEntity$frictionState(sp, net.kyori.adventure.util.TriState.NOT_SET);
            try {
                Class<?> stats = Class.forName("net.minecraft.stats.Stats");
                Object customType = stats.getField("CUSTOM").get(null);
                Object jumpId = stats.getField("JUMP").get(null);
                Object jump = customType.getClass().getMethod("get", Object.class).invoke(customType, jumpId);
                net.minecraft.stats.ServerStatsCounter counter = FieldRedirects.get$ServerPlayer$stats(sp);
                if (counter != FieldRedirects.get$ServerPlayer$stats(sp)) out.add("stats counter must be one per player");
                net.minecraft.stats.Stat<?> jumpStat = (net.minecraft.stats.Stat<?>) jump;
                var bukkit = sp.getBukkitEntity();
                check(out, "stat start", bukkit.getStatistic(org.bukkit.Statistic.JUMP), counter.getValue(jumpStat));
                counter.setValue(sp, jumpStat, 5);
                check(out, "stat after set (server)", 5, bukkit.getStatistic(org.bukkit.Statistic.JUMP));
                check(out, "stat after set (counter)", 5, counter.getValue(jumpStat));
                // 통계 맵·바뀐 표시·파일 보기(2026-12-21): Paper 몸통(getValue(종류, 값)·toJson·markAllDirty·parseLocal)이 서버 통계를 읽고 쓴다
                check(out, "stat by type and value", 5, call(counter, "getValue", new Class<?>[] {Class.forName("net.minecraft.stats.StatType"), Object.class}, customType, jumpId));
                var map = FieldRedirects.get$StatsCounter$stats(counter);
                check(out, "stats map getInt", 5, map.getInt(jumpStat));
                check(out, "stats map contains", true, map.containsKey(jumpStat));
                boolean mapHasJump = false;
                for (var e : ((it.unimi.dsi.fastutil.objects.Object2IntMap<net.minecraft.stats.Stat<?>>) map).object2IntEntrySet()) mapHasJump |= e.getKey().equals(jumpStat) && e.getIntValue() == 5;
                check(out, "stats map entry set", true, mapHasJump);
                java.lang.reflect.Method toJson = net.minecraft.stats.ServerStatsCounter.class.getDeclaredMethod("toJson");
                toJson.setAccessible(true);
                String json = (String) toJson.invoke(counter);
                check(out, "toJson has jump " + json, true, json.contains("\"minecraft:custom\":{") && json.contains("\"minecraft:jump\":5") && json.contains("\"DataVersion\""));
                var dirty = FieldRedirects.get$ServerStatsCounter$dirty(counter);
                dirty.clear();
                check(out, "dirty cleared", 0, dirty.size());
                call(counter, "markAllDirty", new Class<?>[0]);
                check(out, "dirty after markAllDirty", true, dirty.contains(jumpStat));
                check(out, "file name", sp.getUUID() + ".json", FieldRedirects.get$ServerStatsCounter$file(counter).getName());
                call(counter, "parseLocal", new Class<?>[] {Class.forName("com.mojang.datafixers.DataFixer"), String.class}, net.minecraft.util.datafix.DataFixers.getDataFixer(), "{\"stats\":{\"minecraft:custom\":{\"minecraft:jump\":9}},\"DataVersion\":3955}");
                check(out, "parseLocal merges", 9, bukkit.getStatistic(org.bukkit.Statistic.JUMP));
            } catch (ReflectiveOperationException | RuntimeException e) {
                out.add("stats: " + e + (e.getCause() != null ? " cause " + e.getCause() + " at " + e.getCause().getStackTrace()[0] + " / " + e.getCause().getStackTrace()[1] : ""));
            }
            // 플레이어 날씨·리스폰 지점(서버 값), 패킷 처리자의 player·cserver(손 필드)
            check(out, "weather none", null, FieldRedirects.get$ServerPlayer$weather(sp));
            sp.setPlayerWeather(org.bukkit.WeatherType.DOWNFALL, true);
            check(out, "weather field", org.bukkit.WeatherType.DOWNFALL, FieldRedirects.get$ServerPlayer$weather(sp));
            check(out, "weather bukkit", org.bukkit.WeatherType.DOWNFALL, sp.getBukkitEntity().getPlayerWeather());
            sp.resetPlayerWeather();
            check(out, "weather reset", null, sp.getPlayerWeather());
            check(out, "respawn none pos", null, FieldRedirects.get$ServerPlayer$respawnPosition(sp));
            check(out, "respawn none dim", net.minecraft.world.level.Level.OVERWORLD, FieldRedirects.get$ServerPlayer$respawnDimension(sp));
            var bw = sp.getBukkitEntity().getWorld();
            sp.getBukkitEntity().setBedSpawnLocation(new org.bukkit.Location(bw, 10, 70, -4, 90.0F, 0.0F), true);
            check(out, "respawn pos", new net.minecraft.core.BlockPos(10, 70, -4), FieldRedirects.get$ServerPlayer$respawnPosition(sp));
            check(out, "respawn angle", 90.0F, FieldRedirects.get$ServerPlayer$respawnAngle(sp));
            check(out, "respawn forced", true, FieldRedirects.get$ServerPlayer$respawnForced(sp));
            check(out, "respawn dim", net.minecraft.world.level.Level.OVERWORLD, FieldRedirects.get$ServerPlayer$respawnDimension(sp));
            // NMS setRespawnPosition: 서버 PlayerVitals 가 값을 쓰고 차원도 바뀐다(2026-12-20). 지우면 오버월드·0·강제 아님.
            var nether = net.minecraft.world.level.Level.NETHER;
            check(out, "setRespawnPosition ok", true, sp.setRespawnPosition(nether, new net.minecraft.core.BlockPos(3, 64, 9), 45.0F, false, false,
                    com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.Cause.UNKNOWN));
            check(out, "nms respawn pos", new net.minecraft.core.BlockPos(3, 64, 9), FieldRedirects.get$ServerPlayer$respawnPosition(sp));
            check(out, "nms respawn dim", nether, FieldRedirects.get$ServerPlayer$respawnDimension(sp));
            check(out, "nms respawn angle", 45.0F, FieldRedirects.get$ServerPlayer$respawnAngle(sp));
            check(out, "nms respawn forced", false, FieldRedirects.get$ServerPlayer$respawnForced(sp));
            sp.setRespawnPosition(net.minecraft.world.level.Level.OVERWORLD, null, 0.0F, false, false, com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.Cause.UNKNOWN);
            check(out, "nms respawn cleared pos", null, FieldRedirects.get$ServerPlayer$respawnPosition(sp));
            check(out, "nms respawn cleared dim", net.minecraft.world.level.Level.OVERWORLD, FieldRedirects.get$ServerPlayer$respawnDimension(sp));
            // 공개 CommandSourceStack 생성자(2026-12-20): 출처·좌표·시선·월드·권한·이름을 직접 정한다. 서버 출처는 콘솔, 실행 엔티티가 있으면 그 엔티티.
            var ms = net.minecraft.server.MinecraftServer.getServer();
            var pos = new net.minecraft.world.phys.Vec3(1.5, 64.0, -2.5);
            var rot = new net.minecraft.world.phys.Vec2(10.0F, 20.0F);
            var plain = new net.minecraft.commands.CommandSourceStack(ms, pos, rot, ms.overworld(), 3, "probe", net.minecraft.network.chat.Component.literal("probe"), ms, null);
            check(out, "stack pos", pos, plain.getPosition());
            check(out, "stack rot", rot, plain.getRotation());
            check(out, "stack level", ms.overworld(), plain.getLevel());
            check(out, "stack entity", null, plain.getEntity());
            check(out, "stack source", ms, FieldRedirects.get$CommandSourceStack$source(plain));
            check(out, "stack name", "probe", FieldRedirects.get$CommandSourceStack$textName(plain));
            check(out, "stack perm", 3, FieldRedirects.get$CommandSourceStack$permissionLevel(plain));
            if (!(plain.getBukkitSender() instanceof org.bukkit.command.ConsoleCommandSender)) out.add("stack console sender " + plain.getBukkitSender());
            var asPlayer = new net.minecraft.commands.CommandSourceStack(ms, pos, rot, ms.overworld(), 2, "pl", net.minecraft.network.chat.Component.literal("pl"), ms, sp);
            check(out, "stack entity set", sp, asPlayer.getEntity());
            check(out, "stack entity sender", sp.getBukkitEntity(), asPlayer.getBukkitSender());
            check(out, "stack with perm", 4, FieldRedirects.get$CommandSourceStack$permissionLevel(asPlayer.withPermission(4)));
            // setCamera(2026-12-20): 관전 시점 설정·되돌리기를 서버 Region.setCamera 가 한다(대상 자리 보정 텔레포트·카메라 패킷). 한 틱 안에 끝난다.
            var bukkitPlayer = sp.getBukkitEntity();
            bukkitPlayer.setGameMode(org.bukkit.GameMode.SPECTATOR);
            server.tick(2);
            var pigAt = bukkitPlayer.getLocation().add(3, 0, 0);
            var pig = server.onRegion(new org.domi.furnace.api.world.BlockPos(pigAt.getBlockX(), pigAt.getBlockY(), pigAt.getBlockZ()),
                    () -> pigAt.getWorld().spawnEntity(pigAt, org.bukkit.entity.EntityType.PIG));
            server.tick(2);
            var pigHandle = ((org.bukkit.craftbukkit.entity.CraftEntity) pig).getHandle();
            var playerAt = new org.domi.furnace.api.world.BlockPos(bukkitPlayer.getLocation().getBlockX(), bukkitPlayer.getLocation().getBlockY(), bukkitPlayer.getLocation().getBlockZ());
            // 플레이어를 가진 region 스레드에서 부르면 Paper 처럼 바로 반영된다(호출 직후 camera 필드가 새 값)
            var immediate = server.onRegion(playerAt, () -> { sp.setCamera(pigHandle); return FieldRedirects.get$ServerPlayer$camera(sp); });
            check(out, "camera set (immediate)", pigHandle, immediate);
            var back = server.onRegion(playerAt, () -> { sp.setCamera(null); return FieldRedirects.get$ServerPlayer$camera(sp); });
            check(out, "camera reset (immediate)", sp, back);
            // PlayerList.setUsingWhiteList(2026-12-20): 서버 허용 목록 켜짐을 바꾼다(필드 보기가 그 값을 비춘다)
            var plist = ms.getPlayerList();
            plist.setUsingWhiteList(true);
            check(out, "whitelist on", true, FieldRedirects.get$PlayerList$doWhiteList(plist));
            plist.setUsingWhiteList(false);
            check(out, "whitelist off", false, FieldRedirects.get$PlayerList$doWhiteList(plist));
            if (sp.connection.player != sp) out.add("listener player");
            if (FieldRedirects.get$ServerPlayer$textFilter(sp) == null) out.add("textFilter");
            if (FieldRedirects.get$ServerPlayer$chatSession(sp) != null) out.add("chatSession");
            String lang = language(sp);
            check(out, "language", sp.getBukkitEntity().getLocale(), lang);
            try {
                net.minecraft.stats.ServerRecipeBook book = FieldRedirects.get$ServerPlayer$recipeBook(sp);
                // 시험 서버에는 데이터 팩(레시피)이 없다 — 모르는 레시피는 0 개로 끝나고 주인 스레드 홉이 막히지 않는 것까지만 본다(발견·잊기 수는 서버 PluginRecipeApiTest 가 증명)
                var id = new net.minecraft.resources.ResourceLocation("furnaceprobe:bones");
                net.minecraft.world.item.crafting.Recipe<?> holder = new net.minecraft.world.item.crafting.ShapelessRecipe(id, "", net.minecraft.world.item.crafting.CraftingBookCategory.MISC,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE_MEAL), net.minecraft.core.NonNullList.create());
                check(out, "recipe before", false, book.contains(id));
                check(out, "recipe unknown add", 0, ticking(server, () -> book.addRecipes(List.of(holder), sp)));
                check(out, "recipe unknown contains", false, book.contains(holder));
                check(out, "recipe unknown remove", 0, ticking(server, () -> book.removeRecipes(List.of(holder), sp)));
                var crafting = net.minecraft.world.inventory.RecipeBookType.CRAFTING;
                var smoker = net.minecraft.world.inventory.RecipeBookType.SMOKER;
                book.setBookSetting(smoker, true, true);
                book.setOpen(crafting, true);
                check(out, "setting open", true, book.isOpen(crafting));
                check(out, "setting filter untouched", false, book.isFiltering(crafting));
                check(out, "smoker", true, book.isOpen(smoker) && book.isFiltering(smoker));
                var settings = book.getBookSettings();
                check(out, "settings copy", true, settings.isOpen(smoker) && settings.isFiltering(smoker) && settings.isOpen(crafting));
                book.setFiltering(crafting, true);
                check(out, "setFiltering", true, book.isFiltering(crafting));
                book.addHighlight(holder);
                check(out, "highlight", true, book.willHighlight(holder));
                var nbt = book.toNbt();
                check(out, "nbt open", true, nbt.getBoolean("isGuiOpen"));
                check(out, "nbt smoker", true, nbt.getBoolean("isSmokerFilteringCraftable"));
                book.removeHighlight(holder);
                check(out, "highlight removed", false, book.willHighlight(holder));
                var tag = new net.minecraft.nbt.CompoundTag();
                tag.putBoolean("isFurnaceGuiOpen", true);
                book.fromNbt(tag, null);
                check(out, "fromNbt furnace", true, book.isOpen(net.minecraft.world.inventory.RecipeBookType.FURNACE));
                check(out, "fromNbt reset crafting", false, book.isOpen(crafting));
                var view = FieldRedirects.get$RecipeBook$highlight(book);
                check(out, "highlight view add", true, view.add(id));
                check(out, "highlight view has", true, view.contains(id) && view.size() == 1 && book.willHighlight(holder));
                check(out, "highlight view remove", true, view.remove(id) && view.isEmpty());
                check(out, "known view empty", true, FieldRedirects.get$RecipeBook$known(book).isEmpty());
                check(out, "bookSettings field", true, FieldRedirects.get$RecipeBook$bookSettings(book).isOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING) == book.isOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING));
                check(out, "recipe book per player", true, book == FieldRedirects.get$ServerPlayer$recipeBook(sp));
            } catch (Throwable e) {
                out.add("recipeBook: " + e);
            }
            try {
                ticking(server, () -> {
                    sp.updateOptions(new net.minecraft.network.protocol.game.ServerboundClientInformationPacket("de_de", 6, net.minecraft.world.entity.player.ChatVisiblity.SYSTEM,
                            false, 0x7f, net.minecraft.world.entity.HumanoidArm.LEFT, false, false));
                    return 0;
                });
                check(out, "language after options", "de_de", language(sp));
                check(out, "chatVisibility after options", "SYSTEM", String.valueOf(FieldRedirects.get$ServerPlayer$chatVisibility(sp)));
                check(out, "skin parts", 0x7f, sp.getBukkitEntity().furnaceHandle().skinParts());
            } catch (Throwable e) {
                out.add("updateOptions: " + e);
            }
        } finally {
            server.close();
        }
        return out;
    }

    /** 주인 스레드로 넘겨 기다리는 호출은 시험 서버가 틱을 돌려야 끝난다 — 다른 스레드에서 부르고 끝날 때까지 틱한다. */
    private static int ticking(FurnaceTestServer server, java.util.function.IntSupplier call) throws Exception {
        var f = java.util.concurrent.CompletableFuture.supplyAsync(call::getAsInt);
        for (int i = 0; i < 400 && !f.isDone(); i++) { server.tick(1); Thread.sleep(5); }
        return f.get(5, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static Object call(Object target, String name, Class<?>[] types, Object... args) throws ReflectiveOperationException {
        java.lang.reflect.Method m = target.getClass().getMethod(name, types);
        return m.invoke(target, args);
    }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 바닐라 {@code ServerPlayer#locale} 필드(플러그인이 직접 읽는다). */
    private static String language(net.minecraft.server.level.ServerPlayer sp) {
        try {
            return (String) net.minecraft.server.level.ServerPlayer.class.getField("locale").get(sp);
        } catch (ReflectiveOperationException e) {
            return "no locale field: " + e;
        }
    }
}
