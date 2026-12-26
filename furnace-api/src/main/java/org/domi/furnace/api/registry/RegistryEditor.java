// 레지스트리·태그를 읽는 동안 형식 어댑터(Paper 호환 계층)가 끼어드는 자리. PluginFormat.registryEditor() 로 받는다.
// 서버는 데이터를 읽을 때(시작·/reload) 관심 있는 레지스트리마다 물어보고, 있으면 아래 걸이를 부른다. 걸이는 읽는 스레드에서 부른다.
//
//  태그: 팩들의 태그 파일을 쌓은 직후(preFlatten, 중첩 태그를 풀기 전)와 풀어서 원소 목록이 된 직후(postFlatten)에 한 번씩.
//  마법부여: 항목마다 한 번(바닐라·데이터 팩·플러그인 모두), 다 읽은 뒤 레지스트리를 고정하기 전에 freeze 한 번(여기서 항목을 더한다).
package org.domi.furnace.api.registry;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public interface RegistryEditor {

    /** 태그 파일의 항목 하나. tag 면 id 는 다른 태그, 아니면 원소. required=false 면 없어도 태그는 실린다. source 는 어디서 왔는지(로그용). */
    record TagEntryRef(String id, boolean tag, boolean required, String source) {}

    /** 이 레지스트리(minecraft:block 등)의 태그를 고치는 처리기가 있는가. 없으면 서버는 아래 태그 걸이를 부르지 않는다. */
    default boolean wantsTags(String registry) { return false; }

    /**
     * 풀기 전의 태그(태그 id → 항목 목록, 쌓은 순서)를 받아 고쳐 돌려준다. 돌려준 지도가 그대로 쓰인다(받은 지도는 고쳐도 된다).
     *
     * @param initial 서버 시작 때 처음 읽는가(아니면 /reload)
     */
    default Map<String, List<TagEntryRef>> preFlatten(String registry, boolean initial, Map<String, List<TagEntryRef>> tags) { return tags; }

    /**
     * 풀어서 원소만 남은 태그(태그 id → 원소 id, 첫 등장 순)를 받아 고쳐 돌려준다.
     *
     * @param exists 그 레지스트리에 있는 원소 id 인가
     */
    default Map<String, List<String>> postFlatten(String registry, boolean initial, Map<String, List<String>> tags, Predicate<String> exists) { return tags; }

    /** 마법부여(minecraft:enchantment) 항목 사건을 받는 처리기가 있는가(항목 추가·고정 둘 다). */
    default boolean wantsEnchantments() { return false; }

    /** 마법부여 항목 하나를 더하는 중이다. 돌려준 정의가 다르면 그것으로 바꾼다(효과는 그대로 둔다). */
    default EnchantmentDefinition enchantmentAdded(String key, EnchantmentDefinition definition) { return definition; }

    /** 고정하기 전 한 번. 항목을 더하려면 adder 를 쓴다(더한 항목에도 enchantmentAdded 가 불린다). */
    default void enchantmentsFreeze(EnchantmentAdder adder) {}

    /** 그림 변종(minecraft:painting_variant) 항목 사건을 받는 처리기가 있는가. */
    default boolean wantsPaintingVariants() { return false; }

    /** 그림 변종 하나를 더하는 중이다. 돌려준 정의가 다르면 그것으로 바꾼다. */
    default PaintingVariant paintingVariantAdded(String key, PaintingVariant variant) { return variant; }

    /** 고정하기 전 한 번. 항목을 더하려면 adder 를 쓴다(더한 항목에도 paintingVariantAdded 가 불린다). */
    default void paintingVariantsFreeze(PaintingVariantAdder adder) {}

    /** 현수막 무늬(minecraft:banner_pattern) 항목 사건을 받는 처리기가 있는가. */
    default boolean wantsBannerPatterns() { return false; }

    default BannerPatternDefinition bannerPatternAdded(String key, BannerPatternDefinition pattern) { return pattern; }

    default void bannerPatternsFreeze(Adder<BannerPatternDefinition> adder) {}

    /** 피해 종류(minecraft:damage_type) 항목 사건을 받는 처리기가 있는가. */
    default boolean wantsDamageTypes() { return false; }

    default DamageTypeDefinition damageTypeAdded(String key, DamageTypeDefinition type) { return type; }

    default void damageTypesFreeze(Adder<DamageTypeDefinition> adder) {}

    /** 고정 단계에서 항목을 더하는 손잡이. 약속은 {@link EnchantmentAdder} 와 같다. */
    interface Adder<D> {
        void add(String key, D definition);

        boolean contains(String key);

        /** 지금까지 있는 항목(바닐라·팩·앞서 더한 것). 없으면 null. */
        D get(String key);
    }

    /** 고정 단계에서 그림 변종을 더하는 손잡이. 약속은 {@link EnchantmentAdder} 와 같다. */
    interface PaintingVariantAdder {
        void add(String key, PaintingVariant variant);

        boolean contains(String key);

        /** 지금까지 있는 항목. 없으면 null. */
        default PaintingVariant get(String key) { return null; }
    }

    /** 고정 단계에서 마법부여를 더하는 손잡이. 키는 "namespace:path". 이미 있는 키면 IllegalArgumentException. */
    interface EnchantmentAdder {
        void add(String key, EnchantmentDefinition definition);

        /** 지금까지 있는 키(바닐라·팩·앞서 더한 것)인가. */
        boolean contains(String key);

        /** 지금까지 있는 항목. 없으면 null. */
        default EnchantmentDefinition get(String key) { return null; }
    }
}
