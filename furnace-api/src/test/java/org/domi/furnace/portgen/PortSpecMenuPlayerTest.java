package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 창 줄(check=menu)의 플레이어 인자: 받는 규칙과 생성 몸통(인자 구간 PortGuards.argScope 로 감싼다). */
class PortSpecMenuPlayerTest {

    static final String H = "#furnace-ports 1 1.21.1 area=4";
    static final String MENU = "class net.minecraft.world.inventory.AbstractContainerMenu = menu.AbstractContainerMenu kind=menu";

    static PortSpec spec(String... lines) { return PortSpec.parse("4-item-inventory.ports", List.of(lines)); }

    static void problem(String expect, String... lines) {
        PortSpec s = spec(lines);
        assertTrue(s.problems.stream().anyMatch(p -> p.contains(expect)), "expected '" + expect + "', got " + s.problems);
    }

    @Test
    void menuLinesTakePlayersAndValueKinds() {
        assertEquals(List.of(), spec(H, MENU, "  clickMenuButton(Lnet/minecraft/world/entity/player/Player;I)Z -> clickMenuButton check=menu",
                "  a(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;)V -> a check=menu").problems);
        problem("an entity return needs check=pos or check=entity", H, MENU, "  b()Lnet/minecraft/world/entity/player/Player; -> b check=menu");
    }

    @Test
    void entityArgumentLinesRunInsideAnArgumentScope() {
        PortSpec s = spec(H, MENU, "  clickMenuButton(Lnet/minecraft/world/entity/player/Player;I)Z -> clickMenuButton check=menu", "  c(I)V -> c check=menu");
        assertEquals(List.of(), s.problems);
        String impl = PortGen.generate("server", List.of(s)).get("org/domi/furnace/server/port/gen/ItemInventoryPortImpl.java");
        assertTrue(impl.contains("        try (var args$ = PortGuards.argScope()) {\n            return PortKinds.menu(mn, org.domi.furnace.server.menu.AbstractContainerMenu.class, W0)"
                + ".clickMenuButton(PortGuards.entityArg(a0, W0), a1);\n        }\n"), impl);
        assertTrue(!impl.substring(impl.indexOf("run$abstractContainerMenu$c(")).contains("argScope"), impl);
    }
}
