package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

/** 짝 카드: 상세 요약(난수 순서·필드·분기)과 받는 틀 분류. */
class LinkG4CardsTest {

    static final class Van {
        int wet;
        Random random = new Random();

        boolean burn(int x) { return x > 25 && random.nextFloat() < 0.5F && wet == 0; }

        double two() { return random.nextDouble() + random.nextFloat(); }
    }

    static Map<String, LinkG4Cards.Detail> details(Class<?> c) throws Exception {
        try (InputStream in = c.getResourceAsStream("/" + c.getName().replace(".", "/") + ".class")) {
            return LinkG4Cards.details(in.readAllBytes());
        }
    }

    @Test
    void detailKeepsRandomOrderFieldsAndBranches() throws Exception {
        var d = details(Van.class);
        LinkG4Cards.Detail burn = d.get("burn(I)Z"), two = d.get("two()D");
        assertNotNull(burn);
        assertEquals(java.util.List.of("nextFloat"), burn.randoms);
        assertEquals(java.util.List.of("nextDouble", "nextFloat"), two.randoms, "난수 호출 순서가 보존된다");
        assertTrue(burn.branches >= 2, "분기 수: " + burn.branches);
        assertTrue(burn.fieldReads.stream().anyMatch(f -> f.endsWith(".wet")), "필드 읽기: " + burn.fieldReads);
        assertTrue(burn.consts.contains(25) && burn.consts.contains(0.5));
    }

    @Test
    void kindsMatchPortSpecTypes() {
        assertEquals("prim", LinkG4Cards.kindOf(Type.INT_TYPE));
        assertEquals("void", LinkG4Cards.kindOf(Type.VOID_TYPE));
        assertEquals("string", LinkG4Cards.kindOf(Type.getObjectType("java/lang/String")));
        assertEquals("random", LinkG4Cards.kindOf(Type.getObjectType("net/minecraft/util/RandomSource")));
        assertEquals("pos", LinkG4Cards.kindOf(Type.getObjectType("net/minecraft/core/BlockPos")));
        assertEquals("level", LinkG4Cards.kindOf(Type.getObjectType("net/minecraft/server/level/ServerLevel")));
        assertNull(LinkG4Cards.kindOf(Type.getObjectType("net/minecraft/world/entity/Entity")), "엔티티 인자는 아직 틀 없음");
        assertNull(LinkG4Cards.kindOf(Type.getType("[I")));
    }
}
