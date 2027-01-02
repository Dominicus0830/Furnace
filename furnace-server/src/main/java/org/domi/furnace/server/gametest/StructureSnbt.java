// 바닐라 NbtUtils.structureToSnbt(packStructureTemplate + SnbtPrinterTagVisitor)와 NbtToSnbt.convertStructure: 구조물 .nbt 를 SNBT 글로 내보낸다.
package org.domi.furnace.server.gametest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.nbt.SnbtPrinterTagVisitor")
public final class StructureSnbt {

    /** 바닐라 StructureUtils.testStructuresDir. */
    public static final Path EXPORT_DIR = Path.of("Minecraft.Server/src/test/convertables/data");

    private static final Map<String, List<String>> KEY_ORDER = Map.of(
            "{}", List.of("DataVersion", "author", "size", "data", "entities", "palette", "palettes"),
            "{}.data.[].{}", List.of("pos", "state", "nbt"),
            "{}.entities.[].{}", List.of("blockPos", "pos"));
    private static final java.util.Set<String> NO_INDENTATION = java.util.Set.of("{}.size.[]", "{}.data.[].{}", "{}.palette.[].{}", "{}.entities.[].{}");
    private static final Pattern SIMPLE_VALUE = Pattern.compile("[A-Za-z0-9._+-]+");

    private StructureSnbt() {}

    /** NbtToSnbt.convertStructure: gzip NBT 를 읽어 {@code dir/name.snbt}(UTF-8, 끝에 줄바꿈)로 쓴다. */
    public static Path convert(Path nbtFile, String name, Path dir) throws IOException {
        NbtCompound root;
        try (InputStream in = Files.newInputStream(nbtFile)) {
            root = NbtIo.readGzip(in);
        }
        Path out = dir.resolve(name + ".snbt");
        Files.createDirectories(out.getParent());
        Files.write(out, (print(pack(root)) + "\n").getBytes(StandardCharsets.UTF_8));
        return out;
    }

    /** packStructureTemplate: 팔레트는 "이름{속성:값}" 글로, blocks 는 y·x·z 순의 data 로. 받은 컴파운드를 고친다. */
    static NbtCompound pack(NbtCompound root) {
        NbtList palettes = root.tags().get("palettes") instanceof NbtList l ? l : null;
        NbtList source = palettes != null ? (palettes.items().isEmpty() ? null : (NbtList) palettes.items().get(0))
                : root.tags().get("palette") instanceof NbtList l ? l : null;
        List<String> names = new ArrayList<>();
        if (source != null) for (Object o : source.items()) if (o instanceof NbtCompound c) names.add(packState(c));
        root.tags().put("palette", list((byte) 8, names));
        if (palettes != null) {
            List<Object> packed = new ArrayList<>();
            for (Object row : palettes.items()) {
                if (!(row instanceof NbtList states)) continue;
                NbtCompound m = new NbtCompound();
                for (int i = 0; i < states.items().size(); i++) m.tags().put(names.get(i), packState((NbtCompound) states.items().get(i)));
                packed.add(m);
            }
            root.tags().put("palettes", list((byte) 10, packed));
        }
        if (root.tags().get("entities") instanceof NbtList entities) {
            List<Object> sorted = new ArrayList<>(entities.items());
            sorted.sort(Comparator.comparing(StructureSnbt::pos, Comparator.nullsLast(YXZ)));
            root.tags().put("entities", list((byte) 10, sorted));
        }
        List<Object> data = new ArrayList<>();
        if (root.tags().get("blocks") instanceof NbtList blocks) data.addAll(blocks.items());
        data.sort(Comparator.comparing(StructureSnbt::pos, Comparator.nullsLast(YXZ)));
        for (Object o : data) {
            NbtCompound c = (NbtCompound) o;
            c.tags().put("state", names.get(c.tags().get("state") instanceof Number n ? n.intValue() : 0));
        }
        root.tags().put("data", list((byte) 10, data));
        root.tags().remove("blocks");
        return root;
    }

    private static final Comparator<NbtList> YXZ = Comparator.<NbtList>comparingDouble(l -> at(l, 1))
            .thenComparingDouble(l -> at(l, 0)).thenComparingDouble(l -> at(l, 2));

    private static NbtList pos(Object o) {
        return o instanceof NbtCompound c && c.tags().get("pos") instanceof NbtList l ? l : null;
    }

    private static double at(NbtList l, int i) {
        return i < l.items().size() && l.items().get(i) instanceof Number n ? n.doubleValue() : 0;
    }

    private static NbtList list(byte type, List<?> values) {
        NbtList l = new NbtList(type);
        l.items().addAll(values);
        return l;
    }

    private static String packState(NbtCompound state) {
        StringBuilder b = new StringBuilder((String) state.tags().get("Name"));
        if (state.tags().get("Properties") instanceof NbtCompound p) {
            b.append('{');
            String sep = "";
            for (String k : new TreeSet<>(p.tags().keySet())) {
                b.append(sep).append(k).append(':').append(p.tags().get(k));
                sep = ",";
            }
            b.append('}');
        }
        return b.toString();
    }

    static String print(NbtCompound root) {
        StringBuilder out = new StringBuilder();
        print(root, "    ", 0, new ArrayList<>(), out);
        return out.toString();
    }

    private static void print(Object v, String indentation, int depth, List<String> path, StringBuilder out) {
        switch (v) {
            case String s -> Snbt.quoteString(s, out);
            case Byte n -> out.append(n.byteValue()).append('b');
            case Short n -> out.append(n.shortValue()).append('s');
            case Integer n -> out.append(n.intValue());
            case Long n -> out.append(n.longValue()).append('L');
            case Float n -> out.append(n.floatValue()).append('f');
            case Double n -> out.append(n.doubleValue()).append('d');
            case byte[] a -> {
                out.append("[B;");
                for (int i = 0; i < a.length; i++) out.append(i == 0 ? " " : ", ").append(a[i]).append('B');
                out.append(']');
            }
            case int[] a -> {
                out.append("[I;");
                for (int i = 0; i < a.length; i++) out.append(i == 0 ? " " : ", ").append(a[i]);
                out.append(']');
            }
            case long[] a -> {
                out.append("[L;");
                for (int i = 0; i < a.length; i++) out.append(i == 0 ? " " : ", ").append(a[i]).append('L');
                out.append(']');
            }
            case NbtList l -> {
                if (l.items().isEmpty()) {
                    out.append("[]");
                    return;
                }
                out.append('[');
                path.add("[]");
                String s = NO_INDENTATION.contains(String.join(".", path)) ? "" : indentation;
                if (!s.isEmpty()) out.append('\n');
                for (int i = 0; i < l.items().size(); i++) {
                    if (i > 0) out.append(',').append(s.isEmpty() ? " " : "\n");
                    out.append(s.repeat(depth + 1));
                    print(l.items().get(i), s, depth + 1, path, out);
                }
                if (!s.isEmpty()) out.append('\n').append(s.repeat(depth));
                out.append(']');
                path.removeLast();
            }
            case NbtCompound c -> {
                if (c.tags().isEmpty()) {
                    out.append("{}");
                    return;
                }
                out.append('{');
                path.add("{}");
                String s = NO_INDENTATION.contains(String.join(".", path)) ? "" : indentation;
                if (!s.isEmpty()) out.append('\n');
                String sep = "";
                for (String k : keys(c, String.join(".", path))) {
                    out.append(sep).append(s.repeat(depth + 1));
                    if (SIMPLE_VALUE.matcher(k).matches()) out.append(k);
                    else Snbt.quoteString(k, out);
                    out.append(": ");
                    path.add(k);
                    print(c.tags().get(k), s, depth + 1, path, out);
                    path.removeLast();
                    sep = s.isEmpty() ? ", " : ",\n";
                }
                if (!s.isEmpty()) out.append('\n').append(s.repeat(depth));
                out.append('}');
                path.removeLast();
            }
            default -> throw new IllegalArgumentException("not an NBT value: " + v);
        }
    }

    private static List<String> keys(NbtCompound c, String path) {
        TreeSet<String> rest = new TreeSet<>(c.tags().keySet());
        List<String> out = new ArrayList<>();
        for (String k : KEY_ORDER.getOrDefault(path, List.of())) if (rest.remove(k)) out.add(k);
        out.addAll(rest);
        return out;
    }
}
