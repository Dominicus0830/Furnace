package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** kind=container(서버가 연 창의 컨테이너 거울)와 창 줄의 Slot·Container 인자: 받는 규칙과 생성 몸통. */
class PortSpecContainerTest {

    static final String H = "#furnace-ports 1 1.21.1 area=4";
    static final String CONT = "class net.minecraft.world.Container = menu.Container kind=container";
    static final String MENU = "class net.minecraft.world.inventory.AbstractContainerMenu = menu.AbstractContainerMenu kind=menu";
    static final String STACK = "Lnet/minecraft/world/item/ItemStack;";

    static PortSpec spec(String... lines) { return PortSpec.parse("4-item-inventory.ports", List.of(lines)); }

    static void problem(String expect, String... lines) {
        PortSpec s = spec(lines);
        assertTrue(s.problems.stream().anyMatch(p -> p.contains(expect)), "expected '" + expect + "', got " + s.problems);
    }

    @Test
    void rules() {
        assertEquals(List.of(), spec(H, CONT, "  getItem(I)" + STACK + " -> get check=menu live", "  setItem(I" + STACK + ")V -> set check=menu",
                MENU, "  slotsChanged(Lnet/minecraft/world/Container;)V -> slotsChanged check=menu",
                "  canTakeItemForPickAll(" + STACK + "Lnet/minecraft/world/inventory/Slot;)Z -> canTakeItemForPickAll check=menu").problems);
        problem("instance lines on kind=container use check=menu", H, CONT, "  getContainerSize()I -> size check=pure");
        problem("'live' item returns are only available on kind=container lines taking the slot number", H, CONT, "  a()" + STACK + " -> a check=menu live");
        problem("Slot and Container arguments need an instance line on a kind=menu class", H, CONT, "  a(Lnet/minecraft/world/inventory/Slot;)V -> a check=menu");
        problem("Slot and Container arguments need an instance line on a kind=menu class", H, "class net.minecraft.world.entity.Mob = entity.Mob kind=entity",
                "  a(Lnet/minecraft/world/Container;)V -> a check=entity");
    }

    @Test
    void generatedBodies() {
        PortSpec s = spec(H, CONT, "  getItem(I)" + STACK + " -> get check=menu live", MENU, "  canDragTo(Lnet/minecraft/world/inventory/Slot;)Z -> canDragTo check=menu");
        assertEquals(List.of(), s.problems);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/ItemInventoryPortImpl.java");
        assertTrue(impl.contains("return PortKinds.itemOut(PortKinds.container(mn, selfSlot, org.domi.furnace.server.menu.Container.class, W0).get(a0));"), impl);
        assertTrue(impl.contains("public boolean container$get$replace(org.domi.furnace.api.entity.Player selfP, int selfId, int selfSlot, int a0, "
                + "org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) {\n        return PortGuards.onMenu(selfP, selfId, W0, mn -> PortKinds.replaceIn("), impl);
        assertTrue(impl.contains(".canDragTo(PortKinds.slot(mn, a0, W1));"), impl);
        var compat = PortGen.generate("compat", List.of(s));
        String c = compat.get("org/domi/furnace/compat/nms/port/gen/ItemInventoryPorts.java");
        assertTrue(c.contains("Peers.ContainerRef self$ = Peers.container(self, W0);"), c);
        assertTrue(c.contains("return Peers.liveItem(b().container$get(self$.player(), self$.containerId(), self$.menuSlot(), a0), (e$, n$) -> Container$getItem$replace(self, a0, e$, n$));"), c);
        assertTrue(c.contains("public static boolean Container$getItem$replace(Object self, int a0, org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next)"), c);
        assertTrue(c.contains("Peers.menuSlot(self, a0, W1)"), c);
        String links = compat.get("links:4-item-inventory.ports.links");
        assertFalse(links.contains("net.minecraft.world.Container"), links);   // 인터페이스 — 손 거울이 스텁을 부른다
        assertTrue(links.contains("canDragTo"), links);
    }
}
