package org.bukkit.craftbukkit.inventory;

import java.util.Objects;
import net.minecraft.world.item.Item;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.compat.paper.CompatItems;
import org.domi.furnace.compat.paper.ItemSlot;

/**
 * NMS 아이템 스택을 비추는 Bukkit 스택(CraftBukkit 이름, H6). 거울은 칸 번호가 아니라 <b>NMS 스택 객체</b>에 묶인다 —
 * {@link #asCraftMirror} 로 만든 것을 바꾸면 그 NMS 스택이 바뀌고, NMS 스택을 바꾸면 거울에서 보인다. 개수를 0 으로 하거나 종류를 공기로 하면
 * CraftBukkit 처럼 NMS 스택에서 떨어진다(그 뒤는 빈 스택).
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

        /** CraftBukkit: 빈 거울은 그대로, 아니면 NMS 개수를 바꾸고 0 이면 떨어진다. */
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
            if (n == 0) owner.handle = null;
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
        var value = original.asFurnace();
        if (value.type().equals("minecraft:air")) return net.minecraft.world.item.ItemStack.EMPTY;
        return net.minecraft.world.item.ItemStack.fromFurnace(value, original.getAmount());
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

    /** NMS → 새 평범한 Bukkit 사본. 빈 스택이면 공기 스택(null 이 아니다). */
    public static ItemStack asBukkitCopy(net.minecraft.world.item.ItemStack original) {
        if (original == null || original.isEmpty()) return new ItemStack(Material.AIR);
        return new ItemStack(new org.domi.furnace.compat.paper.PlainSlot(original.furnaceValue(), original.getCount()));   // Paper: 평범한 ItemStack
    }

    /** NMS 스택을 비추는 거울. null·빈 스택이면 빈 거울. */
    public static CraftItemStack asCraftMirror(net.minecraft.world.item.ItemStack original) {
        return new CraftItemStack(original == null || original.isEmpty() ? (net.minecraft.world.item.ItemStack) null : original);
    }

    /** Bukkit → 자기 NMS 사본을 든 새 CraftItemStack. */
    public static CraftItemStack asCraftCopy(ItemStack original) {
        if (original instanceof CraftItemStack c) return c.clone();
        Objects.requireNonNull(original, "original");
        return new CraftItemStack(nonEmpty(asNMSCopy(original)));
    }

    /** Paper {@code getItemMeta(NMS)}: 그 스택의 메타 사본(빈 스택·공기는 null). */
    public static org.bukkit.inventory.meta.ItemMeta getItemMeta(net.minecraft.world.item.ItemStack item) {
        if (item == null || item.isEmpty()) return null;
        return asCraftMirror(item).getItemMeta();
    }

    /** Paper {@code setItemMeta(NMS, meta)}: 메타를 그 NMS 스택에 제자리로 적용한다(적용할 수 없는 종류·빈 스택이면 false). */
    public static boolean setItemMeta(net.minecraft.world.item.ItemStack item, org.bukkit.inventory.meta.ItemMeta meta) {
        if (item == null || item.isEmpty()) return false;
        return asCraftMirror(item).setItemMeta(meta);
    }

    public static CraftItemStack asNewCraftStack(Item item) { return asNewCraftStack(item, 1); }

    /** 종류와 개수로 새 CraftItemStack(공기이거나 개수 0 이면 빈 스택). */
    public static CraftItemStack asNewCraftStack(Item item, int amount) {
        Objects.requireNonNull(item, "item");
        if (item.furnaceKey().equals("minecraft:air") || amount == 0) return new CraftItemStack((net.minecraft.world.item.ItemStack) null);
        return new CraftItemStack(new net.minecraft.world.item.ItemStack(item, amount));
    }

    private static net.minecraft.world.item.ItemStack nonEmpty(net.minecraft.world.item.ItemStack s) { return s.isEmpty() ? null : s; }

    // ------------------------------------------------------------------ 인스턴스

    /**
     * CraftBukkit 처럼: 지금 종류(빈 스택은 공기)와 같으면 그대로, 공기·아이템 아닌 종류면 떨어지고, 빈 거울에 종류를 주면 개수 1 인 새 NMS 스택,
     * 붙어 있으면 같은 NMS 스택에서 종류만 바꾼다(개수·컴포넌트 패치 유지 — 개수 0 으로 붙어 있어도 떨어지지 않는다).
     */
    @Override
    public void setType(Material type) {
        Objects.requireNonNull(type, "Material cannot be null");
        if (((Mirror) furnaceSlot()).backing() != null) {
            super.setType(type);   // 칸에 묶인 것은 칸을 고친다
            return;
        }
        var h = live();
        String key = type.getKey().toString();
        if (h != null ? h.getItem().furnaceKey().equals(key) : type == Material.AIR) return;
        // 목록에 없는 아이템은 AIR 로 읽히므로 setType(getType()) 이 지우지 않게 한다(Paper: 지금 종류와 같으면 그대로)
        if (type == Material.AIR && h != null && !h.isEmpty() && org.domi.furnace.compat.paper.CompatItems.unlisted(h.getItem().furnaceKey())) return;
        if (type == Material.AIR || !type.isItem()) {
            handle = null;
            return;
        }
        if (h == null) {
            handle = new net.minecraft.world.item.ItemStack(Item.byKey(key), 1);
            return;
        }
        h.furnaceSetItem(Item.byKey(key));
    }

    /** CraftBukkit 처럼 CraftItemStack 사본(NMS 스택도 따로). */
    @Override
    public CraftItemStack clone() {
        var h = live();
        return new CraftItemStack(h == null ? null : nonEmpty(h.copy()));
    }
}
