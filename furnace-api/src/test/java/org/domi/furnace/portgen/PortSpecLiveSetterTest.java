package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 표지 live=<서버 설정자>: 창이 든 칸 하나(커서 칸)를 돌려주는 줄 — 돌려준 스택을 고치면 그 값이 아직 expect 일 때 설정자로 되쓴다. */
class PortSpecLiveSetterTest {

    static final String H = "#furnace-ports 1 1.21.1 area=4";
    static final String MENU = "class net.minecraft.world.inventory.AbstractContainerMenu = menu.AbstractContainerMenu kind=menu";
    static final String STACK = "Lnet/minecraft/world/item/ItemStack;";

    static PortSpec spec(String... lines) { return PortSpec.parse("4-item-inventory.ports", List.of(lines)); }

    static void problem(String expect, String... lines) {
        PortSpec s = spec(lines);
        assertTrue(s.problems.stream().anyMatch(p -> p.contains(expect)), "expected '" + expect + "', got " + s.problems);
    }

    @Test
    void rules() {
        assertEquals(List.of(), spec(H, MENU, "  getCarried()" + STACK + " -> getCarried check=menu live=setCarried hand").problems);
        problem("live=<setter> only goes on kind=menu check=menu lines taking no arguments", H, MENU, "  getItem(I)" + STACK + " -> getItem check=menu live=setItem");
        problem("live=<setter> only goes on kind=menu check=menu lines taking no arguments", H,
                "class net.minecraft.world.entity.Mob = entity.Mob kind=entity", "  getMainHandItem()" + STACK + " -> mainHand check=entity live=setMainHand");
        problem("live and live=<setter> together", H, MENU, "  getCarried()" + STACK + " -> getCarried check=menu live live=setCarried");
        problem("live=<setter> needs a server method name", H, MENU, "  getCarried()" + STACK + " -> getCarried check=menu live=");
    }

    @Test
    void generatedBodies() {
        PortSpec s = spec(H, MENU, "  getCarried()" + STACK + " -> getCarried check=menu live=setCarried hand");
        assertEquals(List.of(), s.problems);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/ItemInventoryPortImpl.java");
        assertTrue(impl.contains("public boolean abstractContainerMenu$getCarried$replace(org.domi.furnace.api.entity.Player selfP, int selfId, "
                + "org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next)"), impl);
        assertTrue(impl.contains("return PortKinds.replaceVia(t$.getCarried(), t$::setCarried, expect, next, W0);"), impl);
        String c = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/ItemInventoryPorts.java");
        assertTrue(c.contains("(e$, n$) -> AbstractContainerMenu$getCarried$replace(self, e$, n$))"), c);
        assertTrue(c.contains("public static boolean AbstractContainerMenu$getCarried$replace(Object self, org.domi.furnace.api.item.ItemStack expect, "
                + "org.domi.furnace.api.item.ItemStack next)"), c);
        String api = PortGen.generate("api", List.of(s)).get("org/domi/furnace/api/internal/port/ItemInventoryPort.java");
        assertTrue(api.contains("boolean abstractContainerMenu$getCarried$replace("), api);
    }
}
