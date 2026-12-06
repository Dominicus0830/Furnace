package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** kind=item(NMS ItemStack 이 받는 쪽): 받는 규칙과 생성 몸통 — 복사본을 서버 정적 메서드에, write 줄은 새 값을 되쓴다. */
class PortSpecItemTest {

    static final String H = "#furnace-ports 1 1.21.1 area=4";
    static final String ITEM = "class net.minecraft.world.item.ItemStack = item.ItemTools kind=item";

    static PortSpec spec(String... lines) { return PortSpec.parse("4-item-inventory.ports", List.of(lines)); }

    static void problem(String expect, String... lines) {
        PortSpec s = spec(lines);
        assertTrue(s.problems.stream().anyMatch(p -> p.contains(expect)), "expected '" + expect + "', got " + s.problems);
    }

    @Test
    void rules() {
        assertEquals(List.of(), spec(H, ITEM, "  isDamageableItem()Z -> isDamageable check=pure",
                "  getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F -> destroySpeed check=pure", "  setPopTime(I)V -> withPopTime check=pure write").problems);
        problem("instance lines on kind=item use check=pure", H, ITEM, "  a()Z -> a check=any");
        problem("write lines must return void", H, ITEM, "  a()Z -> a check=pure write");
        problem("write only goes on kind=item", H, "class net.minecraft.world.inventory.AnvilMenu = menu.AnvilMenu kind=menu", "  a()V -> a check=menu write");
        problem("an entity argument needs", H, ITEM, "  consume(ILnet/minecraft/world/entity/LivingEntity;)V -> consume check=pure write");
    }

    @Test
    void generatedBodies() {
        PortSpec s = spec(H, ITEM, "  getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F -> destroySpeed check=pure",
                "  setPopTime(I)V -> withPopTime check=pure write");
        assertEquals(List.of(), s.problems);
        Map<String, String> server = PortGen.generate("server", List.of(s));
        String impl = server.get("org/domi/furnace/server/port/gen/ItemInventoryPortImpl.java");
        assertTrue(impl.contains("return org.domi.furnace.server.item.ItemTools.destroySpeed(PortKinds.item(self, W0), a0);"), impl);
        assertTrue(impl.contains("public org.domi.furnace.api.item.ItemStack itemTools$withPopTime(org.domi.furnace.api.item.ItemStack self, int a0)"), impl);
        assertTrue(impl.contains("return PortKinds.itemOut(org.domi.furnace.server.item.ItemTools.withPopTime(PortKinds.item(self, W1), a0));"), impl);
        String compat = PortGen.generate("compat", List.of(s)).get("org/domi/furnace/compat/nms/port/gen/ItemInventoryPorts.java");
        assertTrue(compat.contains("return b().itemTools$destroySpeed(Peers.itemSelf(self, W0), Peers.state(a0, W0));"), compat);
        assertTrue(compat.contains("public static void ItemStack$setPopTime(Object self, int a0)"), compat);
        assertTrue(compat.contains("Peers.itemBack(self, b().itemTools$withPopTime(Peers.itemSelf(self, W1), a0));"), compat);
    }
}
