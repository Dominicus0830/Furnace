// 바닐라 데이터(로컬 tools/vanilla-data/server-1.21.3)로 만든 조합법 순서·표시 정보·update_recipes 가 바닐라 1.21.3 과 같은지.
// 기대값: 바닐라 RecipeManager 를 띄워 아래 text 와 같은 꼴(set 줄, stonecutter 본문, display 줄, recipe 줄)로 뽑은 것의 SHA-256.
package org.domi.furnace.server.recipe;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import org.domi.furnace.server.data.PackRepository;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.ResourceManager;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.net.registry.TagSet;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class VanillaRecipesTest {

    static final String VANILLA_RECIPES_SHA256 = "1844041f54571536a214a984eaa0307bd984552f90e5f41c2822004f5144b2be";

    @Test
    void recipeDisplaysAndUpdateRecipesMatchVanilla() throws Exception {
        Path root = Path.of("../tools/vanilla-data/server-" + GameVersion.MINECRAFT);
        Assumptions.assumeTrue(Files.isDirectory(root.resolve("data/minecraft/recipe")), "로컬 바닐라 데이터 없음");
        PackRepository repo = new PackRepository(root, null);
        repo.reload();
        repo.setSelected(List.of("vanilla"));
        TagRegistries regs = new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
        try (ResourceManager rm = repo.openResourceManager()) {
            TagSet tags = TagSet.of(regs.loadAll(rm));
            RecipeContext ctx = new RecipeContext() {
                public Integer itemId(ResourceId item) { return regs.id("minecraft:item", item); }
                public int[] itemTag(ResourceId tag) { return tags.ids("minecraft:item", tag.toString()); }
                public int serializerId(String type) { return RecipeManager.serializerIndex(type); }
            };
            RecipeManager m = RecipeManager.load(rm, ctx);
            assertEquals(1337, m.size());
            String text = dump(m, ctx);
            String dump = System.getProperty("furnace.recipeDump");
            if (dump != null) Files.writeString(Path.of(dump), text);
            assertEquals(VANILLA_RECIPES_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes())));
        }
    }

    private static String dump(RecipeManager m, RecipeContext ctx) {
        StringBuilder out = new StringBuilder();
        ByteBuf body = Unpooled.wrappedBuffer(m.networkBody());
        var sets = new TreeMap<String, String>();
        for (int n = Types.readVarInt(body); n > 0; n--) {
            String key = Types.readString(body, 32767);
            int[] ids = new int[Types.readVarInt(body)];
            for (int i = 0; i < ids.length; i++) ids[i] = Types.readVarInt(body);
            Arrays.sort(ids);
            sets.put(key, Arrays.toString(ids));
        }
        sets.forEach((k, v) -> out.append("set ").append(k).append(' ').append(v).append('\n'));
        out.append("stonecutter ").append(ByteBufUtil.hexDump(body)).append('\n');
        for (var d : m.displays()) {
            ByteBuf b = Unpooled.buffer();
            d.write(b, ctx);
            out.append("display ").append(d.recipe()).append(' ').append(d.showNotification()).append(' ').append(ByteBufUtil.hexDump(b)).append('\n');
        }
        for (ResourceId id : m.ids()) out.append("recipe ").append(id).append('\n');
        return out.toString();
    }

    @Test
    void shapedPatternShrinksLikeVanilla() {
        assertArrayEquals(new String[] {"#", "#"}, Recipe.Shaped.shrink(List.of("  ", " #", " #")));
        assertArrayEquals(new String[] {"# #", "###"}, Recipe.Shaped.shrink(List.of("# #", "###", "   ")));
        assertArrayEquals(new String[0], Recipe.Shaped.shrink(List.of("   ", "   ")));
    }
}
