// 조각 단위 데이터 픽서(T-199): 같은 고침 표를 블록 이름·상태·아이템 이름·아이템 칸에 하나씩 적용했을 때, 구조물 템플릿 전체를 고친 것과 같은 결과가 나오는지.
// FAWE 의 LegacyMapper 가 legacy.json 의 1.13.2(1631) 이름을 올리는 길이다. 기대값은 StructureDataFixerTest 가 이미 확인한 단계 표(바닐라 1.21.1 DataFixers)를 따른다.
package org.domi.furnace.server.datafix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DataFixerPiecesTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static NbtCompound nbt(String snbt) { return (NbtCompound) Snbt.parse(snbt); }

    @Test
    void blockNamesFrom1631() {
        // FAWE LegacyMapper 가 "Unknown block" 으로 적던 이름들(1.13.2 → 1.21.1)
        assertEquals("minecraft:short_grass", StructureDataFixer.fixBlockName("minecraft:grass", 1631));
        assertEquals("minecraft:oak_sign", StructureDataFixer.fixBlockName("minecraft:sign", 1631));
        assertEquals("minecraft:oak_wall_sign", StructureDataFixer.fixBlockName("minecraft:wall_sign", 1631));
        assertEquals("minecraft:dirt_path", StructureDataFixer.fixBlockName("minecraft:grass_path", 1631));
        // 이름공간이 없어도 붙여서 본다
        assertEquals("minecraft:short_grass", StructureDataFixer.fixBlockName("grass", 1631));
        // 이미 새 이름이면 그대로, 같은 판·밖의 판이면 아무것도 안 한다
        assertEquals("minecraft:stone", StructureDataFixer.fixBlockName("minecraft:stone", 1631));
        assertEquals("minecraft:grass", StructureDataFixer.fixBlockName("minecraft:grass", org.domi.furnace.api.GameVersion.DATA_VERSION));
        assertEquals("minecraft:grass", StructureDataFixer.fixBlockName("minecraft:grass", 1451));
        assertEquals("minecraft:grass", StructureDataFixer.fixBlockName("minecraft:grass", 4000));
        // grass(3692) 보다 새 판의 데이터는 grass 를 그대로 둔다(그때는 이미 풀 블록이 아니라 grass_block 이다)
        assertEquals("minecraft:grass", StructureDataFixer.fixBlockName("minecraft:grass", 3692));
    }

    @Test
    void itemNamesFrom1631() {
        assertEquals("minecraft:oak_sign", StructureDataFixer.fixItemName("minecraft:sign", 1631));
        assertEquals("minecraft:red_dye", StructureDataFixer.fixItemName("minecraft:rose_red", 1631));
        assertEquals("minecraft:green_dye", StructureDataFixer.fixItemName("minecraft:cactus_green", 1631));
        assertEquals("minecraft:yellow_dye", StructureDataFixer.fixItemName("minecraft:dandelion_yellow", 1631));
        assertEquals("minecraft:short_grass", StructureDataFixer.fixItemName("minecraft:grass", 1631));
        assertEquals("minecraft:stone", StructureDataFixer.fixItemName("minecraft:stone", 1631));
        assertEquals("minecraft:rose_red", StructureDataFixer.fixItemName("minecraft:rose_red", org.domi.furnace.api.GameVersion.DATA_VERSION));
    }

    @Test
    void blockStateKeepsPropertiesAndFixesWallSides() {
        NbtCompound sign = StructureDataFixer.fixBlockState(nbt("{Name:\"minecraft:sign\",Properties:{rotation:\"7\",waterlogged:\"false\"}}"), 1631);
        assertEquals("minecraft:oak_sign", sign.getString("Name"));
        assertEquals("7", ((NbtCompound) sign.tags().get("Properties")).getString("rotation"));
        // 담장(2503): 옛 true/false → low/none
        NbtCompound wall = StructureDataFixer.fixBlockState(nbt("{Name:\"minecraft:cobblestone_wall\",Properties:{east:\"true\",north:\"false\",south:\"false\",up:\"true\",waterlogged:\"false\",west:\"false\"}}"), 1631);
        NbtCompound p = (NbtCompound) wall.tags().get("Properties");
        assertEquals("low", p.getString("east"));
        assertEquals("none", p.getString("north"));
        assertEquals("true", p.getString("up"));
    }

    @Test
    void itemStackAndBlockEntityPieces() {
        // 1631 의 아이템은 tag 시대 꼴 — 이름이 바뀌고 Count 가 count 로(컴포넌트화)
        NbtCompound it = StructureDataFixer.fixItem(nbt("{id:\"minecraft:rose_red\",Count:3b,Damage:0s}"), 1631);
        assertEquals("minecraft:red_dye", it.getString("id"));
        assertEquals(3, it.getInt("count"));
        // 표지판 블록 엔티티(3439): 앞뒤 글 꼴로
        NbtCompound be = StructureDataFixer.fixBlockEntityPiece(nbt("{id:\"minecraft:sign\",Text1:'{\"text\":\"a\"}',Text2:'',Text3:'',Text4:'',x:1,y:2,z:3}"), 1631);
        assertEquals("minecraft:sign", be.getString("id"));
        assertEquals(true, be.tags().get("front_text") instanceof NbtCompound);
    }

    /** 1.21.3(4082) 화로의 시간 칸 이름은 1.21.4 이름으로 올라간다(바닐라 FurnaceBlockEntity 변환). */
    @Test
    void furnaceTimesFrom1213AreRenamed() {
        NbtCompound be = StructureDataFixer.fixBlockEntityPiece(nbt("{id:\"minecraft:furnace\",BurnTime:1500s,CookTime:40s,CookTimeTotal:200s,x:1,y:2,z:3}"), 4082);
        assertEquals(1500, be.getInt("lit_time_remaining"));
        assertEquals(1500, be.getInt("lit_total_time"));
        assertEquals(40, be.getInt("cooking_time_spent"));
        assertEquals(200, be.getInt("cooking_total_time"));
        assertEquals(false, be.tags().containsKey("BurnTime"));
    }

    @Test
    void sameOrUnsupportedVersionReturnsTheInput() {
        NbtCompound st = nbt("{Name:\"minecraft:grass\"}");
        assertSame(st, StructureDataFixer.fixBlockState(st, org.domi.furnace.api.GameVersion.DATA_VERSION));
        assertSame(st, StructureDataFixer.fixBlockState(st, 1000));
    }

    /** 손 표가 끝나는 1.21.1(3955) 뒤의 고침(배 종류 나누기·속성 이름·자물쇠·불에 안 타는 아이템)도 조각마다 이어진다. */
    @Test
    void piecesFrom1211GetTheLaterFixes() {
        assertEquals("minecraft:spruce_boat", StructureDataFixer.fixEntityPiece(nbt("{id:\"minecraft:boat\",Type:\"spruce\"}"), 3955).getString("id"));
        NbtCompound zombie = StructureDataFixer.fixEntityPiece(nbt("{id:\"minecraft:zombie\",attributes:[{id:\"minecraft:generic.max_health\",base:30.0d}]}"), 3955);
        assertEquals("minecraft:max_health", ((NbtCompound) ((org.domi.furnace.server.net.io.nbt.NbtList) zombie.tags().get("attributes")).items().get(0)).getString("id"));

        NbtCompound chest = StructureDataFixer.fixBlockEntityPiece(nbt("{id:\"minecraft:chest\",Lock:\"key\",Items:[{Slot:0b,id:\"minecraft:stick\",count:1,components:{\"minecraft:fire_resistant\":{}}}]}"), 3955);
        assertEquals(false, chest.tags().containsKey("Lock"));
        assertEquals(true, chest.tags().get("lock") instanceof NbtCompound);
        NbtCompound inner = (NbtCompound) ((org.domi.furnace.server.net.io.nbt.NbtList) chest.tags().get("Items")).items().get(0);
        assertEquals(Snbt.write(nbt("{\"minecraft:damage_resistant\":{types:\"#minecraft:is_fire\"}}")), Snbt.write((NbtCompound) inner.tags().get("components")));

        // 손 표를 거친 옛 데이터도 끝까지 올라간다: 1.13.2 배
        assertEquals("minecraft:birch_boat", StructureDataFixer.fixEntityPiece(nbt("{id:\"minecraft:boat\",Type:\"birch\"}"), 1631).getString("id"));
        assertEquals("minecraft:stone", StructureDataFixer.fixBlockName("minecraft:stone", 3955));
        assertEquals("minecraft:stick", StructureDataFixer.fixItemName("minecraft:stick", 3955));
    }
}
