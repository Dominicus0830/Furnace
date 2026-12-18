// 바닐라 Item.appendHoverText 재정의들(아이템별 추가 설명 줄)과 BlockItem 이 부르는 Block.appendHoverText 재정의들.
// 어느 아이템이 어느 클래스인지는 바닐라 Items 등록 그대로(현수막·현수막 무늬·방패·가방·다 쓴 책·염소 뿔·장식 단지·셜커 상자 …).
package org.domi.furnace.server.item;

import java.util.List;
import java.util.Map;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort({
        "net.minecraft.world.item.BannerItem",
        "net.minecraft.world.item.ShieldItem",
        "net.minecraft.world.item.BannerPatternItem",
        "net.minecraft.world.item.DiscFragmentItem",
        "net.minecraft.world.item.BundleItem",
        "net.minecraft.world.item.WrittenBookItem",
        "net.minecraft.world.item.InstrumentItem",
        "net.minecraft.world.level.block.DecoratedPotBlock",
        "net.minecraft.world.level.block.ShulkerBoxBlock",
        "net.minecraft.world.item.PotionItem",
        "net.minecraft.world.item.LingeringPotionItem",
        "net.minecraft.world.item.TippedArrowItem",
        "net.minecraft.world.item.OminousBottleItem",
        "net.minecraft.world.item.SuspiciousStewItem",
        "net.minecraft.world.item.alchemy.PotionContents",
        "net.minecraft.world.effect.MobEffectUtil",
        "net.minecraft.util.StringUtil",
        "net.minecraft.world.item.FireworkRocketItem",
        "net.minecraft.world.item.FireworkStarItem",
        "net.minecraft.world.item.component.Fireworks",
        "net.minecraft.world.item.component.FireworkExplosion",
        "net.minecraft.world.item.CrossbowItem",
        "net.minecraft.world.item.MapItem",
        "net.minecraft.world.level.Spawner",
        "net.minecraft.world.item.MobBucketItem",
        "net.minecraft.world.item.HangingEntityItem",
        "net.minecraft.world.item.SmithingTemplateItem"})
final class ItemHoverText {

    private ItemHoverText() {}

    /** Item.appendHoverText(stack, context, tooltip, flag) — 아이템 종류로 고른다. 재정의가 없는 아이템은 아무 줄도 없다. */
    static void append(ItemStack s, ItemTooltip.Context ctx, List<Text> out, ItemTooltip.Flag flag) {
        String item = ItemTools.itemName(s);
        String path = item.substring(item.indexOf(':') + 1);
        if (path.endsWith("_banner") || item.equals("minecraft:shield")) {
            bannerLayers(s, out);
        } else if (path.endsWith("_banner_pattern") || item.equals("minecraft:disc_fragment_5")) {
            // BannerPatternItem·DiscFragmentItem.getDisplayName: 설명 키 + ".desc"
            out.add(Text.translatable(ItemNames.descriptionId(s) + ".desc").color(NamedTextColor.GRAY));
        } else if (path.endsWith("shulker_box")) {
            shulkerBox(s, out);
        } else {
            switch (item) {
                case "minecraft:bundle" -> bundle(s, out);
                case "minecraft:written_book" -> writtenBook(s, out);
                case "minecraft:goat_horn" -> instrument(s, out);
                case "minecraft:decorated_pot" -> decoratedPot(s, out);
                case "minecraft:potion", "minecraft:splash_potion" -> {
                    if (ItemTooltip.has(s, "minecraft:potion_contents")) potion(potionEffects(s), out, 1.0F, tickRate(ctx));
                }
                case "minecraft:lingering_potion" -> potion(potionEffects(s), out, 0.25F, tickRate(ctx));
                case "minecraft:tipped_arrow" -> {
                    if (ItemTooltip.has(s, "minecraft:potion_contents")) potion(potionEffects(s), out, 0.125F, tickRate(ctx));
                }
                case "minecraft:ominous_bottle" -> {
                    int amp = ItemTools.component(s, "minecraft:ominous_bottle_amplifier") instanceof Number n ? n.intValue() : 0;
                    potion(List.of(new MobEffectInstance(MobEffect.BAD_OMEN, 120000, amp, false, false, true)), out, 1.0F, tickRate(ctx));
                }
                case "minecraft:suspicious_stew" -> {
                    if (flag.creative()) potion(stewEffects(s), out, 1.0F, tickRate(ctx));
                }
                case "minecraft:firework_rocket" -> fireworks(s, out);
                case "minecraft:firework_star" -> {
                    if (ItemTools.component(s, "minecraft:firework_explosion") instanceof Map<?, ?> e) {
                        out.add(shapeName(e));
                        explosionDetails(e, out::add);
                    }
                }
                case "minecraft:crossbow" -> crossbow(s, ctx, out, flag);
                case "minecraft:filled_map" -> map(s, ctx, out, flag);
                case "minecraft:spawner" -> spawner(s, out, "SpawnData");
                case "minecraft:trial_spawner" -> spawner(s, out, "spawn_data");
                case "minecraft:tropical_fish_bucket" -> tropicalFish(s, out);
                case "minecraft:painting" -> painting(s, out, flag);
                default -> {
                    if (path.endsWith("_smithing_template")) smithingTemplate(path, out);
                }
            }
        }
    }

    /** BannerItem.appendHoverTextFromBannerBlockEntityTag: 무늬 층 앞 6개 — 무늬 번역 키 + "." + 색 이름(회색). */
    private static void bannerLayers(ItemStack s, List<Text> out) {
        if (!(ItemTools.component(s, "minecraft:banner_patterns") instanceof List<?> layers)) return;
        for (int i = 0; i < Math.min(layers.size(), 6); i++) {
            if (!(layers.get(i) instanceof Map<?, ?> layer)) continue;
            String key = ItemTooltip.registryString("minecraft:banner_pattern", layer.get("pattern"), "translation_key");
            if (key != null) out.add(Text.translatable(key + "." + layer.get("color")).color(NamedTextColor.GRAY));
        }
    }

    /** BundleItem: 채운 정도(무게 × 64, 버림)/64. */
    private static void bundle(ItemStack s, List<Text> out) {
        if (!(ItemTools.component(s, "minecraft:bundle_contents") instanceof List<?> items)) return;
        long[] w = weight(items);
        out.add(Text.translatable("item.minecraft.bundle.fullness", (int) (w[0] * 64 / w[1]), 64).color(NamedTextColor.GRAY));
    }

    /** BundleContents.weight: 아이템마다 getWeight × 개수의 합(분수 {분자, 분모}, 약분). */
    static long[] weight(List<?> items) {
        long[] sum = {0, 1};
        for (Object o : items) {
            if (!(o instanceof Map<?, ?> m)) continue;
            ItemStack st = ItemStackCodecs.fromCanonical(Val.map(m));
            if (st.isEmpty()) continue;
            long[] one;
            if (ItemTools.component(st, "minecraft:bundle_contents") instanceof List<?> inner) {
                one = add(new long[] {1, 16}, weight(inner));   // 가방 안의 가방: 1/16 + 그 안의 무게
            } else if (ItemTools.component(st, "minecraft:bees") instanceof List<?> bees && !bees.isEmpty()) {
                one = new long[] {1, 1};
            } else {
                one = new long[] {1, ItemStackCodecs.maxStackSize(st)};
            }
            sum = add(sum, reduce(one[0] * st.count(), one[1]));
        }
        return sum;
    }

    private static long[] add(long[] a, long[] b) { return reduce(a[0] * b[1] + b[0] * a[1], a[1] * b[1]); }

    private static long[] reduce(long n, long d) {
        long g = java.math.BigInteger.valueOf(n).gcd(java.math.BigInteger.valueOf(d)).longValue();
        return g == 0 ? new long[] {0, 1} : new long[] {n / g, d / g};
    }

    /** WrittenBookItem: 지은이(비어 있지 않으면)와 세대(회색). */
    private static void writtenBook(ItemStack s, List<Text> out) {
        if (!(ItemTools.component(s, "minecraft:written_book_content") instanceof Map<?, ?> book)) return;
        if (book.get("author") instanceof String author && !author.isBlank()) {
            out.add(Text.translatable("book.byAuthor", author).color(NamedTextColor.GRAY));
        }
        int gen = book.get("generation") instanceof Number n ? n.intValue() : 0;
        out.add(Text.translatable("book.generation." + gen).color(NamedTextColor.GRAY));
    }

    /** InstrumentItem: 레지스트리 키가 있는 악기면 "instrument.<ns>.<경로>"(회색). 직접 정의한 악기는 키가 없어 줄이 없다. */
    private static void instrument(ItemStack s, List<Text> out) {
        if (!(ItemTools.component(s, "minecraft:instrument") instanceof String id)) return;
        String full = id.indexOf(':') < 0 ? "minecraft:" + id : id;
        String[] ns = full.split(":", 2);
        out.add(Text.translatable("instrument." + ns[0] + "." + ns[1].replace('/', '.')).color(NamedTextColor.GRAY));
    }

    /** DecoratedPotBlock: 무늬가 하나라도 있으면 빈 줄 + 앞·왼·오른·뒤 조각 이름(없는 면은 벽돌, 회색, 스타일 없는 복사). */
    private static void decoratedPot(ItemStack s, List<Text> out) {
        if (!(ItemTools.component(s, "minecraft:pot_decorations") instanceof List<?> d) || d.size() < 4) return;
        // 정규 값 순서는 뒤·왼·오른·앞(PotDecorations.ordered), 벽돌 = 빈 면
        boolean empty = true;
        for (Object o : d) if (!"minecraft:brick".equals(o)) empty = false;
        if (empty) return;
        out.add(Text.empty());
        for (int i : new int[] {3, 1, 2, 0}) {
            Integer id = ItemContext.id("minecraft:item", String.valueOf(d.get(i)));
            Text name = id == null ? Text.empty() : ItemNames.hoverName(new ItemStack(id, 1, ComponentPatch.EMPTY));
            out.add(Text.of(name.content(), Style.empty(), List.of()).color(NamedTextColor.GRAY));
        }
    }

    /** ShulkerBoxBlock: 전리품 표가 있으면 "알 수 없는 내용물", 든 아이템 앞 5개의 이름 × 개수, 나머지 수(기울임). */
    private static void shulkerBox(ItemStack s, List<Text> out) {
        if (ItemTooltip.has(s, "minecraft:container_loot")) out.add(Text.translatable("container.shulkerBox.unknownContents"));
        int shown = 0, total = 0;
        if (ItemTools.component(s, "minecraft:container") instanceof List<?> slots) {
            for (Object o : slots) {
                if (!(o instanceof Map<?, ?> slot) || !(slot.get("item") instanceof Map<?, ?> m)) continue;
                ItemStack st = ItemStackCodecs.fromCanonical(Val.map(m));
                if (st.isEmpty()) continue;
                total++;
                if (shown <= 4) {
                    shown++;
                    out.add(Text.translatable("container.shulkerBox.itemCount", ItemNames.hoverName(st), st.count()));
                }
            }
        }
        if (total - shown > 0) out.add(Text.translatable("container.shulkerBox.more", total - shown).decorate(TextDecoration.ITALIC));
    }
    // ---------------------------------------------------------------- 물약 효과

    private static float tickRate(ItemTooltip.Context ctx) { return ctx == null ? 20.0F : ctx.tickRate(); }

    private static List<MobEffectInstance> potionEffects(ItemStack s) { return org.domi.furnace.server.entity.Consuming.potionEffects(s); }

    /** SuspiciousStewItem: 효과마다 SuspiciousStewEffects.Entry.createEffectInstance(효과, 지속 시간). */
    private static List<MobEffectInstance> stewEffects(ItemStack s) {
        List<MobEffectInstance> list = new java.util.ArrayList<>();
        if (ItemTools.component(s, "minecraft:suspicious_stew_effects") instanceof List<?> l) {
            for (Object o : l) {
                if (!(o instanceof Map<?, ?> m)) continue;
                MobEffect e = MobEffect.byName(String.valueOf(m.get("id")));
                if (e != null) list.add(new MobEffectInstance(e, m.get("duration") instanceof Number n ? n.intValue() : 160));
            }
        }
        return list;
    }

    /**
     * PotionContents.addPotionTooltip: 효과마다 이름(단계·지속 시간을 붙여, 이로우면 파랑·해로우면 빨강·중립 파랑), 효과가 없으면 "효과 없음",
     * 속성을 바꾸는 효과가 있으면 빈 줄 + "마셨을 때:" + 수정자 줄.
     */
    static void potion(List<MobEffectInstance> effects, List<Text> out, float durationScale, float tickRate) {
        List<Object[]> mods = new java.util.ArrayList<>();
        for (MobEffectInstance i : effects) {
            String n = i.effect().name();
            Text t = Text.translatable("effect." + n.replace(':', '.'));
            for (Object[] m : i.effect().attributeModifiers()) {
                mods.add(new Object[] {m[0], ((Number) m[2]).doubleValue() * (i.amplifier() + 1), m[3]});   // AttributeTemplate.create(단계)
            }
            if (i.amplifier() > 0) t = Text.translatable("potion.withAmplifier", t, Text.translatable("potion.potency." + i.amplifier()));
            if (!i.endsWithin(20)) t = Text.translatable("potion.withDuration", t, duration(i, durationScale, tickRate));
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
    private static Text duration(MobEffectInstance i, float scale, float tickRate) {
        if (i.isInfiniteDuration()) return Text.translatable("effect.duration.infinite");
        int ticks = (int) Math.floor((float) i.duration() * scale);
        int sec = (int) Math.floor((float) ticks / tickRate);
        int min = sec / 60;
        sec %= 60;
        int hours = min / 60;
        min %= 60;
        return Text.text(hours > 0 ? String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", hours, min, sec)
                : String.format(java.util.Locale.ROOT, "%02d:%02d", min, sec));
    }

    // ---------------------------------------------------------------- 폭죽·쇠뇌

    /** DyeColor 의 폭죽 색(번호 순) — FireworkExplosion.getColorName 이 염료 이름을 찾는다. */
    private static final int[] FIREWORK_COLORS = {15790320, 15435844, 12801229, 6719955, 14602026, 4312372, 14188952, 4408131, 11250603, 2651799,
            8073150, 2437522, 5320730, 3887386, 11743532, 1973019};

    /** Fireworks.addToTooltip: 비행 시간(0 보다 크면) + 폭발마다 모양 이름과 "  " 를 붙인 세부 줄. */
    private static void fireworks(ItemStack s, List<Text> out) {
        if (!(ItemTools.component(s, "minecraft:fireworks") instanceof Map<?, ?> fw)) return;
        int flight = fw.get("flight_duration") instanceof Number n ? n.intValue() : 0;
        if (flight > 0) {
            out.add(Text.translatable("item.minecraft.firework_rocket.flight").append(Text.space()).append(String.valueOf(flight))
                    .color(NamedTextColor.GRAY));
        }
        if (fw.get("explosions") instanceof List<?> ex) {
            for (Object o : ex) {
                if (!(o instanceof Map<?, ?> e)) continue;
                out.add(shapeName(e));
                explosionDetails(e, t -> out.add(Text.text("  ").append(t)));
            }
        }
    }

    private static Text shapeName(Map<?, ?> e) {
        return Text.translatable("item.minecraft.firework_star.shape." + e.get("shape")).color(NamedTextColor.GRAY);
    }

    /** FireworkExplosion.addAdditionalTooltip: 색, 바래는 색, 꼬리, 반짝임. */
    private static void explosionDetails(Map<?, ?> e, java.util.function.Consumer<Text> out) {
        if (e.get("colors") instanceof List<?> c && !c.isEmpty()) out.accept(colors(Text.empty().color(NamedTextColor.GRAY), c));
        if (e.get("fade_colors") instanceof List<?> c && !c.isEmpty()) {
            out.accept(colors(Text.translatable("item.minecraft.firework_star.fade_to").append(Text.space()).color(NamedTextColor.GRAY), c));
        }
        if (Boolean.TRUE.equals(e.get("has_trail"))) out.accept(Text.translatable("item.minecraft.firework_star.trail").color(NamedTextColor.GRAY));
        if (Boolean.TRUE.equals(e.get("has_twinkle"))) out.accept(Text.translatable("item.minecraft.firework_star.flicker").color(NamedTextColor.GRAY));
    }

    private static Text colors(Text t, List<?> colors) {
        for (int i = 0; i < colors.size(); i++) {
            if (i > 0) t = t.append(", ");
            int c = ((Number) colors.get(i)).intValue();
            String name = null;
            for (int d = 0; d < FIREWORK_COLORS.length; d++) if (FIREWORK_COLORS[d] == c) name = org.domi.furnace.server.block.entity.SignText.COLORS[d];
            t = t.append(Text.translatable(name == null ? "item.minecraft.firework_star.custom_color" : "item.minecraft.firework_star." + name));
        }
        return t;
    }

    /** CrossbowItem: 장전된 첫 투사체 "발사체: [이름]", 고급이면 폭죽 로켓의 설명 줄을 "  " 들여 회색으로. */
    private static void crossbow(ItemStack s, ItemTooltip.Context ctx, List<Text> out, ItemTooltip.Flag flag) {
        if (!(ItemTools.component(s, "minecraft:charged_projectiles") instanceof List<?> l) || l.isEmpty()) return;
        ItemStack first = ItemStackCodecs.fromCanonical(Val.map(l.get(0)));
        out.add(Text.translatable("item.minecraft.crossbow.projectile").append(Text.space()).append(ItemNames.displayName(first)));
        if (flag.advanced() && ItemTools.itemName(first).equals("minecraft:firework_rocket")) {
            List<Text> inner = new java.util.ArrayList<>();
            fireworks(first, inner);
            for (Text t : inner) out.add(Text.text("  ").append(t).color(NamedTextColor.GRAY));
        }
    }

    // ---------------------------------------------------------------- 지도·스포너·양동이·그림·형판

    /** MapItem.appendHoverText: 잠긴 지도, 고급이면 지도 번호(후처리 없을 때)·축척·단계 또는 "알 수 없는 지도". */
    private static void map(ItemStack s, ItemTooltip.Context ctx, List<Text> out, ItemTooltip.Flag flag) {
        Integer id = ItemTools.component(s, "minecraft:map_id") instanceof Number n ? n.intValue() : null;
        ItemTooltip.MapState data = id == null || ctx == null || ctx.maps() == null ? null : ctx.maps().apply(id);
        Object post = ItemTools.component(s, "minecraft:map_post_processing");
        if (data != null && (data.locked() || "lock".equals(post))) {
            out.add(Text.translatable("filled_map.locked", id).color(NamedTextColor.GRAY));
        }
        if (!flag.advanced()) return;
        if (data == null) {
            out.add(Text.translatable("filled_map.unknown").color(NamedTextColor.GRAY));
            return;
        }
        if (post == null) out.add(ItemTooltip.mapId(id));
        int scale = Math.min(data.scale() + ("scale".equals(post) ? 1 : 0), 4);
        out.add(Text.translatable("filled_map.scale", 1 << scale).color(NamedTextColor.GRAY));
        out.add(Text.translatable("filled_map.level", scale, 4).color(NamedTextColor.GRAY));
    }

    /** Spawner.appendHoverText: 블록 엔티티 데이터의 소환 엔티티 이름(회색), 없으면 빈 줄 + 사용법 두 줄. */
    private static void spawner(ItemStack s, List<Text> out, String key) {
        Text name = null;
        if (ItemTools.component(s, "minecraft:block_entity_data") instanceof NbtCompound tag && tag.tags().get(key) instanceof NbtCompound data) {
            String id = data.getCompound("entity").getString("id");
            org.domi.furnace.server.data.ResourceId rid = org.domi.furnace.server.data.ResourceId.tryParse(id);
            if (rid != null && ItemContext.id("minecraft:entity_type", rid.toString()) != null) {
                name = Text.translatable("entity." + rid.namespace() + "." + rid.path().replace('/', '.')).color(NamedTextColor.GRAY);
            }
        }
        if (name != null) {
            out.add(name);
        } else {
            out.add(Text.empty());
            out.add(Text.translatable("block.minecraft.spawner.desc1").color(NamedTextColor.GRAY));
            out.add(Text.space().append(Text.translatable("block.minecraft.spawner.desc2").color(NamedTextColor.BLUE)));
        }
    }

    /** MobBucketItem(열대어): 미리 정해진 변종이면 그 이름, 아니면 무늬 이름과 색 이름(기울임 회색). */
    private static void tropicalFish(ItemStack s, List<Text> out) {
        if (!(ItemTools.component(s, "minecraft:bucket_entity_data") instanceof NbtCompound tag) || tag.tags().isEmpty()) return;
        if (!(tag.tags().get("BucketVariantTag") instanceof Number packed)) return;
        int[] v = org.domi.furnace.server.entity.TropicalFish.variantOf(packed.intValue());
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

    /** HangingEntityItem(그림): 엔티티 데이터의 변종이면 제목(노랑)·작가(회색)·크기, 읽지 못하면 "무작위 변종", 데이터가 없으면 창작에서만. */
    private static void painting(ItemStack s, List<Text> out, ItemTooltip.Flag flag) {
        Text random = Text.translatable("painting.random").color(NamedTextColor.GRAY);
        if (!(ItemTools.component(s, "minecraft:entity_data") instanceof NbtCompound tag) || tag.tags().isEmpty()) {
            if (flag.creative()) out.add(random);
            return;
        }
        String v = tag.tags().get("variant") instanceof String str ? (str.indexOf(':') < 0 ? "minecraft:" + str : str) : null;
        if (v == null || !org.domi.furnace.server.entity.Painting.known(v)) {
            out.add(random);
            return;
        }
        String[] ns = v.split(":", 2);
        out.add(Text.translatable("painting." + ns[0] + "." + ns[1] + ".title").color(NamedTextColor.YELLOW));
        out.add(Text.translatable("painting." + ns[0] + "." + ns[1] + ".author").color(NamedTextColor.GRAY));
        int[] size = org.domi.furnace.server.entity.Painting.sizeOf(v);
        out.add(Text.translatable("painting.dimensions", size[0], size[1]));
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
