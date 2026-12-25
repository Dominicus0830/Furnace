// 그림 변종 정의 ↔ 데이터 팩 JSON 꼴.
package org.domi.furnace.server.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.domi.furnace.api.registry.PaintingVariant;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;

public final class PaintingVariantCodec {

    private PaintingVariantCodec() {}

    public static JsonObject json(PaintingVariant v) {
        JsonObject o = new JsonObject();
        o.addProperty("asset_id", ResourceId.parse(v.assetId()).toString());
        o.addProperty("height", v.height());
        o.addProperty("width", v.width());
        if (v.title() != null) o.add("title", JsonParser.parseString(v.title().toJson()));
        if (v.author() != null) o.add("author", JsonParser.parseString(v.author().toJson()));
        return o;
    }

    public static PaintingVariant definition(JsonObject o) {
        return new PaintingVariant(o.get("width").getAsInt(), o.get("height").getAsInt(), ResourceId.parse(o.get("asset_id").getAsString()).toString(),
                o.has("title") ? JsonTextSerializer.json().deserialize(o.get("title").toString()) : null,
                o.has("author") ? JsonTextSerializer.json().deserialize(o.get("author").toString()) : null);
    }
}
