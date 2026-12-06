package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.EulerAngle;
import io.papermc.paper.math.Rotations;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 ArmorStand(자세·장비·잠긴 칸·움직임/틱 끄기). 몸통은 Paper CraftArmorStand·ArmorStand 와 같다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitArmorStandTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Stand");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()) + 3, -50, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    ArmorStand spawn() {
        return owner(() -> (ArmorStand) world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.ARMOR_STAND));
    }

    @Test
    void posesInRadiansAndDegrees() {
        ArmorStand a = spawn();
        try {
            owner(() -> {
                assertEquals(new EulerAngle(Math.toRadians(-10.0F), 0, Math.toRadians(-10.0F)), a.getLeftArmPose(), "바닐라 기본 왼팔 자세");
                assertEquals(Rotations.ofDegrees(-15.0F, 0, 10.0F), a.getRightArmRotations());
                a.setHeadPose(new EulerAngle(Math.PI / 2, 0, 0));
                assertEquals(90.0, a.getHeadRotations().x(), 1e-4);
                a.setBodyRotations(Rotations.ofDegrees(400, -30, 0));
                assertEquals(40.0, a.getBodyRotations().x(), 1e-4, "바닐라 Rotations 는 % 360");
                assertEquals(-30.0, a.getBodyRotations().y(), 1e-4);
                assertEquals(Math.toRadians(40.0), a.getBodyPose().getX(), 1e-6);
                return null;
            });
        } finally {
            owner(() -> { a.remove(); return null; });
        }
    }

    @Test
    void equipmentAndDisabledSlots() {
        ArmorStand a = spawn();
        try {
            owner(() -> {
                a.setItem(EquipmentSlot.HEAD, new ItemStack(Material.DIAMOND_HELMET));
                assertEquals(Material.DIAMOND_HELMET, a.getHelmet().getType());
                assertEquals(Material.DIAMOND_HELMET, a.getItem(EquipmentSlot.HEAD).getType());
                var e = assertThrows(IllegalArgumentException.class, () -> a.getItem(EquipmentSlot.BODY));
                assertEquals("Cannot get body item", e.getMessage());

                assertFalse(a.hasArms());
                assertEquals(Set.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND), a.getDisabledSlots(), "팔이 없으면 손 칸은 막힌다(바닐라 isDisabled)");
                a.setArms(true);
                assertTrue(a.getDisabledSlots().isEmpty());
                a.setDisabledSlots(EquipmentSlot.HEAD, EquipmentSlot.OFF_HAND);
                assertEquals(Set.of(EquipmentSlot.HEAD), a.getDisabledSlots(), "Paper: 보조 손은 건너뛴다");
                assertTrue(a.hasEquipmentLock(EquipmentSlot.HEAD, ArmorStand.LockType.ADDING));
                a.addDisabledSlots(EquipmentSlot.FEET);
                assertTrue(a.isSlotDisabled(EquipmentSlot.FEET));
                a.removeDisabledSlots(EquipmentSlot.HEAD);
                assertFalse(a.isSlotDisabled(EquipmentSlot.HEAD));
                a.addEquipmentLock(EquipmentSlot.CHEST, ArmorStand.LockType.REMOVING_OR_CHANGING);
                assertTrue(a.hasEquipmentLock(EquipmentSlot.CHEST, ArmorStand.LockType.REMOVING_OR_CHANGING));
                assertFalse(a.isSlotDisabled(EquipmentSlot.CHEST), "꺼내기 잠금은 칸 막힘이 아니다");
                a.removeEquipmentLock(EquipmentSlot.CHEST, ArmorStand.LockType.REMOVING_OR_CHANGING);
                assertFalse(a.hasEquipmentLock(EquipmentSlot.CHEST, ArmorStand.LockType.REMOVING_OR_CHANGING));
                return null;
            });
        } finally {
            owner(() -> { a.remove(); return null; });
        }
    }

    @Test
    void canMoveFalseKeepsItInTheAir() {
        ArmorStand a = owner(() -> (ArmorStand) world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y() + 5, origin.z() + 0.5), EntityType.ARMOR_STAND));
        try {
            owner(() -> {
                for (int dy = 0; dy <= 6; dy++) world.getBlockAt(origin.x(), origin.y() + dy, origin.z()).setType(Material.AIR);
                assertTrue(a.canMove());
                assertTrue(a.canTick());
                a.setCanMove(false);
                return null;
            });
            server.tick(10);
            owner(() -> {
                assertEquals(origin.y() + 5, a.getY(), 1e-9, "Paper canMove=false: 중력으로도 움직이지 않는다");
                a.setCanMove(true);
                a.setCanTick(false);
                assertFalse(a.canTick());
                return null;
            });
            server.tick(10);
            owner(() -> {
                assertEquals(origin.y() + 5, a.getY(), 1e-9, "canTick=false: 틱을 건너뛴다");
                a.setCanTick(true);
                return null;
            });
            server.tick(20);
            owner(() -> {
                assertTrue(a.getY() < origin.y() + 5, "다시 틱이 돌면 떨어진다");
                return null;
            });
        } finally {
            owner(() -> { a.remove(); return null; });
        }
    }
}
