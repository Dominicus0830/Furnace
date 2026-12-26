package furnacetools;

import com.mojang.brigadier.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;

/**
 * SNBT 읽기 정답표: 커밋된 표의 첫 열(입력)을 바닐라 {@code TagParser.readValue} 에 넣은 결과를 다시 쓴다.
 * 허용 입력은 {@code 입력 OK Tag.toString 읽은위치}, 거절 입력은 {@code 입력 ERR 오류문구}. 인자: 결과 파일.
 */
public final class ExportSnbtGolden {
    private ExportSnbtGolden() {}

    public static void main(String[] args) throws Exception {
        Vanilla.boot();
        Path source = Vanilla.repo().resolve("furnace-server/src/test/resources/snbt/vanilla-tagparser-" + Vanilla.mc() + ".tsv");
        List<String> out = new ArrayList<>();
        out.add("# Results of vanilla " + Vanilla.mc() + " server jar TagParser.readValue (tools/vanilla-extract snbt-golden). "
                + "Columns: input, OK, Tag.toString, cursor after read | input, ERR, message");
        for (String line : Files.readAllLines(source, StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String input = line.split("\t", -1)[0];
            try {
                StringReader reader = new StringReader(input);
                Tag tag = new TagParser(reader).readValue();
                out.add(input + "\tOK\t" + tag + "\t" + reader.getCursor());
            } catch (Exception e) {
                out.add(input + "\tERR\t" + e.getMessage());
            }
        }
        Files.writeString(Path.of(args[0]), String.join("\n", out) + "\n", StandardCharsets.UTF_8);
    }
}
