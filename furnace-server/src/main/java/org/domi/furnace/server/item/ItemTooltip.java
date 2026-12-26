// 바닐라 1.20.1 ItemStack.getTooltipLines(Player, TooltipFlag): 아이템 설명 줄(이름·아이템별 추가 줄·태그 줄·속성·고급 정보).
// 장식 재료·무늬 설명은 DynamicRegistries 의 정의에서 읽는다(정의가 없으면 그 줄을 뺀다). 아이템별 추가 줄(Item.appendHoverText 재정의)은 ItemHoverText.
package org.domi.furnace.server.item;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.command.arguments.BlockStateArgument;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort({
        "net.minecraft.world.item.ItemStack",
        "net.minecraft.world.item.armortrim.ArmorTrim"})
public final class ItemTooltip {

    private ItemTooltip() {}

    /** 바닐라 TooltipFlag: 고급 정보(F3+H)·창작 모드 보관함. */
    public record Flag(boolean advanced, boolean creative) {}

    /** 설명을 만들 때 월드에서 읽는 것: 지도 상태(없으면 null). */
    public record Context(java.util.function.IntFunction<MapState> maps) {}

    /** 지도 저장 데이터에서 설명 줄이 보는 값(MapItemSavedData.locked·scale). */
    public record MapState(boolean locked, int scale) {}

    /** 바닐라 ItemStack.ATTRIBUTE_MODIFIER_FORMAT. */
    static final ThreadLocal<DecimalFormat> MODIFIER_FORMAT =
            ThreadLocal.withInitial(() -> new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    /** 바닐라 EquipmentSlot.values() 순서. */
    private static final List<String> SLOTS = List.of("mainhand", "offhand", "feet", "legs", "chest", "head");

    /** 바닐라 Item.BASE_ATTACK_DAMAGE_UUID·BASE_ATTACK_SPEED_UUID. */
    private static final UUID BASE_ATTACK_DAMAGE = UUID.fromString("cb3f55d3-645c-4f38-a497-9c13a33db5cf"),
            BASE_ATTACK_SPEED = UUID.fromString("fa233e1c-4180-4865-b01b-bcce9785aca3");

    /** 바닐라 ItemStack.TooltipPart 의 가림 비트(HideFlags). */
    static final int HIDE_ENCHANTMENTS = 1, HIDE_MODIFIERS = 2, HIDE_UNBREAKABLE = 4, HIDE_CAN_DESTROY = 8, HIDE_CAN_PLACE = 16, HIDE_ADDITIONAL = 32,
            HIDE_DYE = 64, HIDE_UPGRADES = 128;

    private static final Style LORE_STYLE = Style.style(NamedTextColor.DARK_PURPLE, TextDecoration.ITALIC);

    /** getHideFlags: 숫자가 아니면 0. */
    static int hideFlags(ItemStack s) { return s.tag().contains("HideFlags", 99) ? s.tag().getInt("HideFlags") : 0; }

    /** ItemStack.getTooltipLines. player 는 설명을 보는 플레이어(없으면 null — 기본 공격력·공격 속도를 더하지 않고 장식 줄도 없다). */
    public static List<Text> lines(ItemStack s, Context ctx, Player player, Flag flag) {
        List<Text> out = new ArrayList<>();
        ItemTag tag = s.tag();
        boolean named = ItemNames.showsCustomName(s);
        String item = ItemTools.itemName(s);
        int hide = hideFlags(s);
        Text name = Text.empty().append(ItemNames.hoverName(s)).color(ItemNames.rarityColor(s));
        out.add(named ? name.decorate(TextDecoration.ITALIC) : name);
        if (!flag.advanced() && !named && item.equals("minecraft:filled_map") && tag.contains("map", 99)) {
            out.add(Text.text("#" + tag.getInt("map")).color(NamedTextColor.GRAY));
        }
        if ((hide & HIDE_ADDITIONAL) == 0) ItemHoverText.append(s, ctx, out, flag);
        if (tag.present()) {
            if ((hide & HIDE_UPGRADES) == 0 && player != null) trim(s, out);
            if ((hide & HIDE_ENCHANTMENTS) == 0) enchantments(tag.enchantments(), out);
            NbtCompound display = tag.element("display");
            if (display != null) {
                if ((hide & HIDE_DYE) == 0 && display.contains("color", 99)) dyed(display.getInt("color"), flag, out);
                NbtList lore = display.getList("Lore", NbtIo.TAG_STRING);
                for (int i = 0; i < lore.size(); i++) {
                    Text line = parse(lore.getString(i));
                    if (line != null) out.add(merge(line, LORE_STYLE));
                }
            }
        }
        if ((hide & HIDE_MODIFIERS) == 0) attributes(s, player, out);
        if (tag.present()) {
            if ((hide & HIDE_UNBREAKABLE) == 0 && tag.unbreakable()) out.add(Text.translatable("item.unbreakable").color(NamedTextColor.BLUE));
            if ((hide & HIDE_CAN_DESTROY) == 0) adventure(tag, "CanDestroy", "item.canBreak", out);
            if ((hide & HIDE_CAN_PLACE) == 0) adventure(tag, "CanPlaceOn", "item.canPlace", out);
        }
        if (flag.advanced()) {
            if (ItemTools.isDamaged(s)) {
                out.add(Text.translatable("item.durability", ItemTools.maxDamage(s) - ItemTools.damage(s), ItemTools.maxDamage(s)));
            }
            out.add(Text.text(item).color(NamedTextColor.DARK_GRAY));
            if (tag.present()) out.add(Text.translatable("item.nbt_tags", tag.size()).color(NamedTextColor.DARK_GRAY));
        }
        return out;
    }

    // ---------------------------------------------------------------- 태그 줄

    /** 글 JSON. 비었거나 읽을 수 없으면 null. */
    private static Text parse(String json) {
        try {
            return FlatText.parse(json);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** ArmorTrim.appendUpgradeHoverText: "업그레이드:" 제목, 무늬 설명(재료 설명의 스타일로), 재료 설명. */
    private static void trim(ItemStack s, List<Text> out) {
        NbtCompound t = s.tag().element("Trim");
        if (t == null || !ItemContext.isInTag("minecraft:item", "minecraft:trimmable_armor", s.itemId())) return;
        Text material = registryText("minecraft:trim_material", t.getString("material"), "description");
        Text pattern = registryText("minecraft:trim_pattern", t.getString("pattern"), "description");
        if (material == null || pattern == null) return;
        out.add(Text.translatable("item.minecraft.smithing_template.upgrade").color(NamedTextColor.GRAY));
        out.add(Text.space().append(pattern.style(material.style().applyTo(pattern.style()))));
        out.add(Text.space().append(material));
    }

    /** ItemStack.appendEnchantmentNames: 아는 인챈트만 목록 순서대로. */
    static void enchantments(ItemTag.Enchants e, List<Text> out) {
        for (int i = 0; i < e.size(); i++) {
            String id = e.ids()[i];
            if (id != null && ItemContext.id("minecraft:enchantment", id) != null) out.add(EnchantTools.fullName(id, e.levels()[i]));
        }
    }

    /** 염색: 고급이면 "#RRGGBB", 아니면 "염색됨"(회색 기울임). */
    private static void dyed(int rgb, Flag flag, List<Text> out) {
        if (flag.advanced()) out.add(Text.translatable("item.color", String.format(Locale.ROOT, "#%06X", rgb)).color(NamedTextColor.GRAY));
        else out.add(Text.translatable("item.dyed").color(NamedTextColor.GRAY).decorate(TextDecoration.ITALIC));
    }

    /** CanDestroy·CanPlaceOn: 빈 줄 + 머리 줄 + 항목마다 블록 이름들(진회색). 읽을 수 없는 항목은 "missingno". */
    private static void adventure(ItemTag tag, String key, String header, List<Text> out) {
        NbtList l = tag.getList(key, NbtIo.TAG_STRING);
        if (l.size() == 0) return;
        out.add(Text.empty());
        out.add(Text.translatable(header).color(NamedTextColor.GRAY));
        for (int i = 0; i < l.size(); i++) out.addAll(expandBlockState(l.getString(i)));
    }

    /** ItemStack.expandBlockState: 블록이면 그 이름 하나, 태그면 든 블록 이름들. */
    private static List<Text> expandBlockState(String text) {
        List<Text> out = new ArrayList<>();
        try {
            BlockStateArgument.Parsed p = BlockStateArgument.parse(new StringReader(text), true, true);
            if (p.tag() == null) out.add(blockName(B.BLOCKS.nameOfState(p.state())));
            else for (int b : ItemContext.tagEntries("minecraft:block", p.tag())) out.add(blockName(ItemContext.name("minecraft:block", b)));
        } catch (CommandSyntaxException e) {
            out.add(Text.text("missingno").color(NamedTextColor.DARK_GRAY));
        }
        return out;
    }

    private static Text blockName(String block) {
        String[] ns = block.split(":", 2);
        return Text.translatable("block." + ns[0] + "." + ns[1].replace('/', '.')).color(NamedTextColor.DARK_GRAY);
    }

    // ---------------------------------------------------------------- 속성

    /** 칸마다 빈 줄 + "손에 들었을 때:" 같은 머리 줄 + 수정자 줄. */
    private static void attributes(ItemStack s, Player player, List<Text> out) {
        for (String slot : SLOTS) {
            List<ItemTools.AttributeEntry> entries = ItemTools.attributeEntries(s, slot);
            if (entries.isEmpty()) continue;
            out.add(Text.empty());
            out.add(Text.translatable("item.modifiers." + slot).color(NamedTextColor.GRAY));
            for (ItemTools.AttributeEntry e : entries) modifierLine(out, s, player, e);
        }
    }

    private static void modifierLine(List<Text> out, ItemStack s, Player player, ItemTools.AttributeEntry e) {
        double amount = e.amount();
        boolean base = false;
        // 바닐라는 UUID 객체가 같은지(==) 보므로 아이템 기본 수정자만 해당한다 — 태그에서 읽은 같은 UUID 는 아니다
        if (player != null && !s.tag().contains("AttributeModifiers", NbtIo.TAG_LIST)) {
            if (e.id().equals(BASE_ATTACK_DAMAGE)) {
                amount += player.attributeBase(Attribute.ATTACK_DAMAGE);
                int sharpness = ItemTools.enchantmentLevel(s, "minecraft:sharpness");
                if (sharpness > 0) amount += 1.0F + (float) Math.max(0, sharpness - 1) * 0.5F;   // EnchantmentHelper.getDamageBonus(stack, UNDEFINED)
                base = true;
            } else if (e.id().equals(BASE_ATTACK_SPEED)) {
                amount += player.attributeBase(Attribute.ATTACK_SPEED);
                base = true;
            }
        }
        double shown = e.operation() != 0 ? amount * 100.0 : e.type().equals("minecraft:generic.knockback_resistance") ? amount * 10.0 : amount;
        Text attrName = Text.translatable("attribute.name." + e.type().substring(e.type().indexOf(':') + 1));
        DecimalFormat f = MODIFIER_FORMAT.get();
        if (base) {
            out.add(Text.space().append(Text.translatable("attribute.modifier.equals." + e.operation(), f.format(shown), attrName))
                    .color(NamedTextColor.DARK_GREEN));
        } else if (amount > 0.0) {
            out.add(Text.translatable("attribute.modifier.plus." + e.operation(), f.format(shown), attrName).color(NamedTextColor.BLUE));
        } else if (amount < 0.0) {
            out.add(Text.translatable("attribute.modifier.take." + e.operation(), f.format(-shown), attrName).color(NamedTextColor.RED));
        }
    }

    // ---------------------------------------------------------------- 보조

    /** ComponentUtils.mergeStyles: 글 자신의 스타일이 이기고 비어 있는 칸만 style 로 채운다. */
    static Text merge(Text t, Style style) { return t.style(t.style().applyTo(style)); }

    /** 레지스트리 정의의 글 필드. 정의가 없으면 null. */
    static Text registryText(String registry, String name, String field) {
        ResourceId id = ResourceId.tryParse(name);
        var dyn = org.domi.furnace.server.data.DynamicRegistries.current();
        var def = dyn == null || id == null ? null : dyn.definition(registry, id.toString());
        if (def == null || !def.has(field)) return null;
        try {
            return org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(def.get(field).toString());
        } catch (RuntimeException e) {
            return null;
        }
    }
}
