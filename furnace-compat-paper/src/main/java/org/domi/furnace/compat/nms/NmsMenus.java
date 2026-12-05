package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.internal.ChunkInternals;

/**
 * 서버가 연 창을 NMS shim 의 {@code AbstractContainerMenu} 로 비추는 곳(NMS shim "컨테이너 묶음"). 창의 번호·종류·칸 수·칸 값은 서버 창에서 읽는다
 * ({@link ChunkInternals#menuLookNow}). 플레이어 인벤토리 칸은 그 플레이어의 shim Inventory 칸이고, 창이 가진 컨테이너 칸(상자·제작 결과 …)은 서버 컨테이너마다
 * 하나씩 만든 거울({@code OwnedContainer})이 이식 줄로 읽고 쓴다(창과 같은 잠금·스레드 규칙).
 */
public final class NmsMenus {

    private NmsMenus() {}

    /** 창 하나의 서버 쪽 끈: 플레이어 핸들과 창 번호, 마지막으로 읽은 모습(창이 닫힌 뒤에도 이 값이 남는다 — 바닐라도 닫힌 창 객체는 마지막 상태를 든다). */
    public static final class Live {
        private final org.domi.furnace.api.entity.Player handle;
        private final int containerId;
        private volatile ChunkInternals.MenuLook last;

        Live(org.domi.furnace.api.entity.Player handle, int containerId, ChunkInternals.MenuLook first) {
            this.handle = handle;
            this.containerId = containerId;
            this.last = first;
        }

        public org.domi.furnace.api.entity.Player handle() { return handle; }

        public int containerId() { return containerId; }

        /** 지금 모습. 창이 이미 닫혔으면 마지막으로 본 것. */
        public ChunkInternals.MenuLook look() {
            try {
                return last = NmsChunks.bridge().menuLookNow(handle, containerId);
            } catch (IllegalStateException closed) {
                ChunkInternals.MenuLook l = last;
                if (l == null) throw closed;
                return l;
            }
        }
    }

    /** 첫 모습을 읽어 끈을 만든다(번호 -1 이면 지금 열린 창). */
    public static Live open(org.domi.furnace.api.entity.Player handle, int containerId) {
        ChunkInternals.MenuLook first = NmsChunks.bridge().menuLookNow(handle, containerId);
        return new Live(handle, first.containerId(), first);
    }

    /**
     * 창이 가진 서버 컨테이너 하나의 거울(kinds/container.md): 칸 번호는 서버 컨테이너 안 번호와 같다. 읽기·쓰기는 이식 줄(kind=container, check=menu —
     * 창과 같은 잠금·스레드 규칙: 블록에 매인 창은 그 칸 region 에서)로 서버 컨테이너에 바로 간다(Paper 처럼 쓰기도 된다). {@code getItem} 은 칸에 묶인 스택이라
     * 고치면 그 칸이 아직 같은 값일 때 되쓴다. 창이 닫히면 서버가 그 창을 찾지 못해 거절한다.
     */
    static final class OwnedContainer implements Container, org.domi.furnace.compat.nms.port.PortContainerPeer {
        private final Live live;
        private final int menuSlot;

        OwnedContainer(Live live, int menuSlot) {
            this.live = live;
            this.menuSlot = menuSlot;
        }

        @Override
        public org.domi.furnace.api.entity.Player furnacePortPlayer() { return live.handle(); }

        @Override
        public int furnacePortContainerId() { return live.containerId(); }

        @Override
        public int furnacePortMenuSlot() { return menuSlot; }

        @Override
        public int getContainerSize() { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$getContainerSize(this); }

        @Override
        public boolean isEmpty() { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$isEmpty(this); }

        @Override
        public ItemStack getItem(int slot) { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$getItem(this, slot); }

        @Override
        public ItemStack removeItem(int slot, int amount) { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$removeItem(this, slot, amount); }

        @Override
        public ItemStack removeItemNoUpdate(int slot) { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$removeItemNoUpdate(this, slot); }

        /** 바닐라 setItem 은 넘긴 객체를 그대로 든다 — 그 객체를 칸에 묶어 나중에 고쳐도 칸이 바뀌게 한다. */
        @Override
        public void setItem(int slot, ItemStack stack) {
            org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$setItem(this, slot, stack);
            if (stack != null) stack.furnaceBindLive((e, n) -> org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$getItem$replace(this, slot, e, n));
        }

        @Override
        public void setChanged() { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$setChanged(this); }

        @Override
        public boolean stillValid(Player player) { return true; }

        /** 바닐라 clearContent(목록 비우기, setChanged 없음) — 칸마다 removeItemNoUpdate. */
        @Override
        public void clearContent() {
            for (int k = getContainerSize() - 1; k >= 0; k--) removeItemNoUpdate(k);
        }

        @Override
        public java.util.List<ItemStack> getContents() {
            java.util.List<ItemStack> out = new java.util.ArrayList<>(getContainerSize());
            for (int k = 0; k < getContainerSize(); k++) out.add(getItem(k));
            return out;
        }

        @Override
        public int getMaxStackSize() { return 99; }

        @Override
        public void setMaxStackSize(int size) { throw bukkitSide("setMaxStackSize"); }

        @Override
        public org.bukkit.Location getLocation() { throw bukkitSide("getLocation"); }

        @Override
        public org.bukkit.inventory.InventoryHolder getOwner() { throw bukkitSide("getOwner"); }

        @Override
        public java.util.List<org.bukkit.entity.HumanEntity> getViewers() { throw bukkitSide("getViewers"); }

        @Override
        public void onOpen(org.bukkit.craftbukkit.entity.CraftHumanEntity who) { throw bukkitSide("onOpen"); }

        @Override
        public void onClose(org.bukkit.craftbukkit.entity.CraftHumanEntity who) { throw bukkitSide("onClose"); }

        private static org.domi.furnace.compat.nms.UnsupportedNmsCall bukkitSide(String what) {
            return new org.domi.furnace.compat.nms.UnsupportedNmsCall("Container#" + what, "the Bukkit-side view of this window container is not part of the shim (use the Bukkit Inventory)");
        }
    }

    /**
     * 칸 목록: 플레이어 인벤토리 칸은 그 플레이어의 {@link Inventory} 의 칸, 나머지는 서버 컨테이너마다 하나씩 만든 거울의 칸(번호는 그 컨테이너 안 번호 —
     * {@link ChunkInternals.MenuLook} 의 containerGroup·containerIndex).
     */
    public static List<Slot> slots(Live live, Inventory inventory, int[] playerIndex, int[] containerGroup, int[] containerIndex) {
        int groups = 0;
        for (int g : containerGroup) groups = Math.max(groups, g + 1);
        OwnedContainer[] owned = new OwnedContainer[groups];
        List<Slot> out = new ArrayList<>(playerIndex.length);
        for (int i = 0; i < playerIndex.length; i++) {
            if (playerIndex[i] >= 0) {
                out.add(new Slot(inventory, playerIndex[i], 0, 0));
                continue;
            }
            int g = containerGroup[i];
            if (owned[g] == null) owned[g] = new OwnedContainer(live, i);
            out.add(new Slot(owned[g], containerIndex[i], 0, 0));
        }
        return out;
    }

    /** 서버 창 모습의 칸 목록. */
    public static List<Slot> slots(Live live, Inventory inventory, ChunkInternals.MenuLook look) {
        return slots(live, inventory, look.playerIndex(), look.containerGroup(), look.containerIndex());
    }

    /** 열린 창(인벤토리 창이 아닌)의 보기. */
    public static AbstractContainerMenu view(Live live, Inventory inventory, ChunkInternals.MenuLook look) {
        String cls = look.type() == null ? null : NmsKinds.menuClass(look.type());
        if (cls == null) return new View(live, inventory, look);   // 종류 표에 없는 창(데이터 팩·플러그인 종류): 바닐라에도 정답 클래스가 없다
        return NmsKinds.create(cls, AbstractContainerMenu.class, new Mirror(live, inventory, look));
    }

    /** 서버 창 보기를 바닐라 종류 클래스의 객체로 만들 때 생성기 전용 생성자 표지에 싣는 재료. */
    public record Mirror(Live live, Inventory inventory, ChunkInternals.MenuLook look) {}

    /** 서버가 연 창(상자·제작대·플러그인 메뉴 …)의 보기 — 칸 클릭·시동 같은 서버 창의 동작은 없다. */
    private static final class View extends AbstractContainerMenu implements org.domi.furnace.compat.nms.port.PortMenuPeer {
        private final Live live;
        private final Player owner;

        View(Live live, Inventory inventory, ChunkInternals.MenuLook look) {
            super(MenuType.furnaceOf(look.type()), look.containerId());
            this.live = live;
            this.owner = inventory.player;
            for (Slot s : slots(live, inventory, look)) addSlot(s);
        }

        @Override
        public org.domi.furnace.api.entity.Player furnacePortPlayer() { return live.handle(); }

        @Override
        public int furnacePortContainerId() { return live.containerId(); }

        @Override
        public ItemStack getCarried() { return carriedCopy(live.look().carried()); }

        @Override
        public void setCarried(ItemStack stack) {
            throw new UnsupportedNmsCall("AbstractContainerMenu#setCarried", "the item on the cursor of a window the server opened belongs to the player's connection;"
                    + " it cannot be set from here");
        }

        @Override
        public int getStateId() { return live.look().stateId(); }

        @Override
        public org.bukkit.inventory.InventoryView getBukkitView() { return bukkitView(owner, live); }

        @Override
        public int incrementStateId() {
            throw new UnsupportedNmsCall("AbstractContainerMenu#incrementStateId", "the state number of a window the server opened is kept by the server");
        }

        @Override
        public boolean stillValid(Player player) {
            throw new UnsupportedNmsCall("AbstractContainerMenu#stillValid", "the view of a window the server opened has no validity rule of its own");
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            throw new UnsupportedNmsCall("AbstractContainerMenu#quickMoveStack", "shift-clicking is handled by the server's own window");
        }
    }

    /** 그 창의 Bukkit 보기: 지금 열려 있는 창이 이 창일 때만(닫힌 창은 Bukkit 에 보기가 없다). */
    public static org.bukkit.inventory.InventoryView bukkitView(Player owner, Live live) {
        if (!(owner.getBukkitEntity() instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp)) {
            throw new UnsupportedNmsCall("AbstractContainerMenu#getBukkitView", "only a connected player has a window view");
        }
        var view = cp.getOpenInventory();
        try {
            if (NmsChunks.bridge().menuLookNow(live.handle(), -1).containerId() != live.containerId()) {
                throw new UnsupportedNmsCall("AbstractContainerMenu#getBukkitView", "the window " + live.containerId() + " is no longer open");
            }
        } catch (IllegalStateException | IllegalArgumentException gone) {
            throw new UnsupportedNmsCall("AbstractContainerMenu#getBukkitView", "the window " + live.containerId() + " is no longer open");
        }
        return view;
    }

    /** 커서에 든 스택의 사본(서버의 커서는 연결이 쥐고 있어 사본을 고쳐도 커서는 안 바뀐다). */
    public static ItemStack carriedCopy(org.domi.furnace.api.item.ItemStack carried) {
        return carried.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(carried, carried.amount());
    }

    /** 인벤토리 창(번호 0)의 칸 → 플레이어 Inventory 번호(제작 결과·격자 5칸은 -1). 서버의 InventoryMenu 와 같은 배치. */
    public static int[] inventoryMenuPlayerIndex() {
        int[] a = new int[46];
        java.util.Arrays.fill(a, -1);
        for (int i = 0; i < 4; i++) a[5 + i] = 39 - i;   // 머리·가슴·다리·발
        for (int i = 9; i < 36; i++) a[i] = i;
        for (int i = 0; i < 9; i++) a[36 + i] = i;
        a[45] = 40;
        return a;
    }

    /** 접속한 플레이어의 인벤토리 창 보기용 끈(창 번호 0). */
    public static Live inventoryMenuLive(org.domi.furnace.api.entity.Player handle) { return new Live(handle, 0, null); }

    /** 인벤토리 창의 제작 결과 칸(0)은 컨테이너 0, 격자 4칸(1..4)은 컨테이너 1 의 0..3 — 서버 InventoryMenu 와 같은 배치. */
    public static List<Slot> inventoryMenuSlots(Live live, Inventory inventory) {
        int[] group = new int[46], index = new int[46];
        java.util.Arrays.fill(group, -1);
        java.util.Arrays.fill(index, -1);
        group[0] = 0;
        index[0] = 0;
        for (int i = 0; i < 4; i++) {
            group[1 + i] = 1;
            index[1 + i] = i;
        }
        return slots(live, inventory, inventoryMenuPlayerIndex(), group, index);
    }
}
