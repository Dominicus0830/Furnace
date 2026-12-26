package org.domi.furnace.compat.nms;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.text.SimpleDateFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;

/** 진행 객체와 저장 파일 모양(과제 이름 → 기준·달성) 사이를 Paper 의 읽개·쓰개({@code AdvancementProgress$Serializer})로 오간다. */
public final class NmsAdvancementData {

    private NmsAdvancementData() {}

    /** 저장 파일의 시각 모양(바닐라 CriterionProgress). SimpleDateFormat 은 여러 스레드가 함께 못 써 부를 때마다 만든다. */
    private static SimpleDateFormat time() { return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT); }

    private static final class Lib {
        static final Gson GSON = make();

        private static Gson make() {
            try {
                ClassLoader loader = NmsAdvancementData.class.getClassLoader();
                var progress = Class.forName("net.minecraft.advancements.AdvancementProgress$Serializer", true, loader).getDeclaredConstructor();
                progress.setAccessible(true);
                return new GsonBuilder().registerTypeAdapter(AdvancementProgress.class, progress.newInstance()).setPrettyPrinting().create();
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("PlayerAdvancements", "the full shell AdvancementProgress is not loaded");
            }
        }
    }

    /** 저장 파일의 내용(DataVersion 은 뺀 것)을 파일 차례대로. 바닐라처럼 먼저 이룬 과제가 앞에 온다. */
    public static Map<ResourceLocation, AdvancementProgress> parse(JsonObject json) {
        Map<String, AdvancementProgress> read = Lib.GSON.fromJson(json, new TypeToken<Map<String, AdvancementProgress>>() {}.getType());
        if (read == null) throw new JsonParseException("Found null for advancements");
        Map<ResourceLocation, AdvancementProgress> out = new LinkedHashMap<>();
        read.entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(e -> out.put(new ResourceLocation(e.getKey()), e.getValue()));
        return out;
    }

    public static JsonObject encode(Map<ResourceLocation, AdvancementProgress> progress) {
        JsonObject out = new JsonObject();
        progress.forEach((id, one) -> out.add(id.toString(), Lib.GSON.toJsonTree(one, AdvancementProgress.class)));
        return out;
    }

    /** 과제 하나를 서버 진행에 넣는다. 서버를 비추는 진행은 필드가 비어 있으므로 공개 메서드로 읽어 파일 모양을 만든다. */
    public static void apply(org.domi.furnace.api.entity.Player player, Advancement advancement, AdvancementProgress progress) {
        if (player == null) return;
        JsonObject criteria = new JsonObject();
        SimpleDateFormat time = time();
        for (String name : progress.getCompletedCriteria()) criteria.addProperty(name, time.format(progress.getCriterion(name).getObtained()));
        JsonObject one = new JsonObject();
        one.add("criteria", criteria);
        JsonObject root = new JsonObject();
        root.add(advancement.getId().toString(), one);
        NmsChunks.bridge().advancementsApply(player, root.toString());
    }
}
