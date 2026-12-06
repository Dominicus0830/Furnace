// 엔티티 종류별 바닐라 생성자 고정 값(크기·추적·면역 블록·붙는 점) — entities/type_props_1.21.1.txt(ExportEntityTypeProps) 에서 읽는다. 호환 계층의 EntityType 값.
package org.domi.furnace.server.entity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.GameVersion;

public final class EntityTypeProps {
    private EntityTypeProps() {}

    /** 한 종류의 값. attachments 는 붙는 점 종류(소문자 이름)마다 점 목록 — 점은 {x, y, z}. */
    public record Info(float width, float height, float eyeHeight, boolean fixed, int clientTrackingRange, int updateInterval,
                       float spawnDimensionsScale, List<String> features, List<String> immuneTo, Map<String, List<double[]>> attachments) {}

    private static final Map<String, Info> BY_NAME = load();

    /** "minecraft:zombie" 의 값. 모르는 종류는 null. */
    public static Info of(String typeKey) { return BY_NAME.get(typeKey); }

    private static Map<String, Info> load() {
        Map<String, Info> out = new HashMap<>();
        try (var in = EntityTypeProps.class.getClassLoader().getResourceAsStream("entities/type_props_" + GameVersion.RESOURCE_TAG + ".txt")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.trim().split(" ");
                Map<String, List<double[]>> att = new LinkedHashMap<>();
                if (!p[10].equals("-")) {
                    for (String kind : p[10].split(";")) {
                        int c = kind.indexOf(':');
                        List<double[]> pts = new ArrayList<>();
                        for (String pt : kind.substring(c + 1).split("/")) pts.add(Arrays.stream(pt.split(",")).mapToDouble(Double::parseDouble).toArray());
                        att.put(kind.substring(0, c), List.copyOf(pts));
                    }
                }
                out.put(p[0], new Info(Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3]),
                        Boolean.parseBoolean(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6]), Float.parseFloat(p[7]),
                        List.of(p[8].split(",")), p[9].equals("-") ? List.of() : List.of(p[9].split(",")), Map.copyOf(att)));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return Map.copyOf(out);
    }
}
