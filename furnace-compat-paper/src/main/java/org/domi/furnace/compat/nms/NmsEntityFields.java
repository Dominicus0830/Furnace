package org.domi.furnace.compat.nms;

import org.domi.furnace.api.internal.ChunkInternals.EntityField;

/**
 * 필드 리다이렉트 대상(설계 docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md 4장, 명세 entity.spec 의 {@code =>} 줄): 플러그인 바이트코드의
 * {@code zombie.hurtTime}·{@code entity.hurtMarked = true} 를 연결기가 생성 접근자({@code FieldRedirects})로 바꾸고, 접근자가 소유 검사 뒤 여기를 부른다.
 * 값은 서버 엔티티의 바닐라 필드다(월드 밖 엔티티는 재생 상태 — 넣을 때 쓴 순서대로 재생).
 */
public final class NmsEntityFields {

    private NmsEntityFields() {}

    public static int hurtTime(net.minecraft.world.entity.LivingEntity self) {
        return (Integer) self.furnaceField("LivingEntity#hurtTime", EntityField.HURT_TIME);
    }

    public static void hurtTime(net.minecraft.world.entity.LivingEntity self, int value) {
        self.furnaceSetField("LivingEntity#hurtTime", EntityField.HURT_TIME, value);
    }

    public static int hurtDuration(net.minecraft.world.entity.LivingEntity self) {
        return (Integer) self.furnaceField("LivingEntity#hurtDuration", EntityField.HURT_DURATION);
    }

    public static void hurtDuration(net.minecraft.world.entity.LivingEntity self, int value) {
        self.furnaceSetField("LivingEntity#hurtDuration", EntityField.HURT_DURATION, value);
    }

    public static boolean hurtMarked(net.minecraft.world.entity.Entity self) {
        return (Boolean) self.furnaceField("Entity#hurtMarked", EntityField.HURT_MARKED);
    }

    public static void hurtMarked(net.minecraft.world.entity.Entity self, boolean value) {
        self.furnaceSetField("Entity#hurtMarked", EntityField.HURT_MARKED, value);
    }

    /** 명세 {@code 필드 => server} 줄의 읽기: 서버 엔티티 클래스의 같은 이름 원시형 필드(key {@code "단순클래스이름#필드"}). 상자 값. */
    /** 바닐라 {@code Entity.random}: 서버 엔티티 난수를 그대로 돌리는 보기(엔티티마다 같은 객체). 호출마다 주인 스레드 검사. */
    public static net.minecraft.util.RandomSource random(net.minecraft.world.entity.Entity self) { return self.furnaceRandomField(); }

    public static Object named(net.minecraft.world.entity.Entity self, String key) {
        return self.furnaceNamedField(key, key);
    }

    /** 명세 {@code 필드 => server ... write} 줄의 쓰기. */
    public static void setNamed(net.minecraft.world.entity.Entity self, String key, Object value) {
        self.furnaceSetNamedField(key, key, value);
    }
}
