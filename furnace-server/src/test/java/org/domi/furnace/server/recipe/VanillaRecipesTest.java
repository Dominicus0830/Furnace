// 바닐라 데이터(로컬 tools/vanilla-data/server-1.20.1)로 만든 update_recipes 의 레시피 조각이 바닐라 1.20.1 서버가 보낸 것과
// 바이트 단위로 같은지. 바닐라는 레시피를 HashSet 순서(실행마다 다름)로 보내므로 조각을 id 순으로 정렬해 SHA-256 을 견준다.
// 기대값은 바닐라 서버에 접속해 캡처한 본문에서 뽑았다.
package org.domi.furnace.server.recipe;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.domi.furnace.server.data.ResourceId;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import java.util.List;
import org.domi.furnace.server.net.io.Types;

class VanillaRecipesTest {

    static final String VANILLA_SORTED_RECIPES_SHA256 = "e3ff7e9386a8daac7d3c0234095105714c852e9f46606aa279a83dc493bd1612";
    static final int VANILLA_BODY_BYTES = 136056;

    @Test
    void updateRecipesMatchesVanillaServerBytes() throws Exception {
        Path root = Path.of("../tools/vanilla-data/server-" + GameVersion.MINECRAFT);
        Assumptions.assumeTrue(Files.isDirectory(root.resolve("data/minecraft/recipes")), "로컬 바닐라 데이터 없음");
        RecipeManager m = TestRecipes.manager();
        assertEquals(1174, m.size());
        String dump = System.getProperty("furnace.recipeDump");
        if (dump != null) Files.write(Path.of(dump), m.networkBody());
        // 본문 = 레시피 수 + 조각들. 조각 = 직렬화기 이름, id, 내용
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        int bytes = 0;
        for (ResourceId id : m.ids().stream().sorted(java.util.Comparator.comparing(ResourceId::toString)).toList()) {
            var buf = io.netty.buffer.Unpooled.buffer();
            Types.writeString(buf, m.recipe(id).type());
            Types.writeString(buf, id.toString());
            m.recipe(id).encode(buf, m.context());
            byte[] piece = new byte[buf.readableBytes()];
            buf.readBytes(piece);
            buf.release();
            digest.update(piece);
            bytes += piece.length;
        }
        assertEquals(VANILLA_BODY_BYTES, bytes + 2, "레시피 수(VarInt 2바이트)를 더한 본문 길이");
        assertEquals(VANILLA_BODY_BYTES, m.networkBody().length);
        assertEquals(VANILLA_SORTED_RECIPES_SHA256, HexFormat.of().formatHex(digest.digest()));
    }

    @Test
    void shapedPatternShrinksLikeVanilla() {
        assertArrayEquals(new String[] {"#", "#"}, Recipe.Shaped.shrink(List.of("  ", " #", " #")));
        assertArrayEquals(new String[] {"# #", "###"}, Recipe.Shaped.shrink(List.of("# #", "###", "   ")));
        assertArrayEquals(new String[0], Recipe.Shaped.shrink(List.of("   ", "   ")));
    }
}
