package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

/**
 * 설정 파일의 글자가 Paper 와 같은가(따옴표·줄 접기·앵커·주석·키 해석). 정답 yaml-config-paper-1.21.1.txt 는 {@link #scenes()} 를
 * Paper 1.21.1 의 Bukkit API 클래스로 돌려 얻은 것이다(장면마다 "### 이름" 줄 뒤가 정답).
 */
class YamlConfigurationTextTest {

    /** RoseGarden 처럼 {@code yamlDumperOptions} 를 꺼내 줄 접기를 끄고 들여쓰기를 indent 와 같게 바꿔도 저장된다(Paper). */
    @Test
    void pluginChangesToDumperOptionsSurviveSave() throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.set("list", List.of("a", "b"));
        c.set("long", LONG);
        var field = YamlConfiguration.class.getDeclaredField("yamlDumperOptions");
        field.setAccessible(true);
        var dump = (org.yaml.snakeyaml.DumperOptions) field.get(c);
        dump.setIndicatorIndent(2);
        dump.setSplitLines(false);
        String saved = c.saveToString();
        org.junit.jupiter.api.Assertions.assertTrue(saved.contains("long: " + LONG), saved);
        YamlConfiguration again = new YamlConfiguration();
        again.loadFromString(saved);
        org.junit.jupiter.api.Assertions.assertEquals(List.of("a", "b"), again.getStringList("list"));
        org.junit.jupiter.api.Assertions.assertEquals(saved, c.saveToString());
    }

    private static final String LONG = "The quick brown fox jumps over the lazy dog and then it runs away from the angry bear in the forest, again and again.";

    /** 장면 이름 → 저장한 글. Bukkit API 만 쓴다(Paper 에서도 그대로 돈다). */
    static Map<String, String> scenes() throws Exception {
        Map<String, String> out = new LinkedHashMap<>();
        YamlConfiguration c = new YamlConfiguration();
        Vector shared = new Vector(1, 2, 3);
        List<String> sharedList = new ArrayList<>(List.of("a"));
        c.set("long", LONG);
        c.set("quoted", "&c" + LONG + ": '");
        c.set("lines", "a\nb\n");
        c.set("words", List.of("yes", "12", "", " a ", "a: b", "#x", "=="));
        c.set("section-sign", "\u00a7c\ud55c\uae00");
        c.set("bytes", new byte[] {1, 2, 3});
        c.set("ints", new int[] {1, 2});
        c.set("numbers", Arrays.asList((byte) 1, 1.1f, 1e10, 1L << 40, Double.NaN, null));
        c.set("date", new Date(0));
        c.set("same.one", shared);
        c.set("same.two", shared);
        c.set("same.list", Arrays.asList(sharedList, sharedList));
        c.set("nested", new LinkedHashMap<>(Map.of("a.b", Map.of(1, Color.RED))));
        out.put("values", c.saveToString());
        c = new YamlConfiguration();
        c.options().width(30).indent(4);
        c.set("a.b", LONG);
        c.set("a.l", List.of(Map.of("k", 1), List.of(1, 2)));
        out.put("width and indent", c.saveToString());

        c = new YamlConfiguration();
        c.options().setHeader(Arrays.asList("head", null, "", "two")).setFooter(List.of("foot"));
        c.set("s.k", 1);
        c.set("l", List.of(1));
        c.setComments("s", Arrays.asList("one", null, "three"));
        c.setInlineComments("s", List.of("in"));
        c.setInlineComments("s.k", List.of("in k"));
        c.setInlineComments("l", List.of("in l"));
        out.put("comments", c.saveToString());
        YamlConfiguration back = new YamlConfiguration();
        back.loadFromString(c.saveToString());
        out.put("comments again", back.options().getHeader() + "|" + back.getComments("s") + back.getInlineComments("s") + "|" + back.options().getFooter() + "\n" + back.saveToString());

        String keys = "# head\n\n# k\nyes: 1\n1: a\n0x10: 017\ntime: 12:30\nday: 2001-12-14\nbig: 99999999999999999999\nx.y: {z.w: on}\nnone:\nl: &a\n- 1\n# lost\n- 2\nm: *a\nn: &b {q: 1}\no:\n  <<: *b\n  r: 2 # tail\n";
        back = new YamlConfiguration();
        back.loadFromString(keys);
        out.put("read", back.getKeys(true) + "\n" + back.saveToString());
        back = new YamlConfiguration();
        back.options().parseComments(false).pathSeparator('/');
        back.loadFromString(keys);
        out.put("read without comments", back.getKeys(true) + "\n" + back.saveToString());
        for (String bad : new String[] {"hello", "\ta: 1", "a: 'x", "a: 1\n---\nb: 2\n"}) {
            try {
                new YamlConfiguration().loadFromString(bad);
                out.put("bad " + bad, "loaded\n");
            } catch (InvalidConfigurationException e) {
                out.put("bad " + bad, e.getMessage() + "\n");
            }
        }
        return out;
    }

    static String write(Map<String, String> scenes) {
        StringBuilder sb = new StringBuilder();
        scenes.forEach((k, v) -> sb.append("### ").append(k.replace("\n", "\\n").replace("\t", "\\t")).append('\n').append(v));
        return sb.toString();
    }

    @Test
    void textIsTheSameAsPaper() throws Exception {
        String paper;
        try (var in = getClass().getResourceAsStream("/yaml-config-paper-1.21.1.txt")) {
            paper = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertEquals(paper, write(scenes()));
    }
}
