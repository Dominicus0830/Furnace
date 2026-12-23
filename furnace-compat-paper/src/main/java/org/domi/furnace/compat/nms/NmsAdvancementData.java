package org.domi.furnace.compat.nms;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** {@code PlayerAdvancements$Data}·진행 객체와 서버 진행 사이를 Paper 의 코덱(저장 파일 모양)으로 오간다. */
public final class NmsAdvancementData {

    private NmsAdvancementData() {}

    /** DFU JsonOps.INSTANCE — 호환 모듈은 DFU 대역(JsonOps 없음)으로 컴파일하므로 실행 때 붙은 진짜 DFU 에서 읽는다. */
    @SuppressWarnings("unchecked")
    private static DynamicOps<JsonElement> ops() {
        try {
            return (DynamicOps<JsonElement>) Class.forName("com.mojang.serialization.JsonOps", true, NmsAdvancementData.class.getClassLoader())
                    .getField("INSTANCE").get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("DFU JsonOps is not on the class path", e);
        }
    }

    public static <T> T read(Codec<T> codec, org.domi.furnace.api.entity.Player player) {
        String json = player == null ? "{}" : NmsChunks.bridge().advancementsData(player);
        return codec.parse(ops(), JsonParser.parseString(json)).getOrThrow();
    }

    public static <T> T parse(Codec<T> codec, JsonElement json) {
        return codec.parse(ops(), json).getOrThrow();
    }

    public static <T> JsonElement encode(Codec<T> codec, T data) {
        return codec.encodeStart(ops(), data).getOrThrow();
    }

    public static <T> void apply(Codec<T> codec, org.domi.furnace.api.entity.Player player, T data) {
        if (player != null) NmsChunks.bridge().advancementsApply(player, codec.encodeStart(ops(), data).getOrThrow().toString());
    }

    /** 저장 파일의 시각 모양(바닐라 AdvancementProgress 코덱). */
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT);

    /** 과제 하나. 서버를 비추는 진행은 코덱이 읽는 필드가 비어 있으므로 공개 메서드로 읽어 파일 모양을 만든다. */
    public static void apply(org.domi.furnace.api.entity.Player player, AdvancementHolder holder, AdvancementProgress progress) {
        if (player == null) return;
        JsonObject criteria = new JsonObject();
        for (String name : progress.getCompletedCriteria()) {
            criteria.addProperty(name, TIME.format(progress.getCriterion(name).getObtained().atZone(ZoneId.systemDefault())));
        }
        JsonObject one = new JsonObject();
        one.add("criteria", criteria);
        JsonObject root = new JsonObject();
        root.add(holder.id().toString(), one);
        NmsChunks.bridge().advancementsApply(player, root.toString());
    }
}
