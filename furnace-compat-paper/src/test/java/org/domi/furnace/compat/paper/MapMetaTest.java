package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.inventory.SerializableMeta;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MapMeta;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** MapMeta(Paper CraftMetaMap): 번호·배율(없음/확대/잠금)·색, 직렬화 키(map-id·scaling·display-map-color), 채워진 지도에만 붙는다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MapMetaTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void onlyFilledMapGetsMapMeta() {
        assertInstanceOf(MapMeta.class, new ItemStack(Material.FILLED_MAP).getItemMeta());
        assertFalse(new ItemStack(Material.MAP).getItemMeta() instanceof MapMeta);
        MapMeta withId = (MapMeta) new ItemStack(Material.FILLED_MAP).getItemMeta();
        withId.setMapId(1);
        assertFalse(new ItemStack(Material.PAPER).setItemMeta(withId));
        assertTrue(new ItemStack(Material.FILLED_MAP).setItemMeta(withId));
    }

    @Test
    void emptyMetaHasNothing() {
        MapMeta meta = (MapMeta) new ItemStack(Material.FILLED_MAP).getItemMeta();
        assertFalse(meta.hasMapId());
        assertFalse(meta.hasMapView());
        assertFalse(meta.isScaling());
        assertFalse(meta.hasColor());
        assertNull(meta.getColor());
        assertFalse(meta.hasLocationName());
        assertThrows(IllegalStateException.class, meta::getMapId);
        assertThrows(IllegalStateException.class, meta::getMapView);
        // 아이템 기본 지도 색(바닐라 filled_map 의 기본값)은 정한 값이 아니다 — Paper 는 컴포넌트 패치만 읽는다
        assertTrue(meta.serialize().keySet().stream().noneMatch(k -> k.equals("map-id") || k.equals("scaling") || k.equals("display-map-color")));
        assertEquals("MAP", meta.serialize().get("meta-type"));
    }

    @Test
    void valuesLandOnTheItemComponents() {
        ItemStack stack = new ItemStack(Material.FILLED_MAP);
        MapMeta meta = (MapMeta) stack.getItemMeta();
        meta.setMapId(7);
        meta.setScaling(true);
        meta.setColor(Color.fromRGB(0x123456));
        assertTrue(stack.setItemMeta(meta));
        var furnace = stack.asFurnace();
        assertEquals(7, furnace.get(ItemComponents.MAP_ID));
        assertEquals(0x123456, furnace.get(ItemComponents.MAP_COLOR));
        assertEquals("\"scale\"", furnace.components().get("minecraft:map_post_processing"));

        MapMeta back = (MapMeta) stack.getItemMeta();
        assertTrue(back.hasMapId());
        assertEquals(7, back.getMapId());
        assertTrue(back.isScaling());
        assertEquals(Color.fromRGB(0x123456), back.getColor());
        assertEquals(meta, back);
    }

    @Test
    void lockIsASettingButNotScaling() {
        MapMeta meta = (MapMeta) new ItemStack(Material.FILLED_MAP).getItemMeta();
        meta.setScaling(false);
        assertFalse(meta.isScaling());
        assertEquals(false, meta.serialize().get("scaling"));
        meta.setScaling(true);
        assertEquals(true, meta.serialize().get("scaling"));
    }

    @Test
    void mapViewSetterUsesTheIdAndNullClears() {
        MapMeta meta = (MapMeta) new ItemStack(Material.FILLED_MAP).getItemMeta();
        meta.setMapId(3);
        assertTrue(meta.hasMapView());
        meta.setMapView(null);
        assertFalse(meta.hasMapId());
        meta.setColor(Color.RED);
        meta.setColor(null);
        assertFalse(meta.hasColor());
    }

    @Test
    void cloneIsIndependent() {
        MapMeta meta = (MapMeta) new ItemStack(Material.FILLED_MAP).getItemMeta();
        meta.setMapId(5);
        MapMeta copy = meta.clone();
        copy.setMapId(6);
        assertEquals(5, meta.getMapId());
        assertEquals(6, copy.getMapId());
    }

    @Test
    void serializeUsesPaperKeysAndRoundTripsThroughYaml() throws Exception {
        ItemStack stack = new ItemStack(Material.FILLED_MAP);
        MapMeta meta = (MapMeta) stack.getItemMeta();
        meta.setMapId(11);
        meta.setScaling(true);
        meta.setColor(Color.fromRGB(0x0A0B0C));
        stack.setItemMeta(meta);
        Map<String, Object> ser = stack.getItemMeta().serialize();
        assertEquals("MAP", ser.get("meta-type"));
        assertEquals(11, ser.get("map-id"));
        assertEquals(true, ser.get("scaling"));
        assertEquals(Color.fromRGB(0x0A0B0C), ser.get("display-map-color"));

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("item", stack);
        YamlConfiguration read = new YamlConfiguration();
        read.loadFromString(yaml.saveToString());
        ItemStack again = read.getItemStack("item");
        assertEquals(stack, again);
        MapMeta m = (MapMeta) again.getItemMeta();
        assertEquals(11, m.getMapId());
        assertTrue(m.isScaling());
    }

    @Test
    void paperMapIsReadWithItsKeys() throws Throwable {
        Map<String, Object> paper = new LinkedHashMap<>();
        paper.put("meta-type", "MAP");
        paper.put("map-id", 9);
        paper.put("scaling", false);
        paper.put("display-loc-name", "ignored");
        paper.put("display-map-color", Color.fromRGB(0x112233));
        ItemMeta meta = SerializableMeta.deserialize(paper);
        MapMeta map = assertInstanceOf(MapMeta.class, meta);
        assertEquals(9, map.getMapId());
        assertFalse(map.isScaling());
        assertEquals(Color.fromRGB(0x112233), map.getColor());
        assertTrue(new ItemStack(Material.FILLED_MAP).setItemMeta(meta));
        paper.put("map-id", "x");
        assertThrows(IllegalArgumentException.class, () -> SerializableMeta.deserialize(paper));
    }
}
