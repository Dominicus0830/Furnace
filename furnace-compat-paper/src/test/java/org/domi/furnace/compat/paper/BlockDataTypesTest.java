package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Chest;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Wall;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 블록마다 Paper 와 같은 BlockData 하위 인터페이스가 붙고, 그 메서드가 실제 속성으로 동작하는가. */
class BlockDataTypesTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void start() { server = FurnaceTestServer.builder().failFast(false).start(); }

    @AfterAll
    static void stop() { if (server != null) server.close(); }

    /** 모든 블록의 모든 인터페이스: 읽고, 읽은 값을 다시 써도 상태가 그대로다. */
    @Test
    void everyAccessorRoundTripsOnEveryBlock() throws Exception {
        List<String> failures = new ArrayList<>();
        int checked = 0;
        try (var in = new BufferedReader(new InputStreamReader(getClass().getResourceAsStream("/blockdata-interfaces-1.21.10.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null;) {
                if (line.startsWith("#")) continue;
                String[] cols = line.split("\t", -1);
                Material material = Material.matchMaterial(cols[0]);
                BlockData data = (BlockData) CompatBlockData.create(material, null);
                for (String name : cols[1].split(",")) {
                    if (name.isEmpty()) continue;
                    String binary = "org.bukkit.block.data." + (name.startsWith("type.") ? "type." + name.substring(5) : name);
                    Class<?> role = Class.forName(binary);
                    assertTrue(role.isInstance(data), cols[0] + " " + name);
                    for (Method m : role.getDeclaredMethods()) {
                        if (!m.isDefault()) continue;
                        try {
                            checked += exercise(role, data, m);
                        } catch (ReflectiveOperationException e) {
                            failures.add(cols[0] + " " + name + "#" + m.getName() + ": " + e.getCause());
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), failures.stream().limit(20).toList());
        assertTrue(checked > 1000, "checked " + checked);
    }

    /** 인자 없는 읽기는 부르고, 대응하는 setX(값) 이 있으면 읽은 값을 되써 상태가 같은지 본다. */
    private static int exercise(Class<?> role, BlockData data, Method getter) throws ReflectiveOperationException {
        String n = getter.getName();
        if (getter.getParameterCount() != 0 || !(n.startsWith("get") || n.startsWith("is") || n.startsWith("has"))) return 0;
        Object value = getter.invoke(data);
        String setter = "set" + n.substring(n.startsWith("is") ? 2 : 3);
        for (Method m : role.getMethods()) {
            if (!m.getName().equals(setter) || m.getParameterCount() != 1) continue;
            BlockData copy = data.clone();
            m.invoke(copy, value);
            assertEquals(data.getAsString(), copy.getAsString(), role.getSimpleName() + "#" + setter);
        }
        return 1;
    }

    @Test
    void typedValuesUseVanillaPropertyNames() {
        Leaves leaves = (Leaves) Material.OAK_LEAVES.createBlockData();
        leaves.setDistance(3);
        leaves.setPersistent(true);
        assertTrue(leaves.getAsString().contains("distance=3"), leaves.getAsString());
        assertTrue(leaves.getAsString().contains("persistent=true"), leaves.getAsString());
        Door door = (Door) Material.OAK_DOOR.createBlockData();
        door.setHinge(Door.Hinge.RIGHT);
        assertTrue(door.getAsString().contains("hinge=right"), door.getAsString());
        Chest chest = (Chest) Material.CHEST.createBlockData("[type=left]");
        assertEquals(Chest.Type.LEFT, chest.getType());
        Wall wall = (Wall) Material.COBBLESTONE_WALL.createBlockData();
        wall.setHeight(BlockFace.NORTH, Wall.Height.TALL);
        assertEquals(Wall.Height.TALL, wall.getHeight(BlockFace.NORTH));
    }
}
