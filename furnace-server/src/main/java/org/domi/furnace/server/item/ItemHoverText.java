// 바닐라 1.20.1 Item.appendHoverText 재정의들(아이템별 추가 설명 줄)과 BlockItem 이 부르는 Block.appendHoverText 재정의들.
// 어느 아이템이 어느 클래스인지는 바닐라 Items 등록 그대로.
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.ItemStackNbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort({
        "net.minecraft.world.item.BannerItem",
        "net.minecraft.world.item.ShieldItem",
        "net.minecraft.world.item.BannerPatternItem",
        "net.minecraft.world.item.DiscFragmentItem",
        "net.minecraft.world.item.RecordItem",
        "net.minecraft.world.item.EnchantedBookItem",
        "net.minecraft.world.item.BundleItem",
        "net.minecraft.world.item.WrittenBookItem",
        "net.minecraft.world.item.InstrumentItem",
        "net.minecraft.world.level.block.DecoratedPotBlock",
        "net.minecraft.world.level.block.ShulkerBoxBlock",
        "net.minecraft.world.level.block.SpawnerBlock",
        "net.minecraft.world.item.PotionItem",
        "net.minecraft.world.item.LingeringPotionItem",
        "net.minecraft.world.item.TippedArrowItem",
        "net.minecraft.world.item.SuspiciousStewItem",
        "net.minecraft.world.item.alchemy.PotionUtils",
        "net.minecraft.world.effect.MobEffectUtil",
        "net.minecraft.world.item.FireworkRocketItem",
        "net.minecraft.world.item.FireworkStarItem",
        "net.minecraft.world.item.CrossbowItem",
        "net.minecraft.world.item.MapItem",
        "net.minecraft.world.item.MobBucketItem",
        "net.minecraft.world.item.HangingEntityItem",
        "net.minecraft.world.item.SmithingTemplateItem"})
final class ItemHoverText {

    private ItemHoverText() {}

    /** Item.appendHoverText(stack, level, tooltip, flag) — 아이템 종류로 고른다. 재정의가 없는 아이템은 아무 줄도 없다. */
    static void append(ItemStack s, ItemTooltip.Context ctx, List<Text> out, ItemTooltip.Flag flag) {
        String item = ItemTools.itemName(s);
        String path = item.substring(item.indexOf(':') + 1);
        if (path.endsWith("_banner") || path.equals("shield")) {
            bannerLayers(s, out);
        } else if (path.endsWith("_banner_pattern") || path.equals("disc_fragment_5") || path.startsWith("music_disc_")) {
            out.add(Text.translatable(ItemNames.descriptionId(s) + ".desc").color(NamedTextColor.GRAY));
        } else if (path.endsWith("shulker_box")) {
            shulkerBox(s, out);
        } else if (path.endsWith("_smithing_template")) {
            smithingTemplate(path, out);
        } else {
            switch (path) {
                case "enchanted_book" -> ItemTooltip.enchantments(s.tag().storedEnchantments(), out);
                case "bundle" -> out.add(Text.translatable("item.minecraft.bundle.fullness", BundleItems.contentWeight(s), 64).color(NamedTextColor.GRAY));
                case "written_book" -> writtenBook(s, out);
                case "goat_horn" -> {
                    String id = Instruments.of(s);
                    if (id != null) out.add(Text.translatable("instrument." + id.replace(':', '.').replace('/', '.')).color(NamedTextColor.GRAY));
                }
                case "decorated_pot" -> decoratedPot(s, out);
                case "potion", "splash_potion" -> potion(PotionItems.effects(s), out, 1.0F);
                case "lingering_potion" -> potion(PotionItems.effects(s), out, 0.25F);
                case "tipped_arrow" -> potion(PotionItems.effects(s), out, 0.125F);
                case "suspicious_stew" -> {
                    if (flag.creative()) potion(PotionItems.stewEffects(s), out, 1.0F);
                }
                case "firework_rocket" -> fireworks(s, out);
                case "firework_star" -> {
                    NbtCompound e = s.tag().element("Explosion");
                    if (e != null) out.addAll(explosion(e));
                }
                case "crossbow" -> crossbow(s, out, flag);
                case "filled_map" -> map(s, ctx, out, flag);
                case "spawner" -> spawner(s, out);
                case "tropical_fish_bucket" -> tropicalFish(s, out);
                case "painting" -> painting(s, out, flag);
                default -> { }
            }
        }
    }

    /** BannerItem.appendHoverTextFromBannerBlockEntityTag: 무늬 층 앞 6개. */
    private static void bannerLayers(ItemStack s, List<Text> out) {
        NbtCompound be = ItemTools.blockEntityTag(s);
        if (be == null) return;
        NbtList layers = be.getList("Patterns", NbtIo.TAG_COMPOUND);
        for (int i = 0; i < layers.size() && i < 6; i++) {
            NbtCompound layer = layers.getCompound(i);
            String pattern = BannerPatterns.byHash(layer.getString("Pattern"));
            if (pattern == null) continue;
            out.add(Text.translatable("block.minecraft.banner." + pattern.substring("minecraft:".length()) + "." + ItemNames.dyeName(layer.getInt("Color")))
                    .color(NamedTextColor.GRAY));
        }
    }

    /** WrittenBookItem: 태그가 있으면 지은이(비어 있지 않으면)와 세대. */
    private static void writtenBook(ItemStack s, List<Text> out) {
        if (!s.tag().present()) return;
        String author = s.tag().getString("author");
        if (!author.isEmpty()) out.add(Text.translatable("book.byAuthor", author).color(NamedTextColor.GRAY));
        out.add(Text.translatable("book.generation." + s.tag().getInt("generation")).color(NamedTextColor.GRAY));
    }

    /** DecoratedPotBlock: 무늬가 하나라도 있으면 빈 줄 + 앞·왼·오른·뒤 조각 이름(회색, 스타일 없는 복사). */
    private static void decoratedPot(ItemStack s, List<Text> out) {
        String[] d = sherds(ItemTools.blockEntityTag(s));
        if (Arrays.stream(d).allMatch("minecraft:brick"::equals)) return;
        out.add(Text.empty());
        for (int i : new int[] {3, 1, 2, 0}) {
            Text name = ItemNames.hoverName(new ItemStack(ItemContext.id("minecraft:item", d[i]), 1));
            out.add(Text.of(name.content(), Style.empty(), List.of()).color(NamedTextColor.GRAY));
        }
    }

    /** DecoratedPotBlockEntity.Decorations.load: 뒤·왼·오른·앞 조각 아이템. 없거나 모르는 이름은 벽돌(모르는 이름은 공기). */
    static String[] sherds(NbtCompound be) {
        String[] out = {"minecraft:brick", "minecraft:brick", "minecraft:brick", "minecraft:brick"};
        if (be == null || !be.contains("sherds", NbtIo.TAG_LIST)) return out;
        NbtList l = be.getList("sherds", NbtIo.TAG_STRING);
        for (int i = 0; i < 4 && i < l.size(); i++) {
            ResourceId id = ResourceId.tryParse(l.getString(i));
            out[i] = id != null && ItemContext.id("minecraft:item", id.toString()) != null ? id.toString() : "minecraft:air";
        }
        return out;
    }

    /** ShulkerBoxBlock: 전리품 표가 있으면 "???????", 든 아이템 앞 5개의 이름 x개수, 나머지 수(기울임). */
    private static void shulkerBox(ItemStack s, List<Text> out) {
        NbtCompound be = ItemTools.blockEntityTag(s);
        if (be == null) return;
        if (be.contains("LootTable", NbtIo.TAG_STRING)) out.add(Text.text("???????"));
        if (!be.contains("Items", NbtIo.TAG_LIST)) return;
        ItemStack[] slots = new ItemStack[27];
        NbtList l = be.getList("Items", NbtIo.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            NbtCompound e = l.getCompound(i);
            int slot = e.getByte("Slot") & 255;
            if (slot < slots.length) slots[slot] = ItemStackNbt.read(e);
        }
        int shown = 0, total = 0;
        for (ItemStack st : slots) {
            if (st == null || st.isEmpty()) continue;
            total++;
            if (shown > 4) continue;
            shown++;
            out.add(ItemNames.hoverName(st).append(" x").append(String.valueOf(st.count())));
        }
        if (total - shown > 0) out.add(Text.translatable("container.shulkerBox.more", total - shown).decorate(TextDecoration.ITALIC));
    }

    // ---------------------------------------------------------------- 물약 효과

    /**
     * PotionUtils.addPotionTooltip: 효과마다 이름(단계·지속 시간을 붙여, 해로우면 빨강 그 밖은 파랑), 효과가 없으면 "효과 없음",
     * 속성을 바꾸는 효과가 있으면 빈 줄 + "마셨을 때:" + 수정자 줄.
     */
    static void potion(List<MobEffectInstance> effects, List<Text> out, float durationScale) {
        List<Object[]> mods = new ArrayList<>();
        for (MobEffectInstance i : effects) {
            String n = i.effect().name();
            Text t = Text.translatable("effect." + n.replace(':', '.'));
            for (MobEffect.EffectModifier m : i.effect().attributeModifiers()) {
                mods.add(new Object[] {m.attribute().name().substring("minecraft:".length()), i.effect().modifierFor(m, i.amplifier()).amount(), m.operation()});
            }
            if (i.amplifier() > 0) t = Text.translatable("potion.withAmplifier", t, Text.translatable("potion.potency." + i.amplifier()));
            if (!i.endsWithin(20)) t = Text.translatable("potion.withDuration", t, duration(i, durationScale));
            out.add(t.color(i.effect().category() == MobEffect.Category.HARMFUL ? NamedTextColor.RED : NamedTextColor.BLUE));
        }
        if (effects.isEmpty()) out.add(Text.translatable("effect.none").color(NamedTextColor.GRAY));
        if (mods.isEmpty()) return;
        out.add(Text.empty());
        out.add(Text.translatable("potion.whenDrank").color(NamedTextColor.DARK_PURPLE));
        java.text.DecimalFormat f = ItemTooltip.MODIFIER_FORMAT.get();
        for (Object[] m : mods) {
            double amount = (Double) m[1];
            int op = (Integer) m[2];
            double shown = op == 0 ? amount : amount * 100.0;
            Text attr = Text.translatable("attribute.name." + m[0]);
            if (amount > 0.0) out.add(Text.translatable("attribute.modifier.plus." + op, f.format(shown), attr).color(NamedTextColor.BLUE));
            else if (amount < 0.0) out.add(Text.translatable("attribute.modifier.take." + op, f.format(-shown), attr).color(NamedTextColor.RED));
        }
    }

    /** MobEffectUtil.formatDuration: 무한이면 "∞" 번역, 아니면 floor(지속 × 배율) 틱을 StringUtil.formatTickDuration 으로. */
    private static Text duration(MobEffectInstance i, float scale) {
        if (i.isInfiniteDuration()) return Text.translatable("effect.duration.infinite");
        int sec = (int) Math.floor((float) i.duration() * scale) / 20;
        int min = sec / 60;
        sec %= 60;
        int hours = min / 60;
        min %= 60;
        return Text.text(hours > 0 ? String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", hours, min, sec)
                : String.format(java.util.Locale.ROOT, "%02d:%02d", min, sec));
    }

    // ---------------------------------------------------------------- 폭죽·쇠뇌

    /** DyeColor 의 폭죽 색(번호 순) — FireworkStarItem.getColorName 이 염료 이름을 찾는다. */
    private static final int[] FIREWORK_COLORS = {15790320, 15435844, 12801229, 6719955, 14602026, 4312372, 14188952, 4408131, 11250603, 2651799,
            8073150, 2437522, 5320730, 3887386, 11743532, 1973019};

    /** FireworkRocketItem.Shape.byId: 범위 밖은 작은 공. */
    private static final String[] SHAPES = {"small_ball", "large_ball", "star", "creeper", "burst"};

    /** FireworkRocketItem: 비행 시간 + 폭발마다 모양 이름과 "  " 를 붙인 세부 줄. */
    private static void fireworks(ItemStack s, List<Text> out) {
        NbtCompound fw = s.tag().element("Fireworks");
        if (fw == null) return;
        if (fw.contains("Flight", 99)) {
            out.add(Text.translatable("item.minecraft.firework_rocket.flight").append(Text.space()).append(String.valueOf(fw.getByte("Flight")))
                    .color(NamedTextColor.GRAY));
        }
        NbtList explosions = fw.getList("Explosions", NbtIo.TAG_COMPOUND);
        for (int i = 0; i < explosions.size(); i++) {
            List<Text> lines = explosion(explosions.getCompound(i));
            for (int k = 1; k < lines.size(); k++) lines.set(k, Text.text("  ").append(lines.get(k)).color(NamedTextColor.GRAY));
            out.addAll(lines);
        }
    }

    /** FireworkStarItem.appendHoverText(tag, tooltip): 모양, 색, 바래는 색, 꼬리, 반짝임. */
    private static List<Text> explosion(NbtCompound e) {
        List<Text> out = new ArrayList<>();
        int shape = e.getByte("Type");
        out.add(Text.translatable("item.minecraft.firework_star.shape." + SHAPES[shape < 0 || shape >= SHAPES.length ? 0 : shape]).color(NamedTextColor.GRAY));
        int[] colors = e.getIntArray("Colors"), fade = e.getIntArray("FadeColors");
        if (colors.length > 0) out.add(colors(Text.empty().color(NamedTextColor.GRAY), colors));
        if (fade.length > 0) {
            out.add(colors(Text.translatable("item.minecraft.firework_star.fade_to").append(Text.space()).color(NamedTextColor.GRAY), fade));
        }
        if (e.getBoolean("Trail")) out.add(Text.translatable("item.minecraft.firework_star.trail").color(NamedTextColor.GRAY));
        if (e.getBoolean("Flicker")) out.add(Text.translatable("item.minecraft.firework_star.flicker").color(NamedTextColor.GRAY));
        return out;
    }

    private static Text colors(Text t, int[] colors) {
        for (int i = 0; i < colors.length; i++) {
            if (i > 0) t = t.append(", ");
            String name = "custom_color";
            for (int d = 0; d < FIREWORK_COLORS.length; d++) if (FIREWORK_COLORS[d] == colors[i]) name = ItemNames.dyeName(d);
            t = t.append(Text.translatable("item.minecraft.firework_star." + name));
        }
        return t;
    }

    /** CrossbowItem: 장전된 첫 투사체 "발사체: [이름]", 고급이면 폭죽 로켓의 설명 줄을 "  " 들여 회색으로. */
    private static void crossbow(ItemStack s, List<Text> out, ItemTooltip.Flag flag) {
        NbtList l = s.tag().getList("ChargedProjectiles", NbtIo.TAG_COMPOUND);
        if (!s.tag().getBoolean("Charged") || l.size() == 0) return;
        ItemStack first = ItemStackNbt.read(l.getCompound(0));
        out.add(Text.translatable("item.minecraft.crossbow.projectile").append(Text.space()).append(ItemNames.displayName(first)));
        if (flag.advanced() && ItemTools.itemName(first).equals("minecraft:firework_rocket")) {
            List<Text> inner = new ArrayList<>();
            fireworks(first, inner);
            for (Text t : inner) out.add(Text.text("  ").append(t).color(NamedTextColor.GRAY));
        }
    }

    // ---------------------------------------------------------------- 지도·스포너·양동이·그림·형판

    /** MapItem.appendHoverText: 잠긴 지도, 고급이면 지도 번호·축척·단계 또는 "알 수 없는 지도". */
    private static void map(ItemStack s, ItemTooltip.Context ctx, List<Text> out, ItemTooltip.Flag flag) {
        Integer id = s.tag().contains("map", 99) ? s.tag().getInt("map") : null;
        ItemTooltip.MapState data = id == null || ctx == null || ctx.maps() == null ? null : ctx.maps().apply(id);
        boolean lock = s.tag().getBoolean("map_to_lock");
        int scaleBy = s.tag().present() ? s.tag().nbt().getByte("map_scale_direction") : 0;
        if (data != null && (data.locked() || lock)) out.add(Text.translatable("filled_map.locked", id).color(NamedTextColor.GRAY));
        if (!flag.advanced()) return;
        if (data == null) {
            out.add(Text.translatable("filled_map.unknown").color(NamedTextColor.GRAY));
            return;
        }
        if (!lock && scaleBy == 0) out.add(Text.translatable("filled_map.id", id).color(NamedTextColor.GRAY));
        int scale = Math.min(data.scale() + scaleBy, 4);
        out.add(Text.translatable("filled_map.scale", 1 << scale).color(NamedTextColor.GRAY));
        out.add(Text.translatable("filled_map.level", scale, 4).color(NamedTextColor.GRAY));
    }

    /** SpawnerBlock: 블록 엔티티 데이터의 소환 엔티티 이름(회색), 없으면 빈 줄 + 사용법 두 줄. */
    private static void spawner(ItemStack s, List<Text> out) {
        NbtCompound be = ItemTools.blockEntityTag(s);
        ResourceId id = be == null ? null : ResourceId.tryParse(be.getCompound("SpawnData").getCompound("entity").getString("id"));
        if (id != null && ItemContext.id("minecraft:entity_type", id.toString()) != null) {
            out.add(Text.translatable("entity." + id.namespace() + "." + id.path().replace('/', '.')).color(NamedTextColor.GRAY));
            return;
        }
        out.add(Text.empty());
        out.add(Text.translatable("block.minecraft.spawner.desc1").color(NamedTextColor.GRAY));
        out.add(Text.space().append(Text.translatable("block.minecraft.spawner.desc2").color(NamedTextColor.BLUE)));
    }

    /** HangingEntityItem(그림): EntityTag 의 변종이면 제목(노랑)·작가(회색)·크기, 모르는 변종이면 "무작위 변종", 태그가 없으면 창작에서만. */
    private static void painting(ItemStack s, List<Text> out, ItemTooltip.Flag flag) {
        Text random = Text.translatable("painting.random").color(NamedTextColor.GRAY);
        NbtCompound entity = s.tag().element("EntityTag");
        if (entity == null) {
            if (flag.creative()) out.add(random);
            return;
        }
        ResourceId id = ResourceId.tryParse(entity.getString("variant"));
        if (id == null || !org.domi.furnace.server.entity.Painting.known(id.toString())) {
            out.add(random);
            return;
        }
        out.add(Text.translatable("painting." + id.namespace() + "." + id.path() + ".title").color(NamedTextColor.YELLOW));
        out.add(Text.translatable("painting." + id.namespace() + "." + id.path() + ".author").color(NamedTextColor.GRAY));
        int[] size = org.domi.furnace.server.entity.Painting.sizeOf(id.toString());
        out.add(Text.translatable("painting.dimensions", size[0], size[1]));
    }

    /** MobBucketItem(열대어): 미리 정해진 변종이면 그 이름, 아니면 무늬 이름과 색 이름(기울임 회색). */
    private static void tropicalFish(ItemStack s, List<Text> out) {
        if (!(s.tag().get("BucketVariantTag") instanceof Integer packed)) return;
        int[] v = org.domi.furnace.server.entity.TropicalFish.variantOf(packed);
        int common = org.domi.furnace.server.entity.TropicalFish.commonVariantIndex(v);
        if (common != -1) {
            out.add(Text.translatable("entity.minecraft.tropical_fish.predefined." + common).color(NamedTextColor.GRAY).decorate(TextDecoration.ITALIC));
            return;
        }
        String[] colors = org.domi.furnace.server.block.entity.SignText.COLORS;
        out.add(Text.translatable("entity.minecraft.tropical_fish.type." + org.domi.furnace.server.entity.TropicalFish.patternName(v[0]))
                .color(NamedTextColor.GRAY).decorate(TextDecoration.ITALIC));
        String base = "color.minecraft." + colors[v[1]], pattern = "color.minecraft." + colors[v[2]];
        Text t = Text.translatable(base);
        if (!base.equals(pattern)) t = t.append(", ").append(Text.translatable(pattern));
        out.add(t.color(NamedTextColor.GRAY).decorate(TextDecoration.ITALIC));
    }

    /** SmithingTemplateItem: 업그레이드 설명, 빈 줄, "적용 대상:" + 대상, "재료:" + 재료. */
    private static void smithingTemplate(String path, List<Text> out) {
        boolean netherite = path.equals("netherite_upgrade_smithing_template");
        String kind = netherite ? "netherite_upgrade" : "armor_trim";
        out.add(netherite ? Text.translatable("upgrade.minecraft.netherite_upgrade").color(NamedTextColor.GRAY)
                : Text.translatable("trim_pattern.minecraft." + path.substring(0, path.length() - "_armor_trim_smithing_template".length()))
                        .color(NamedTextColor.GRAY));
        out.add(Text.empty());
        out.add(Text.translatable("item.minecraft.smithing_template.applies_to").color(NamedTextColor.GRAY));
        out.add(Text.space().append(Text.translatable("item.minecraft.smithing_template." + kind + ".applies_to").color(NamedTextColor.BLUE)));
        out.add(Text.translatable("item.minecraft.smithing_template.ingredients").color(NamedTextColor.GRAY));
        out.add(Text.space().append(Text.translatable("item.minecraft.smithing_template." + kind + ".ingredients").color(NamedTextColor.BLUE)));
    }
}
