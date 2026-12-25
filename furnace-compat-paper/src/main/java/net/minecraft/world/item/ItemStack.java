package net.minecraft.world.item;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.world.level.ItemLike;
import org.domi.furnace.api.item.ItemComponents;

/**
 * 아이템 스택 shim(Mojang 이름, H6 최소 표면). 바닐라처럼 <b>가변</b>이고 equals 는 객체 정체성이다(바닐라도 equals 를 덮지 않는다).
 * 종류·개수·데이터 컴포넌트(Furnace 아이템의 SNBT 패치)를 들고, {@code CraftItemStack.asNMSCopy/asBukkitCopy/asCraftMirror} 로 Bukkit 스택과 오간다.
 * 비었나·개수·같은 종류·같은 컴포넌트·복사·나누기는 바닐라 1.21.1 바이트코드와 같은 규칙이다. 컴포넌트를 타입으로 읽고 쓰는
 * {@code get(DataComponentType)}·{@code set}·{@code remove} 는 {@link net.minecraft.core.component.DataComponents} 에 있는 종류만 된다(H7b).
 */
public final class ItemStack {

    /** 빈 스택(바닐라처럼 공유 객체 — 바꾸지 말 것). */
    public static final ItemStack EMPTY = new ItemStack((Void) null);

    /**
     * Paper 1.21.1 {@code OPTIONAL_STREAM_CODEC}: VarInt 개수(0 이하면 빈 스택, 뒤는 없다) → 아이템 번호 → 컴포넌트 패치. 바이트는 서버의 같은 코덱이 만든다
     * (서버가 클라이언트에 보내는 아이템과 같은 바이트). 아무 스레드.
     */
    public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, ItemStack> OPTIONAL_STREAM_CODEC =
            new net.minecraft.network.codec.StreamCodec<>() {
                @Override
                public ItemStack decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
                    var w = org.domi.furnace.compat.nms.NmsChunks.bridge().readItemStackWire(buf.nioBuffer(buf.readerIndex(), buf.readableBytes()));
                    buf.skipBytes(w.length());
                    return w.stack().isEmpty() ? EMPTY : fromFurnace(w.stack(), w.stack().amount());
                }

                @Override
                public void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, ItemStack stack) {
                    buf.writeBytes(org.domi.furnace.compat.nms.NmsChunks.bridge().itemStackWireBytes(stack.furnaceValue()));
                }
            };

    /** Paper 1.21.1 {@code STREAM_CODEC}: {@link #OPTIONAL_STREAM_CODEC} 와 같되 빈 스택은 읽기·쓰기 모두 "Empty ItemStack not allowed". */
    public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, ItemStack> STREAM_CODEC =
            new net.minecraft.network.codec.StreamCodec<>() {
                @Override
                public ItemStack decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
                    ItemStack s = OPTIONAL_STREAM_CODEC.decode(buf);
                    if (s.isEmpty()) throw new io.netty.handler.codec.DecoderException("Empty ItemStack not allowed");
                    return s;
                }

                @Override
                public void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, ItemStack stack) {
                    if (stack.isEmpty()) throw new io.netty.handler.codec.EncoderException("Empty ItemStack not allowed");
                    OPTIONAL_STREAM_CODEC.encode(buf, stack);
                }
            };

    private Item item;
    private int count;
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
    /** 기본값에서 바뀐 컴포넌트(키 → 저장 꼴 SNBT). 이 스택 값의 주인은 이 객체다 — 컴포넌트 지도·Bukkit 거울은 모두 여기를 비춘다. */
    private Map<String, String> changedComponents;
    private Set<String> removed;
    /**
     * Paper {@code components} 필드의 리다이렉트 거울(반사 신원뿐). 값은 {@link #furnaceComponentMap()} 이 준다 — 이 스택을 읽고 쓰는 살아 있는 지도.
     */
    private net.minecraft.core.component.PatchedDataComponentMap components;
    { components = null; }
    private net.minecraft.core.component.PatchedDataComponentMap componentMap;
    private Item componentMapItem;
    /** Paper 와 같은 이름·형식의 필드: {@code getBukkitStack()} 이 이 스택을 비추는 거울 하나를 기억한다(Paper 몸통이 쓴다). 종류를 바꾸면 비운다. */
    private org.bukkit.craftbukkit.inventory.CraftItemStack bukkitStack;
    /**
     * 사용자 데이터(custom_data)의 살아 있는 값(2026-12-21): 바닐라는 컴포넌트 지도가 객체를 그대로 쥐어 {@code CustomData.getUnsafe()} 로 얻은 묶음을
     * 제자리에서 고치면 아이템이 바뀐다(FastNbt·ItemsAdder 가 이 길로 쓴다). Furnace 는 컴포넌트를 SNBT 꼴로 쥐므로, 읽을 때 만든 객체를 기억해 두었다가
     * 다음에 컴포넌트를 읽거나 내보낼 때 바뀐 내용을 되쓴다({@link #syncLiveCustom}).
     */
    private net.minecraft.world.item.component.CustomData liveCustom;
    private String liveCustomRaw;
    private String liveCustomEnc;
    /** liveCustomEnc 를 만들 때의 내용(사본) — 안 바뀌었으면 SNBT 를 다시 쓰지 않고 안다. */
    private net.minecraft.nbt.CompoundTag liveCustomSeen;
    private boolean syncingCustom;
    /** 접속한 플레이어의 손 칸에 묶인 보기면 값이 있다({@link #liveHand}) — 바꾸면 그 칸에 되쓴다. */
    private LiveSlot live;

    /** 바닐라의 비공개 생성자 {@code ItemStack(Void)}: 종류도 컴포넌트도 없는 EMPTY 하나를 만든다. */
    private ItemStack(Void none) {
        this.item = null;
        this.count = 0;
        this.changedComponents = Map.of();
        this.removed = Set.of();
    }

    public ItemStack(ItemLike item) { this(item, 1); }

    public ItemStack(ItemLike item, int count) {
        this.item = Objects.requireNonNull(item, "item").asItem();
        this.count = count;
        this.changedComponents = Map.of();
        this.removed = Set.of();
    }

    private ItemStack(Item item, int count, Map<String, String> components, Set<String> removed) {
        this.item = item;
        this.count = count;
        this.changedComponents = components;
        this.removed = removed;
    }

    /** 바닐라의 비공개 생성자: 컴포넌트 지도의 지금 패치를 옮겨 담는다(지도를 그대로 쥐지 않는다 — 부르는 쪽은 늘 새로 만든 지도나 사본을 넘긴다). */
    private ItemStack(ItemLike item, int count, net.minecraft.core.component.PatchedDataComponentMap components) {
        this(item, count);
        furnaceRestorePatch(components.asPatch());
    }

    // ------------------------------------------------------------------ Furnace 다리(호환 모듈 전용)

    /** 호환 모듈 전용 — Furnace 값과 개수로(개수 0·음수도 그대로 — 비었나는 바닐라 규칙으로 본다). 빈 값이면 EMPTY 가 아닌 새 빈 스택. */
    /** 바닐라 ItemStack(Holder, count, patch): 종류 기본값 위에 패치를 얹는다(기본값과 같은 값은 패치에서 뗀다 — 바닐라 fromPatch 와 같다). */
    public ItemStack(net.minecraft.core.Holder<Item> item, int count, net.minecraft.core.component.DataComponentPatch patch) {
        this(item.value(), count);
        applyComponents(patch);
    }

    public static ItemStack fromFurnace(org.domi.furnace.api.item.ItemStack value, int count) {
        return new ItemStack(Item.byKey(value.type()), count, value.components(), value.removedComponents());
    }

    /** 호환 모듈 전용 — 지금 값(비었으면 Furnace EMPTY). */
    public org.domi.furnace.api.item.ItemStack furnaceValue() {
        if (isEmpty()) return org.domi.furnace.api.item.ItemStack.EMPTY;
        syncLiveCustom();
        return new org.domi.furnace.api.item.ItemStack(item.furnaceKey(), count, changedComponents, removed);
    }

    /** 호환 모듈 전용 — 종류·컴포넌트·개수를 Furnace 값으로 바꾼다(CraftItemStack 거울의 쓰기). EMPTY 는 바꾸지 않는다. */
    public void furnaceSet(org.domi.furnace.api.item.ItemStack value) {
        if (this == EMPTY) throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        this.item = Item.byKey(value.type());
        this.count = value.amount();
        this.changedComponents = value.components();
        this.liveCustom = null;
        this.removed = value.removedComponents();
        changed();
    }

    /** 호환 모듈 전용 — 종류만 바꾼다(개수·컴포넌트 패치는 그대로, CraftBukkit 의 setItem 자리). EMPTY 는 바꾸지 않는다. */
    public void furnaceSetItem(Item item) {
        if (this == EMPTY) throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        this.item = java.util.Objects.requireNonNull(item, "item");
        this.bukkitStack = null;
        changed();
    }

    /** 바닐라 {@code setItem}: 종류만 바꾼다(개수·컴포넌트 패치는 그대로). EMPTY 는 바꿀 수 없다. */
    public void setItem(Item item) { furnaceSetItem(item); }

    /** 바닐라 {@code popTime}: 아이템을 집었을 때 인벤토리 칸 표시에 쓰는 값. 서버 상태와 이어지지 않고 이 스택 객체만 든다. */
    private int popTime;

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

    public boolean is(net.minecraft.core.Holder<Item> holder) { return is(holder.value()); }

    public boolean is(net.minecraft.core.HolderSet<Item> set) { return set.contains(getItemHolder()); }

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
        syncLiveCustom();
        ItemStack out = new ItemStack(originalItem ? item.asItem() : getItem(), count, changedComponents, removed);
        out.popTime = popTime;   // 바닐라 copy 가 popTime 을 옮긴다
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

    /**
     * 컴포넌트를 읽을 값 — 바닐라 컴포넌트 조회는 isEmpty 를 보지 않는다(개수 0 인 엔더 진주도 16). EMPTY 는 컴포넌트가 하나도 없어 null.
     */
    private org.domi.furnace.api.item.ItemStack componentView() {
        if (this == EMPTY) return null;
        syncLiveCustom();
        return new org.domi.furnace.api.item.ItemStack(item.furnaceKey(), Math.max(count, 0), changedComponents, removed);
    }

    /**
     * 바닐라 getComponentsPatch: 비었으면 EMPTY, 아니면 기본값에서 바뀐 것(값·지움). 지금 값의 사본이라 이 스택을 고쳐도 따라가지 않는다. 값은 Furnace 가
     * 들고 있는 SNBT 꼴 그대로이고(바닐라는 타입 값), {@code DataComponentPatch.CODEC} 이 컴포넌트 규칙으로 정규화해 쓴다.
     */
    /** 바닐라 getComponents(): 이 스택이 쥔 컴포넌트 지도 자체(스택이 바뀌면 따라 바뀌고, 형변환해 쓰면 스택이 바뀐다). 비었으면 빈 지도. */
    public net.minecraft.core.component.DataComponentMap getComponents() {
        return isEmpty() ? org.domi.furnace.compat.nms.NmsStackComponents.EMPTY : furnaceComponentMap();
    }

    /** 호환 모듈 전용: Paper 필드 {@code components} 의 값(빈 스택도 준다). 종류가 그대로인 동안 같은 객체다. */
    public net.minecraft.core.component.PatchedDataComponentMap furnaceComponentMap() {
        var m = componentMap;
        if (m == null || componentMapItem != item) {
            componentMapItem = item;
            componentMap = m = net.minecraft.core.component.PatchedDataComponentMap.furnaceLive(this,
                    item == null ? org.domi.furnace.compat.nms.NmsStackComponents.EMPTY : item.components());
        }
        return m;
    }

    /** 호환 모듈 전용: 패치의 한 항목(값 있음=채운 Optional, 지움=빈 Optional, 기본값 그대로=null). */
    public java.util.Optional<?> furnacePatched(net.minecraft.core.component.DataComponentType<?> type) {
        syncLiveCustom();
        String key = type.furnaceKey();
        if (removed.contains(key)) return java.util.Optional.empty();
        String snbt = changedComponents.get(key);
        if (snbt == null) return null;
        if (type == net.minecraft.core.component.DataComponents.CUSTOM_DATA) return java.util.Optional.ofNullable(liveCustomData(componentView()));
        return java.util.Optional.of(net.minecraft.core.component.DataComponentPatch.furnaceValue(type, snbt));
    }

    /** 호환 모듈 전용: 패치의 한 항목을 바꾼다({@link #furnacePatched} 와 같은 꼴, null 은 기본값으로 되돌림). EMPTY 는 {@link #set} 처럼 거절한다. */
    public void furnacePatch(net.minecraft.core.component.DataComponentType<?> type, java.util.Optional<?> value) {
        if (this == EMPTY) throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        syncLiveCustom();
        String key = type.furnaceKey();
        Map<String, String> set = new java.util.TreeMap<>(changedComponents);
        Set<String> gone = new java.util.TreeSet<>(removed);
        set.remove(key);
        gone.remove(key);
        if (value != null) {
            if (value.isPresent()) set.put(key, net.minecraft.core.component.DataComponentPatch.furnaceSnbt(type, value.get()));
            else gone.add(key);
        }
        furnaceReplace(set, gone);
    }

    /** 호환 모듈 전용: 바닐라 {@code components.restorePatch(patch)} — 패치를 통째로 바꾼다. */
    public void furnaceRestorePatch(net.minecraft.core.component.DataComponentPatch patch) {
        if (this == EMPTY) {
            if (patch.isEmpty()) return;
            throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        }
        liveCustom = null;
        furnaceReplace(patch.furnaceSet(), patch.furnaceRemoved());
    }

    private void furnaceReplace(Map<String, String> set, Set<String> gone) {
        var next = new org.domi.furnace.api.item.ItemStack(item.furnaceKey(), Math.max(count, 0), set, gone);
        this.changedComponents = next.components();
        this.removed = next.removedComponents();
        changed();
    }

    /**
     * 바닐라 {@code this.components.asPatch()}: 기본값에서 바뀐 값·지운 종류(빈 스택도 들고 있는 그대로 — getComponentsPatch 는 빈 스택이면 EMPTY).
     * Paper 몸통(CODEC·OPTIONAL_CODEC 의 components 읽기 등)이 필드 사슬로 부른다.
     */
    @org.domi.furnace.compat.nms.NmsFieldChain("components:Lnet/minecraft/core/component/PatchedDataComponentMap;|asPatch()Lnet/minecraft/core/component/DataComponentPatch;")
    public net.minecraft.core.component.DataComponentPatch furnaceComponentsAsPatch() {
        syncLiveCustom();
        return this == EMPTY ? net.minecraft.core.component.DataComponentPatch.EMPTY : net.minecraft.core.component.DataComponentPatch.furnaceOf(changedComponents, removed);
    }

    public net.minecraft.core.component.DataComponentPatch getComponentsPatch() {
        syncLiveCustom();
        return isEmpty() ? net.minecraft.core.component.DataComponentPatch.EMPTY : net.minecraft.core.component.DataComponentPatch.furnaceOf(changedComponents, removed);
    }

    /**
     * 바닐라 applyComponents(patch): 값은 set, 지움은 remove 규칙으로 하나씩 얹는다(기본값과 같은 값은 패치에서 뗀다). 바닐라는 끝에
     * {@code verifyComponentsAfterLoad}(머리 프로필 확인)도 부르지만, Furnace 는 그 확인을 스택이 놓이는 칸의 쓰기 지점에서 한다(서버 {@code ProfileFill}).
     * 모르는 컴포넌트·규칙에 안 맞는 값(패치를 직접 만든 경우)은 IllegalArgumentException. EMPTY 는 바닐라처럼 조용히 아무것도 하지 않는다.
     */
    public void applyComponents(net.minecraft.core.component.DataComponentPatch patch) {
        if (patch.isEmpty() || this == EMPTY) return;   // 바닐라: EMPTY 는 components 가 없어서 아무것도 바뀌지 않는다(던지지 않는다)
        var next = org.domi.furnace.api.item.ItemSupport.get().applyComponentPatch(componentView(),
                new org.domi.furnace.api.item.ItemComponentPatch(patch.furnaceSet(), patch.furnaceRemoved()));
        this.changedComponents = next.components();
        this.removed = next.removedComponents();
        changed();
    }

    /** 바닐라 getOrDefault(MAX_STACK_SIZE, 1) — 종류 기본값 위에 패치를 얹은 값, 패치로 지웠거나 EMPTY 면 1. */
    public int getMaxStackSize() {
        var v = componentView();
        return v == null ? 1 : v.getOrDefault(ItemComponents.MAX_STACK_SIZE, 1);
    }

    /** 바닐라 getOrDefault(MAX_DAMAGE, 0) — 내구도가 없는 아이템·EMPTY 는 0. */
    public int getMaxDamage() {
        var v = componentView();
        return v == null ? 0 : v.getOrDefault(ItemComponents.MAX_DAMAGE, 0);
    }

    /** 바닐라 Mth.clamp(getOrDefault(DAMAGE, 0), 0, getMaxDamage()) — 내구도 없는 아이템의 damage 는 0 으로 잘린다. */
    public int getDamageValue() {
        var v = componentView();
        return v == null ? 0 : Math.min(Math.max(v.damage(), 0), getMaxDamage());
    }

    /**
     * 바닐라 setDamageValue(damage): 0..최대 내구도로 잘라 damage 컴포넌트에 넣는다(내구도 없는 아이템은 0 으로 잘려 바뀌지 않는다).
     * 손에 묶인 보기면 그 칸에 되쓴다.
     */
    public void setDamageValue(int damage) { set(net.minecraft.core.component.DataComponents.DAMAGE, Math.clamp(damage, 0, getMaxDamage())); }

    /** 바닐라 getEnchantments: enchantments 컴포넌트(없으면 EMPTY)의 사본. 읽기 전용 — 고쳐도 이 아이템은 안 바뀐다. */
    public net.minecraft.world.item.enchantment.ItemEnchantments getEnchantments() {
        var v = componentView();
        return v == null ? net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY
                : net.minecraft.world.item.enchantment.ItemEnchantments.fromFurnace(v.get(ItemComponents.ENCHANTMENTS));
    }

    /**
     * 바닐라 isCorrectToolForDrops(state): tool 컴포넌트의 규칙이 이 상태를 맞는 도구로 치는가(없으면 거짓). 규칙은 서버의 도구 판정
     * ({@code ItemStack.isCorrectToolForDrops})과 같은 것이다.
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
     * 호환 모듈 전용 — 접속한 플레이어의 손 칸을 바닐라처럼 "그 칸의 스택 객체"로 준다. 이 객체를 고치면(개수·컴포넌트·내구도) 그 칸의 값이 같은 순간 바뀐다.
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
        return s;
    }

    /** 호환 모듈 전용 — 이미 있는 스택 객체를 컨테이너 칸에 묶는다(바닐라 {@code setItem} 은 넘긴 객체를 그대로 든다). EMPTY·빈 스택은 묶지 않는다. */
    public void furnaceBindLive(java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer) {
        if (this == EMPTY || isEmpty()) return;
        live = new LiveSlot(writer, furnaceValue());
    }

    /** 호환 모듈 전용 — 칸의 지금 값을 이 객체에 옮기고(되쓰지 않는다) writer 로 다시 묶는다. 빈 값이면 개수 0 이 된다. */
    public void furnaceRebind(java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer,
                              org.domi.furnace.api.item.ItemStack now) {
        if (this == EMPTY) return;
        if (now.isEmpty()) {
            count = 0;
        } else {
            item = Item.byKey(now.type());
            count = now.amount();
            changedComponents = now.components();
            removed = now.removedComponents();
            liveCustom = null;
        }
        live = new LiveSlot(writer, now);
    }

    /** 바닐라 limitSize: 개수가 max 를 넘으면 max 로 줄인다. */
    public void limitSize(int max) {
        if (!isEmpty() && getCount() > max) setCount(max);
    }

    /** 바뀐 값을 묶인 칸에 되쓴다. 칸이 그새 바뀌었으면 칸에서 떨어진다. */
    private void changed() {
        LiveSlot l = live;
        if (l == null) return;
        var now = furnaceValue();
        if (l.writer.test(l.last, now)) l.last = now;
        else live = null;
    }

    // ------------------------------------------------------------------ 데이터 컴포넌트(H7b, DataComponents 에 있는 종류만)

    private static net.minecraft.core.component.DataComponents.Type<?, ?> type(net.minecraft.core.component.DataComponentType<?> t) {
        if (t instanceof net.minecraft.core.component.DataComponents.Type<?, ?> k) return k;
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("DataComponentType " + t, "the shim has no value conversion for this kind (only the constants of DataComponents work)");
    }

    /** 종류 기본값 위에 패치를 얹은 값(바닐라 get — EMPTY 는 늘 null). */
    @SuppressWarnings("unchecked")
    public <T> T get(net.minecraft.core.component.DataComponentType<? extends T> t) {
        var k = (net.minecraft.core.component.DataComponents.Type<Object, T>) type(t);
        var v = componentView();
        if (v == null) return null;
        if (k == net.minecraft.core.component.DataComponents.CUSTOM_DATA) return (T) liveCustomData(v);
        return k.toNms(v.get(k.furnace()));
    }

    /** custom_data 읽기: 같은 값이면 같은 객체를 돌려줘 {@code getUnsafe()} 로 제자리에서 고친 내용이 이어진다. */
    @SuppressWarnings("unchecked")
    private net.minecraft.world.item.component.CustomData liveCustomData(org.domi.furnace.api.item.ItemStack v) {
        var k = (net.minecraft.core.component.DataComponents.Type<String, net.minecraft.world.item.component.CustomData>) net.minecraft.core.component.DataComponents.CUSTOM_DATA;
        String raw = v.get(k.furnace());
        if (raw == null) { liveCustom = null; return null; }
        if (liveCustom != null && raw.equals(liveCustomRaw)) return liveCustom;
        var created = k.toNms(raw);
        liveCustom = created;
        liveCustomRaw = raw;
        liveCustomEnc = k.toFurnace(created);
        liveCustomSeen = created.copyTag();
        return created;
    }

    /** 살아 있는 custom_data 가 제자리에서 바뀌었으면 컴포넌트에 되쓴다. */
    @SuppressWarnings("unchecked")
    private void syncLiveCustom() {
        var c = liveCustom;
        if (c == null || syncingCustom || this == EMPTY) return;
        if (c.getUnsafe().equals(liveCustomSeen)) return;
        var k = (net.minecraft.core.component.DataComponents.Type<String, net.minecraft.world.item.component.CustomData>) net.minecraft.core.component.DataComponents.CUSTOM_DATA;
        String enc = k.toFurnace(c);
        liveCustomSeen = c.copyTag();
        if (enc.equals(liveCustomEnc)) return;
        syncingCustom = true;
        try {
            var next = new org.domi.furnace.api.item.ItemStack(item.furnaceKey(), Math.max(count, 0), changedComponents, removed).with(k.furnace(), enc);
            this.changedComponents = next.components();
            this.removed = next.removedComponents();
            liveCustomRaw = enc;
            liveCustomEnc = enc;
        } finally { syncingCustom = false; }
        changed();
    }

    public <T> T getOrDefault(net.minecraft.core.component.DataComponentType<? extends T> t, T fallback) {
        T v = get(t);
        return v != null ? v : fallback;
    }

    public boolean has(net.minecraft.core.component.DataComponentType<?> t) { return get(t) != null; }

    /** 값을 넣고 이전 값을 돌려준다(null 을 넣으면 지운다 — 바닐라 PatchedDataComponentMap.set 과 같다). */
    @SuppressWarnings("unchecked")
    public <T> T set(net.minecraft.core.component.DataComponentType<? super T> t, T value) {
        if (this == EMPTY) throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        var k = (net.minecraft.core.component.DataComponents.Type<Object, Object>) type(t);
        T old = (T) get((net.minecraft.core.component.DataComponentType<Object>) t);
        var v = componentView();
        var next = value == null ? v.without(k.furnace()) : v.with(k.furnace(), k.toFurnace(value));
        this.changedComponents = next.components();
        this.removed = next.removedComponents();
        changed();
        return old;
    }

    /** 지우고 이전 값을 돌려준다. */
    public <T> T remove(net.minecraft.core.component.DataComponentType<? extends T> t) {
        if (this == EMPTY) throw new IllegalStateException("ItemStack.EMPTY cannot be modified");
        @SuppressWarnings("unchecked") var k = (net.minecraft.core.component.DataComponents.Type<Object, T>) type(t);
        T old = get(t);
        var next = componentView().without(k.furnace());
        this.changedComponents = next.components();
        this.removed = next.removedComponents();
        changed();
        return old;
    }

    /** 바닐라 getHoverName: 사용자 이름이 있으면 그것, 아니면 아이템 이름(item_name). */
    public net.minecraft.network.chat.Component getHoverName() {
        var custom = get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        if (custom != null) return custom;
        var name = get(net.minecraft.core.component.DataComponents.ITEM_NAME);
        if (name != null) return name;
        return net.minecraft.network.chat.Component.translatable(getDescriptionId());
    }

    /** 바닐라 getDescriptionId: getItem().getDescriptionId(this) — 물약·방패·자석 나침반은 스택에 따라 다르다(비었으면 공기). */
    public String getDescriptionId() { return getItem().getDescriptionId(this); }

    /** 호환 모듈 전용 — 종류 기본값 위에 패치를 얹은 컴포넌트 값(EMPTY 는 null). */
    <T> T furnaceComponent(org.domi.furnace.api.item.ItemComponent<T> component) {
        var v = componentView();
        return v == null ? null : v.get(component);
    }

    /** 같은 종류인가(바닐라 isSameItem). */
    public static boolean isSameItem(ItemStack a, ItemStack b) { return a.is(b.getItem()); }

    /** 같은 종류이고, 둘 다 비었거나 컴포넌트가 같은가(바닐라 isSameItemSameComponents). */
    public static boolean isSameItemSameComponents(ItemStack a, ItemStack b) {
        if (!a.is(b.getItem())) return false;
        if (a.isEmpty() && b.isEmpty()) return true;
        a.syncLiveCustom();
        b.syncLiveCustom();
        return a.changedComponents.equals(b.changedComponents) && a.removed.equals(b.removed);
    }

    /** 종류와 컴포넌트의 해시(바닐라 hashItemAndComponents — null 이면 0). */
    public static int hashItemAndComponents(ItemStack stack) {
        if (stack == null) return 0;
        return 31 * (31 + stack.getItem().hashCode()) + stack.getComponents().hashCode();
    }

    /** 같은 객체이거나, 개수가 같고 isSameItemSameComponents(바닐라 matches). */
    public static boolean matches(ItemStack a, ItemStack b) {
        if (a == b) return true;
        return a.getCount() == b.getCount() && isSameItemSameComponents(a, b);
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
