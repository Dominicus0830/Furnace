// 아이템 스택(번호·개수·NBT)을 바닐라 1.20.1 서버 jar 의 답과 견준다: 저장 꼴, 패킷, 내구도·겹치기·희귀도 판정, 이름, 인챈트, 속성, 물약 색, 설명 줄, 고치기.
// 정답은 ExportItemStackOracle(tools/vanilla-extract, item-stack-oracle)이 뽑는다. 표본은 item-nbt/samples.txt.
package org.domi.furnace.server.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.UnaryOperator;
import java.util.zip.GZIPInputStream;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.ItemStackNbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtTags;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ItemContextExtension.class)
class ItemStackOracleTest {

    private static final List<String> SLOTS = List.of("mainhand", "offhand", "feet", "legs", "chest", "head");

    @BeforeAll
    static void tags() { ItemContext.installTags(ItemContext.gameplayTags()); }

    private static Map<String, String> samples() throws Exception {
        Map<String, String> m = new LinkedHashMap<>();
        try (var in = new BufferedReader(new InputStreamReader(ItemStackOracleTest.class.getResourceAsStream("/item-nbt/samples.txt"), StandardCharsets.UTF_8))) {
            for (String l; (l = in.readLine()) != null; ) {
                if (!l.startsWith("tag ")) continue;
                String[] p = l.split(" ", 3);
                m.put(p[1], p[2]);
            }
        }
        return m;
    }

    /** 저장 꼴에서 읽는다(개수 3). */
    private static ItemStack load(String id, String snbt) {
        NbtCompound t = new NbtCompound();
        t.putString("id", id);
        t.putByte("Count", (byte) 3);
        t.put("tag", Snbt.parse(snbt));
        return ItemStackNbt.read(t);
    }

    @Test
    void everyStackMatchesVanilla() throws Exception {
        Map<String, String> tags = samples();
        Map<String, List<String>> byColumn = new TreeMap<>();
        List<String> badItems = new ArrayList<>();
        String[] columns = null;
        int stacks = 0, items = 0;
        try (var in = new BufferedReader(new InputStreamReader(new GZIPInputStream(
                ItemStackOracleTest.class.getResourceAsStream("/item-nbt/oracle_" + GameVersion.MINECRAFT + ".txt.gz")), StandardCharsets.UTF_8))) {
            for (String l; (l = in.readLine()) != null; ) {
                String[] p = l.split("\t", -1);
                switch (p[0]) {
                    case "N" -> columns = p;
                    case "I" -> {
                        stacks++;
                        compare(p[1], "(갓 만든 것)", columns, p, 2, facts(new ItemStack(ItemContext.id("minecraft:item", p[1]), 1)), byColumn);
                    }
                    case "S" -> {
                        stacks++;
                        compare(p[1], p[2], columns, p, 3, facts(load(p[1], tags.get(p[2]))), byColumn);
                    }
                    case "H" -> {
                        items++;
                        MessageDigest sha = MessageDigest.getInstance("SHA-256");
                        for (var t : tags.entrySet()) {
                            sha.update((t.getKey() + "\t" + String.join("\t", facts(load(p[1], t.getValue()))) + "\n").getBytes(StandardCharsets.UTF_8));
                        }
                        if (!HexFormat.of().formatHex(sha.digest()).equals(p[2])) badItems.add(p[1]);
                    }
                    case "E" -> {
                        List<ItemStack> all = new ArrayList<>();
                        for (String t : tags.values()) all.add(load(p[1], t));
                        ItemStack s = load(p[1], tags.get(p[2]));
                        StringBuilder b = new StringBuilder();
                        for (ItemStack o : all) b.append(s.sameItemSameTags(o) ? '1' : '0');
                        b.append(s.sameItemSameTags(new ItemStack(s.itemId(), 1)) ? '1' : '0');
                        assertEquals(p[3], b.toString(), "겹치기 판정: " + p[1] + " " + p[2]);
                    }
                    default -> { }
                }
            }
        }
        StringBuilder report = new StringBuilder();
        byColumn.forEach((c, l) -> {
            report.append("\n== ").append(c).append(": ").append(l.size()).append("개");
            for (int i = 0; i < Math.min(4, l.size()); i++) report.append('\n').append(l.get(i));
        });
        assertTrue(items > 1200 && stacks > 9000, "정답 파일이 비었다: " + items + " " + stacks);
        assertEquals("", report.toString(), "바닐라와 다른 칸");
        assertEquals(List.of(), badItems, "표본 가운데 바닐라와 다른 것이 있는 아이템");
    }

    private static void compare(String item, String sample, String[] columns, String[] want, int from, List<String> got, Map<String, List<String>> bad) {
        for (int i = 0; i < got.size(); i++) {
            String w = want[from + i];
            if (!w.equals(got.get(i))) {
                bad.computeIfAbsent(columns[i + 1], k -> new ArrayList<>()).add(item + " " + sample + "\n  바닐라 " + cut(w) + "\n  서버   " + cut(got.get(i)));
            }
        }
        assertEquals(want.length - from, got.size(), "칸 수");
    }

    private static String cut(String s) { return s.length() > 900 ? s.substring(0, 900) + "…" : s; }

    // ------------------------------------------------------------------ 칸

    private interface Fact { String get() throws Exception; }

    private static String attempt(Fact f) {
        try {
            return f.get().replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
        } catch (Exception e) {
            return "!" + e;
        }
    }

    private static String edited(ItemStack s, UnaryOperator<ItemStack> edit) {
        return attempt(() -> {
            ItemStack c = edit.apply(s);
            return c.tag().present() ? canon(c.tag().nbt()) : "-";
        });
    }

    private static List<String> facts(ItemStack s) {
        List<String> f = new ArrayList<>();
        f.add(attempt(() -> canon(ItemStackNbt.write(s))));
        f.add(attempt(() -> {
            ByteBuf buf = Unpooled.buffer();
            ItemStackCodecs.writeStack(buf, s);
            int size = buf.readableBytes();
            ByteBuf head = Unpooled.buffer();
            head.writeBoolean(true);
            org.domi.furnace.server.net.io.Types.writeVarInt(head, s.itemId());
            head.writeByte(s.count());
            String h = ByteBufUtil.hexDump(head), tag = s.tag().present() ? canon(s.tag().nbt()) : "00";
            if (!ByteBufUtil.hexDump(buf).startsWith(h) || size * 2 != h.length() + tag.length()) throw new IllegalStateException("길이가 다르다");
            return h + tag + "/" + canon(ItemStackNbt.write(ItemStackCodecs.readStack(buf)));
        }));
        f.add(attempt(() -> ItemTools.damage(s) + "/" + ItemTools.maxDamage(s)));
        f.add(attempt(() -> bit("damageable", ItemTools.isDamageable(s)) + bit("damaged", ItemTools.isDamaged(s)) + bit("stackable", ItemTools.isStackable(s))
                + bit("enchantable", EnchantTools.isEnchantable(s)) + bit("enchanted", ItemTools.isEnchanted(s)) + bit("named", ItemTools.hasCustomName(s))
                + bit("edible", ItemProps.of(s).food() != null)));
        f.add(attempt(() -> String.valueOf(ItemStackCodecs.maxStackSize(s))));
        f.add(attempt(() -> ItemNames.rarity(s)));
        f.add(attempt(() -> json(ItemNames.hoverName(s))));
        f.add(attempt(() -> json(ItemNames.displayName(s))));
        f.add(attempt(() -> ItemNames.descriptionId(s)));
        f.add(attempt(() -> String.valueOf(ItemTools.repairCost(s))));
        f.add(attempt(() -> {
            StringBuilder b = new StringBuilder();
            EnchantTools.forCrafting(s).forEach((id, level) -> b.append(id).append('=').append(level).append(','));
            return b.append(ItemTools.enchantmentLevel(s, "minecraft:sharpness")).toString();
        }));
        f.add(attempt(() -> {
            StringBuilder b = new StringBuilder();
            for (String slot : SLOTS) {
                TreeSet<String> l = new TreeSet<>();
                for (var e : ItemTools.attributeEntries(s, slot)) l.add(e.type() + "|" + e.id() + "|" + e.name() + "|" + e.amount() + "|" + e.operation());
                b.append(slot).append(l);
            }
            return b.toString();
        }));
        f.add(attempt(() -> {
            StringBuilder b = new StringBuilder();
            for (MobEffectInstance e : PotionItems.effects(s)) b.append(canon(e.save())).append(',');
            return b.append(PotionItems.color(s)).toString();
        }));
        f.add(attempt(() -> lines(ItemTooltip.lines(s, null, null, new ItemTooltip.Flag(false, false)))));
        f.add(attempt(() -> lines(ItemTooltip.lines(s, null, null, new ItemTooltip.Flag(true, false)))));
        f.add(edited(s, c -> ItemTools.withDamage(c, 5)));
        f.add(edited(s, c -> ItemTools.withDamage(c, -1)));
        f.add(edited(s, c -> ItemTools.withCustomName(c, "{\"text\":\"X\"}")));
        f.add(edited(s, c -> ItemTools.withCustomName(c, null)));
        f.add(edited(s, c -> ItemTools.withRepairCost(c, 3)));
        f.add(edited(s, c -> EnchantTools.enchant(c, "minecraft:sharpness", 3)));
        f.add(edited(s, c -> EnchantTools.set(c, Map.of("minecraft:unbreaking", 2))));
        f.add(edited(s, c -> EnchantTools.set(c, Map.of())));
        f.add(edited(s, c -> c.withoutTagKey("display")));
        return f;
    }

    private static String bit(String name, boolean b) { return b ? name + "," : ""; }

    private static String lines(List<Text> l) {
        StringBuilder b = new StringBuilder();
        for (Text t : l) b.append(json(t)).append('\n');
        return b.toString();
    }

    private static String json(Text t) { return sort(JsonParser.parseString(t.toJson())).toString(); }

    /** 키를 정렬한다. {"text":x} 만 있는 글과 그냥 글자는 같은 것으로 적는다. */
    private static JsonElement sort(JsonElement e) {
        if (e instanceof JsonArray l) {
            JsonArray o = new JsonArray();
            for (JsonElement x : l) o.add(sort(x));
            return o;
        }
        if (e instanceof JsonObject m) {
            if (m.size() == 1 && m.has("text")) return m.get("text");
            TreeMap<String, JsonElement> t = new TreeMap<>();
            for (var x : m.entrySet()) t.put(x.getKey(), sort(x.getValue()));
            JsonObject o = new JsonObject();
            t.forEach(o::add);
            return o;
        }
        return e instanceof JsonPrimitive p ? p : e;
    }

    /** 이름 없는 루트 + 키를 정렬한 바이트(16진). */
    private static String canon(NbtCompound t) {
        ByteBuf b = Unpooled.buffer();
        b.writeByte(NbtIo.TAG_COMPOUND).writeShort(0);
        write(b, t);
        return ByteBufUtil.hexDump(b);
    }

    private static void write(ByteBuf b, Object v) {
        switch (v) {
            case NbtCompound c -> {
                for (String k : new TreeSet<>(c.tags().keySet())) {
                    b.writeByte(NbtTags.typeOf(c.tags().get(k)));
                    utf(b, k);
                    write(b, c.tags().get(k));
                }
                b.writeByte(0);
            }
            case NbtList l -> {
                b.writeByte(l.size() == 0 ? 0 : NbtTags.typeOf(l.get(0))).writeInt(l.size());
                for (int i = 0; i < l.size(); i++) write(b, l.get(i));
            }
            case Byte x -> b.writeByte(x);
            case Short x -> b.writeShort(x);
            case Integer x -> b.writeInt(x);
            case Long x -> b.writeLong(x);
            case Float x -> b.writeFloat(x);
            case Double x -> b.writeDouble(x);
            case String x -> utf(b, x);
            case byte[] x -> b.writeInt(x.length).writeBytes(x);
            case int[] x -> {
                b.writeInt(x.length);
                for (int i : x) b.writeInt(i);
            }
            case long[] x -> {
                b.writeInt(x.length);
                for (long i : x) b.writeLong(i);
            }
            default -> throw new IllegalArgumentException(v.getClass().getName());
        }
    }

    private static void utf(ByteBuf b, String s) {
        var out = new java.io.ByteArrayOutputStream();
        try {
            new java.io.DataOutputStream(out).writeUTF(s);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        b.writeBytes(out.toByteArray());
    }
}
