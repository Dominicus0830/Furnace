package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 표시 엔티티(블록·아이템·글자)와 상호작용 엔티티 Paper 멤버 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityDisplayMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("DispMem");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @SuppressWarnings("unchecked")
    <T extends Entity> T spawn(EntityType type) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
    }

    @Test
    void displayCommon() {
        BlockDisplay d = spawn(EntityType.BLOCK_DISPLAY);
        try {
            owner(() -> {
                var tr = new org.bukkit.util.Transformation(new org.joml.Vector3f(1, 2, 3), new org.joml.Quaternionf(0, 0, 0, 1), new org.joml.Vector3f(2, 2, 2), new org.joml.Quaternionf(0, 0, 0, 1));
                d.setTransformation(tr);
                var got = d.getTransformation();
                assertEquals(new org.joml.Vector3f(1, 2, 3), got.getTranslation());
                assertEquals(new org.joml.Vector3f(2, 2, 2), got.getScale());
                assertThrows(IllegalArgumentException.class, () -> d.setTransformation(null));
                d.setTransformationMatrix(new org.joml.Matrix4f().translation(5, 6, 7).scale(3));
                assertEquals(5.0F, d.getTransformation().getTranslation().x, 1e-4);
                assertEquals(3.0F, d.getTransformation().getScale().y, 1e-4);
                assertEquals(0, d.getInterpolationDuration());
                d.setInterpolationDuration(20);
                assertEquals(20, d.getInterpolationDuration());
                d.setInterpolationDelay(4);
                assertEquals(4, d.getInterpolationDelay());
                assertEquals(0, d.getTeleportDuration());
                d.setTeleportDuration(10);
                assertEquals(10, d.getTeleportDuration());
                assertThrows(IllegalArgumentException.class, () -> d.setTeleportDuration(60));
                assertEquals(1.0F, d.getViewRange());
                d.setViewRange(2.5F);
                assertEquals(2.5F, d.getViewRange());
                d.setShadowRadius(1.5F);
                assertEquals(1.5F, d.getShadowRadius());
                d.setShadowStrength(0.5F);
                assertEquals(0.5F, d.getShadowStrength());
                d.setDisplayWidth(2.0F);
                d.setDisplayHeight(3.0F);
                assertEquals(2.0F, d.getDisplayWidth());
                assertEquals(3.0F, d.getDisplayHeight());
                assertEquals(Display.Billboard.FIXED, d.getBillboard());
                d.setBillboard(Display.Billboard.CENTER);
                assertEquals(Display.Billboard.CENTER, d.getBillboard());
                assertThrows(IllegalArgumentException.class, () -> d.setBillboard(null));
                assertNull(d.getBrightness());
                d.setBrightness(new Display.Brightness(7, 12));
                assertEquals(7, d.getBrightness().getBlockLight());
                assertEquals(12, d.getBrightness().getSkyLight());
                d.setBrightness(null);
                assertNull(d.getBrightness());
                assertEquals(org.bukkit.Color.fromARGB(-1), d.getGlowColorOverride());
                d.setGlowColorOverride(org.bukkit.Color.fromARGB(255, 10, 20, 30));
                assertEquals(org.bukkit.Color.fromARGB(255, 10, 20, 30), d.getGlowColorOverride());
                d.setBlock(Material.GOLD_BLOCK.createBlockData());
                assertEquals(Material.GOLD_BLOCK, d.getBlock().getMaterial());
                assertThrows(IllegalArgumentException.class, () -> d.setBlock(null));
                return null;
            });
        } finally {
            owner(() -> { d.remove(); return null; });
        }
    }

    @Test
    void itemAndTextDisplay() {
        ItemDisplay id = spawn(EntityType.ITEM_DISPLAY);
        TextDisplay td = spawn(EntityType.TEXT_DISPLAY);
        try {
            owner(() -> {
                assertEquals(Material.AIR, id.getItemStack().getType());
                id.setItemStack(new org.bukkit.inventory.ItemStack(Material.DIAMOND, 2));
                assertEquals(Material.DIAMOND, id.getItemStack().getType());
                assertEquals(ItemDisplay.ItemDisplayTransform.NONE, id.getItemDisplayTransform());
                id.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
                assertEquals(ItemDisplay.ItemDisplayTransform.GUI, id.getItemDisplayTransform());
                assertThrows(IllegalArgumentException.class, () -> id.setItemDisplayTransform(null));

                td.setText("§aHello\nWorld");
                assertEquals("§aHello\nWorld", td.getText());
                td.text(net.kyori.adventure.text.Component.text("Hi"));
                assertEquals(net.kyori.adventure.text.Component.text("Hi"), td.text());
                assertEquals(200, td.getLineWidth());
                td.setLineWidth(80);
                assertEquals(80, td.getLineWidth());
                assertEquals(org.bukkit.Color.fromARGB(0x40000000), td.getBackgroundColor());
                td.setBackgroundColor(null);
                assertNull(td.getBackgroundColor());
                td.setBackgroundColor(org.bukkit.Color.fromARGB(128, 1, 2, 3));
                assertEquals(org.bukkit.Color.fromARGB(128, 1, 2, 3), td.getBackgroundColor());
                assertEquals((byte) -1, td.getTextOpacity());
                td.setTextOpacity((byte) 100);
                assertEquals((byte) 100, td.getTextOpacity());
                assertFalse(td.isShadowed());
                td.setShadowed(true);
                assertTrue(td.isShadowed());
                td.setSeeThrough(true);
                assertTrue(td.isSeeThrough());
                td.setDefaultBackground(true);
                assertTrue(td.isDefaultBackground());
                assertEquals(TextDisplay.TextAlignment.CENTER, td.getAlignment());
                td.setAlignment(TextDisplay.TextAlignment.LEFT);
                assertEquals(TextDisplay.TextAlignment.LEFT, td.getAlignment());
                td.setAlignment(TextDisplay.TextAlignment.RIGHT);
                assertEquals(TextDisplay.TextAlignment.RIGHT, td.getAlignment());
                assertTrue(td.isShadowed());   // 정렬이 다른 서식 비트를 건드리지 않는다
                assertThrows(IllegalArgumentException.class, () -> td.setAlignment(null));
                return null;
            });
        } finally {
            owner(() -> { id.remove(); td.remove(); return null; });
        }
    }

    @Test
    void interaction() {
        Interaction ia = spawn(EntityType.INTERACTION);
        try {
            owner(() -> {
                assertEquals(1.0F, ia.getInteractionWidth());
                ia.setInteractionWidth(2.5F);
                assertEquals(2.5F, ia.getInteractionWidth());
                ia.setInteractionHeight(0.5F);
                assertEquals(0.5F, ia.getInteractionHeight());
                assertFalse(ia.isResponsive());
                ia.setResponsive(true);
                assertTrue(ia.isResponsive());
                assertNull(ia.getLastAttack());
                assertNull(ia.getLastInteraction());
                return null;
            });
        } finally {
            owner(() -> { ia.remove(); return null; });
        }
    }
}
