package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.domi.furnace.api.worldgen.DimensionTypeDefinition;
import org.junit.jupiter.api.Test;

/** 바닐라 내장 차원 타입의 ambient_light(오버월드 0, 네더 0.1, 엔드 0)와 플러그인 정의 값이 서버 값까지 오는가. */
class DimensionAmbientLightTest {

    @Test
    void vanillaTypesCarryTheirBuiltInValue() {
        assertEquals(0.0F, DimensionType.OVERWORLD.ambientLight());
        assertEquals(0.1F, DimensionType.NETHER.ambientLight());
        assertEquals(0.0F, DimensionType.END.ambientLight());
        assertEquals(0.0F, DimensionType.vanillaType("minecraft:overworld_caves").ambientLight());
        assertEquals(0.1F, DimensionType.NETHER.forLevel("x:y", DimensionType.NETHER.gen()).ambientLight());
    }

    @Test
    void pluginDefinedValueReachesTheServerType() {
        var def = DimensionTypeDefinition.overworld().ambientLight(0.5F).build();
        assertEquals(0.5F, DimensionType.fromDefinition("a:b", "a:t", def, DimensionType.OVERWORLD.gen()).ambientLight());
    }
}
