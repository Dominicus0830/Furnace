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

    /** 바닐라 ItemStack.components: 그 스택을 읽고 쓰는 살아 있는 지도(값의 주인은 스택). */
    public static net.minecraft.core.component.PatchedDataComponentMap stackComponents(net.minecraft.world.item.ItemStack self) { return self.furnaceComponentMap(); }

    private static String path(Item self) {
        String id = self.furnaceKey();
        if (!id.startsWith("minecraft:")) throw new IllegalStateException("not a vanilla item: " + id);
        return id.substring("minecraft:".length());
    }

    /** 바닐라 Item.requiredFeatures: 1.21.1 의 Items 등록에는 requiredFeatures 를 부르는 아이템이 없어 모두 속성 묶음의 기본값(바닐라 기능만)이다 — 가방도. */
    public static net.minecraft.world.flag.FeatureFlagSet requiredFeatures(Item self) { return net.minecraft.world.flag.FeatureFlags.VANILLA_SET; }

    /** 바닐라 MenuType.requiredFeatures: 1.21.1 의 창 종류는 모두 기능 인자 없이 등록돼 기본값이다. */
    public static net.minecraft.world.flag.FeatureFlagSet requiredFeatures(net.minecraft.world.inventory.MenuType<?> self) {
        return net.minecraft.world.flag.FeatureFlags.VANILLA_SET;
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

    /** 바닐라 Item.BY_BLOCK. 공기는 AirItem 이라(BlockItem 이 아니다) 표에 없다. */
    public static java.util.Map<Block, Item> byBlock() {
        return new NmsLazyMap<>(() -> {
            java.util.Map<Block, Item> m = new java.util.HashMap<>();
            for (Block b : net.minecraft.core.registries.BuiltInRegistries.BLOCK)
                if (b.asItem() instanceof net.minecraft.world.item.BlockItem i) m.put(b, i);
            return m;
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

    /** 바닐라 AnimalArmorItem.bodyType: 늑대 갑옷만 개과, 말 갑옷은 말과. */
    public static net.minecraft.world.item.AnimalArmorItem.BodyType armorBodyType(Item self) {
        return path(self).equals("wolf_armor") ? net.minecraft.world.item.AnimalArmorItem.BodyType.CANINE : net.minecraft.world.item.AnimalArmorItem.BodyType.EQUESTRIAN;
    }

    /** 바닐라 BannerPatternItem.bannerPattern: {@code <무늬>_banner_pattern} 의 태그 {@code pattern_item/<무늬>}. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static net.minecraft.tags.TagKey bannerPattern(Item self) {
        String p = path(self);
        if (!p.endsWith("_banner_pattern")) throw new IllegalStateException("not a banner pattern item: " + p);
        return net.minecraft.tags.TagKey.create((net.minecraft.resources.ResourceKey) net.minecraft.core.registries.Registries.BANNER_PATTERN,
                ResourceLocation.withDefaultNamespace("pattern_item/" + p.substring(0, p.length() - "_banner_pattern".length())));
    }

    /** 바닐라 InstrumentItem.instruments: 1.21.1 의 악기 아이템은 염소 뿔 하나(태그 goat_horns). */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static net.minecraft.tags.TagKey instruments(Item self) {
        if (!path(self).equals("goat_horn")) throw new IllegalStateException("not an instrument item: " + path(self));
        return net.minecraft.tags.TagKey.create((net.minecraft.resources.ResourceKey) net.minecraft.core.registries.Registries.INSTRUMENT, ResourceLocation.withDefaultNamespace("goat_horns"));
    }

    /** 바닐라 MinecartItem.type: 아이템 이름이 수레 종류를 정한다. */
    public static net.minecraft.world.entity.vehicle.AbstractMinecart.Type minecartType(Item self) {
        String name = switch (path(self)) {
            case "minecart" -> "RIDEABLE";
            case "chest_minecart" -> "CHEST";
            case "furnace_minecart" -> "FURNACE";
            case "tnt_minecart" -> "TNT";
            case "hopper_minecart" -> "HOPPER";
            case "command_block_minecart" -> "COMMAND_BLOCK";
            default -> throw new IllegalStateException("not a minecart item: " + path(self));
        };
        return net.minecraft.world.entity.vehicle.AbstractMinecart.Type.valueOf(name);
    }

    /** 바닐라 SolidBucketItem.placeSound: 1.21.1 은 가루눈 양동이 하나. */
    public static net.minecraft.sounds.SoundEvent solidBucketSound(Item self) {
        if (!path(self).equals("powder_snow_bucket")) throw new IllegalStateException("not a solid bucket: " + path(self));
        return net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_POWDER_SNOW;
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

    public static int spawnEggBackground(Item self) { return spawnEggColor(self, 0); }

    public static int spawnEggHighlight(Item self) { return spawnEggColor(self, 1); }

    private static int spawnEggColor(Item self, int layer) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(spawnEggType(self));
        int rgb = org.domi.furnace.api.Furnace.server().gameRegistries().spawnEggColor(id.toString(), layer);
        if (rgb < 0) throw new IllegalStateException("no spawn egg color for " + id);
        return rgb;
    }

    /** 바닐라 SpawnEggItem.BY_ID(생성자가 넣는 엔티티 종류 → 알 표): 처음 쓸 때 아이템 표에서 짠다. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static java.util.Map spawnEggs() {
        return new NmsLazyMap<>(() -> {
            java.util.Map<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.item.SpawnEggItem> m = new java.util.IdentityHashMap<>();
            for (Item i : BuiltInRegistries.ITEM)
                if (i instanceof net.minecraft.world.item.SpawnEggItem egg) m.put(spawnEggType(i), egg);
            return m;
        });
    }

    /** 바닐라 MobBucketItem.type: {@code <엔티티>_bucket}(복어·연어·대구·열대어·아홀로틀·올챙이). */
    public static net.minecraft.world.entity.EntityType<?> mobBucketType(Item self) {
        String p = path(self);
        if (!p.endsWith("_bucket")) throw new IllegalStateException("not a mob bucket: " + p);
        return entity(p.substring(0, p.length() - "_bucket".length()));
    }

    /** 바닐라 HangingEntityItem.type: 그림·아이템 액자·발광 아이템 액자(아이템 이름 = 엔티티 이름). */
    public static net.minecraft.world.entity.EntityType<?> hangingType(Item self) { return entity(path(self)); }

    // 동물 갑옷 그림(바닐라 AnimalArmorItem 생성자): 늑대는 고정 경로, 말은 재질 이름이 붙고, 덧그림은 늑대 갑옷만.
    public static ResourceLocation armorTexture(Item self) { return ResourceLocation.withDefaultNamespace(armorTexturePath(path(self)) + ".png"); }

    public static ResourceLocation armorOverlayTexture(Item self) {
        String p = path(self);
        return p.equals("wolf_armor") ? ResourceLocation.withDefaultNamespace(armorTexturePath(p) + "_overlay.png") : null;
    }

    private static String armorTexturePath(String p) {
        return p.equals("wolf_armor") ? "textures/entity/wolf/wolf_armor" : "textures/entity/horse/armor/horse_armor_" + armorMaterial(p);
    }

    public static boolean boatHasChest(Item self) { String p = path(self); return p.endsWith("_chest_boat") || p.endsWith("_chest_raft"); }

    /** 바닐라: 벽에 걸 때 받치는 방향은 매다는 표지판만 위, 나머지(횃불·표지판·머리·깃발·산호 부채)는 아래. */
    public static net.minecraft.core.Direction attachmentDirection(Item self) {
        return path(self).endsWith("_hanging_sign") ? net.minecraft.core.Direction.UP : net.minecraft.core.Direction.DOWN;
    }

    public static net.minecraft.sounds.SoundEvent mobBucketSound(Item self) {
        String p = path(self);
        if (p.equals("axolotl_bucket")) return net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_AXOLOTL;
        if (p.equals("tadpole_bucket")) return net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_TADPOLE;
        return net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_FISH;
    }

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
