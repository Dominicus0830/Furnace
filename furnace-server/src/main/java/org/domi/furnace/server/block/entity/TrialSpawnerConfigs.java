// 바닐라 TRIAL_SPAWNER_CONFIG 레지스트리(1.21.2~, 데이터 팩 trial_spawner/*.json): 시련 생성기의 normal_config·ominous_config 는 이 이름을 적거나 구성을 바로 적는다.
// 바닐라 레지스트리처럼 서버를 켤 때 한 번 읽는다(/reload 로 바뀌지 않는다).
package org.domi.furnace.server.block.entity;

import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.JsonNbt;
import org.domi.furnace.server.data.ResourceManager;

@VanillaPort("net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfigs")
public final class TrialSpawnerConfigs {

    private TrialSpawnerConfigs() {}

    private static final String DIR = "trial_spawner/", EXT = ".json";
    private static volatile Map<String, TrialSpawnerConfig> configs = Map.of();

    public static void install(ResourceManager rm) {
        Map<String, TrialSpawnerConfig> out = new LinkedHashMap<>();   // 자원 id 순(바닐라 등록 순서)
        for (var e : rm.listResources("trial_spawner", id -> id.path().endsWith(EXT)).entrySet()) {
            String path = e.getKey().path();
            String name = e.getKey().namespace() + ":" + path.substring(DIR.length(), path.length() - EXT.length());
            try (InputStream in = e.getValue().open().get()) {
                out.put(name, TrialSpawnerConfig.load(JsonNbt.compound(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject())));
            } catch (java.io.IOException | RuntimeException ex) {
                throw new IllegalStateException("Failed to parse " + e.getKey() + " from pack: " + ex.getMessage(), ex);
            }
        }
        install(out);
    }

    /** 시험·도구용: 직접 설치. */
    static void install(Map<String, TrialSpawnerConfig> entries) { configs = Collections.unmodifiableMap(new LinkedHashMap<>(entries)); }

    /** 모든 구성 이름, 등록 순서대로. */
    public static List<String> ids() { return List.copyOf(configs.keySet()); }

    /** 그 이름의 구성, 없으면 null. */
    public static TrialSpawnerConfig get(String id) {
        String n = BaseSpawner.normalizeId(id);
        return n == null ? null : configs.get(n);
    }
}
