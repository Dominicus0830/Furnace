package org.bukkit.craftbukkit.inventory;

import java.util.Objects;
import net.minecraft.world.item.Item;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.ItemMetaBridge;
import org.domi.furnace.compat.paper.ItemSlot;
import org.domi.furnace.compat.paper.ItemTags;

/**
 * NMS 아이템 스택을 비추는 Bukkit 스택(CraftBukkit 이름, H6). 거울은 칸 번호가 아니라 <b>NMS 스택 객체</b>에 묶인다 —
 * {@link #asCraftMirror} 로 만든 것을 바꾸면 그 NMS 스택이 바뀌고, NMS 스택을 바꾸면 거울에서 보인다. 종류를 공기로 하면
 * CraftBukkit 처럼 NMS 스택에서 떨어진다(그 뒤는 빈 스택). 개수를 0 으로 해도 떨어지지는 않아 다시 늘리면 되살아난다.
 * 정적 다리 {@link #asNMSCopy}·{@link #asBukkitCopy}·{@link #asCraftMirror}·{@link #asCraftCopy}·{@link #asNewCraftStack} 는 CraftBukkit 과 같은 규칙이다.
 * 라이브러리가 리플렉션으로 읽고 쓰는 필드 {@code handle} 도 같은 이름·타입이다.
 * <p>Paper 처럼 서버에서 꺼낸 아이템(인벤토리 칸·커서·장비·이벤트 값)도 이 클래스다. 칸에서 꺼낸 것({@link #furnaceMirror})은 Bukkit 메서드가 그 칸을 바로 읽고 쓰고,
 * {@code handle} 은 그 칸에 묶인 NMS 스택이다(고치면 칸이 바뀐다). Furnace 는 칸이 NMS 객체를 들지 않아, 다른 곳에서 칸이 바뀐 것은 다음 Bukkit 호출 때 {@code handle} 에 옮겨진다.
 */
@DelegateDeserialization(ItemStack.class)
public final class CraftItemStack extends ItemStack {

    /** CraftBukkit 과 같은 이름의 필드(리플렉션으로 읽고 쓰는 라이브러리가 있다). 비었으면 null — ItemStack.EMPTY 를 들지 않는다. Paper 처럼 공개다. */
    public net.minecraft.world.item.ItemStack handle;

    private CraftItemStack(Mirror slot, net.minecraft.world.item.ItemStack handle) {
        super(slot);
        slot.owner = this;
        this.handle = handle == null || handle == net.minecraft.world.item.ItemStack.EMPTY ? null : handle;
    }

    private CraftItemStack(Mirror slot) {
        super(slot);
        slot.owner = this;
    }

    private CraftItemStack(net.minecraft.world.item.ItemStack handle) { this(new Mirror(), handle); }

    /** 호환 모듈 전용: 칸을 비추는 CraftItemStack(Paper 의 {@code asCraftMirror(칸의 NMS 스택)}). */
    public static CraftItemStack furnaceMirror(ItemSlot backing) { return furnaceMirror(backing, backing.get()); }

    /** 방금 읽은 칸 값을 알 때(칸을 두 번 읽지 않는다). */
    public static CraftItemStack furnaceMirror(ItemSlot backing, org.domi.furnace.api.item.ItemStack now) {
        var mirror = new Mirror();
        mirror.backing = Objects.requireNonNull(backing, "backing");
        var out = new CraftItemStack(mirror);
        mirror.sync(now);
        return out;
    }

    /** 호환 모듈 전용: 서버 값의 사본을 든 CraftItemStack. 빈 값이면 빈 거울. 개수가 0 이하인 공기 아닌 값은 종류를 지키려고 평범한 ItemStack 이다. */
    public static ItemStack furnaceCopy(org.domi.furnace.api.item.ItemStack value, int amount) {
        if (value.type().equals("minecraft:air")) return new CraftItemStack((net.minecraft.world.item.ItemStack) null);
        if (amount <= 0) return new ItemStack(new org.domi.furnace.compat.paper.PlainSlot(value, amount));
        return new CraftItemStack(net.minecraft.world.item.ItemStack.fromFurnace(value, amount));
    }

    private net.minecraft.world.item.ItemStack live0() {
        var h = handle;
        return h == net.minecraft.world.item.ItemStack.EMPTY ? null : h;
    }

    /** 지금 handle — 리플렉션으로 ItemStack.EMPTY 를 넣었어도 빈 거울(null)로 본다(EMPTY 는 바꿀 수 없다). 칸에 묶였으면 칸의 지금 값을 옮긴 뒤 준다. */
    private net.minecraft.world.item.ItemStack live() {
        var mirror = (Mirror) furnaceSlot();
        var backing = mirror.backing();
        if (backing != null) mirror.sync(backing.get());
        return live0();
    }

    /** 거울 칸: 읽을 때마다 지금 handle 필드를 본다(리플렉션으로 바꿔 끼워도 따라간다). 칸에 묶인 것은 handle 이 그대로인 동안 칸을 읽고 쓴다. */
    private static final class Mirror implements ItemSlot {
        CraftItemStack owner;
        /** 비추는 칸(없으면 handle 만). */
        ItemSlot backing;
        /** 칸에 묶어 둔 NMS 스택. 리플렉션으로 handle 을 바꿔 끼우면 칸에서 떨어진다(Paper 와 같다). */
        private net.minecraft.world.item.ItemStack bound;
        private org.domi.furnace.api.item.ItemStack seen;

        ItemSlot backing() { return backing != null && owner.handle == bound ? backing : null; }

        /** 칸의 지금 값을 handle 에 옮긴다(칸에는 되쓰지 않는다). */
        void sync(org.domi.furnace.api.item.ItemStack now) {
            if (now == seen) return;
            seen = now;
            if (bound == null) {
                if (now.isEmpty()) return;
                bound = net.minecraft.world.item.ItemStack.fromFurnace(now, now.amount());
                owner.handle = bound;
            }
            ItemSlot to = backing;
            bound.furnaceRebind((expect, next) -> {
                if (!to.get().equals(expect)) return false;
                to.set(next);
                return true;
            }, now);
        }

        @Override
        public org.domi.furnace.api.item.ItemStack get() {
            var b = backing();
            if (b != null) {
                var now = b.get();
                sync(now);
                return now;
            }
            var h = owner.live0();
            return h == null ? org.domi.furnace.api.item.ItemStack.EMPTY : h.furnaceValue();
        }

        @Override
        public void set(org.domi.furnace.api.item.ItemStack value) {
            var b = backing();
            if (b != null) {
                b.set(value);
                sync(b.get());
                return;
            }
            if (value.type().equals("minecraft:air")) {
                owner.handle = null;
                return;
            }
            var h = owner.live0();
            if (h == null) owner.handle = net.minecraft.world.item.ItemStack.fromFurnace(value, value.amount());
            else h.furnaceSet(value);
        }

        @Override
        public int amount() {
            var b = backing();
            if (b != null) return b.amount();
            var h = owner.live0();
            return h == null ? 0 : h.getCount();
        }

        /** 빈 거울은 그대로, 아니면 NMS 개수를 바꾼다. */
        @Override
        public void setAmount(int n) {
            var b = backing();
            if (b != null) {
                b.setAmount(n);
                sync(b.get());
                return;
            }
            var h = owner.live0();
            if (h == null) return;
            h.setCount(n);
        }
    }

    // ------------------------------------------------------------------ 정적 다리

    /** Bukkit → 새 NMS 사본. null·공기는 EMPTY. CraftItemStack 이면 그 NMS 스택의 사본. */
    public static net.minecraft.world.item.ItemStack asNMSCopy(ItemStack original) {
        if (original instanceof CraftItemStack c) {
            var h = c.live();
            return h == null ? net.minecraft.world.item.ItemStack.EMPTY : h.copy();
        }
        if (original == null) return net.minecraft.world.item.ItemStack.EMPTY;
        var value = CompatItems.toFurnace(original);
        return value.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : net.minecraft.world.item.ItemStack.fromFurnace(value, original.getAmount());
    }

    /** 개수만 바꾼 새 NMS 사본. */
    public static net.minecraft.world.item.ItemStack copyNMSStack(net.minecraft.world.item.ItemStack original, int amount) {
        net.minecraft.world.item.ItemStack stack = original.copy();
        stack.setCount(amount);
        return stack;
    }

    /** Paper {@code asNMSCopy(List)}: 칸마다 새 NMS 사본(없는 칸·공기는 EMPTY). */
    public static java.util.List<net.minecraft.world.item.ItemStack> asNMSCopy(java.util.List<? extends ItemStack> originals) {
        java.util.List<net.minecraft.world.item.ItemStack> out = new java.util.ArrayList<>(originals.size());
        for (ItemStack original : originals) out.add(asNMSCopy(original));
        return out;
    }

    /**
     * Paper {@code unwrap}: CraftItemStack 이면 그 NMS 스택 자체(빈 거울은 EMPTY — 복사 아님, 쓰면 Bukkit 스택에 보인다).
     * 평범한 ItemStack 은 Paper 가 붙여 둔 숨은 Craft 대리자가 없어 새 사본이다(쓰기가 Bukkit 스택에 거슬러 가지 않는다 — 차이).
     */
    public static net.minecraft.world.item.ItemStack unwrap(ItemStack craft) {
        Objects.requireNonNull(craft, "craft");
        if (craft instanceof CraftItemStack c) {
            var h = c.live();
            return h == null ? net.minecraft.world.item.ItemStack.EMPTY : h;
        }
        return asNMSCopy(craft);
    }

    /** NMS → 새 평범한 Bukkit 사본(태그는 메타로 읽어 옮긴다 — 메타가 모르는 마법이나 빈 목록은 빠진다). 빈 스택이면 공기 스택(null 이 아니다). */
    public static ItemStack asBukkitCopy(net.minecraft.world.item.ItemStack original) {
        if (original == null || original.isEmpty()) return new ItemStack(Material.AIR);
        var value = original.furnaceValue();
        if (value.tag().present()) value = ItemMetaBridge.putInto(ItemMetaBridge.of(value), value.withTag(org.domi.furnace.api.item.ItemTag.NONE));
        return new ItemStack(new org.domi.furnace.compat.paper.PlainSlot(value, original.getCount()));
    }

    /** NMS 스택을 비추는 거울. null·빈 스택이면 빈 거울. */
    public static CraftItemStack asCraftMirror(net.minecraft.world.item.ItemStack original) {
        return new CraftItemStack(original == null || original.isEmpty() ? (net.minecraft.world.item.ItemStack) null : original);
    }

    /** Bukkit → 자기 NMS 사본을 든 새 CraftItemStack. */
    public static CraftItemStack asCraftCopy(ItemStack original) {
        if (original instanceof CraftItemStack c) return c.clone();
        Objects.requireNonNull(original, "original");
        if (original.getType().isLegacy()) {   // Paper 는 여기서만 내구도를 데이터 값으로 보지 않는다(LEGACY_WOOL 에 14 도 하얀 양털)
            var value = original.asFurnace();
            if (!CompatItems.material(value.type()).isItem()) return new CraftItemStack((net.minecraft.world.item.ItemStack) null);
            return new CraftItemStack(nonEmpty(net.minecraft.world.item.ItemStack.fromFurnace(value, original.getAmount())));
        }
        return new CraftItemStack(nonEmpty(asNMSCopy(original)));
    }

    /** 그 스택의 메타 사본(빈 스택·공기는 null). */
    public static ItemMeta getItemMeta(net.minecraft.world.item.ItemStack item) {
        if (item == null) return null;
        return item.isEmpty() ? getItemMeta(item, Material.AIR) : asCraftMirror(item).getItemMeta();
    }

    /** 그 스택의 태그를 material 종류의 메타로 읽은 사본. */
    public static ItemMeta getItemMeta(net.minecraft.world.item.ItemStack item, Material material) {
        if (item == null || item.getTag() == null || item.getTag().isEmpty()) return CraftItemFactory.instance().getItemMeta(material);
        return CraftMetaItem.read(org.domi.furnace.compat.paper.MetaKind.of(material), material.getKey().toString(), item.getTag());
    }

    /** 메타를 그 NMS 스택에 제자리로 넣는다. 스택이 없거나 이 아이템에 붙일 수 없는 종류면 false. null·빈 메타면 태그를 없앤다. */
    public static boolean setItemMeta(net.minecraft.world.item.ItemStack item, ItemMeta meta) {
        if (item == null) return false;
        if (meta == null || CraftItemFactory.instance().equals(meta, null)) {
            if (item != net.minecraft.world.item.ItemStack.EMPTY) item.setTag(null);
            return true;
        }
        var next = CraftMetaItem.putInto(meta, item.furnaceValue());
        if (next == null) return false;
        if (!next.isEmpty()) item.furnaceSet(next);
        return true;
    }

    /** 메타가 아는 칸을 그 NMS 스택의 태그에 덧쓴다(다른 칸은 그대로 둔다). */
    public static void applyMetaToItem(net.minecraft.world.item.ItemStack item, ItemMeta meta) {
        ((CraftMetaItem) meta).applyToItem(item.getOrCreateTag());
    }

    public static CraftItemStack asNewCraftStack(Item item) { return asNewCraftStack(item, 1); }

    /** 종류와 개수로 새 CraftItemStack(공기면 빈 스택). */
    public static CraftItemStack asNewCraftStack(Item item, int amount) {
        Objects.requireNonNull(item, "item");
        if (item.furnaceKey().equals("minecraft:air")) return new CraftItemStack((net.minecraft.world.item.ItemStack) null);
        return new CraftItemStack(new net.minecraft.world.item.ItemStack(item, amount));
    }

    private static net.minecraft.world.item.ItemStack nonEmpty(net.minecraft.world.item.ItemStack s) { return s.isEmpty() ? null : s; }

    // ------------------------------------------------------------------ 인스턴스

    /**
     * 지금 종류(빈 스택은 공기)와 같으면 그대로, 공기·아이템 아닌 종류면 떨어지고, 빈 거울에 종류를 주면 개수 1 인 새 NMS 스택,
     * 붙어 있으면 같은 NMS 스택에서 종류를 바꾸고 태그를 새 종류의 메타로 읽어 다시 쓴다(새 종류가 모르는 종류별 칸은 사라진다).
     */
    @Override
    public void setType(Material type) {
        if (type == null) type = Material.AIR;   // Paper: 모르는 종류처럼 빈 스택이 된다
        type = org.domi.furnace.compat.paper.LegacyMaterials.fromLegacy(type);
        var slot = (Mirror) furnaceSlot();
        String key = type.getKey().toString();
        if (slot.get().type().equals(key)) return;
        // 목록에 없는 아이템은 AIR 로 읽히므로 setType(getType()) 이 지우지 않게 한다(Paper: 지금 종류와 같으면 그대로)
        if (type == Material.AIR && !slot.get().isEmpty() && org.domi.furnace.compat.paper.CompatItems.unlisted(slot.get().type())) return;
        setData(null);
        if (slot.backing() != null) {
            // 칸에 묶인 것은 칸을 고친다
            if (type == Material.AIR || !type.isItem()) {
                slot.set(org.domi.furnace.api.item.ItemStack.EMPTY);
                return;
            }
            var next = new org.domi.furnace.api.item.ItemStack(key, slot.get().amount(), slot.get().tag());
            if (ItemTags.hasMeta(next.tag())) {
                var again = ItemMetaBridge.putInto(ItemMetaBridge.of(next), next);
                if (again != null) next = again;
            }
            slot.set(next);
            return;
        }
        var h = live0();
        if (type == Material.AIR || !type.isItem()) {
            handle = null;
        } else if (h == null) {
            handle = new net.minecraft.world.item.ItemStack(Item.byKey(key), 1);
        } else {
            h.furnaceSetItem(Item.byKey(key));
            if (hasItemMeta()) setItemMeta(getItemMeta());
        }
    }

    /** 비추는 스택이 있는가(개수 0 인 채 붙은 것도 있는 것이다). */
    private boolean attached() { return ((Mirror) furnaceSlot()).backing() != null ? !furnaceSlot().get().isEmpty() : live0() != null; }

    @Override
    public short getDurability() { return attached() ? super.getDurability() : -1; }

    @Override
    public void setDurability(short durability) {
        if (!attached()) return;
        var cur = furnaceSlot().get();
        furnaceSlot().set(cur.editTag(tag -> tag.putInt("Damage", Math.max(0, durability))));   // 바닐라 setDamageValue: 0 도 적는다
    }

    /** Paper: 데이터 값은 내구도가 아니라 종류로 정한다. */
    @Override
    @Deprecated(forRemoval = true, since = "1.13")
    public org.bukkit.material.MaterialData getData() {
        return attached() ? org.domi.furnace.compat.paper.LegacyMaterials.toLegacyData(getType()) : super.getData();
    }

    /** 개수가 0 이 된 스택도 남은 태그를 본다. */
    @Override
    public boolean hasItemMeta() {
        var h = live();
        return h != null && h.isEmpty() ? h.getTag() != null && !h.getTag().isEmpty() : super.hasItemMeta();
    }

    /** 개수가 0 이 된 스택은 공기로 보고 남은 태그를 읽는다. */
    @Override
    public ItemMeta getItemMeta() {
        var h = live();
        return h != null && h.isEmpty() ? getItemMeta(h) : super.getItemMeta();
    }

    /** 빈 스택에는 메타를 넣을 수 없다. 비어 있는 메타는 종류를 가리지 않고 태그를 없앤다. */
    @Override
    public boolean setItemMeta(ItemMeta meta) {
        return attached() && super.setItemMeta(CraftItemFactory.instance().equals(meta, null) ? null : meta);
    }

    @Override
    public boolean containsEnchantment(Enchantment ench) { return getEnchantmentLevel(ench) > 0; }

    /** 태그 목록에서 처음 나온 그 마법의 레벨(바닐라 EnchantmentHelper 처럼 0~255). */
    @Override
    public int getEnchantmentLevel(Enchantment ench) {
        com.google.common.base.Preconditions.checkArgument(ench != null, "Enchantment cannot be null");
        var tag = furnaceSlot().get().tag();
        if (!tag.present()) return 0;
        var list = ItemTags.read(tag).getList("Enchantments", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            var entry = list.getCompound(i);
            if (ench.getKey().equals(org.bukkit.craftbukkit.util.CraftNamespacedKey.fromStringOrNull(entry.getString("id")))) {
                return Math.max(0, Math.min(255, entry.getInt("lvl")));
            }
        }
        return 0;
    }

    @Override
    public void addUnsafeEnchantment(Enchantment ench, int level) {
        com.google.common.base.Preconditions.checkArgument(ench != null, "Enchantment cannot be null");
        ItemMeta meta = getItemMeta();
        meta.addEnchant(ench, level, true);   // 빈 스택은 Paper 처럼 NullPointerException
        setItemMeta(meta);
    }

    /** 서버 스택끼리는 태그로 견준다. 평범한 ItemStack 과는 그쪽의 비교(메타)를 쓴다. */
    @Override
    public boolean isSimilar(ItemStack stack) {
        if (stack == null) return false;
        if (stack == this) return true;
        if (!(stack instanceof CraftItemStack that)) return stack.getClass() == ItemStack.class && stack.isSimilar(this);
        if (attached() != that.attached()) return false;
        return !attached() || furnaceSlot().get().isSimilar(that.furnaceSlot().get());
    }

    /** CraftBukkit 처럼 CraftItemStack 사본(NMS 스택도 따로). */
    @Override
    public CraftItemStack clone() {
        var h = live();
        return new CraftItemStack(h == null ? null : nonEmpty(h.copy()));
    }
}
