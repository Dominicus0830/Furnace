package net.minecraft.world.inventory;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 창 종류(Mojang 이름 shim). 서버가 연 창의 종류 이름(minecraft:generic_9x3 …)을 이 객체로 비춘다 — 같은 이름이면 같은 객체.
 * 바닐라의 종류 상수는 등록 이름의 객체, {@code MenuSupplier} 필드는 없다(부르면 링크 덫).
 */
class MenuType {

    private static final ConcurrentHashMap<String, MenuType<?>> BY_KEY = new ConcurrentHashMap<>();

    // 바닐라 1.21.1 종류 상수(등록 이름만 — 같은 이름이면 서버가 연 창의 종류와 같은 객체). 
    public static final MenuType<ChestMenu> GENERIC_9x1 = typed("minecraft:generic_9x1");
    public static final MenuType<ChestMenu> GENERIC_9x2 = typed("minecraft:generic_9x2");
    public static final MenuType<ChestMenu> GENERIC_9x3 = typed("minecraft:generic_9x3");
    public static final MenuType<ChestMenu> GENERIC_9x4 = typed("minecraft:generic_9x4");
    public static final MenuType<ChestMenu> GENERIC_9x5 = typed("minecraft:generic_9x5");
    public static final MenuType<ChestMenu> GENERIC_9x6 = typed("minecraft:generic_9x6");
    public static final MenuType<DispenserMenu> GENERIC_3x3 = typed("minecraft:generic_3x3");
    public static final MenuType<CrafterMenu> CRAFTER_3x3 = typed("minecraft:crafter_3x3");
    public static final MenuType<AnvilMenu> ANVIL = typed("minecraft:anvil");
    public static final MenuType<BeaconMenu> BEACON = typed("minecraft:beacon");
    public static final MenuType<BlastFurnaceMenu> BLAST_FURNACE = typed("minecraft:blast_furnace");
    public static final MenuType<BrewingStandMenu> BREWING_STAND = typed("minecraft:brewing_stand");
    public static final MenuType<CraftingMenu> CRAFTING = typed("minecraft:crafting");
    public static final MenuType<EnchantmentMenu> ENCHANTMENT = typed("minecraft:enchantment");
    public static final MenuType<FurnaceMenu> FURNACE = typed("minecraft:furnace");
    public static final MenuType<GrindstoneMenu> GRINDSTONE = typed("minecraft:grindstone");
    public static final MenuType<HopperMenu> HOPPER = typed("minecraft:hopper");
    public static final MenuType<LecternMenu> LECTERN = typed("minecraft:lectern");
    public static final MenuType<LoomMenu> LOOM = typed("minecraft:loom");
    public static final MenuType<MerchantMenu> MERCHANT = typed("minecraft:merchant");
    public static final MenuType<ShulkerBoxMenu> SHULKER_BOX = typed("minecraft:shulker_box");
    public static final MenuType<SmithingMenu> SMITHING = typed("minecraft:smithing");
    public static final MenuType<SmokerMenu> SMOKER = typed("minecraft:smoker");
    public static final MenuType<CartographyTableMenu> CARTOGRAPHY_TABLE = typed("minecraft:cartography_table");
    public static final MenuType<StonecutterMenu> STONECUTTER = typed("minecraft:stonecutter");

    @SuppressWarnings("unchecked")
    private static <M extends AbstractContainerMenu> MenuType<M> typed(String key) { return (MenuType<M>) furnaceOf(key); }

    private final String key;

    private MenuType(String key) { this.key = key; }

    /** 바닐라 MenuType#create: 그 종류의 새 창(플러그인이 만드는 창). */
    public AbstractContainerMenu create(int containerId, net.minecraft.world.entity.player.Inventory inventory) {
        return org.domi.furnace.compat.nms.NmsMenuFactories.create(key, containerId, inventory);
    }

    /** 호환 모듈 전용 — 그 이름의 창 종류(없으면 만든다). */
    public static MenuType<?> furnaceOf(String key) { return BY_KEY.computeIfAbsent(java.util.Objects.requireNonNull(key, "key"), MenuType::new); }

    /** 호환 모듈 전용 — minecraft:menu 레지스트리 이름. */
    public String furnaceKey() { return key; }

    @Override
    public String toString() { return "MenuType[" + key + "]"; }
}
