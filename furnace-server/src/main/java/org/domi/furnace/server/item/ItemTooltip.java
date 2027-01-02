// 바닐라 ItemStack.getTooltipLines(TooltipContext, Player, TooltipFlag): 아이템 설명 줄(이름·아이템별 추가 줄·컴포넌트 줄·속성·고급 정보).
// 컴포넌트 값은 정규 값(ItemTools.component)으로 읽고, 데이터 주도 레지스트리 값(장식·음반·현수막 무늬)은 DynamicRegistries 의 정의에서 읽는다
// (정의가 없으면 바닐라의 풀리지 않는 홀더처럼 그 줄을 뺀다). 아이템별 추가 줄(Item.appendHoverText 재정의)은 ItemHoverText.
package org.domi.furnace.server.item;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;

@VanillaPort({
        "net.minecraft.world.item.ItemStack",
        "net.minecraft.world.item.enchantment.ItemEnchantments",
        "net.minecraft.world.item.component.ItemLore",
        "net.minecraft.world.item.component.DyedItemColor",
        "net.minecraft.world.item.component.Unbreakable",
        "net.minecraft.world.item.armortrim.ArmorTrim",
        "net.minecraft.world.item.JukeboxPlayable",
        "net.minecraft.world.item.AdventureModePredicate",
        "net.minecraft.world.item.component.ItemAttributeModifiers"})
public final class ItemTooltip {

    private ItemTooltip() {}

    /** 바닐라 TooltipFlag: 고급 정보(F3+H)·창작 모드 보관함. */
    public record Flag(boolean advanced, boolean creative) {}

    /** 바닐라 Item.TooltipContext: 인챈트 정의(레지스트리)·틱 속도(지속 시간 글)·지도 상태. 없는 것은 null. */
    public record Context(org.domi.furnace.server.loot.LootRegistries registries, float tickRate, java.util.function.IntFunction<MapState> maps) {}

    /** 지도 저장 데이터에서 설명 줄이 보는 값(MapItemSavedData.locked·scale). */
    public record MapState(boolean locked, int scale) {}

    /** 바닐라 ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT. */
    static final ThreadLocal<DecimalFormat> MODIFIER_FORMAT =
            ThreadLocal.withInitial(() -> new DecimalFormat("#.##", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    /** 바닐라 EquipmentSlotGroup.values() 순서. */
    private static final List<String> SLOT_GROUPS = List.of("any", "mainhand", "offhand", "hand", "feet", "legs", "chest", "head", "armor", "body", "saddle");

    private static final Style LORE_STYLE = Style.style(NamedTextColor.DARK_PURPLE, TextDecoration.ITALIC);

    /** ItemStack.getTooltipLines. player 는 설명을 보는 플레이어(없으면 null — 기본 공격력·공격 속도를 더하지 않는다). */
    public static List<Text> lines(ItemStack s, Context ctx, Player player, Flag flag) {
        var host = player == null ? null : player.inventoryHost();
        boolean opWarning = OpItemData.shouldPrintWarning(s, host == null ? 0 : host.permissionLevel());   // BlockItem·SpawnEggItem.shouldPrintOpWarning
        if (!flag.creative() && tooltipHidden(s)) return opWarning ? OpItemData.warningLines() : List.of();
        List<Text> list = new ArrayList<>();
        Text name = Text.empty().append(ItemNames.hoverName(s)).color(ItemNames.rarityColor(s));
        if (has(s, "minecraft:custom_name")) name = name.decorate(TextDecoration.ITALIC);
        list.add(name);
        details(s, ctx, player, flag, list);
        if (opWarning) list.addAll(OpItemData.warningLines());
        return list;
    }

    /** ItemStack.addDetailsToTooltip: 컴포넌트마다 정해진 차례, tooltip_display 가 숨긴 것은 건너뛴다(관리자 경고 줄은 lines 가 붙인다). */
    static void details(ItemStack s, Context ctx, Player player, Flag flag, List<Text> list) {
        String item = ItemTools.itemName(s);
        Consumer<Text> out = list::add;
        ItemHoverText.append(s, list, flag);
        if (shows(s, "minecraft:tropical_fish/pattern")) ItemHoverText.tropicalFish(s, list);
        if (shows(s, "minecraft:instrument")) ItemHoverText.instrument(s, list);
        if (shows(s, "minecraft:map_id")) ItemHoverText.map(s, ctx, list, flag);
        if (shows(s, "minecraft:bees") && ItemTools.component(s, "minecraft:bees") instanceof List<?> bees) {
            out.accept(Text.translatable("container.beehive.bees", bees.size(), 3).color(NamedTextColor.GRAY));
        }
        if (shows(s, "minecraft:container_loot")) out.accept(Text.translatable("item.container.loot_table.unknown"));
        if (shows(s, "minecraft:container")) ItemHoverText.container(s, list);
        if (shows(s, "minecraft:banner_patterns")) ItemHoverText.bannerLayers(s, list);
        if (shows(s, "minecraft:pot_decorations")) ItemHoverText.decoratedPot(s, list);
        if (shows(s, "minecraft:written_book_content")) ItemHoverText.writtenBook(s, list);
        if (shows(s, "minecraft:charged_projectiles")) ItemHoverText.chargedProjectiles(s, ctx, list);
        if (shows(s, "minecraft:fireworks")) ItemHoverText.fireworks(s, list);
        if (shows(s, "minecraft:firework_explosion")) ItemHoverText.fireworkExplosion(s, list);
        if (shows(s, "minecraft:potion_contents")) ItemHoverText.potionContents(s, ctx, list);
        if (shows(s, "minecraft:jukebox_playable")) jukebox(s, out);
        if (shows(s, "minecraft:trim")) trim(s, out);
        if (shows(s, EnchantTools.STORED)) enchantments(s, ctx, EnchantTools.STORED, out);
        if (shows(s, EnchantTools.ENCHANTMENTS)) enchantments(s, ctx, EnchantTools.ENCHANTMENTS, out);
        if (shows(s, "minecraft:dyed_color")) dyed(s, flag, out);
        if (shows(s, "minecraft:lore") && ItemTools.component(s, "minecraft:lore") instanceof List<?> lore) {
            for (Object line : lore) out.accept(merge(text(line), LORE_STYLE));
        }
        if (!hidden(s, "minecraft:attribute_modifiers")) attributes(s, player, out);
        if (shows(s, "minecraft:unbreakable")) out.accept(Text.translatable("item.unbreakable").color(NamedTextColor.BLUE));
        if (shows(s, "minecraft:ominous_bottle_amplifier")) ItemHoverText.ominousBottle(s, ctx, list);
        if (shows(s, "minecraft:suspicious_stew_effects")) ItemHoverText.stew(s, ctx, list, flag);
        if (shows(s, "minecraft:block_state")) ItemHoverText.blockState(s, list);
        if ((item.equals("minecraft:spawner") || item.equals("minecraft:trial_spawner")) && !hidden(s, "minecraft:block_entity_data")) {
            ItemHoverText.spawner(s, list, "SpawnData");
        }
        if (shows(s, "minecraft:can_break")) adventure(s, "minecraft:can_break", "item.canBreak", out);
        if (shows(s, "minecraft:can_place_on")) adventure(s, "minecraft:can_place_on", "item.canPlace", out);
        if (flag.advanced()) {
            if (ItemTools.isDamaged(s) && !hidden(s, "minecraft:damage")) {
                list.add(Text.translatable("item.durability", ItemTools.maxDamage(s) - ItemTools.damage(s), ItemTools.maxDamage(s)));
            }
            list.add(Text.text(item).color(NamedTextColor.DARK_GRAY));
            int n = componentCount(s);
            if (n > 0) list.add(Text.translatable("item.components", n).color(NamedTextColor.DARK_GRAY));
        }
        // Item.isEnabled(level.enabledFeatures()): 1.21.8 에는 요구 기능이 있는 아이템이 없어(Items 등록 전부 VANILLA_SET) "비활성화됨" 줄은 안 나온다
    }

    /** MapItem.getTooltipForId. */
    static Text mapId(int id) { return Text.translatable("filled_map.id", id).color(NamedTextColor.GRAY); }

    // ---------------------------------------------------------------- 컴포넌트 줄

    /** JukeboxPlayable.addToTooltip: 노래 설명(회색을 덧입힘). 레지스트리에 없는 노래는 줄이 없다. */
    private static void jukebox(ItemStack s, Consumer<Text> out) {
        Object song = ItemTools.component(s, "minecraft:jukebox_playable");
        String key = DataComponents.eitherKey(song);
        Text d = registryText("minecraft:jukebox_song", key != null ? key : song, "description");
        if (d != null) out.accept(merge(d, Style.style(NamedTextColor.GRAY)));
    }

    /** ArmorTrim.addToTooltip: "업그레이드:" 제목, 무늬 설명(재료 설명의 스타일로), 재료 설명. */
    private static void trim(ItemStack s, Consumer<Text> out) {
        if (!(ItemTools.component(s, "minecraft:trim") instanceof Map<?, ?> m)) return;
        Text material = registryText("minecraft:trim_material", m.get("material"), "description");
        Text pattern = registryText("minecraft:trim_pattern", m.get("pattern"), "description");
        if (material == null || pattern == null) return;
        out.accept(Text.translatable("item.minecraft.smithing_template.upgrade").color(NamedTextColor.GRAY));
        // TrimPattern.copyWithStyle: 무늬 설명에 재료 설명의 스타일을 덮는다(MutableComponent.withStyle(Style))
        out.accept(Text.space().append(pattern.style(material.style().applyTo(pattern.style()))));
        out.accept(Text.space().append(material));
    }

    /** ItemEnchantments.addToTooltip: 툴팁 순서 태그(minecraft:tooltip_order)에 든 것부터 그 순서로, 나머지는 아이템의 순서로. */
    private static void enchantments(ItemStack s, Context ctx, String component, Consumer<Text> out) {
        Map<String, Integer> levels = EnchantTools.levels(s, component);
        LinkedHashSet<String> order = new LinkedHashSet<>();
        if (ItemContext.installed() && ItemContext.hasTag("minecraft:enchantment", "minecraft:tooltip_order")) {
            for (int id : ItemContext.tagEntries("minecraft:enchantment", "minecraft:tooltip_order")) order.add(ItemContext.name("minecraft:enchantment", id));
        }
        for (String e : order) {
            Integer l = levels.get(e);
            if (l != null && l > 0) enchantLine(ctx, e, l, out);
        }
        for (var e : levels.entrySet()) if (!order.contains(e.getKey())) enchantLine(ctx, e.getKey(), e.getValue(), out);
    }

    private static void enchantLine(Context ctx, String id, int level, Consumer<Text> out) {
        var e = ctx == null || ctx.registries() == null ? null : ctx.registries().enchantment(id);
        if (e != null) out.accept(org.domi.furnace.server.command.builtin.ItemCommands.fullName(e, level));
    }

    /** DyedItemColor.addToTooltip: 고급이면 "#RRGGBB", 아니면 "염색됨"(회색 기울임). */
    private static void dyed(ItemStack s, Flag flag, Consumer<Text> out) {
        if (flag.advanced()) {
            int rgb = ItemTools.component(s, "minecraft:dyed_color") instanceof Number n ? n.intValue() : 0;
            out.accept(Text.translatable("item.color", String.format(Locale.ROOT, "#%06X", rgb)).color(NamedTextColor.GRAY));
        } else {
            out.accept(Text.translatable("item.dyed").color(NamedTextColor.GRAY).decorate(TextDecoration.ITALIC));
        }
    }

    /** AdventureModePredicate: 머리 줄 + 블록 이름들(진회색, 겹친 블록은 한 번). 블록 목록이 없는 술어가 하나라도 있으면 "알 수 없음". */
    private static void adventure(ItemStack s, String component, String header, Consumer<Text> out) {
        out.accept(Text.empty());
        out.accept(Text.translatable(header).color(NamedTextColor.GRAY));
        List<?> predicates = org.domi.furnace.server.block.AdventurePredicate.predicates(ItemTools.component(s, component));
        LinkedHashSet<String> blocks = new LinkedHashSet<>();
        for (Object p : predicates) {
            Object set = p instanceof Map<?, ?> pm ? pm.get("blocks") : null;
            if (set == null) {
                out.accept(Text.translatable("item.canUse.unknown").color(NamedTextColor.GRAY));
                return;
            }
            blocks.addAll(blockSet(set));
        }
        for (String b : blocks) {
            String[] ns = b.split(":", 2);
            out.accept(Text.translatable("block." + ns[0] + "." + ns[1].replace('/', '.')).color(NamedTextColor.DARK_GRAY));
        }
    }

    /** HolderSet 정규 값(id, "#태그", id 목록)의 블록 이름들(태그는 태그 순서). */
    private static List<String> blockSet(Object set) {
        if (set instanceof String str && str.startsWith("#")) {
            List<String> out = new ArrayList<>();
            if (ItemContext.installed() && ItemContext.hasTag("minecraft:block", str.substring(1))) {
                for (int id : ItemContext.tagEntries("minecraft:block", str.substring(1))) out.add(ItemContext.name("minecraft:block", id));
            }
            return out;
        }
        if (set instanceof String str) return List.of(str);
        List<String> out = new ArrayList<>();
        for (Object o : (List<?>) set) out.add(String.valueOf(o));
        return out;
    }

    // ---------------------------------------------------------------- 속성

    /** ItemStack.addAttributeTooltips: 칸 그룹마다 "손에 들었을 때:" 같은 머리 줄과 수정자 줄(아이템 것 + 인챈트 것). */
    private static void attributes(ItemStack s, Player player, Consumer<Text> out) {
        List<ItemTools.AttributeEntry> entries = ItemTools.attributeEntries(s);
        for (String group : SLOT_GROUPS) {
            boolean[] first = {true};
            Runnable header = () -> {
                if (first[0]) {
                    out.accept(Text.empty());
                    out.accept(Text.translatable("item.modifiers." + group).color(NamedTextColor.GRAY));
                    first[0] = false;
                }
            };
            for (ItemTools.AttributeEntry e : entries) {
                Attribute attr = Attribute.byName(e.type());
                if (attr == null || !e.slot().equals(group)) continue;
                Object kind = e.display() instanceof Map<?, ?> d ? d.get("type") : null;
                if ("hidden".equals(kind)) continue;
                header.run();
                if ("override".equals(kind)) out.accept(text(((Map<?, ?>) e.display()).get("value")));
                else modifierLine(out, player, attr, new AttributeModifier(e.id(), e.amount(), AttributeModifier.operationOf(e.operation())));
            }
            org.domi.furnace.server.entity.EnchantAttributes.forEachInGroup(s, group, (attr, mod) -> {
                header.run();
                modifierLine(out, player, attr, mod);
            });
        }
    }

    /** ItemAttributeModifiers.Display.Default.apply. */
    private static void modifierLine(Consumer<Text> out, Player player, Attribute attr, AttributeModifier mod) {
        double amount = mod.amount();
        boolean base = false;
        if (player != null) {
            if (mod.id().equals("minecraft:base_attack_damage")) {
                amount += player.attributeBase(Attribute.ATTACK_DAMAGE);
                base = true;
            } else if (mod.id().equals("minecraft:base_attack_speed")) {
                amount += player.attributeBase(Attribute.ATTACK_SPEED);
                base = true;
            }
        }
        double shown;
        if (mod.operation() == AttributeModifier.ADD_MULTIPLIED_BASE || mod.operation() == AttributeModifier.ADD_MULTIPLIED_TOTAL) shown = amount * 100.0;
        else if (attr == Attribute.KNOCKBACK_RESISTANCE) shown = amount * 10.0;
        else shown = amount;
        Text attrName = Text.translatable("attribute.name." + attr.name().substring(attr.name().indexOf(':') + 1));
        DecimalFormat f = MODIFIER_FORMAT.get();
        if (base) {
            out.accept(Text.space().append(Text.translatable("attribute.modifier.equals." + mod.operation(), f.format(shown), attrName))
                    .color(NamedTextColor.DARK_GREEN));
        } else if (amount > 0.0) {
            out.accept(Text.translatable("attribute.modifier.plus." + mod.operation(), f.format(shown), attrName).color(sentiment(attr, true)));
        } else if (amount < 0.0) {
            out.accept(Text.translatable("attribute.modifier.take." + mod.operation(), f.format(-shown), attrName).color(sentiment(attr, false)));
        }
    }

    /** Attribute.getStyle(addition): 기본은 좋은 쪽(더하면 파랑, 빼면 빨강), 불탐 시간·낙하 피해 배수는 나쁜 쪽, 중력·크기는 회색. */
    private static TextColor sentiment(Attribute attr, boolean addition) {
        if (attr == Attribute.GRAVITY || attr == Attribute.SCALE) return NamedTextColor.GRAY;
        boolean negative = attr == Attribute.BURNING_TIME || attr == Attribute.FALL_DAMAGE_MULTIPLIER;
        return addition != negative ? NamedTextColor.BLUE : NamedTextColor.RED;
    }

    // ---------------------------------------------------------------- 보조

    static boolean has(ItemStack s, String component) { return ItemTools.component(s, component) != null; }

    /** TooltipDisplay.hideTooltip. */
    static boolean tooltipHidden(ItemStack s) {
        return ItemTools.component(s, "minecraft:tooltip_display") instanceof Map<?, ?> m && Boolean.TRUE.equals(m.get("hide_tooltip"));
    }

    /** !TooltipDisplay.shows(component). */
    static boolean hidden(ItemStack s, String component) {
        return ItemTools.component(s, "minecraft:tooltip_display") instanceof Map<?, ?> m
                && (Boolean.TRUE.equals(m.get("hide_tooltip")) || m.get("hidden_components") instanceof List<?> l && l.contains(component));
    }

    /** ItemStack.addToTooltip 의 조건: 컴포넌트가 있고 숨기지 않았다. */
    static boolean shows(ItemStack s, String component) { return has(s, component) && !hidden(s, component); }

    /** PatchedDataComponentMap.size: 기본 컴포넌트 수 + 패치가 더한 것 − 패치가 지운 것. */
    static int componentCount(ItemStack s) {
        Map<String, Object> proto = ItemPrototypes.defaults(ItemTools.itemName(s));
        int n = proto.size();
        for (var e : s.patch().entries().entrySet()) {
            boolean inProto = proto.containsKey(e.getKey());
            if (e.getValue() == null) {
                if (inProto) n--;
            } else if (!inProto) {
                n++;
            }
        }
        return n;
    }

    /** ComponentUtils.mergeStyles: 글 자신의 스타일이 이기고 비어 있는 칸만 style 로 채운다. */
    static Text merge(Text t, Style style) { return t.style(t.style().applyTo(style)); }

    /** 글 정규 값을 글로. */
    static Text text(Object v) { return Codecs.text(v); }

    /**
     * 홀더 정규 값(레지스트리 id 또는 직접 값)의 글 필드. id 면 데이터 주도 레지스트리 정의에서 읽고, 정의가 없으면 null(풀리지 않는 홀더).
     */
    static Text registryText(String registry, Object holder, String field) {
        if (holder instanceof Map<?, ?> direct) return direct.get(field) == null ? null : treeText(direct.get(field));
        if (!(holder instanceof String id)) return null;
        var dyn = org.domi.furnace.server.data.DynamicRegistries.current();
        var def = dyn == null ? null : dyn.definition(registry, id.indexOf(':') < 0 ? "minecraft:" + id : id);
        if (def == null || !def.has(field)) return null;
        try {
            return org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(def.get(field).toString());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 레지스트리 정의의 글자 필드(현수막 무늬 translation_key 등). 없으면 null. */
    static String registryString(String registry, Object holder, String field) {
        if (holder instanceof Map<?, ?> direct) return direct.get(field) instanceof String str ? str : null;
        if (!(holder instanceof String id)) return null;
        var dyn = org.domi.furnace.server.data.DynamicRegistries.current();
        var def = dyn == null ? null : dyn.definition(registry, id.indexOf(':') < 0 ? "minecraft:" + id : id);
        return def == null || !def.has(field) || !def.get(field).isJsonPrimitive() ? null : def.get(field).getAsString();
    }

    private static Text treeText(Object tree) {
        return Codecs.text(tree);
    }
}
