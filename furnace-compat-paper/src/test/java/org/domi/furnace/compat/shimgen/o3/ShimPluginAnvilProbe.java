package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.AnvilInventory;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 플러그인이 만든 모루 창(docs/roadmap/plugin-menus-2026-12-19.md) — 전체 껍데기 쪽. {@link PluginAnvilShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * AnvilGUI 의 1.21.1 감싸개 순서 그대로: 번호표 → {@code new AnvilMenu(id, inv, ContainerLevelAccess.create(level, 0,0,0))} → checkReachable=false →
 * containerMenu 에 넣기 → initMenu. 결과 계산은 {@code sendAllDataToRemote}·{@code broadcastChanges} 까지 부른다. 블록에 매인 모루(맨 모루)는 블록이 사라지면 닫힌다.
 */
public final class ShimPluginAnvilProbe {
    private ShimPluginAnvilProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static ContainerLevelAccess access(Level level, BlockPos pos) throws ReflectiveOperationException {
        // ref 틀의 정적 공장은 가벼운 빌드 컴파일 세계에 없다 — 전체 껍데기의 Paper 몸통을 부른다
        return (ContainerLevelAccess) ContainerLevelAccess.class.getMethod("create", Level.class, BlockPos.class).invoke(null, level, pos);
    }

    /** AnvilGUI 의 AnvilContainer 와 같은 재정의. */
    public static final class GuiAnvil extends AnvilMenu {
        int removedCalls;

        public GuiAnvil(int containerId, Inventory inventory, ContainerLevelAccess access) {
            super(containerId, inventory, access);
            FieldRedirects.set$AbstractContainerMenu$checkReachable(this, false);
            setTitle(Component.literal("Gui"));
        }

        @Override
        public void createResult() {
            Slot output = getSlot(2);
            if (!output.hasItem()) output.set(getSlot(0).getItem().copy());
            FieldRedirects.get$AnvilMenu$cost(this).set(0);
            try {
                AbstractContainerMenu.class.getMethod("sendAllDataToRemote").invoke(this);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            broadcastChanges();
        }

        @Override
        public void removed(Player player) { removedCalls++; }

        @Override
        protected void clearContainer(Player player, Container container) {}
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer t = server.join("AnvilGui");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();
            ServerLevel level = ((CraftWorld) p.getWorld()).getHandle();

            // 1) AnvilGUI 꼴
            int id = sp.nextContainerCounter();
            GuiAnvil gui = new GuiAnvil(id, sp.getInventory(), access(level, new BlockPos(0, 0, 0)));
            FieldRedirects.set$Player$containerMenu(sp, gui);
            sp.initMenu(gui);
            check(out, "gui id", id, gui.containerId);
            // Paper 몸통 findSlot(slots 연결 필드 읽기, 2026-12-21): 단축 칸 0 은 모루 3칸 + 가방 27칸 뒤
            check(out, "gui findSlot", java.util.OptionalInt.of(30),
                    AbstractContainerMenu.class.getMethod("findSlot", Container.class, int.class).invoke(gui, sp.getInventory(), 0));
            check(out, "inventory menu findSlot", java.util.OptionalInt.of(36),
                    AbstractContainerMenu.class.getMethod("findSlot", Container.class, int.class).invoke(FieldRedirects.get$Player$inventoryMenu(sp), sp.getInventory(), 0));
            check(out, "gui open", true, FieldRedirects.get$Player$containerMenu(sp) == gui);
            check(out, "gui type", InventoryType.ANVIL, p.getOpenInventory().getTopInventory().getType());
            check(out, "gui top equals", gui.getBukkitView().getTopInventory(), p.getOpenInventory().getTopInventory());
            gui.getSlot(0).set(new ItemStack(Items.PAPER, 2));
            gui.setItemName("typed");
            check(out, "gui name", "typed", FieldRedirects.get$AnvilMenu$itemName(gui));
            check(out, "gui result", Items.PAPER, gui.getSlot(2).getItem().getItem());
            check(out, "gui cost", 0, FieldRedirects.get$AnvilMenu$cost(gui).get());
            check(out, "gui view cost", 0, ((AnvilInventory) gui.getBukkitView().getTopInventory()).getRepairCost());
            check(out, "gui rename text", "typed", ((AnvilInventory) gui.getBukkitView().getTopInventory()).getRenameText());
            server.tick(2);
            check(out, "gui still open after ticks", true, FieldRedirects.get$Player$containerMenu(sp) == gui);
            sp.doCloseContainer();
            check(out, "gui removed hook", 1, gui.removedCalls);
            check(out, "gui closed", true, FieldRedirects.get$Player$containerMenu(sp) == FieldRedirects.get$Player$inventoryMenu(sp));
            check(out, "gui keeps items", false, p.getInventory().contains(Material.PAPER));

            // 2) 블록에 매인 맨 모루: 블록이 사라지면 서버가 닫고 입력 칸을 돌려준다
            var at = p.getLocation().getBlock().getRelative(1, 0, 0);
            at.setType(Material.ANVIL);
            server.tick(1);
            int id2 = sp.nextContainerCounter();
            AnvilMenu plain = new AnvilMenu(id2, sp.getInventory(), access(level, new BlockPos(at.getX(), at.getY(), at.getZ())));
            FieldRedirects.set$Player$containerMenu(sp, plain);
            sp.initMenu(plain);
            plain.getSlot(0).set(new ItemStack(Items.DIRT, 4));
            plain.setItemName("x");
            check(out, "plain result", Items.DIRT, plain.getSlot(2).getItem().getItem());
            check(out, "plain cost", true, FieldRedirects.get$AnvilMenu$cost(plain).get() >= 1);
            server.tick(2);
            check(out, "plain open beside anvil", true, FieldRedirects.get$Player$containerMenu(sp) == plain);
            at.setType(Material.AIR);
            server.tick(3);
            check(out, "plain closed without block", true, FieldRedirects.get$Player$containerMenu(sp) == FieldRedirects.get$Player$inventoryMenu(sp));
            check(out, "plain returned input", true, p.getInventory().contains(Material.DIRT, 4));
            t.close();
        } finally {
            server.close();
        }
        return out;
    }
}
