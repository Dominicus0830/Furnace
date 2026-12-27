package net.minecraft.world.item;

import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ItemLike;
import org.domi.furnace.api.item.ItemTag;

/**
 * 아이템 스택 shim(Mojang 이름, H6 최소 표면). 바닐라처럼 <b>가변</b>이고 equals 는 객체 정체성이다(바닐라도 equals 를 덮지 않는다).
 * 종류·개수·NBT 태그를 바닐라와 같은 필드로 들고, {@code CraftItemStack.asNMSCopy/asBukkitCopy/asCraftMirror} 로 Bukkit 스택과 오간다.
 * 규칙은 Paper 1.20.1 바이트코드와 같다. 여기 없는 메서드(툴팁·수리 비용·속성 등)는 Paper 몸통을 껍데기가 채운다 — 같은 필드를 읽는다.
 */
public final class ItemStack {

    /** 빈 스택(바닐라처럼 공유 객체 — 바꾸지 말 것). */
    public static final ItemStack EMPTY = new ItemStack((Void) null);

    private Item item;
    private int count;
    private CompoundTag tag;
    /**
     * Paper 와 같은 이름·형식의 필드: 이 스택을 담은 엔티티(액자·떨어진 아이템). isFramed·getFrame·get/setEntityRepresentation 은 Paper 몸통이 이 필드를 쓴다.
     * 사본(copy)은 물려받지 않는다(바닐라와 같다).
     */
    private net.minecraft.world.entity.Entity entityRepresentation;

    /** 바닐라 isFramed(): 이 스택을 담은 엔티티가 액자인가. */
    public boolean isFramed() { return entityRepresentation instanceof net.minecraft.world.entity.decoration.ItemFrame; }

    /** 바닐라 setEntityRepresentation(entity): 빈 스택이 아니면 담은 엔티티를 적는다. */
    public void setEntityRepresentation(net.minecraft.world.entity.Entity entity) {
        if (!isEmpty()) entityRepresentation = entity;
    }

    /** 바닐라 getFrame(): 담은 액자(없으면 null). */
    public net.minecraft.world.entity.decoration.ItemFrame getFrame() {
        return entityRepresentation instanceof net.minecraft.world.entity.decoration.ItemFrame ? (net.minecraft.world.entity.decoration.ItemFrame) getEntityRepresentation() : null;
    }

    /** 바닐라 getEntityRepresentation(): 빈 스택이 아니면 담은 엔티티. */
    public net.minecraft.world.entity.Entity getEntityRepresentation() { return !isEmpty() ? entityRepresentation : null; }
    /** Paper 와 같은 이름·형식의 필드: {@code getBukkitStack()} 이 이 스택을 비추는 거울 하나를 기억한다(Paper 몸통이 쓴다). 종류를 바꾸면 비운다. */
    private org.bukkit.craftbukkit.inventory.CraftItemStack bukkitStack;
    /** {@link #furnaceValue()} 가 마지막으로 만든 태그 값과 그때의 내용(사본) — 안 바뀌었으면 SNBT 를 다시 쓰지 않는다. */
    private ItemTag encoded;
    private CompoundTag encodedSeen;
    /** 접속한 플레이어의 손 칸에 묶인 보기면 값이 있다({@link #liveHand}) — 바꾸면 그 칸에 되쓴다. */
    private LiveSlot live;

    /** 바닐라의 비공개 생성자 {@code ItemStack(Void)}: 종류도 태그도 없는 EMPTY 하나를 만든다. */
    private ItemStack(Void none) {
        this.item = null;
        this.count = 0;
    }

    public ItemStack(ItemLike item) { this(item, 1); }

    public ItemStack(net.minecraft.core.Holder<Item> entry) { this(entry.value(), 1); }

    public ItemStack(net.minecraft.core.Holder<Item> item, int count) { this(item.value(), count); }

    /** 바닐라: 닳는 아이템은 처음부터 {Damage:0} 태그를 갖는다. */
    public ItemStack(ItemLike item, int count) {
        this.item = Objects.requireNonNull(item, "item").asItem();
        this.count = count;
        if (this.item.canBeDepleted()) setDamageValue(getDamageValue());
    }

    private ItemStack(CompoundTag nbt) { load(nbt); }

    /** 바닐라 of(tag): 저장 태그(id·Count·tag)에서 읽는다. 깨졌으면 EMPTY(바닐라는 기록을 남긴다). */
    public static ItemStack of(CompoundTag nbt) {
        try {
            return new ItemStack(nbt);
        } catch (RuntimeException e) {
            LOGGER.debug("Tried to load invalid item: {}", nbt, e);
            return EMPTY;
        }
    }

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ItemStack.class);

    private void load(CompoundTag nbt) {
        this.item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(nbt.getString("id")));
        this.count = nbt.getByte("Count");
        if (nbt.contains("tag", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            this.tag = nbt.getCompound("tag").copy();
            processEnchantOrder(tag);
            getItem().verifyTagAfterLoad(tag);
        }
        if (getItem().canBeDepleted()) setDamageValue(getDamageValue());
    }

    /** 바닐라 save: 이 묶음에 id·Count·tag 를 적는다. */
    public CompoundTag save(CompoundTag nbt) {
        net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(getItem());
        nbt.putString("id", id == null ? "minecraft:air" : id.toString());
        nbt.putByte("Count", (byte) count);
        if (tag != null) nbt.put("tag", tag.copy());
        return nbt;
    }

    /** Paper: 마법 부여 목록을 id 순서로 놓는다. */
    private void processEnchantOrder(CompoundTag nbt) {
        if (nbt == null || !nbt.contains("Enchantments", net.minecraft.nbt.Tag.TAG_LIST)) return;
        net.minecraft.nbt.ListTag list = nbt.getList("Enchantments", net.minecraft.nbt.Tag.TAG_COMPOUND);
        if (list.size() < 2) return;
        list.sort(java.util.Comparator.comparing(t -> ((CompoundTag) t).getString("id")));
    }

    // ------------------------------------------------------------------ Furnace 다리(호환 모듈 전용)

    /** 호환 모듈 전용 — Furnace 값과 개수로(개수 0·음수도 그대로 — 비었나는 바닐라 규칙으로 본다). 빈 값이면 EMPTY 가 아닌 새 빈 스택. */
    public static ItemStack fromFurnace(org.domi.furnace.api.item.ItemStack value, int count) {
        ItemStack s = new ItemStack(Item.AIR, count);
        s.assign(Item.byKey(value.type()), count, value.tag());
        return s;
    }

    /** 종류·개수·태그를 Furnace 값으로. Furnace 값은 닳지 않은 내구도(Damage 0)를 적지 않으므로 닳는 아이템이면 바닐라처럼 되붙인다. */
    private void assign(Item item, int count, ItemTag value) {
        this.item = item;
        this.count = count;
        this.tag = value.present() ? CompoundTag.fromFurnace(value.nbt()) : null;
        if (getItem().canBeDepleted()) {
            if (tag == null) tag = new CompoundTag();
            if (!tag.contains("Damage", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)) tag.putInt("Damage", 0);
        }
        this.encoded = value;
        this.encodedSeen = value.present() ? tag.copy() : null;
        watchTag();
    }

    /** 지금 태그의 Furnace 값. */
    private ItemTag furnaceTag() {
        CompoundTag t = tag;
        if (t == null) return ItemTag.NONE;
        if (encoded != null && t.equals(encodedSeen)) return encoded;
        var nbt = t.furnace();
        if (getItem().canBeDepleted() && t.getInt("Damage") == 0) nbt.remove("Damage");
        encodedSeen = t.copy();
        return encoded = nbt.isEmpty() && !t.isEmpty() ? ItemTag.NONE : ItemTag.of(nbt);
    }

    /** 호환 모듈 전용 — 지금 값(비었으면 Furnace EMPTY). */
    public org.domi.furnace.api.item.ItemStack furnaceValue() {
        if (isEmpty()) return org.domi.furnace.api.item.ItemStack.EMPTY;
        return new org.domi.furnace.api.item.ItemStack(item.furnaceKey(), count, furnaceTag());
    }

    /** 호환 모듈 전용 — 종류·태그·개수를 Furnace 값으로 바꾼다(CraftItemStack 거울의 쓰기). EMPTY 는 바꾸지 않는다. */
    public void furnaceSet(org.domi.furnace.api.item.ItemStack value) {
        if (this == EMPTY) throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        assign(Item.byKey(value.type()), value.amount(), value.tag());
        changed();
    }

    /** 호환 모듈 전용 — 종류만 바꾼다(개수·태그는 그대로, CraftBukkit 의 setItem 자리). EMPTY 는 바꾸지 않는다. */
    public void furnaceSetItem(Item item) {
        if (this == EMPTY) throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        this.item = java.util.Objects.requireNonNull(item, "item");
        this.bukkitStack = null;
        changed();
    }

    /** 바닐라 {@code setItem}: 종류만 바꾼다(개수·태그는 그대로). EMPTY 는 바꿀 수 없다. */
    public void setItem(Item item) { furnaceSetItem(item); }

    /** 바닐라 {@code popTime}: 아이템을 집었을 때 인벤토리 칸 표시에 쓰는 값. 서버 상태와 이어지지 않고 이 스택 객체만 든다. */
    private int popTime;
    /** 모험 모드의 부수기·놓기 태그 검사(마지막 답을 기억하는 도우미). Paper 몸통이 처음 물을 때 만든다. */
    private net.minecraft.world.item.AdventureModeCheck adventureBreakCheck;
    private net.minecraft.world.item.AdventureModeCheck adventurePlaceCheck;

    public int getPopTime() { return popTime; }

    public void setPopTime(int popTime) { this.popTime = popTime; }

    // ------------------------------------------------------------------ 바닐라 표면

    /** 바닐라: EMPTY 이거나 종류가 공기이거나 개수가 0 이하. */
    public boolean isEmpty() { return this == EMPTY || item == Item.AIR || count <= 0; }

    /** 비었으면 공기. */
    public Item getItem() { return isEmpty() ? Item.AIR : item; }

    public boolean is(Item other) { return getItem() == other; }

    /** 바닐라: 아이템의 레지스트리 손잡이가 태그에 들었는가(지금 걸린 태그). */
    public boolean is(net.minecraft.tags.TagKey<Item> tag) { return getItem().builtInRegistryHolder().is(tag); }

    public boolean is(java.util.function.Predicate<net.minecraft.core.Holder<Item>> predicate) { return predicate.test(getItemHolder()); }

    public boolean is(net.minecraft.core.Holder<Item> holder) { return getItemHolder() == holder; }

    public net.minecraft.core.Holder<Item> getItemHolder() { return getItem().builtInRegistryHolder(); }

    public java.util.stream.Stream<net.minecraft.tags.TagKey<Item>> getTags() { return getItem().builtInRegistryHolder().tags(); }

    /** 비었으면 0. */
    public int getCount() { return isEmpty() ? 0 : count; }

    public void setCount(int count) {
        this.count = count;
        changed();
    }

    public void grow(int n) { setCount(getCount() + n); }

    public void shrink(int n) { grow(-n); }

    public ItemStack copy() { return copy(false); }

    /** Paper copy(originalItem): 참이면 비었는지 보지 않고 들고 있는 종류 그대로 복사한다(개수 0 인 스택의 종류를 살린다). */
    public ItemStack copy(boolean originalItem) {
        if (!originalItem && isEmpty()) return EMPTY;
        ItemStack out = new ItemStack(originalItem ? item : getItem(), count);
        out.popTime = popTime;   // 바닐라 copy 가 popTime 을 옮긴다
        if (tag != null) {
            out.tag = tag.copy();
            out.encoded = encoded;
            out.encodedSeen = encodedSeen;
        }
        return out;
    }

    public ItemStack copyWithCount(int n) {
        if (isEmpty()) return EMPTY;
        ItemStack s = copy();
        s.setCount(n);
        return s;
    }

    /** 앞에서 n 개(가진 것보다 많으면 가진 만큼)를 떼어 새 스택으로 주고 이 스택에서는 뺀다. */
    public ItemStack split(int n) {
        int take = Math.min(n, getCount());
        ItemStack out = copyWithCount(take);
        shrink(take);
        return out;
    }

    // ------------------------------------------------------------------ 태그

    /** 바닐라: 비지 않았고 태그가 있고 태그가 비지 않았는가. */
    public boolean hasTag() { return !isEmpty() && tag != null && !tag.isEmpty(); }

    /** 이 스택이 든 태그 객체 그대로(고치면 스택이 바뀐다). 없으면 null. */
    public CompoundTag getTag() { return tag; }

    public CompoundTag getOrCreateTag() {
        if (tag == null) setTag(new CompoundTag());
        return tag;
    }

    public CompoundTag getOrCreateTagElement(String key) {
        if (tag != null && tag.contains(key, net.minecraft.nbt.Tag.TAG_COMPOUND)) return tag.getCompound(key);
        CompoundTag made = new CompoundTag();
        addTagElement(key, made);
        return made;
    }

    public CompoundTag getTagElement(String key) {
        return tag != null && tag.contains(key, net.minecraft.nbt.Tag.TAG_COMPOUND) ? tag.getCompound(key) : null;
    }

    public void addTagElement(String key, net.minecraft.nbt.Tag value) { getOrCreateTag().put(key, value); }

    public void removeTagKey(String key) {
        if (tag == null || !tag.contains(key)) return;
        tag.remove(key);
        if (tag.isEmpty()) {
            tag = null;
            changed();
        }
    }

    /** 바닐라 setTag: 넘긴 객체를 그대로 든다. 마법 부여 순서를 맞추고, 닳는 아이템이면 Damage 를 붙인다. */
    public void setTag(CompoundTag nbt) {
        if (this == EMPTY && nbt != null) throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        this.tag = nbt;
        processEnchantOrder(nbt);
        if (getItem().canBeDepleted()) setDamageValue(getDamageValue());
        if (nbt != null) getItem().verifyTagAfterLoad(nbt);
        watchTag();
        changed();
    }

    /** 바닐라: 태그의 Enchantments 목록이 비어 있지 않은가. */
    public boolean isEnchanted() {
        return tag != null && tag.contains("Enchantments", net.minecraft.nbt.Tag.TAG_LIST) && !tag.getList("Enchantments", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty();
    }

    public int getMaxStackSize() { return getItem().getMaxStackSize(); }

    /** 내구도가 없는 아이템·빈 스택은 0. */
    public int getMaxDamage() { return getItem().getMaxDamage(); }

    public int getDamageValue() { return tag == null ? 0 : tag.getInt("Damage"); }

    /** 바닐라 1.20.1: 0 아래로만 자른다(최대 내구도로는 자르지 않는다). */
    public void setDamageValue(int damage) { getOrCreateTag().putInt("Damage", Math.max(0, damage)); }

    /**
     * 바닐라 isCorrectToolForDrops(state): 종류의 규칙이 이 상태를 맞는 도구로 치는가. 규칙은 서버의 도구 판정({@code ItemStack.isCorrectToolForDrops})과 같다.
     */
    public boolean isCorrectToolForDrops(net.minecraft.world.level.block.state.BlockState state) {
        return !isEmpty() && org.domi.furnace.compat.nms.NmsChunks.bridge().correctToolForDrops(furnaceValue(), state.furnaceStateId());
    }

    // ------------------------------------------------------------------ 손에 묶인 보기(NMS shim 5번 묶음)

    private static final class LiveSlot {
        /** 칸이 아직 expect 이면 now 로 바꾼다(그새 바뀌었으면 false — 칸에서 떨어진다). 쓸 수 없는 칸은 던진다. */
        final java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer;
        org.domi.furnace.api.item.ItemStack last;

        LiveSlot(java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer,
                 org.domi.furnace.api.item.ItemStack last) {
            this.writer = writer;
            this.last = last;
        }
    }

    /**
     * 호환 모듈 전용 — 접속한 플레이어의 손 칸을 바닐라처럼 "그 칸의 스택 객체"로 준다. 이 객체를 고치면(개수·태그·내구도) 그 칸의 값이 같은 순간 바뀐다.
     * 그새 칸이 다른 스택으로 바뀌었으면 이 객체는 칸에서 떨어진다(바닐라에서 칸에서 빠진 객체와 같다 — 이후 고쳐도 칸은 안 바뀐다). 빈 칸은 EMPTY.
     * 읽기와 되쓰기는 서버 인벤토리의 잠금 안에서 일어난다(아무 스레드).
     */
    public static ItemStack liveHand(org.domi.furnace.api.entity.Player player, boolean mainHand) {
        org.domi.furnace.api.internal.ChunkInternals.HandSlot hs;
        try {
            hs = org.domi.furnace.compat.nms.NmsChunks.bridge().handSlotNow(player, mainHand);
        } catch (IllegalArgumentException e) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LivingEntity#getItemInHand", e.getMessage());
        }
        return live(player, hs.windowSlot(), hs.stack());
    }

    /**
     * 호환 모듈 전용 — 접속한 플레이어의 창 칸(갑옷 칸 등, {@code getItemBySlot})을 {@link #liveHand} 와 같은 규칙의 살아 있는 보기로 준다. 빈 칸은 EMPTY.
     */
    public static ItemStack liveSlot(org.domi.furnace.api.entity.Player player, int windowSlot) {
        org.domi.furnace.api.item.ItemStack now;
        try {
            now = org.domi.furnace.compat.nms.NmsChunks.bridge().windowSlotNow(player, windowSlot);
        } catch (IllegalArgumentException e) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LivingEntity#getItemBySlot", e.getMessage());
        }
        return live(player, windowSlot, now);
    }

    private static ItemStack live(org.domi.furnace.api.entity.Player player, int windowSlot, org.domi.furnace.api.item.ItemStack now) {
        if (now.isEmpty()) return EMPTY;
        ItemStack s = fromFurnace(now, now.amount());
        s.live = new LiveSlot((expect, next) -> org.domi.furnace.compat.nms.NmsChunks.bridge().replaceSlotNow(player, windowSlot, expect, next), now);
        s.watchTag();
        return s;
    }

    /**
     * 호환 모듈 전용 — 컨테이너 칸(블록 엔티티 칸 등)을 살아 있는 보기로 준다: 이 객체를 고치면 writer 가 그 칸에 되쓴다(칸이 expect 가 아니면 false — 칸에서 떨어진다).
     * 바닐라는 칸이 스택 객체를 그대로 들어서 {@code container.getItem(i).shrink(1)} 이 칸을 바꾼다. 빈 칸은 EMPTY.
     */
    public static ItemStack liveContainerSlot(java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer,
                                              org.domi.furnace.api.item.ItemStack now) {
        if (now.isEmpty()) return EMPTY;
        ItemStack s = fromFurnace(now, now.amount());
        s.live = new LiveSlot(writer, now);
        s.watchTag();
        return s;
    }

    /** 호환 모듈 전용 — 이미 있는 스택 객체를 컨테이너 칸에 묶는다(바닐라 {@code setItem} 은 넘긴 객체를 그대로 든다). EMPTY·빈 스택은 묶지 않는다. */
    public void furnaceBindLive(java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer) {
        if (this == EMPTY || isEmpty()) return;
        live = new LiveSlot(writer, furnaceValue());
        watchTag();
    }

    /** 호환 모듈 전용 — 칸의 지금 값을 이 객체에 옮기고(되쓰지 않는다) writer 로 다시 묶는다. 빈 값이면 개수 0 이 된다. */
    public void furnaceRebind(java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer,
                              org.domi.furnace.api.item.ItemStack now) {
        if (this == EMPTY) return;
        if (now.isEmpty()) {
            count = 0;
        } else {
            live = null;
            assign(Item.byKey(now.type()), now.amount(), now.tag());
        }
        live = new LiveSlot(writer, now);
        watchTag();
    }

    /** 칸에 묶여 있으면 태그를 제자리에서 고친 것도 되쓰게 지켜본다. */
    private void watchTag() {
        if (live != null && tag != null) net.minecraft.nbt.NbtBridge.watch(tag, this::changed);
    }

    /** 바뀐 값을 묶인 칸에 되쓴다. 칸이 그새 바뀌었으면 칸에서 떨어진다. */
    private void changed() {
        LiveSlot l = live;
        if (l == null) return;
        var now = furnaceValue();
        if (now.equals(l.last)) return;
        if (l.writer.test(l.last, now)) l.last = now;
        else live = null;
    }

    /** 바닐라 getHoverName: 태그의 이름(display.Name)이 있으면 그것, 아니면 아이템 이름. 이름이 깨졌으면 태그에서 지운다. */
    public net.minecraft.network.chat.Component getHoverName() {
        CompoundTag display = getTagElement("display");
        if (display != null && display.contains("Name", net.minecraft.nbt.Tag.TAG_STRING)) {
            try {
                net.minecraft.network.chat.Component name = net.minecraft.network.chat.Component.Serializer.fromJson(display.getString("Name"));
                if (name != null) return name;
                display.remove("Name");
            } catch (Exception e) {
                display.remove("Name");
            }
        }
        return getItem().getName(this);
    }

    /** 바닐라 setHoverName: 이름을 태그에 적는다. null 이면 이름만 지운다(빈 display 는 남는다). */
    public ItemStack setHoverName(net.minecraft.network.chat.Component name) {
        CompoundTag display = getOrCreateTagElement("display");
        if (name != null) display.putString("Name", net.minecraft.network.chat.Component.Serializer.toJson(name));
        else display.remove("Name");
        return this;
    }

    /** 바닐라 resetHoverName: 이름을 지우고 비게 된 display·태그도 지운다. */
    public void resetHoverName() {
        CompoundTag display = getTagElement("display");
        if (display != null) {
            display.remove("Name");
            if (display.isEmpty()) removeTagKey("display");
        }
        if (tag != null && tag.isEmpty()) {
            tag = null;
            changed();
        }
    }

    public boolean hasCustomHoverName() {
        CompoundTag display = getTagElement("display");
        return display != null && display.contains("Name", net.minecraft.nbt.Tag.TAG_STRING);
    }

    /** 바닐라 getDescriptionId: getItem().getDescriptionId(this) — 물약·방패·자석 나침반은 스택에 따라 다르다(비었으면 공기). */
    public String getDescriptionId() { return getItem().getDescriptionId(this); }

    /** 같은 종류인가(바닐라 isSameItem). */
    public static boolean isSameItem(ItemStack a, ItemStack b) { return a.is(b.getItem()); }

    /** 같은 종류이고, 둘 다 비었거나 태그가 같은가(바닐라 isSameItemSameTags). */
    public static boolean isSameItemSameTags(ItemStack a, ItemStack b) {
        if (!a.is(b.getItem())) return false;
        return a.isEmpty() && b.isEmpty() || Objects.equals(a.tag, b.tag);
    }

    /** 같은 객체이거나, 개수가 같고 isSameItemSameTags(바닐라 matches). */
    public static boolean matches(ItemStack a, ItemStack b) {
        if (a == b) return true;
        return a.getCount() == b.getCount() && isSameItemSameTags(a, b);
    }

    /**
     * 바닐라 {@code ItemStack#useOn(UseOnContext)}(T-212): 서버가 그 칸의 주인 스레드에서 바닐라 그대로 쓴다(Paper 처럼 블록을 놓으면 블록 놓기
     * 이벤트, 취소하면 놓지 않는다). 지금은 바닐라 생성자로 만든 월드에 없는 플레이어의 문맥만 된다({@link org.domi.furnace.compat.nms.NmsItemUse}).
     */
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        return org.domi.furnace.compat.nms.NmsItemUse.useOn(this, context);
    }

    /** 바닐라와 같다: "개수 종류"(예: 3 minecraft:stone). */
    @Override
    public String toString() { return getCount() + " " + getItem(); }
}
