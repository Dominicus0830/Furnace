// 레지스트리 늦은 쓰기 다리(호환 계층 전용, 불안정). Paper 에서 플러그인이 MappedRegistry 얼림을 풀고 바이옴을 넣거나
// WritableRegistry#bindTags 로 바이옴 태그를 다시 묶는 길(Terra 등)을 옮길 때 쓴다. 일반 플러그인은 GAME_REGISTRIES 훅(W2)을 쓴다.
package org.domi.furnace.api.internal;

import java.util.List;
import java.util.Map;
import org.domi.furnace.api.worldgen.BiomeDefinition;

public interface RegistryInternals {

    /** 지금 늦은 등록을 받는가(첫 플레이어가 레지스트리를 받기 전까지). */
    boolean lateRegistrationOpen();

    /**
     * 바이옴을 목록 끝에 붙이고 번호를 돌려준다(바닐라 MappedRegistry#register 와 같은 번호). 이미 있으면 IllegalArgumentException,
     * 닫혔으면 {@code IllegalStateException("Registry is already frozen …")}. owner 는 꺼질 때 상태를 걷을 플러그인 이름.
     */
    int registerBiome(String owner, String key, BiomeDefinition definition);

    /** 그 바이옴의 정의(플러그인 바이옴이 먼저, 없으면 바닐라 데이터 — 소리·음악·입자·스폰 포함). 모르는 키는 null. */
    BiomeDefinition biomeDefinition(String key);

    /**
     * 플러그인이 NMS 레지스트리에 넣은 마법 부여를 서버에도 알린다(바닐라 39종 뒤에 등록 순서, 같은 이름이면 바꾼다). 바닐라처럼 서버를 끌 때까지 남는다.
     */
    default void addEnchantment(CustomEnchantment enchantment) { throw new UnsupportedOperationException("addEnchantment"); }

    /** 바이옴 이름 목록(번호 순, 늦게 붙은 것까지 — 들고 있으면 나중 것도 보이는 살아 있는 목록). */
    List<String> biomes();

    /** 바이옴 태그 전부(태그 이름 → 구성원, 늦은 변경 반영). 태그 이름은 '#' 없이 네임스페이스 포함. */
    Map<String, List<String>> biomeTags();

    /** 바이옴 태그 구성원을 바꾼다(지금과의 차이만 적용). 없는 태그는 새로 만든다. 늦은 등록 창과 무관하게 받는다. */
    void setBiomeTag(String tag, List<String> members);

    /**
     * 지금 걸린 데이터 팩에서 그 폴더(예: {@code loot_table}·{@code predicate}·{@code item_modifier})의 {@code .json} 글 전부. 열쇠는 파일 id
     * ({@code minecraft:blocks/stone}), id 순. 바닐라 {@code SimpleJsonResourceReloadListener.scanDirectory} 가 읽는 파일과 같다(가장 위 팩의 것).
     * 같은 리로드 안에서는 같은 지도 객체를 돌려주므로 호출하는 쪽은 객체가 바뀌었는지로 리로드를 안다. 서버·데이터 팩이 없으면 빈 지도.
     */
    default Map<String, String> dataPackJson(String directory) { throw new UnsupportedOperationException("dataPackJson"); }
}
