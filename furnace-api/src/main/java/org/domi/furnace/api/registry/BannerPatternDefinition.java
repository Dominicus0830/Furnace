// 현수막 무늬(minecraft:banner_pattern) 정의. assetId 는 클라 리소스 팩의 무늬 텍스처, translationKey 는 설명 번역 키 앞부분.
package org.domi.furnace.api.registry;

public record BannerPatternDefinition(String assetId, String translationKey) {

    public BannerPatternDefinition {
        java.util.Objects.requireNonNull(assetId, "assetId");
        java.util.Objects.requireNonNull(translationKey, "translationKey");
    }
}
