package org.domi.furnace.compat.nms;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * 필드 리다이렉트 대상(item-inventory.spec 의 {@code =>} 줄): 아이템 표가 ShimCtor 로 만든 아이템 객체의 Paper 생성자 필드를 바닐라
 * {@code Items} 등록 인자로 보여 준다. 1.20.1 바닐라 Items 의 등록 규칙(이름 = 인자)을 따르고, 값은 모두 고정 표라 어느 스레드에서 읽어도 된다(pure).
 */
public final class NmsItemFields {

    private NmsItemFields() {}

    /** 종류마다 바뀌지 않는 값(서버 아이템 표) — 스택을 만들 때마다 물어 여기 담아 둔다. {최대 쌓기 개수, 최대 내구도}. */
    private static final java.util.concurrent.ConcurrentHashMap<String, int[]> LIMITS = new java.util.concurrent.ConcurrentHashMap<>();

    private static int[] limits(Item self) {
        String key = self.furnaceKey();
        int[] v = LIMITS.get(key);
        if (v != null) return v;
        var one = new org.domi.furnace.api.item.ItemStack(key, 1);
        v = new int[] {one.getOrDefault(org.domi.furnace.api.item.ItemComponents.MAX_STACK_SIZE, 64), one.getOrDefault(org.domi.furnace.api.item.ItemComponents.MAX_DAMAGE, 0)};
        LIMITS.put(key, v);
        return v;
    }

    /** 바닐라 Item.maxStackSize. */
    public static int maxStackSize(Item self) { return limits(self)[0]; }

    /** 바닐라 Item.maxDamage(닳지 않으면 0). */
    public static int maxDamage(Item self) { return limits(self)[1]; }

    private static String path(Item self) {
        String id = self.furnaceKey();
        if (!id.startsWith("minecraft:")) throw new IllegalStateException("not a vanilla item: " + id);
        return id.substring("minecraft:".length());
    }

    /** 바닐라 Item.requiredFeatures: 1.20.1 의 Items 등록에는 requiredFeatures 를 부르는 아이템이 없어 모두 속성 묶음의 기본값(바닐라 기능만)이다 — 가방도. */
    public static net.minecraft.world.flag.FeatureFlagSet requiredFeatures(Item self) { return net.minecraft.world.flag.FeatureFlags.VANILLA_SET; }

    /** 바닐라 MenuType.requiredFeatures: 1.20.1 의 창 종류는 모두 기능 인자 없이 등록돼 기본값이다. */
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

    /** 바닐라 BannerPatternItem.bannerPattern: {@code <무늬>_banner_pattern} 의 태그 {@code pattern_item/<무늬>}. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int[] record(Item self) {
        int[] v = NmsChunks.bridge().recordItem("minecraft:" + path(self));
        if (v == null) throw new IllegalStateException("not a record item: " + path(self));
        return v;
    }

    /** 음반: 비교기 출력·길이(틱)·소리(등록 이름이 아이템 이름의 music_disc_ 를 music_disc. 으로 바꾼 것). */
    public static int recordAnalogOutput(Item self) { return record(self)[0]; }

    public static int recordLengthInTicks(Item self) { return record(self)[1]; }

    public static net.minecraft.sounds.SoundEvent recordSound(Item self) {
        record(self);
        return (net.minecraft.sounds.SoundEvent) net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(new ResourceLocation(path(self).replaceFirst("_disc_", "_disc.")));
    }

    /** 바닐라 RecordItem#getBySound(BY_NAME 은 음반마다 소리가 하나라 차례로 견준 것과 같다). 없으면 null. */
    public static net.minecraft.world.item.RecordItem recordBySound(net.minecraft.sounds.SoundEvent sound) {
        for (Object i : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (i instanceof net.minecraft.world.item.RecordItem r && recordSound(r) == sound) return r;
        }
        return null;
    }

    public static net.minecraft.tags.TagKey bannerPattern(Item self) {
        String p = path(self);
        if (!p.endsWith("_banner_pattern")) throw new IllegalStateException("not a banner pattern item: " + p);
        return net.minecraft.tags.TagKey.create((net.minecraft.resources.ResourceKey) net.minecraft.core.registries.Registries.BANNER_PATTERN,
                new ResourceLocation("pattern_item/" + p.substring(0, p.length() - "_banner_pattern".length())));
    }

    /** 바닐라 InstrumentItem.instruments: 1.20.1 의 악기 아이템은 염소 뿔 하나(태그 goat_horns). */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static net.minecraft.tags.TagKey instruments(Item self) {
        if (!path(self).equals("goat_horn")) throw new IllegalStateException("not an instrument item: " + path(self));
        return net.minecraft.tags.TagKey.create((net.minecraft.resources.ResourceKey) net.minecraft.core.registries.Registries.INSTRUMENT, new ResourceLocation("goat_horns"));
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

    /** 바닐라 SolidBucketItem.placeSound: 1.20.1 은 가루눈 양동이 하나. */
    public static net.minecraft.sounds.SoundEvent solidBucketSound(Item self) {
        if (!path(self).equals("powder_snow_bucket")) throw new IllegalStateException("not a solid bucket: " + path(self));
        return net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_POWDER_SNOW;
    }

    private static net.minecraft.world.entity.EntityType<?> entity(String path) {
        ResourceLocation id = new ResourceLocation(path);
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) throw new IllegalStateException("unknown entity type " + id);
        return BuiltInRegistries.ENTITY_TYPE.get(id);
    }

    /** 바닐라 SpawnEggItem.defaultType: {@code <엔티티>_spawn_egg}(1.20.1 알 모두 이 규칙 — 종류 표로 확인). */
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

    /** 바닐라 ArmorItem.material: 이름 앞머리의 ArmorMaterials 상수. ArmorMaterials 는 껍데기(복사)라 이름으로 읽는다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static net.minecraft.world.item.ArmorMaterial armorMaterial(Item self) {
        String p = path(self);
        String name = p.startsWith("leather_") ? "LEATHER" : p.startsWith("chainmail_") ? "CHAIN" : p.startsWith("iron_") ? "IRON" : p.startsWith("golden_") ? "GOLD"
                : p.startsWith("diamond_") ? "DIAMOND" : p.startsWith("netherite_") ? "NETHERITE" : p.equals("turtle_helmet") ? "TURTLE" : null;
        if (name == null) throw new IllegalStateException("not an armor item: " + p);
        try {
            Class<? extends Enum> all = (Class<? extends Enum>) Class.forName("net.minecraft.world.item.ArmorMaterials", true, Item.class.getClassLoader());
            return (net.minecraft.world.item.ArmorMaterial) Enum.valueOf(all, name);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ArmorMaterials unavailable", e);
        }
    }

    /** 바닐라 ArmorItem.type: 머리·가슴·다리·발(이름 끝). */
    public static net.minecraft.world.item.ArmorItem.Type armorType(Item self) {
        String p = path(self);
        if (p.endsWith("_helmet")) return net.minecraft.world.item.ArmorItem.Type.HELMET;
        if (p.endsWith("_chestplate")) return net.minecraft.world.item.ArmorItem.Type.CHESTPLATE;
        if (p.endsWith("_leggings")) return net.minecraft.world.item.ArmorItem.Type.LEGGINGS;
        if (p.endsWith("_boots")) return net.minecraft.world.item.ArmorItem.Type.BOOTS;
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

    // ------------------------------------------------------------------ 아이템 종류의 정해진 값(1.20.1 에서는 Item 의 필드, 값은 서버 아이템 표)

    private static org.domi.furnace.api.item.ItemStack one(Item self) { return new org.domi.furnace.api.item.ItemStack(self.furnaceKey(), 1); }

    /** 바닐라 Item.rarity. */
    public static net.minecraft.world.item.Rarity rarity(Item self) {
        String name = org.domi.furnace.api.Furnace.server().gameRegistries().defaultItemRarity(self.furnaceKey());
        return name == null ? net.minecraft.world.item.Rarity.COMMON : net.minecraft.world.item.Rarity.valueOf(name.toUpperCase(java.util.Locale.ROOT));
    }

    /** 바닐라 Item.isFireResistant(네더라이트 장비·고대 잔해 …). */
    public static boolean fireResistant(Item self) { return one(self).get(org.domi.furnace.api.item.ItemComponents.FIRE_RESISTANT) != null; }

    /**
     * 바닐라 Item.foodProperties: Items 는 음식마다 아이템과 이름이 같은 Foods 상수를 준다(1.20.1 의 40종 모두, foods_1.20.1.txt 와 대조함). 먹지 못하면 null.
     * Foods 는 껍데기(복사)라 이름으로 읽는다.
     */
    public static net.minecraft.world.food.FoodProperties foodProperties(Item self) {
        if (!self.furnaceKey().startsWith("minecraft:")) return null;
        try {
            return (net.minecraft.world.food.FoodProperties) Class.forName("net.minecraft.world.food.Foods", true, Item.class.getClassLoader())
                    .getField(path(self).toUpperCase(java.util.Locale.ROOT)).get(null);
        } catch (NoSuchFieldException e) {
            return null;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Foods unavailable", e);
        }
    }

    /** 기본 속성 수정자와 그 칸(바닐라 필드처럼 종류마다 한 객체). */
    private record Defaults(net.minecraft.world.entity.EquipmentSlot slot,
                            com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier> map) {}

    private static final java.util.concurrent.ConcurrentHashMap<Item, Defaults> DEFAULTS = new java.util.concurrent.ConcurrentHashMap<>();

    private static Defaults defaults(Item self) {
        Defaults known = DEFAULTS.get(self);
        if (known != null) return known;
        var out = com.google.common.collect.ImmutableMultimap
                .<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>builder();
        net.minecraft.world.entity.EquipmentSlot slot = null;
        for (var e : org.domi.furnace.api.Furnace.server().gameRegistries().defaultItemAttributeModifiers(self.furnaceKey())) {
            slot = net.minecraft.world.entity.EquipmentSlot.byName(e.slot());   // 한 아이템의 수정자는 모두 같은 칸이다
            out.put(net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.get(new net.minecraft.resources.ResourceLocation(e.attribute())),
                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(java.util.UUID.fromString(e.id().substring(e.id().indexOf(':') + 1)),
                            modifierName(self, e.attribute()), e.amount(),
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.fromValue(e.operation().ordinal())));
        }
        Defaults made = new Defaults(slot, out.build()), first = DEFAULTS.putIfAbsent(self, made);
        return first == null ? made : first;
    }

    /** 바닐라 생성자가 적는 수정자 이름(ArmorItem·SwordItem·DiggerItem·TridentItem). */
    private static String modifierName(Item self, String attribute) {
        return switch (attribute) {
            case "minecraft:generic.armor" -> "Armor modifier";
            case "minecraft:generic.armor_toughness" -> "Armor toughness";
            case "minecraft:generic.knockback_resistance" -> "Armor knockback resistance";
            default -> path(self).endsWith("_sword") ? "Weapon modifier" : "Tool modifier";
        };
    }

    /** 바닐라 ArmorItem·SwordItem·DiggerItem·TridentItem 의 defaultModifiers. */
    public static com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>
            defaultModifiers(Item self) { return defaults(self).map(); }

    /** 바닐라 Item.getDefaultAttributeModifiers(slot): 그 칸에서 듣는 기본 수정자, 다른 칸이나 도구·갑옷이 아니면 빈 것. */
    public static com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>
            defaultModifiers(Item self, net.minecraft.world.entity.EquipmentSlot slot) {
        Defaults d = defaults(self);
        return d.slot() == slot ? d.map() : com.google.common.collect.ImmutableMultimap.of();
    }

    private static float amount(Item self, String attribute) {
        for (var e : org.domi.furnace.api.Furnace.server().gameRegistries().defaultItemAttributeModifiers(self.furnaceKey()))
            if (e.attribute().equals(attribute)) return (float) e.amount();
        return 0.0F;
    }

    /** 바닐라 SwordItem.attackDamage·DiggerItem.attackDamageBaseline(등급 보너스까지 더한 값). */
    public static float attackDamage(Item self) { return amount(self, "minecraft:generic.attack_damage"); }

    public static int armorDefense(Item self) { return (int) amount(self, "minecraft:generic.armor"); }

    public static float armorToughness(Item self) { return amount(self, "minecraft:generic.armor_toughness"); }

    /** 바닐라 ArmorItem.knockbackResistance(네더라이트만 0 이 아니다). */
    public static float armorKnockbackResistance(Item self) { return amount(self, "minecraft:generic.knockback_resistance"); }

    /** 바닐라 DiggerItem.speed: 재질의 채굴 속도. */
    public static float diggerSpeed(Item self) { return tier(self).getSpeed(); }

    /** 바닐라 DiggerItem.blocks: 도끼·괭이·곡괭이·삽의 mineable 태그. */
    public static net.minecraft.tags.TagKey<Block> diggerBlocks(Item self) {
        String p = path(self), kind = p.substring(p.lastIndexOf('_') + 1);
        return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, new net.minecraft.resources.ResourceLocation("mineable/" + kind));
    }

    /** 말 갑옷 재질: 텍스처 이름과 방어력(Items 의 등록 값). */
    private static String horseArmor(Item self) {
        String p = path(self);
        return switch (p) {
            case "leather_horse_armor" -> "3leather";
            case "iron_horse_armor" -> "5iron";
            case "golden_horse_armor" -> "7gold";
            case "diamond_horse_armor" -> "11diamond";
            default -> throw new IllegalStateException("not a horse armor item: " + p);
        };
    }

    public static int horseArmorProtection(Item self) { return Integer.parseInt(horseArmor(self).replaceAll("[a-z]+", "")); }

    public static String horseArmorTexture(Item self) { return "textures/entity/horse/armor/horse_armor_" + horseArmor(self).replaceAll("[0-9]+", "") + ".png"; }
}
