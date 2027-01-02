// 변환기(furnace-datafix)와 바닐라 DataFixers 를 같은 월드의 NBT 에 돌려 결과를 견준다. tools/datafix/compare/run.py 가 컴파일해 돌린다.
// 바닐라 jar 는 이름이 가려져 있어 실행할 때 대응표에서 찾은 이름을 -Dv.* 로 받는다.
package cmp;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.lang.reflect.*;
import com.google.gson.*;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.DynamicOps;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DSL;
import org.domi.furnace.datafix.DataConverterImpl;
import org.domi.furnace.server.datafix.DataUpgrade.Kind;
import org.domi.furnace.server.net.io.nbt.*;
import org.domi.furnace.server.world.anvil.RegionFileStore;

public class Compare {
    static final int FROM = Integer.getInteger("v.from"), TO = Integer.getInteger("v.to");
    static DataFixer fixer; static DynamicOps<Object> nbtOps; static Method read, write; static Class<?> refs;
    static final DataConverterImpl ours = new DataConverterImpl();
    static final Map<String, int[]> counts = new TreeMap<>();   // kind -> {samples, different}
    static final Map<String, List<String>> diffs = new TreeMap<>();

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Class.forName(name("sharedConstants")).getMethod(name("tryDetectVersion")).invoke(null);
        fixer = (DataFixer) Class.forName(name("dataFixers")).getMethod(name("getDataFixer")).invoke(null);
        nbtOps = (DynamicOps<Object>) Class.forName(name("nbtOps")).getField(name("nbtOpsInstance")).get(null);
        Class<?> nbtIo = Class.forName(name("nbtIo")), compound = Class.forName(name("compoundTag"));
        read = nbtIo.getMethod(name("read"), DataInput.class);
        write = nbtIo.getMethod(name("write"), compound, DataOutput.class);
        refs = Class.forName(name("references"));
        Path world = Path.of(args[0]);
        List<NbtCompound> items = new ArrayList<>();
        NbtList attributes = null;
        for (String[] d : new String[][] {{"region", "c", "CHUNK"}, {"entities", "r", "ENTITY_CHUNK"}, {"poi", "q", "POI_CHUNK"}}) {
            Path dir = world.resolve(d[0]);
            try (var files = Files.list(dir)) {
                for (Path f : files.sorted().toList()) {
                    String[] p = f.getFileName().toString().split("\\.");
                    int rx = Integer.parseInt(p[1]), rz = Integer.parseInt(p[2]);
                    RegionFileStore store = new RegionFileStore(world, d[0]);
                    for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) {
                        byte[] b = store.readChunk(rx * 32 + x, rz * 32 + z);
                        if (b == null) continue;
                        NbtCompound root = NbtIo.read(b);
                        compare(Kind.valueOf(d[2]), d[2], root, (rx * 32 + x) + "," + (rz * 32 + z));
                        collect(root, items);
                        if (d[2].equals("ENTITY_CHUNK")) for (Object e : root.getList("Entities").items()) {
                            NbtCompound ent = (NbtCompound) e;
                            if (ent.getString("id").equals("minecraft:zombie") && ent.contains("attributes")) attributes = ent.getList("attributes").copy();
                        }
                    }
                    store.closeAll();
                }
            }
        }
        for (String[] s : new String[][] {{"scoreboard", "SCOREBOARD"}, {"raids", "RAIDS"}, {"command_storage_furnace", "COMMAND_STORAGE"}, {"chunks", "FORCED_CHUNKS"}}) {
            NbtCompound root = gzip(world.resolve("data").resolve(s[0] + ".dat"));
            compare(Kind.valueOf(s[1]), s[1], root, s[0]);
        }
        NbtCompound data = gzip(world.resolve("level.dat")).getCompound("Data");
        compare(Kind.LEVEL, "LEVEL", data.copy(), "level.dat");
        compare(Kind.WORLD_GEN_SETTINGS, "WORLD_GEN_SETTINGS", data.getCompound("WorldGenSettings").copy(), "level.dat");
        // 플레이어: 월드에서 모은 아이템 전부를 인벤토리·엔더 상자에 넣고 좀비의 속성을 붙인 것
        NbtCompound player = new NbtCompound();
        player.putInt("DataVersion", FROM);
        NbtList inv = new NbtList(NbtIo.TAG_COMPOUND), ender = new NbtList(NbtIo.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) { NbtCompound it = items.get(i).copy(); it.putByte("Slot", (byte) (i % 36)); (i % 2 == 0 ? inv : ender).add(it); }
        for (String id : new String[] {"minecraft:birch_boat", "minecraft:oak_chest_boat"}) {
            NbtCompound ed = new NbtCompound(); ed.putString("id", id.contains("chest") ? "minecraft:chest_boat" : "minecraft:boat"); ed.putByte("NoGravity", (byte) 1);
            NbtCompound comps = new NbtCompound(); comps.putCompound("minecraft:entity_data", ed);
            NbtCompound it = new NbtCompound(); it.putString("id", id); it.putInt("count", 1); it.putCompound("components", comps); it.putByte("Slot", (byte) 20);
            inv.add(it);
        }
        player.putList("Inventory", inv);
        player.putList("EnderItems", ender);
        if (attributes != null) player.putList("attributes", attributes);
        if (FROM >= 4424) {   // 1.21.5~1.21.8 의 부활 지점 꼴(1.21.9 에서 yaw·pitch 로 나뉜다)
            NbtCompound respawn = new NbtCompound();
            respawn.put("pos", new int[] {3, 100, 5}); respawn.putFloat("angle", 90f); respawn.putByte("forced", (byte) 1);
            respawn.putString("dimension", "minecraft:the_nether");
            player.putCompound("respawn", respawn);
        }
        compare(Kind.PLAYER, "PLAYER", player, "synthetic with " + items.size() + " items");
        json(Kind.STATS, "STATS", "{\"stats\":{\"minecraft:custom\":{\"minecraft:jump\":3},\"minecraft:used\":{\"minecraft:boat\":1,\"minecraft:oak_boat\":2},\"minecraft:killed\":{\"minecraft:boat\":1},\"minecraft:mined\":{\"minecraft:chain\":2},\"minecraft:picked_up\":{\"minecraft:chain\":2}}}");
        json(Kind.ADVANCEMENTS, "ADVANCEMENTS", "{\"minecraft:recipes/transportation/oak_boat\":{\"criteria\":{\"in_water\":\"2025-01-01 00:00:00 +0000\"},\"done\":true},\"minecraft:recipes/decorations/chain\":{\"criteria\":{\"has_iron_ingot\":\"2025-01-01 00:00:00 +0000\"},\"done\":true},\"minecraft:adventure/adventuring_time\":{\"criteria\":{\"minecraft:plains\":\"2025-01-01 00:00:00 +0000\"},\"done\":false}}");
        for (var e : counts.entrySet()) System.out.println(e.getKey() + ": " + e.getValue()[0] + " compared, " + e.getValue()[1] + " differ");
        for (var e : diffs.entrySet()) { System.out.println("== " + e.getKey()); e.getValue().stream().limit(15).forEach(x -> System.out.println("  " + x)); }
        System.out.println("items sampled: " + items.size());
    }

    static void collect(Object o, List<NbtCompound> out) {
        if (o instanceof NbtCompound c) {
            if (c.tags().get("id") instanceof String && c.tags().get("count") instanceof Integer) out.add(c);
            for (Object v : c.tags().values()) collect(v, out);
        } else if (o instanceof NbtList l) for (Object v : l.items()) collect(v, out);
    }

    static NbtCompound gzip(Path p) throws IOException {
        try (var in = Files.newInputStream(p)) { return NbtIo.readGzip(in); }
    }

    static void compare(Kind kind, String ref, NbtCompound root, String what) throws Exception {
        root.tags().remove("DataVersion");
        byte[] bytes = NbtIo.toBytes(root, "");
        Object vanillaTag = read.invoke(null, new DataInputStream(new ByteArrayInputStream(bytes)));
        Object fixed = fixer.update((DSL.TypeReference) reference(ref), new Dynamic<>(nbtOps, vanillaTag), FROM, TO).getValue();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write.invoke(null, fixed, new DataOutputStream(out));
        NbtCompound expected = NbtIo.read(out.toByteArray());
        NbtCompound actual = ours.convert(kind, NbtIo.read(bytes), FROM, TO);
        expected.tags().remove("DataVersion");
        actual.tags().remove("DataVersion");
        List<String> d = new ArrayList<>();
        diff("", expected, actual, d);
        int[] c = counts.computeIfAbsent(ref, k -> new int[2]);
        c[0]++;
        if (!d.isEmpty()) { c[1]++; diffs.computeIfAbsent(ref, k -> new ArrayList<>()).addAll(d.stream().limit(6).map(x -> what + " " + x).toList()); }
        // 바뀐 것이 있는지(바닐라가 손댄 표본 수) 따로 센다
        NbtCompound input = NbtIo.read(bytes);
        List<String> changed = new ArrayList<>();
        diff("", input, expected, changed);
        if (!changed.isEmpty()) {
            counts.computeIfAbsent(ref + " (vanilla changed something)", k -> new int[2])[0]++;
        }
    }

    static String name(String key) {
        return Objects.requireNonNull(System.getProperty("v." + key), key);
    }

    static Object reference(String ref) throws Exception {
        return refs.getField(name("ref." + ref)).get(null);
    }

    static void json(Kind kind, String ref, String text) throws Exception {
        JsonObject in = JsonParser.parseString(text).getAsJsonObject();
        JsonElement expected = fixer.update((DSL.TypeReference) reference(ref), new Dynamic<>(JsonOps.INSTANCE, (JsonElement) in.deepCopy()), FROM, TO).getValue();
        JsonObject actual = ours.convert(kind, in.deepCopy(), FROM, TO);
        actual.remove("DataVersion");
        int[] c = counts.computeIfAbsent(ref, k -> new int[2]);
        c[0]++;
        if (!expected.equals(actual)) { c[1]++; diffs.computeIfAbsent(ref, k -> new ArrayList<>()).add("vanilla=" + expected + " ours=" + actual); }
        System.out.println(ref + " vanilla changed: " + !expected.equals(in) + " -> " + expected);
    }

    static void diff(String path, Object a, Object b, List<String> out) {
        if (a instanceof NbtCompound x && b instanceof NbtCompound y) {
            Set<String> keys = new TreeSet<>(x.tags().keySet());
            keys.addAll(y.tags().keySet());
            for (String k : keys) {
                if (!x.tags().containsKey(k)) out.add(path + "/" + k + " only in second: " + show(y.tags().get(k)));
                else if (!y.tags().containsKey(k)) out.add(path + "/" + k + " only in first: " + show(x.tags().get(k)));
                else diff(path + "/" + k, x.tags().get(k), y.tags().get(k), out);
            }
        } else if (a instanceof NbtList x && b instanceof NbtList y) {
            if (x.size() != y.size()) out.add(path + " list size " + x.size() + " vs " + y.size());
            else for (int i = 0; i < x.size(); i++) diff(path + "[" + i + "]", x.get(i), y.get(i), out);
        } else if (!NbtTags.equal(a, b)) out.add(path + " " + show(a) + " vs " + show(b));
    }

    static String show(Object o) {
        String s = o instanceof NbtCompound c ? c.tags().toString() : o instanceof NbtList l ? l.items().toString() : o.getClass().getSimpleName() + ":" + o;
        return s.length() > 160 ? s.substring(0, 160) + "…" : s;
    }
}
