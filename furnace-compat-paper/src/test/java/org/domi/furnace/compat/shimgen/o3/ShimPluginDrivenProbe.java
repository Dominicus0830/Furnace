package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 플러그인이 AbstractContainerMenu 를 직접 상속해 만든 창(InvSee++ 꼴, docs/roadmap/plugin-menus-2026-12-19.md 6장) — 전체 껍데기 쪽.
 * {@link PluginDrivenShellTest} 가 전체 껍데기 로더에 올려 부른다. Paper 로 컴파일된 플러그인처럼 재정의 안에서 {@code super.removed} 를 부르고(이식 줄로
 * 서버 몸통), 플러그인이 제 재정의를 직접 불러도 재정의가 한 번만 도는지, 칸 하위 클래스의 Paper 재정의(ResultSlot.onTake 등)가 남았는지 본다.
 */
public final class ShimPluginDrivenProbe {
    private ShimPluginDrivenProbe() {}

    /** 플러그인 컨테이너(9칸, 바닐라 SimpleContainer 꼴). */
    public static final class Box implements Container {
        final ItemStack[] items = new ItemStack[9];
        int changed;

        Box() { java.util.Arrays.fill(items, ItemStack.EMPTY); }

        @Override public int getContainerSize() { return items.length; }

        @Override public boolean isEmpty() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }

        @Override public ItemStack getItem(int i) { return items[i]; }

        @Override
        public ItemStack removeItem(int i, int n) {
            ItemStack out = items[i].split(n);
            if (!out.isEmpty()) setChanged();
            return out;
        }

        @Override
        public ItemStack removeItemNoUpdate(int i) {
            ItemStack out = items[i];
            items[i] = ItemStack.EMPTY;
            return out;
        }

        @Override
        public void setItem(int i, ItemStack s) {
            items[i] = s;
            setChanged();
        }

        @Override public void setChanged() { changed++; }

        @Override public boolean stillValid(Player p) { return true; }

        @Override public List<ItemStack> getContents() { return java.util.Arrays.asList(items); }

        @Override public int getMaxStackSize() { return 99; }

        @Override public void setMaxStackSize(int n) {}

        @Override public org.bukkit.Location getLocation() { return null; }

        @Override public org.bukkit.inventory.InventoryHolder getOwner() { return null; }

        @Override public List<org.bukkit.entity.HumanEntity> getViewers() { return new ArrayList<>(); }

        @Override public void onOpen(org.bukkit.craftbukkit.entity.CraftHumanEntity who) {}

        @Override public void onClose(org.bukkit.craftbukkit.entity.CraftHumanEntity who) {}

        @Override public void clearContent() { java.util.Arrays.fill(items, ItemStack.EMPTY); }
    }

    /** InvSee 꼴 창: 위 9칸 + 플레이어 인벤토리 36칸. removed 는 세고 super(Paper 로 컴파일된 플러그인의 invokespecial). */
    public static final class PluginChest extends AbstractContainerMenu {
        final Box box;
        int removed, clicks;

        public PluginChest(int id, Inventory inventory, Box box) {
            super(MenuType.GENERIC_9x1, id);
            this.box = box;
            for (int i = 0; i < 9; i++) addSlot(new Slot(box, i, 8 + i * 18, 18));
            for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inventory, 9 + r * 9 + c, 8 + c * 18, 50 + r * 18));
            for (int c = 0; c < 9; c++) addSlot(new Slot(inventory, c, 8 + c * 18, 108));
        }

        @Override public boolean stillValid(Player player) { return true; }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            ItemStack result = ItemStack.EMPTY;
            Slot slot = slots.get(index);
            if (slot.hasItem()) {
                ItemStack stack = slot.getItem();
                result = stack.copy();
                if (index < 9) {
                    if (!moveItemStackTo(stack, 9, slots.size(), true)) return ItemStack.EMPTY;
                } else if (!moveItemStackTo(stack, 0, 9, false)) {
                    return ItemStack.EMPTY;
                }
                if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
                else slot.setChanged();
            }
            return result;
        }

        @Override
        public void clicked(int slotIndex, int button, ClickType type, Player player) {
            clicks++;
            super.clicked(slotIndex, button, type, player);
        }

        /** Paper removed 재정의 — 가벼운 컴파일 세계에 선언이 없어 super 는 findSpecial(플러그인 바이트코드의 invokespecial 과 같다). */
        public void removed(Player player) {
            removed++;
            try {
                MethodHandles.privateLookupIn(PluginChest.class, MethodHandles.lookup())
                        .findSpecial(AbstractContainerMenu.class, "removed", MethodType.methodType(void.class, Player.class), PluginChest.class)
                        .invoke(this, player);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        }
    }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static void click(FurnaceTestServer server, TestPlayer t, PluginChest menu, int slot, int type) {
        int state = menu.getStateId();
        t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLICK, b -> {
            Types.writeVarInt(b, menu.containerId); Types.writeVarInt(b, state); b.writeShort(slot); b.writeByte(0);
            Types.writeVarInt(b, type); Types.writeVarInt(b, 0); Types.writeVarInt(b, 0);
        });
        server.tick(2);
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        // 칸 조각에 바닐라 몸통을 둔 뒤에도 하위 칸의 Paper 재정의가 껍데기에 남았는가(생성기 함정 — 상위 조각 선언이 하위 재정의를 가리지 않아야)
        for (String c : List.of("net.minecraft.world.inventory.ResultSlot", "net.minecraft.world.inventory.FurnaceResultSlot",
                "net.minecraft.world.inventory.MerchantResultSlot")) {
            try {
                Class.forName(c).getDeclaredMethod("onTake", Player.class, ItemStack.class);
            } catch (NoSuchMethodException gone) {
                out.add(c + "#onTake override missing from the shell");
            }
        }
        check(out, "menu type constant", "minecraft:generic_9x6", MenuType.GENERIC_9x6 == null ? null : MenuType.GENERIC_9x6.furnaceKey());

        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer t = server.join("InvSee");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();

            Box box = new Box();
            box.items[0] = new ItemStack(Items.DIRT, 5);
            int id = sp.nextContainerCounter();
            PluginChest menu = new PluginChest(id, sp.getInventory(), box);
            FieldRedirects.set$Player$containerMenu(sp, menu);
            sp.initMenu(menu);
            check(out, "open", true, FieldRedirects.get$Player$containerMenu(sp) == menu);

            click(server, t, menu, 0, 1);
            check(out, "shift click hook", 1, menu.clicks);
            check(out, "moved out of box", true, box.items[0].isEmpty());
            check(out, "moved into inventory", true, p.getInventory().contains(Material.DIRT, 5));

            // 플러그인이 제 재정의를 직접 부름: 재정의 → super → 이식 줄 → 서버 몸통(갈고리를 다시 걸지 않는다)
            AbstractContainerMenu.class.getMethod("removed", Player.class).invoke(menu, sp);
            check(out, "direct removed runs the override once", 1, menu.removed);
            server.tick(1);

            t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLOSE, b -> Types.writeVarInt(b, menu.containerId));
            server.tick(2);
            check(out, "close runs the override once", 2, menu.removed);
            check(out, "closed", true, FieldRedirects.get$Player$containerMenu(sp) == FieldRedirects.get$Player$inventoryMenu(sp));
            t.close();
        } finally {
            server.close();
        }
        return out;
    }
}
