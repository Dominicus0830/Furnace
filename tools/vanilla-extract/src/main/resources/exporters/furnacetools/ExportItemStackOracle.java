package furnacetools;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.tags.TagManager;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * 아이템 스택(번호·개수·NBT) 대조용 정답(1.20.1 처럼 스택이 NBT 를 갖는 판). 인자: <출력>.
 *
 * <p>표본은 저장소의 item-nbt/samples.txt. 줄 종류: "N 칸이름…"(칸 차례), "I 아이템 칸…"(개수 1 로 갓 만든 스택),
 * "S 아이템 표본 칸…"(표본 태그를 저장 꼴로 읽은 스택), "H 아이템 해시"(그 아이템 × 모든 표본의 칸을 이은 것의 SHA-256),
 * "E 아이템 표본 01…"(그 표본과 다른 표본들이 같은 아이템·같은 태그인가). 태그 바이트는 키를 정렬해 적는다 — 바닐라의 키 순서는 HashMap 순서라
 * 같은 태그라도 만든 길에 따라 다르다. 글(Component)은 키를 정렬한 JSON 이다.
 */
public class ExportItemStackOracle {
    static final HexFormat HEX = HexFormat.of();
    static final String[] COLUMNS = {"save", "net", "damage", "flags", "maxStack", "rarity", "hoverName", "displayName", "descriptionId", "repairCost",
            "enchantments", "attributes", "potion", "tooltip", "tooltipAdvanced", "setDamage5", "setDamage-1", "setHoverName", "resetHoverName",
            "setRepairCost3", "enchantSharpness3", "setEnchantmentsUnbreaking2", "removeEnchantments", "removeDisplay"};

    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        ResourceManager rm = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(new ServerPacksSource().getVanillaPack()));
        bind(BuiltInRegistries.ITEM, rm);
        bind(BuiltInRegistries.BLOCK, rm);
        bind(BuiltInRegistries.INSTRUMENT, rm);
        bind(BuiltInRegistries.BANNER_PATTERN, rm);
        bind(BuiltInRegistries.PAINTING_VARIANT, rm);

        List<String> full = new ArrayList<>();
        Map<String, String> tags = new LinkedHashMap<>();
        for (String line : Files.readAllLines(Vanilla.repo().resolve("furnace-server/src/test/resources/item-nbt/samples.txt"))) {
            if (line.startsWith("item ")) full.add(line.substring(5).trim());
            else if (line.startsWith("tag ")) {
                String[] p = line.split(" ", 3);
                if (tags.put(p[1], p[2]) != null) throw new IllegalStateException("표본 이름이 겹친다: " + p[1]);
            }
        }
        PrintStream out = new PrintStream(new java.io.FileOutputStream(a[0]), false, "UTF-8");
        out.println("# 자동 생성(ExportItemStackOracle, 바닐라 " + Vanilla.mc() + "): 아이템 스택 저장·패킷·판정·글 정답");
        out.println("N\t" + String.join("\t", COLUMNS));
        int failures = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            if (id.equals("minecraft:air")) continue;
            out.println("I\t" + id + "\t" + String.join("\t", facts(new ItemStack(item))));
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            List<ItemStack> all = new ArrayList<>();
            for (var t : tags.entrySet()) {
                ItemStack s = load(id, t.getValue());
                String row = String.join("\t", facts(s));
                failures += row.split("\t", -1).length - row.replace("\t!", "").split("\t", -1).length;
                sha.update((t.getKey() + "\t" + row + "\n").getBytes(StandardCharsets.UTF_8));
                if (full.contains(id)) {
                    out.println("S\t" + id + "\t" + t.getKey() + "\t" + row);
                    all.add(load(id, t.getValue()));
                }
            }
            out.println("H\t" + id + "\t" + HEX.formatHex(sha.digest()));
            if (id.equals("minecraft:stone") || id.equals("minecraft:diamond_sword")) {
                int i = 0;
                for (String name : tags.keySet()) {
                    StringBuilder b = new StringBuilder();
                    for (ItemStack o : all) b.append(ItemStack.isSameItemSameTags(all.get(i), o) ? '1' : '0');
                    b.append(ItemStack.isSameItemSameTags(all.get(i), new ItemStack(item)) ? '1' : '0');
                    out.println("E\t" + id + "\t" + name + "\t" + b);
                    i++;
                }
            }
        }
        out.close();
        System.out.println("exported " + tags.size() + " tags, threw " + failures);
    }

    /** 저장 꼴에서 읽는다(개수 3 — 겹치지 않는 아이템도 읽기는 개수를 자르지 않는다). */
    static ItemStack load(String id, String snbt) throws Exception {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putByte("Count", (byte) 3);
        t.put("tag", TagParser.parseTag(snbt));
        return sorted(ItemStack.of(t));
    }

    /**
     * Paper 는 읽기·태그 바꾸기·enchant 뒤에 Enchantments 를 id 순서로 줄 세운다(processEnchantOrder, 안정 정렬). 바닐라에는 없는 차이라 여기서 같은 일을 해
     * 나머지를 견준다. setEnchantments 는 Paper 도 줄 세우지 않는다.
     */
    static ItemStack sorted(ItemStack s) {
        if (s.getTag() == null || !s.getTag().contains("Enchantments", 9)) return s;
        ListTag l = s.getTag().getList("Enchantments", 10);
        if (l.size() > 1) l.sort(java.util.Comparator.comparing(e -> ((CompoundTag) e).getString("id")));
        return s;
    }

    interface Fact { String get() throws Exception; }

    static String attempt(Fact f) {
        try {
            return f.get().replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
        } catch (Exception e) {
            return "!";
        }
    }

    interface Edit { void run(ItemStack s) throws Exception; }

    static String edited(ItemStack s, Edit e) {
        return attempt(() -> {
            ItemStack c = s.copy();
            e.run(c);
            return c.getTag() == null ? "-" : HEX.formatHex(canon(c.getTag()));
        });
    }

    /** 바닐라 getHoverName 은 읽을 수 없는 이름을 태그에서 지운다 — 앞 칸이 뒤 칸을 바꾸지 않게 글 칸은 사본으로 묻는다. */
    static List<String> facts(ItemStack s) {
        List<String> f = new ArrayList<>();
        f.add(attempt(() -> HEX.formatHex(canon(s.save(new CompoundTag())))));
        f.add(attempt(() -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeItem(s);
            FriendlyByteBuf head = new FriendlyByteBuf(Unpooled.buffer());
            head.writeBoolean(true);
            head.writeVarInt(Item.getId(s.getItem()));
            head.writeByte(s.getCount());
            byte[] h = new byte[head.readableBytes()];
            head.readBytes(h);
            byte[] all = new byte[buf.readableBytes()];
            buf.getBytes(0, all);
            for (int i = 0; i < h.length; i++) if (h[i] != all[i]) throw new IllegalStateException("머리가 다르다");
            byte[] tag = s.getTag() == null ? new byte[] {0} : canon(s.getTag());
            if (all.length != h.length + tag.length + (s.getTag() == null ? 0 : 0)) throw new IllegalStateException("길이가 다르다 " + all.length + " " + h.length + " " + tag.length);
            ItemStack back = buf.readItem();
            return HEX.formatHex(h) + HEX.formatHex(tag) + "/" + HEX.formatHex(canon(back.save(new CompoundTag())));
        }));
        f.add(attempt(() -> s.getDamageValue() + "/" + s.getMaxDamage()));
        f.add(attempt(() -> bit("damageable", s.isDamageableItem()) + bit("damaged", s.isDamaged()) + bit("stackable", s.isStackable())
                + bit("enchantable", s.isEnchantable()) + bit("enchanted", s.isEnchanted()) + bit("named", s.hasCustomHoverName()) + bit("edible", s.isEdible())));
        f.add(attempt(() -> String.valueOf(s.getMaxStackSize())));
        f.add(attempt(() -> s.getRarity().name().toLowerCase(java.util.Locale.ROOT)));
        f.add(attempt(() -> json(s.copy().getHoverName())));
        f.add(attempt(() -> json(s.copy().getDisplayName())));
        f.add(attempt(() -> s.getDescriptionId()));
        f.add(attempt(() -> String.valueOf(s.getBaseRepairCost())));
        f.add(attempt(() -> {
            StringBuilder b = new StringBuilder();
            for (Map.Entry<Enchantment, Integer> e : EnchantmentHelper.getEnchantments(s).entrySet()) {
                b.append(BuiltInRegistries.ENCHANTMENT.getKey(e.getKey())).append('=').append(e.getValue()).append(',');
            }
            return b.append(EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, s)).toString();
        }));
        f.add(attempt(() -> {
            StringBuilder b = new StringBuilder();
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                TreeSet<String> l = new TreeSet<>();
                for (Map.Entry<Attribute, AttributeModifier> e : s.getAttributeModifiers(slot).entries()) {
                    AttributeModifier m = e.getValue();
                    l.add(BuiltInRegistries.ATTRIBUTE.getKey(e.getKey()) + "|" + m.getId() + "|" + m.getName() + "|" + m.getAmount() + "|" + m.getOperation().toValue());
                }
                b.append(slot.getName()).append(l);
            }
            return b.toString();
        }));
        f.add(attempt(() -> {
            StringBuilder b = new StringBuilder();
            for (MobEffectInstance e : PotionUtils.getMobEffects(s)) b.append(HEX.formatHex(canon(e.save(new CompoundTag())))).append(',');
            return b.append(PotionUtils.getColor(s)).toString();
        }));
        f.add(attempt(() -> lines(s.copy().getTooltipLines(null, TooltipFlag.Default.NORMAL))));
        f.add(attempt(() -> lines(s.copy().getTooltipLines(null, TooltipFlag.Default.ADVANCED))));
        f.add(edited(s, c -> c.setDamageValue(5)));
        f.add(edited(s, c -> c.setDamageValue(-1)));
        f.add(edited(s, c -> c.setHoverName(Component.literal("X"))));
        f.add(edited(s, ItemStack::resetHoverName));
        f.add(edited(s, c -> c.setRepairCost(3)));
        f.add(edited(s, c -> {
            c.enchant(Enchantments.SHARPNESS, 3);
            sorted(c);
        }));
        f.add(edited(s, c -> EnchantmentHelper.setEnchantments(Map.of(Enchantments.UNBREAKING, 2), c)));
        f.add(edited(s, c -> EnchantmentHelper.setEnchantments(Map.of(), c)));
        f.add(edited(s, c -> c.removeTagKey("display")));
        return f;
    }

    static String bit(String name, boolean b) { return b ? name + "," : ""; }

    static String lines(List<Component> l) {
        StringBuilder b = new StringBuilder();
        for (Component c : l) b.append(json(c)).append('\n');
        return b.toString();
    }

    static String json(Component c) { return sort(Component.Serializer.toJsonTree(c)).toString(); }

    /** 키를 정렬한다. {"text":x} 만 있는 글과 그냥 글자는 같은 것으로 적는다. */
    static JsonElement sort(JsonElement e) {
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

    /** 이름 없는 루트(이름은 빈 글자) + 키를 정렬한 바이트 — 패킷의 태그 자리와 같은 꼴. */
    static byte[] canon(CompoundTag t) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream o = new DataOutputStream(b);
        o.writeByte(10);
        o.writeUTF("");
        write(t, o);
        return b.toByteArray();
    }

    static void write(Tag t, DataOutputStream o) throws IOException {
        if (t instanceof CompoundTag c) {
            for (String k : new TreeSet<>(c.getAllKeys())) {
                o.writeByte(c.get(k).getId());
                o.writeUTF(k);
                write(c.get(k), o);
            }
            o.writeByte(0);
        } else if (t instanceof ListTag l) {
            o.writeByte(l.isEmpty() ? 0 : l.get(0).getId());
            o.writeInt(l.size());
            for (Tag x : l) write(x, o);
        } else {
            t.write(o);
        }
    }

    static <T> void bind(Registry<T> reg, ResourceManager rm) {
        ResourceKey<? extends Registry<T>> key = reg.key();
        TagLoader<Holder<T>> loader = new TagLoader<>(id -> reg.getHolder(ResourceKey.create(key, id)), TagManager.getTagDir(key));
        Map<TagKey<T>, List<Holder<T>>> m = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, Collection<Holder<T>>> e : loader.loadAndBuild(rm).entrySet()) {
            m.put(TagKey.create(key, e.getKey()), List.copyOf(e.getValue()));
        }
        reg.bindTags(m);
    }
}
