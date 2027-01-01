import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Paper 의 CraftLegacy 에 모든 옛 상수 × 데이터 0~255 와 모든 블록 상태를 물어 furnace-compat-legacy 의 표 다섯을 만든다(리플렉션 — 컴파일에 Paper 가 필요 없다).
 * 줄: "키 \t 값 번호(또는 속성) \t 결과", '*' 는 그 키의 기본값. 쓰는 법은 run.sh.
 */
public final class ExtractLegacy {
    public static void main(String[] args) {
        var err = System.err;   // 부트스트랩이 System.err 를 로거로 바꾸므로 먼저 잡아 둔다
        try {
            extract(args[0]);
        } catch (Throwable t) {
            t.printStackTrace(err);
            System.exit(1);
        }
    }

    private static void extract(String out) throws Exception {
        Class.forName("net.minecraft.SharedConstants").getMethod("tryDetectVersion").invoke(null);
        Class.forName("net.minecraft.server.Bootstrap").getMethod("bootStrap").invoke(null);
        fakeServer();
        Class<?> legacy = Class.forName("org.bukkit.craftbukkit.legacy.CraftLegacy");
        Class<?> material = Class.forName("org.bukkit.Material");
        Class<?> state = Class.forName("net.minecraft.world.level.block.state.BlockState");
        Object blocks = Class.forName("net.minecraft.core.registries.BuiltInRegistries").getField("BLOCK").get(null);
        Object items = Class.forName("net.minecraft.core.registries.BuiltInRegistries").getField("ITEM").get(null);
        var getKey = Class.forName("net.minecraft.core.Registry").getMethod("getKey", Object.class);
        var serialize = Class.forName("net.minecraft.commands.arguments.blocks.BlockStateParser").getMethod("serialize", state);
        var fromState = legacy.getMethod("fromLegacyData", material, byte.class);
        var fromItem = legacy.getMethod("fromLegacyData", material, short.class);
        var toLegacy = legacy.getMethod("toLegacy", state);
        var getData = Class.forName("org.bukkit.material.MaterialData").getMethod("getData");
        var getType = Class.forName("org.bukkit.material.MaterialData").getMethod("getItemType");

        Map<String, List<String[]>> states = new LinkedHashMap<>(), itemRows = new LinkedHashMap<>();
        for (Object m : (Object[]) material.getMethod("values").invoke(null)) {
            if (!(boolean) material.getMethod("isLegacy").invoke(m)) continue;
            String name = ((Enum<?>) m).name();
            for (int data = 0; data < 256; data++) {
                Object s = fromState.invoke(null, m, (byte) data);
                states.computeIfAbsent(name, k -> new ArrayList<>()).add(new String[] {Integer.toString(data), (String) serialize.invoke(null, s)});
                Object item = fromItem.invoke(null, m, (short) data);
                itemRows.computeIfAbsent(name, k -> new ArrayList<>()).add(new String[] {Integer.toString(data), getKey.invoke(items, item).toString()});
            }
        }
        Map<String, List<String[]>> back = new LinkedHashMap<>();
        for (Object block : (Iterable<?>) blocks) {
            Object definition = block.getClass().getMethod("getStateDefinition").invoke(block);
            for (Object s : (Iterable<?>) definition.getClass().getMethod("getPossibleStates").invoke(definition)) {
                String full = (String) serialize.invoke(null, s);
                int i = full.indexOf('[');
                Object data = toLegacy.invoke(null, s);
                String value = ((Enum<?>) getType.invoke(data)).name() + "\t" + ((byte) getData.invoke(data));
                back.computeIfAbsent(i < 0 ? full : full.substring(0, i), k -> new ArrayList<>()).add(new String[] {i < 0 ? "" : full.substring(i), value});
            }
        }
        var toData = legacy.getMethod("toLegacyData", material);
        var fromData = legacy.getMethod("fromLegacy", Class.forName("org.bukkit.material.MaterialData"), boolean.class);
        var newData = Class.forName("org.bukkit.material.MaterialData").getConstructor(material, byte.class);
        try (var to = new PrintWriter(out + "/to-legacy.tsv", StandardCharsets.UTF_8);
             var from = new PrintWriter(out + "/from-legacy.tsv", StandardCharsets.UTF_8)) {
            to.print("Material\ttoLegacy\tdata\n");
            from.print("legacy\tdata\tblockFirst\titemFirst\n");
            for (Object m : (Object[]) material.getMethod("values").invoke(null)) {
                String name = ((Enum<?>) m).name();
                if (!(boolean) material.getMethod("isLegacy").invoke(m)) {
                    Object d = toData.invoke(null, m);
                    to.print(name + "\t" + ((Enum<?>) getType.invoke(d)).name() + "\t" + getData.invoke(d) + "\n");
                    continue;
                }
                for (int data = 0; data < 256; data++) {
                    Object key = newData.newInstance(m, (byte) data);
                    String block = ((Enum<?>) fromData.invoke(null, key, false)).name(), item = ((Enum<?>) fromData.invoke(null, key, true)).name();
                    if (!block.equals("AIR") || !item.equals("AIR")) from.print(name + "\t" + data + "\t" + block + "\t" + item + "\n");
                }
            }
        }
        write(out + "/from-legacy-state.tsv", states);
        write(out + "/from-legacy-item.tsv", itemRows);
        write(out + "/to-legacy-state.tsv", back);
        System.exit(0);
    }

    /** Material 의 isBlock 이 묻는 Bukkit.getUnsafe()·getRegistry 만 답하는 서버. */
    private static void fakeServer() throws Exception {
        Class<?> server = Class.forName("org.bukkit.Server");
        Object numbers = Class.forName("org.bukkit.craftbukkit.util.CraftMagicNumbers").getField("INSTANCE").get(null);
        Object vanilla = Class.forName("net.minecraft.core.RegistryAccess").getMethod("fromRegistryOfRegistries", Class.forName("net.minecraft.core.Registry"))
                .invoke(null, Class.forName("net.minecraft.core.registries.BuiltInRegistries").getField("REGISTRY").get(null));
        Class.forName("org.bukkit.craftbukkit.CraftRegistry").getMethod("setMinecraftRegistry", Class.forName("net.minecraft.core.RegistryAccess")).invoke(null, vanilla);
        Class<?> access = Class.forName("io.papermc.paper.registry.RegistryAccess");
        var field = Class.forName("org.bukkit.Bukkit").getDeclaredField("server");
        field.setAccessible(true);
        field.set(null, java.lang.reflect.Proxy.newProxyInstance(server.getClassLoader(), new Class<?>[] {server}, (proxy, method, args) -> switch (method.getName()) {
            case "getUnsafe" -> numbers;
            case "getLogger" -> java.util.logging.Logger.getLogger("extract");
            case "getRegistry" -> access.getMethod("getRegistry", Class.class).invoke(access.getMethod("registryAccess").invoke(null), args[0]);
            case "equals" -> proxy == args[0];
            case "hashCode" -> 1;
            case "toString" -> "extract";
            default -> throw new UnsupportedOperationException(method.getName());
        }));
    }

    /** 키마다 가장 흔한 결과를 '*' 로 적고, 다른 것만 따로 적는다. */
    private static void write(String path, Map<String, List<String[]>> table) throws Exception {
        try (var w = new PrintWriter(path, StandardCharsets.UTF_8)) {
            table.forEach((key, rows) -> {
                Map<String, Integer> count = new LinkedHashMap<>();
                rows.forEach(r -> count.merge(r[1], 1, Integer::sum));
                String common = count.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
                for (String[] r : rows) if (!r[1].equals(common)) w.print(key + "\t" + r[0] + "\t" + r[1] + "\n");
                w.print(key + "\t*\t" + common + "\n");
            });
        }
    }
}
