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
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort({
        "net.minecraft.world.item.BannerItem",
        "net.minecraft.world.item.ShieldItem",
        "net.minecraft.world.item.BannerPatternItem",
        "net.minecraft.world.item.DiscFragmentItem",
        "net.minecraft.world.item.BundleItem",
        "net.minecraft.world.item.WrittenBookItem",
        "net.minecraft.world.item.InstrumentItem",
        "net.minecraft.world.level.block.DecoratedPotBlock",
        "net.minecraft.world.level.block.ShulkerBoxBlock"})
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
                default -> { }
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
}
