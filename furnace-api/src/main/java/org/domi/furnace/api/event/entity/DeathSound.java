package org.domi.furnace.api.event.entity;

/**
 * 죽을 때 내는 소리. 사망 이벤트가 끝난 뒤(취소되지 않았을 때) 죽은 자리에서 난다.
 *
 * @param play     낼지. 조용한 엔티티나 무적 시간 안의 피해로 죽은 경우는 처음부터 거짓이다
 * @param sound    소리 이름({@code minecraft:entity.cow.death}), 그 종류에 사망 소리가 없으면 null
 * @param category 소리 갈래 이름(hostile·neutral·players …)
 */
public record DeathSound(boolean play, String sound, String category, float volume, float pitch) {

    /** 소리 없음(서버가 부르지 않은 이벤트의 기본값). */
    public static final DeathSound NONE = new DeathSound(false, null, "neutral", 1.0F, 1.0F);

    public DeathSound {
        if (category == null) throw new IllegalArgumentException("category must not be null");
    }

    /** 실제로 소리가 나는가. */
    public boolean audible() { return play && sound != null; }

    public DeathSound withPlay(boolean play) { return new DeathSound(play, sound, category, volume, pitch); }

    public DeathSound withSound(String sound) { return new DeathSound(play, sound, category, volume, pitch); }

    public DeathSound withCategory(String category) { return new DeathSound(play, sound, category, volume, pitch); }

    public DeathSound withVolume(float volume) { return new DeathSound(play, sound, category, volume, pitch); }

    public DeathSound withPitch(float pitch) { return new DeathSound(play, sound, category, volume, pitch); }
}
