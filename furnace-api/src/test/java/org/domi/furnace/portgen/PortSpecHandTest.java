package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 표지 hand: 손 shim 멤버가 부르는 줄 — 스텁은 만들고 연결 줄은 만들지 않는다(손 멤버에 연결 줄을 두면 관문 "line not used"). */
class PortSpecHandTest {

    static final String H = "#furnace-ports 1 1.21.1 area=4";
    static final String MENU = "class net.minecraft.world.inventory.AbstractContainerMenu = menu.AbstractContainerMenu kind=menu";

    @Test
    void handLinesMakeStubsButNoLinks() {
        PortSpec s = PortSpec.parse("4-item-inventory.ports", List.of(H, MENU, "  incrementStateId()I -> incrementStateId check=menu hand",
                "  broadcastChanges()V -> broadcastChanges check=menu",
                "class net.minecraft.world.inventory.ChestMenu = menu.ChestMenu kind=menu",
                "  stillValid(Lnet/minecraft/world/entity/player/Player;)Z -> stillValid check=menu hand"));
        assertEquals(List.of(), s.problems);
        var compat = PortGen.generate("compat", List.of(s));
        String c = compat.get("org/domi/furnace/compat/nms/port/gen/ItemInventoryPorts.java");
        assertTrue(c.contains("public static int AbstractContainerMenu$incrementStateId(Object self)"), c);
        assertTrue(c.contains("public static boolean ChestMenu$stillValid(Object self, Object a0)"), c);
        String links = compat.get("links:4-item-inventory.ports.links");
        assertFalse(links.contains("incrementStateId"), links);
        assertTrue(links.contains("broadcastChanges"), links);
        assertFalse(links.contains("ChestMenu"), links);   // 줄이 모두 hand 인 클래스는 머리도 없다
    }
}
