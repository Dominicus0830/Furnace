package org.domi.furnace.compat.nms;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * 필드 리다이렉트 대상(item-inventory.spec 의 {@code =>} 줄): 아이템 표가 ShimCtor 로 만든 아이템 객체의 Paper 생성자 필드를 바닐라
 * {@code Items} 등록 인자로 보여 준다. 1.21.1 바닐라 Items 의 등록 규칙(이름 = 인자)을 따르고, 값은 모두 고정 표라 어느 스레드에서 읽어도 된다(pure).
 */
public final class NmsItemFields {

    private NmsItemFields() {}

    private static String path(Item self) {
        String id = self.furnaceKey();
        if (!id.startsWith("minecraft:")) throw new IllegalStateException("not a vanilla item: " + id);
        return id.substring("minecraft:".length());
    }

    /** 바닐라 Item.craftingRemainingItem: Material#getCraftingRemainingItem 과 같은 표(양동이·유리병), 없으면 null. */
    public static Item craftingRemainingItem(Item self) {
        org.bukkit.Material m = org.bukkit.Material.matchMaterial(self.furnaceKey());
        org.bukkit.Material r = m == null ? null : m.getCraftingRemainingItem();
        return r == null ? null : Item.byKey(r.getKey().toString());
    }

    /** 바닐라 BlockItem.block(AirItem.block 도): 그 아이템을 놓는 블록 — 손 getBlock 연결과 같은 블록 표. */
    public static Block block(Item self) { return NmsBlocks.byItem(self); }

    private static final java.util.concurrent.ConcurrentHashMap<Item, Block> WALL = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 바닐라 StandingAndWallBlockItem.wallBlock: 같은 아이템을 내는 두 블록 중 서 있는 쪽(getBlock) 아닌 것(횃불↔벽 횃불, 깃발↔벽 깃발, 표지판↔벽 표지판,
     * 머리↔벽 머리, 산호 부채↔벽 산호 부채 — Items 등록과 같다).
     */
    public static Block wallBlock(Item self) {
        return WALL.computeIfAbsent(self, item -> {
            Block standing = NmsBlocks.byItem(item);
            for (Block b : BuiltInRegistries.BLOCK) {
                if (b != standing && b.asItem() == item) return b;
            }
            throw new IllegalStateException("no wall block for " + item);
        });
    }

    /** 바닐라 DyeItem.ITEM_BY_COLOR(생성자가 넣는 색 → 염료 표, EnumMap). */
    public static java.util.Map<net.minecraft.world.item.DyeColor, net.minecraft.world.item.DyeItem> dyeByColor() {
        return new NmsLazyMap<>(() -> {
            java.util.Map<net.minecraft.world.item.DyeColor, net.minecraft.world.item.DyeItem> m = new java.util.EnumMap<>(net.minecraft.world.item.DyeColor.class);
            for (Item i : net.minecraft.core.registries.BuiltInRegistries.ITEM)
                if (i instanceof net.minecraft.world.item.DyeItem dye) m.put(dyeColor(i), dye);
            return m;
        });
    }

    /** 바닐라 DyeItem.dyeColor: {@code <색>_dye}. */
    public static net.minecraft.world.item.DyeColor dyeColor(Item self) {
        String p = path(self);
        if (!p.endsWith("_dye")) throw new IllegalStateException("not a dye item: " + p);
        net.minecraft.world.item.DyeColor c = net.minecraft.world.item.DyeColor.byName(p.substring(0, p.length() - 4), null);
        if (c == null) throw new IllegalStateException("unknown dye color of " + p);
        return c;
    }

    private static net.minecraft.world.entity.EntityType<?> entity(String path) {
        ResourceLocation id = ResourceLocation.withDefaultNamespace(path);
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) throw new IllegalStateException("unknown entity type " + id);
        return BuiltInRegistries.ENTITY_TYPE.get(id);
    }

    /** 바닐라 SpawnEggItem.defaultType: {@code <엔티티>_spawn_egg}(1.21.1 알 모두 이 규칙 — 종류 표로 확인). */
    public static net.minecraft.world.entity.EntityType<?> spawnEggType(Item self) {
        String p = path(self);
        if (!p.endsWith("_spawn_egg")) throw new IllegalStateException("not a spawn egg: " + p);
        return entity(p.substring(0, p.length() - "_spawn_egg".length()));
    }

    /** 바닐라 MobBucketItem.type: {@code <엔티티>_bucket}(복어·연어·대구·열대어·아홀로틀·올챙이). */
    public static net.minecraft.world.entity.EntityType<?> mobBucketType(Item self) {
        String p = path(self);
        if (!p.endsWith("_bucket")) throw new IllegalStateException("not a mob bucket: " + p);
        return entity(p.substring(0, p.length() - "_bucket".length()));
    }

    /** 바닐라 HangingEntityItem.type: 그림·아이템 액자·발광 아이템 액자(아이템 이름 = 엔티티 이름). */
    public static net.minecraft.world.entity.EntityType<?> hangingType(Item self) { return entity(path(self)); }

    /** 바닐라 BucketItem.content: 빈 양동이는 EMPTY, 용암 양동이는 LAVA, 물·물고기 양동이는 WATER. */
    public static net.minecraft.world.level.material.Fluid bucketContent(Item self) {
        String p = path(self);
        if (p.equals("bucket")) return net.minecraft.world.level.material.Fluids.EMPTY;
        if (p.equals("lava_bucket")) return net.minecraft.world.level.material.Fluids.LAVA;
        if (p.endsWith("_bucket")) return net.minecraft.world.level.material.Fluids.WATER;
        throw new IllegalStateException("not a bucket: " + p);
    }

    /** 갑옷 아이템 이름 → 바닐라 Items 등록의 갑옷 재질(ArmorMaterials 이름). */
    private static String armorMaterial(String p) {
        if (p.equals("turtle_helmet")) return "turtle";
        if (p.equals("wolf_armor")) return "armadillo";
        if (p.startsWith("golden_")) return "gold";
        for (String m : new String[] {"leather", "chainmail", "iron", "diamond", "netherite"}) if (p.startsWith(m + "_")) return m;
        throw new IllegalStateException("not an armor item: " + p);
    }

    /** 바닐라 ArmorItem.material: 재질 레지스트리(armor_material — 부트스트랩 내장 레지스트리)의 그 이름 손잡이. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static net.minecraft.core.Holder<?> armorMaterial(Item self) {
        net.minecraft.core.Registry r = net.minecraft.core.RegistryAccess.SERVER.registryOrThrow(net.minecraft.core.registries.Registries.ARMOR_MATERIAL);
        ResourceLocation id = ResourceLocation.withDefaultNamespace(armorMaterial(path(self)));
        java.util.Optional<net.minecraft.core.Holder<?>> h = r.getHolder(id);
        return h.orElseThrow(() -> new IllegalStateException("unknown armor material " + id));
    }

    /** 바닐라 ArmorItem.type: 머리·가슴·다리·발(이름 끝), 늑대·말 갑옷(AnimalArmorItem)은 BODY. */
    public static net.minecraft.world.item.ArmorItem.Type armorType(Item self) {
        String p = path(self);
        if (p.endsWith("_helmet")) return net.minecraft.world.item.ArmorItem.Type.HELMET;
        if (p.endsWith("_chestplate")) return net.minecraft.world.item.ArmorItem.Type.CHESTPLATE;
        if (p.endsWith("_leggings")) return net.minecraft.world.item.ArmorItem.Type.LEGGINGS;
        if (p.endsWith("_boots")) return net.minecraft.world.item.ArmorItem.Type.BOOTS;
        if (p.equals("wolf_armor") || p.endsWith("_horse_armor")) return net.minecraft.world.item.ArmorItem.Type.BODY;
        throw new IllegalStateException("not an armor item: " + p);
    }

    /** 바닐라 TieredItem.tier: 도구·검 이름 앞(wooden·stone·iron·golden·diamond·netherite)이 Tiers 상수(WOOD·STONE·IRON·GOLD·DIAMOND·NETHERITE). Tiers 는 껍데기(복사)라 이름으로 읽는다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static net.minecraft.world.item.Tier tier(Item self) {
        String p = path(self);
        String name = p.startsWith("wooden_") ? "WOOD" : p.startsWith("stone_") ? "STONE" : p.startsWith("iron_") ? "IRON"
                : p.startsWith("golden_") ? "GOLD" : p.startsWith("diamond_") ? "DIAMOND" : p.startsWith("netherite_") ? "NETHERITE" : null;
        if (name == null) throw new IllegalStateException("not a tiered item: " + p);
        try {
            Class<? extends Enum> tiers = (Class<? extends Enum>) Class.forName("net.minecraft.world.item.Tiers", true, Item.class.getClassLoader());
            return (net.minecraft.world.item.Tier) Enum.valueOf(tiers, name);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Tiers unavailable", e);
        }
    }

    /** 바닐라 DataComponentPatch.map: 패치의 (종류 → 값/지움) 사본 — 불변 패치의 보기라 어느 스레드든 읽는다(pure). */
    public static it.unimi.dsi.fastutil.objects.Reference2ObjectMap<net.minecraft.core.component.DataComponentType<?>, java.util.Optional<?>> patchMap(
            net.minecraft.core.component.DataComponentPatch self) {
        return self.furnaceMapView();
    }
}
