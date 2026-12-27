package net.minecraft.world.item;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 아이템 종류 shim(Mojang 이름, H6 최소 표면). 같은 레지스트리 키는 같은 객체라 바닐라처럼 {@code ==} 로 비교할 수 있다.
 * 레지스트리({@code BuiltInRegistries.ITEM}·{@code Items.*}, N0)의 값도 이 객체다.
 */
class Item {

    private static final ConcurrentHashMap<String, Item> BY_KEY = new ConcurrentHashMap<>();

    /** 바닐라 BY_BLOCK: 블록 → 그 블록을 놓는 아이템(블록 아이템 생성자가 채우는 표 — 블록 아이템이 없는 블록은 없다). */
    public static final java.util.Map<net.minecraft.world.level.block.Block, Item> BY_BLOCK = org.domi.furnace.compat.nms.NmsItemFields.byBlock();

    /** 공기(빈 스택의 종류). */
    static final Item AIR = byKey("minecraft:air");

    private final String key;

    /**
     * 생성기 전용 생성자(T-231): {@link #byKey} 가 바닐라 클래스(종류 표 — 블록 아이템은 {@code BlockItem}, 칼은 {@code SwordItem} …)로 만든다.
     * 표지에 레지스트리 키가 실려 온다. 바닐라 하위 클래스(생성 shim)는 이 생성자로 올라온다.
     */
    protected Item(org.domi.furnace.compat.nms.ShimCtor tag) {
        if (tag == null || !(tag.payload() instanceof String k)) throw new IllegalStateException("items are created by Item.byKey only");
        this.key = k;
    }

    /**
     * 바닐라·Paper 생성자 Item(Properties). Paper 는 맨 처음 {@code BuiltInRegistries.ITEM.createIntrusiveHolder(this)} 를 부르는데, 서버가 뜬 뒤에는
     * ITEM 레지스트리가 얼어 있어 "This registry can't create intrusive holders" 로 던진다 — 같은 레지스트리 호출로 같은 예외(속성은 그 뒤에야 읽으므로 null 이어도
     * 같은 예외다). 클래스 초기화 중(Paper 는 만드는 때)에도 아이템 종류는 서버 아이템 표가 정하므로 표 밖 새 아이템은 만들 수 없다고 던진다.
     * 하위 아이템 생성자(Paper 몸통 복사)는 상위 생성자 호출까지만 옮겨지고 여기로 올라온다(BodyCopies 의 늘 던지는 생성자).
     */
    public Item(Item.Properties properties) {
        net.minecraft.core.registries.BuiltInRegistries.ITEM.createIntrusiveHolder(this);
        throw new IllegalStateException("items come from the server item table; a new item type cannot be made");
    }

    /** 호환 모듈 전용 — 레지스트리 키(minecraft:stone)의 종류. */
    public static Item byKey(String key) {
        Objects.requireNonNull(key, "key");
        String k = key.indexOf(':') < 0 ? "minecraft:" + key : key;
        Item known = BY_KEY.get(k);
        if (known != null) return known;
        // computeIfAbsent 를 쓰지 않는다: 만드는 중에 하위 클래스의 정적 초기화가 다시 byKey 를 부를 수 있다. 먼저 들어간 객체가 이긴다.
        Item made = create(k), first = BY_KEY.putIfAbsent(k, made);
        return first == null ? made : first;
    }

    /**
     * 표에 있는 이름은 그 바닐라 클래스로, 없는 이름(바닐라에 없는 종류)은 Item 으로. 하위 클래스의 정적 초기화가 byKey 를 다시 불러도 된다({@link #byKey}).
     */
    private static Item create(String key) {
        String cls = org.domi.furnace.compat.nms.NmsKinds.itemClass(key);
        if (cls == null) return new Item(org.domi.furnace.compat.nms.ShimCtor.carrying(key));
        return org.domi.furnace.compat.nms.NmsKinds.create(cls, Item.class, key);
    }

    /** 호환 모듈 전용 — 레지스트리 키. */
    public String furnaceKey() { return key; }

    @Override
    public Item asItem() { return this; }

    /** 바닐라: null 이면 0, 아니면 레지스트리 번호(모르는 아이템은 공기의 번호). */
    public static int getId(Item item) { return item == null ? 0 : net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(item); }

    /** 바닐라: 모르는 번호면 공기. */
    public static Item byId(int id) { return net.minecraft.core.registries.BuiltInRegistries.ITEM.byId(id); }

    /** 바닐라 Item.byBlock: 블록 아이템이 없으면 공기(벽 횃불 → 횃불). */
    public static Item byBlock(net.minecraft.world.level.block.Block block) { return block.asItem(); }

    public net.minecraft.core.Holder.Reference<Item> builtInRegistryHolder() {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.furnaceHolder(new net.minecraft.resources.ResourceLocation(key)).orElseThrow();
    }

    /**
     * 바닐라 getDescriptionId: 블록 아이템(BlockItem·AirItem)은 그 블록의 번역 키 block.&lt;이름공간&gt;.&lt;경로&gt;, 그 밖은 item.&lt;이름공간&gt;.&lt;경로&gt;
     * (경로의 / 는 .). 1.20.1 에서 블록 아이템의 블록 이름은 아이템 이름과 같고, 이름이 다른 것(씨앗·당근 등 ItemNameBlockItem, 가루눈 양동이)은
     * 아이템 키를 쓴다. 블록과 이름이 같은데 블록 키가 아닌 아이템은 밀(그냥 Item)과 네더 사마귀(ItemNameBlockItem) 둘뿐이다(1.20.1 jar 의
     * Items 등록 대조).
     */
    public String getDescriptionId() {
        boolean block = !ITEM_NAMED.contains(key)
                && net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(new net.minecraft.resources.ResourceLocation(key));
        int c = key.indexOf(':');
        return (block ? "block." : "item.") + key.substring(0, c) + "." + key.substring(c + 1).replace('/', '.');
    }

    /** Paper: 늘 item.&lt;이름공간&gt;.&lt;경로&gt; (블록 아이템의 block 키는 getDescriptionId 가 고른다). */
    protected String getOrCreateDescriptionId() {
        int c = key.indexOf(':');
        return "item." + key.substring(0, c) + "." + key.substring(c + 1).replace('/', '.');
    }

    /** 블록과 이름이 같지만 아이템 키를 쓰는 아이템. */
    private static final java.util.Set<String> ITEM_NAMED = java.util.Set.of("minecraft:wheat", "minecraft:nether_wart");

    /** 바닐라 getDescriptionId(stack): 물약·방패·자석 나침반은 스택에 따라 키가 바뀐다. */
    public String getDescriptionId(ItemStack stack) {
        return org.domi.furnace.compat.paper.ItemTranslationKeys.forStack(key, getDescriptionId(), stack.getTag());
    }

    /** 바닐라 getName(stack): 스택의 번역 키로 된 이름. */
    public net.minecraft.network.chat.Component getName(ItemStack stack) { return net.minecraft.network.chat.Component.translatable(getDescriptionId(stack)); }

    /** 바닐라: 태그를 읽은 뒤의 확인(머리 아이템이 덮는다). */
    public void verifyTagAfterLoad(net.minecraft.nbt.CompoundTag nbt) {}

    public final int getMaxStackSize() { return org.domi.furnace.compat.nms.NmsItemFields.maxStackSize(this); }

    /** 내구도가 없으면 0. */
    public final int getMaxDamage() { return org.domi.furnace.compat.nms.NmsItemFields.maxDamage(this); }

    /** 바닐라: 이 칸에서 듣는 기본 속성 수정자. 도구·검·갑옷은 하위 클래스(Paper 몸통)가 덮고 값은 같다. */
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier>
            getDefaultAttributeModifiers(net.minecraft.world.entity.EquipmentSlot slot) { return org.domi.furnace.compat.nms.NmsItemFields.defaultModifiers(this, slot); }

    /** 바닐라: 마법이 붙으면 한 단계 오른다(흔함·흔치 않음은 희귀, 희귀는 영웅). */
    public Rarity getRarity(ItemStack stack) {
        Rarity base = org.domi.furnace.compat.nms.NmsItemFields.rarity(this);
        if (!stack.isEnchanted()) return base;
        return base == Rarity.COMMON || base == Rarity.UNCOMMON ? Rarity.RARE : base == Rarity.RARE ? Rarity.EPIC : base;
    }

    public boolean canBeDepleted() { return getMaxDamage() > 0; }

    /** 바닐라 1.20.1 과 같다: 이름공간을 뺀 등록 이름(stone). */
    @Override
    public String toString() { return key.substring(key.indexOf(':') + 1); }

    /**
     * 바닐라 {@code Item#use(level, player, hand)}(T-212): 그 손의 스택을 서버가 바닐라 그대로 쓴다. 지금은 바닐라 생성자로 만든 월드에 없는 플레이어만
     * 되고, 활·쇠뇌·삼지창·낚싯대는 아직 UnsupportedNmsCall 이다({@link org.domi.furnace.compat.nms.NmsItemUse}).
     */
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
                                                                       net.minecraft.world.InteractionHand hand) {
        return org.domi.furnace.compat.nms.NmsItemUse.use(level, player, hand);
    }
}
