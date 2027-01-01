package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * 필드 리다이렉트 {@code => bound}(2026-12-16): 호환 명세의 bound 줄마다 서버 길찾기·제어 클래스에 같은 이름·같은 원시형(또는 열거형) 필드가 있고, 쓰기 줄이면 final 이 아니다.
 * 묶인 보기가 부르는 {@link NamedFields} 가 그 자리에서 던지지 않는지 서버만으로 본다(전체 껍데기 시험은 몇 줄만 돌려 본다).
 */
class NamedFieldsSpecTest {

    private static final List<String> SERVER_PACKAGES = List.of(
            "org.domi.furnace.server.entity.ai.control.", "org.domi.furnace.server.entity.ai.navigation.",
            "org.domi.furnace.server.entity.ai.behavior.", "org.domi.furnace.server.entity.ai.brain.", "org.domi.furnace.server.entity.ai.sensing.",
            "org.domi.furnace.server.block.entity.", "org.domi.furnace.server.world.gameevent.",
            "org.domi.furnace.server.entity.");   // BaseSpawner(스포너 수레), ItemBasedSteering(돼지·스트라이더 막대 가속, 2026-12-19)

    private static final java.util.Set<String> WRITABLE_VIEW_BUILT = java.util.Set.of("BaseSpawner#nextSpawnData", "BaseSpawner#spawnPotentials",
            "TrialSpawner#normalConfig", "TrialSpawner#ominousConfig",
            "TrialSpawnerData#nextSpawnData", "TrialSpawnerData#ejectingLootTable", "TrialSpawner#playerDetector",
            "VaultSharedData#displayItem", "VaultSharedData#connectedPlayers", "Data#currentVibration");

    /** 서버 필드가 아니라 보기가 만드는 객체 필드(읽기 전용) — 서버에 같은 이름 칸이 있는지만 본다. */
    private static final java.util.Set<String> VIEW_BUILT = java.util.Set.of("Brain#sensors", "BaseSpawner#nextSpawnData", "BaseSpawner#spawnPotentials",
            "TrialSpawner#normalConfig", "TrialSpawner#ominousConfig", "TrialSpawner#data",
            "TrialSpawnerData#detectedPlayers", "TrialSpawnerData#currentMobs", "TrialSpawnerData#nextSpawnData", "TrialSpawnerData#ejectingLootTable",
            "TrialSpawner#stateAccessor", "TrialSpawner#playerDetector", "BeeData#occupant",
            "VaultServerData#rewardedPlayers", "VaultServerData#itemsToEject", "VaultSharedData#displayItem", "VaultSharedData#connectedPlayers",
            "Data#currentVibration", "Data#selectionStrategy");

    /** 서버에 칸이 없고 보기가 Paper 의 늘 같은 값을 주는 칸(읽기 전용) — 시련 스포너 엔티티 고르기(Paper 블록 엔티티가 늘 SELECT_FROM_LEVEL). */
    private static final java.util.Set<String> VIEW_ONLY = java.util.Set.of("TrialSpawner#entitySelector");

    /** 서버에 칸이 없고 보기가 스스로 답하는 칸 — 퍼지는 덩어리의 월드는 그 촉매의 월드다(NmsSculk, 다른 월드 쓰기는 거절). */
    private static final java.util.Set<String> VIEW_SERVED = java.util.Set.of("SculkSpreader#level");

    /** 서버에 같은 이름 클래스가 없고 다른 서버 객체의 칸을 보기가 조작으로 읽고 쓰는 칸 → 그 서버 클래스·필드(있는지만 본다). ItemCooldowns 는 서버 플레이어가 표를 든다(2026-12-21). */
    private static final Map<String, String[]> ELSEWHERE = Map.ofEntries(
            // 드래곤 전투: 형이 다른 값은 DragonFightCalls 가 바꿔 읽고 쓴다
            Map.entry("EndDragonFight#dragonUUID", new String[] {"org.domi.furnace.server.entity.EndDragonFight", "dragonUUID"}),
            Map.entry("EndDragonFight#portalLocation", new String[] {"org.domi.furnace.server.entity.EndDragonFight", "portalLocation"}),
            Map.entry("EndDragonFight#respawnStage", new String[] {"org.domi.furnace.server.entity.EndDragonFight", "respawnStage"}),
            Map.entry("EndDragonFight#respawnCrystals", new String[] {"org.domi.furnace.server.entity.EndDragonFight", "respawnCrystals"}),
            Map.entry("ItemCooldowns#cooldowns", new String[] {"org.domi.furnace.server.entity.Player", "cooldowns"}),
            Map.entry("ItemCooldowns#tickCount", new String[] {"org.domi.furnace.server.entity.Player", "cooldownTick"}),
            // 끈 정보(2026-12-22): 보기가 서버 끈을 CommonNamedFields 의 Leashable#… 으로 읽고 쓴다. 칸은 몹과 배에 있다
            Map.entry("LeashData#leashHolder", new String[] {"org.domi.furnace.server.entity.Mob", "leashHolder"}),
            Map.entry("LeashData#delayedLeashInfo", new String[] {"org.domi.furnace.server.entity.Mob", "leashPending"}),
            // 명령 블록 상태(2026-12-21): 보기가 서버 BaseCommandBlock 의 칸을 EntityEdit.OnCommandBlock 으로 읽고 쓴다(글 칸은 Component ↔ Text 로 바꾼다)
            Map.entry("BaseCommandBlock#command", new String[] {"org.domi.furnace.server.block.entity.BaseCommandBlock", "command"}),
            Map.entry("BaseCommandBlock#customName", new String[] {"org.domi.furnace.server.block.entity.BaseCommandBlock", "customName"}),
            Map.entry("BaseCommandBlock#lastOutput", new String[] {"org.domi.furnace.server.block.entity.BaseCommandBlock", "lastOutput"}),
            Map.entry("BaseCommandBlock#successCount", new String[] {"org.domi.furnace.server.block.entity.BaseCommandBlock", "successCount"}),
            Map.entry("BaseCommandBlock#trackOutput", new String[] {"org.domi.furnace.server.block.entity.BaseCommandBlock", "trackOutput"}),
            Map.entry("BaseCommandBlock#updateLastExecution", new String[] {"org.domi.furnace.server.block.entity.BaseCommandBlock", "updateLastExecution"}),
            Map.entry("BaseCommandBlock#lastExecution", new String[] {"org.domi.furnace.server.block.entity.BaseCommandBlock", "lastExecution"}),
            // 전리품 용기 다시 채우기 기록(2026-12-22): 보기가 서버 LootableData 의 칸을 EntityEdit.OnLootable 로 읽고 쓴다
            Map.entry("PaperLootableInventoryData#lastFill", new String[] {"org.domi.furnace.server.loot.LootableData", "lastFill"}),
            Map.entry("PaperLootableInventoryData#nextRefill", new String[] {"org.domi.furnace.server.loot.LootableData", "nextRefill"}),
            Map.entry("PaperLootableInventoryData#numRefills", new String[] {"org.domi.furnace.server.loot.LootableData", "numRefills"}),
            // 엔더 상자 칸(2026-12-22): 접속한 플레이어의 PlayerEnderChestContainer 만 서버 칸을 비춘 목록을 준다(NmsPlayerEnderChest)
            Map.entry("SimpleContainer#items", new String[] {"org.domi.furnace.server.entity.EnderChestInventory", "items"}),
            // 블록 엔티티가 품은 Paper 객체(2026-12-22): 서버는 여는 사람 수·뚜껑·노래를 블록 엔티티가 직접 든다
            Map.entry("ContainerOpenersCounter#openCount", new String[] {"org.domi.furnace.server.block.entity.OpenersBlockEntity", "openCount"}),
            Map.entry("ContainerOpenersCounter#opened", new String[] {"org.domi.furnace.server.block.entity.OpenersBlockEntity", "apiOpened"}),
            Map.entry("ContainerOpenersCounter#maxInteractionRange", new String[] {"org.domi.furnace.server.block.entity.OpenersBlockEntity", "INTERACTION_RANGE"}),
            Map.entry("ChestLidController#shouldBeOpen", new String[] {"org.domi.furnace.server.block.entity.OpenersBlockEntity", "lidOpen"}),
            Map.entry("JukeboxSongPlayer#song", new String[] {"org.domi.furnace.server.block.entity.JukeboxBlockEntity", "song"}),
            Map.entry("JukeboxSongPlayer#ticksSinceSongStarted", new String[] {"org.domi.furnace.server.block.entity.JukeboxBlockEntity", "ticksSinceSongStarted"}),
            Map.entry("VibrationSelector#currentVibrationData", new String[] {"org.domi.furnace.server.world.gameevent.VibrationSystem$VibrationSelector", "candidate"}),
            // 거래 창에서 고른 거래 번호(2026-12-27): 서버는 거래 창이 여는 보관함이 든다(보기는 CraftInventoryMerchant 로 답한다)
            Map.entry("MerchantContainer#selectionHint", new String[] {"org.domi.furnace.server.menu.MerchantMenu$TradeContainer", "selectionHint"}),
            // 촉매의 퍼지는 덩어리(2026-12-23): 서버 SculkSpreader 는 block.types 에 있고 보기가 NamedBlockEntityFields 의 조작으로 읽고 쓴다
            Map.entry("SculkSpreader#cursors", new String[] {"org.domi.furnace.server.block.types.SculkSpreader", "cursors"}),
            Map.entry("ChargeCursor#pos", new String[] {"org.domi.furnace.server.block.types.SculkSpreader$ChargeCursor", "pos"}),
            Map.entry("ChargeCursor#charge", new String[] {"org.domi.furnace.server.block.types.SculkSpreader$ChargeCursor", "charge"}),
            Map.entry("ChargeCursor#updateDelay", new String[] {"org.domi.furnace.server.block.types.SculkSpreader$ChargeCursor", "updateDelay"}),
            Map.entry("ChargeCursor#decayDelay", new String[] {"org.domi.furnace.server.block.types.SculkSpreader$ChargeCursor", "decayDelay"}),
            Map.entry("ChargeCursor#facings", new String[] {"org.domi.furnace.server.block.types.SculkSpreader$ChargeCursor", "facings"}));

    private static final Map<Character, Class<?>> PRIMS = Map.of('Z', boolean.class, 'B', byte.class, 'C', char.class, 'S', short.class,
            'I', int.class, 'J', long.class, 'F', float.class, 'D', double.class);

    @Test
    void everyBoundLineHasTheServerField() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("settings.gradle.kts"))) root = root.getParent();
        assertTrue(root != null, "저장소 루트를 못 찾았다");
        List<String> problems = new ArrayList<>();
        int lines = 0;
        try (Stream<Path> s = Files.list(root.resolve("furnace-compat-paper/src/shimspec"))) {
            for (Path f : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".spec")).sorted()::iterator) {
                String cls = null;
                for (String l : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                    if (l.isBlank() || l.trim().startsWith("#")) continue;
                    if (!l.startsWith(" ")) {
                        String[] w = l.trim().split("\\s+");
                        cls = w.length > 1 ? w[1] : null;
                        continue;
                    }
                    String t = l.trim();
                    int arrow = t.indexOf("=>");
                    if (arrow < 0 || cls == null) continue;
                    String[] rhs = t.substring(arrow + 2).trim().split("\\s+");
                    if (!rhs[0].equals("bound")) continue;
                    lines++;
                    String head = t.substring(0, arrow).trim();
                    String name = head.substring(0, head.indexOf(':'));
                    String desc = head.substring(head.indexOf(':') + 1);
                    // 안쪽 클래스는 가장 안쪽 이름(생성기 열쇠와 같다 — BeehiveBlockEntity$BeeData → BeeData)
                    String binary = cls.substring(cls.lastIndexOf('.') + 1);
                    String simple = binary.substring(binary.lastIndexOf('$') + 1);
                    String where = f.getFileName() + ": " + simple + "#" + name;
                    if (VIEW_SERVED.contains(simple + "#" + name)) continue;
                    if (VIEW_ONLY.contains(simple + "#" + name)) {
                        if (List.of(rhs).contains("write")) problems.add(where + " — 보기만의 칸은 읽기 전용");
                        continue;
                    }
                    String[] elsewhere = ELSEWHERE.get(simple + "#" + name);
                    if (elsewhere != null) {
                        try {
                            Class.forName(elsewhere[0]).getDeclaredField(elsewhere[1]);
                        } catch (ReflectiveOperationException e) {
                            problems.add(where + " — 서버 " + elsewhere[0] + " 에 " + elsewhere[1] + " 이 없다");
                        }
                        continue;
                    }
                    Class<?> server = serverClass(binary);
                    if (server == null) { problems.add(where + " — 서버에 같은 이름 클래스가 없다"); continue; }
                    java.lang.reflect.Field fld;
                    try {
                        fld = server.getDeclaredField(name);
                    } catch (NoSuchFieldException e) {
                        problems.add(where + " — 서버 " + server.getName() + " 에 필드가 없다");
                        continue;
                    }
                    if (VIEW_BUILT.contains(simple + "#" + name)) {
                        // 쓰기는 보기가 서버 형식으로 바꿔 넣는 칸(BaseSpawner 의 스폰 데이터·후보)만 허용 — 나머지는 읽기 전용
                        if (List.of(rhs).contains("write") && !WRITABLE_VIEW_BUILT.contains(simple + "#" + name)) problems.add(where + " — 보기가 만드는 칸은 읽기 전용");
                        continue;
                    }
                    // 원시형은 같은 형식, 열거형(L…;)은 서버도 열거형이고 상수 이름이 바닐라와 같다(바닐라 상수는 명세 ref 줄 — 여기선 서버 쪽만 본다)
                    boolean ok = desc.length() == 1 ? PRIMS.get(desc.charAt(0)) == fld.getType()
                            : desc.startsWith("L") && fld.getType().isEnum() && enumSimple(desc).equals(fld.getType().getSimpleName());
                    if (!ok) problems.add(where + " — 형식 " + desc + " != 서버 " + fld.getType());
                    boolean write = List.of(rhs).contains("write");
                    if (write && java.lang.reflect.Modifier.isFinal(fld.getModifiers())) problems.add(where + " — 쓰기 줄인데 서버 필드가 final");
                    if (!NamedFields.resolvable(server, simple + "#" + name)) problems.add(where + " — NamedFields 가 못 푼다");
                }
            }
        }
        assertTrue(lines > 0, "bound 줄이 하나도 없다");
        assertEquals(List.of(), problems);
    }

    /** {@code Lnet/…/Behavior$Status;} → {@code Status}. */
    private static String enumSimple(String desc) {
        String n = desc.substring(1, desc.length() - 1);
        return n.substring(Math.max(n.lastIndexOf('/'), n.lastIndexOf('$')) + 1);
    }

    private static Class<?> serverClass(String simple) {
        for (String p : SERVER_PACKAGES) {
            try {
                return Class.forName(p + simple, false, NamedFieldsSpecTest.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                // 다음 패키지
            }
        }
        return null;
    }
}
