// 효과 구름(Paper AreaEffectCloud)의 지금 상태 손잡이: 반경·지속·대기·재적용 간격. 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

import java.util.UUID;

public interface AreaEffectCloudState extends EntityState {

    /** 반경(칸). 바닐라처럼 쓸 때 0~32 로 자른다. */
    float radius();

    void setRadius(float radius);

    /** 효과를 한 번 줄 때마다 더해지는 반경(보통 음수). */
    float radiusOnUse();

    void setRadiusOnUse(float radius);

    /** 틱마다 더해지는 반경. */
    float radiusPerTick();

    void setRadiusPerTick(float radius);

    /** 남은 지속 시간(틱). */
    int duration();

    void setDuration(int ticks);

    /** 효과를 한 번 줄 때마다 더해지는 지속 시간. */
    int durationOnUse();

    void setDurationOnUse(int ticks);

    /** 효과가 시작되기 전 대기(틱). */
    int waitTime();

    void setWaitTime(int ticks);

    /** 같은 생물에게 효과를 다시 주기까지의 간격(틱). */
    int reapplicationDelay();

    void setReapplicationDelay(int ticks);

    /** 사용자 지정 효과(기본 물약 효과는 넣지 않는다). */
    java.util.List<MobEffect> customEffects();

    /** 사용자 지정 효과를 통째로 바꾼다(기본 물약·색은 그대로). */
    void setCustomEffects(java.util.List<MobEffect> effects);

    /** 기본 물약 이름(minecraft:swiftness 처럼). 없으면 null. */
    String basePotion();

    /** 기본 물약을 바꾼다(null 이면 비운다). 모르는 이름은 IllegalArgumentException. */
    void setBasePotion(String potion);

    /** 사용자 지정 색(0xRRGGBB). 없으면 null. */
    Integer customColor();

    /** 사용자 지정 색을 바꾼다(null 이면 지운다). */
    void setCustomColor(Integer rgb);

    /** 바닐라 PotionContents.getColor: 사용자 지정 색, 없으면 효과 색 평균(효과가 없으면 물 색, ARGB). */
    int color();

    /** 입자 종류 키(minecraft:entity_effect 처럼). */
    String particleType();

    /** 입자를 바꾼다(옵션 모양이 종류와 맞지 않거나 모르는 종류면 IllegalArgumentException). */
    void setParticle(org.domi.furnace.api.world.ParticleEffect particle);

    /** 소유자(효과를 만든 쪽)의 UUID. 없으면 null. */
    UUID ownerId();

    /** 소유자 UUID 를 바꾼다(null 이면 비운다). 소유자 객체는 다음에 UUID 로 다시 찾는다. */
    void setOwnerId(UUID id);
}
