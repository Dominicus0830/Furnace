// 바닐라 1.21.8 StrictJsonParser: 데이터 팩 파일은 엄격한 JSON 으로 읽는다(주석·홑따옴표·따옴표 없는 이름·NaN·뒤에 남는 글은 거절).
package org.domi.furnace.server.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonIOException;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.MalformedJsonException;
import java.io.IOException;
import java.io.Reader;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.util.StrictJsonParser")
public final class StrictJson {

    private StrictJson() {}

    public static JsonElement parse(Reader in) {
        try {
            JsonReader reader = new JsonReader(in);
            reader.setStrictness(Strictness.STRICT);
            JsonElement e = JsonParser.parseReader(reader);
            if (!e.isJsonNull() && reader.peek() != JsonToken.END_DOCUMENT) throw new JsonSyntaxException("Did not consume the entire document.");
            return e;
        } catch (NumberFormatException | MalformedJsonException ex) {
            throw new JsonSyntaxException(ex);
        } catch (IOException ex) {
            throw new JsonIOException(ex);
        }
    }
}
