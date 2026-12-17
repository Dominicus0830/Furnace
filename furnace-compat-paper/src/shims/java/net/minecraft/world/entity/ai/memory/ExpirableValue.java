package net.minecraft.world.entity.ai.memory;

/**
 * 기억 값과 남은 유효 틱(바닐라 1.21.1 ExpirableValue, Long.MAX_VALUE = 영구). 남은 틱 {@code timeToLive} 는 필드 리다이렉트 {@code => bound}(2026-12-17):
 * 몹 두뇌 보기가 준 값(getMemories)이면 서버 기억 값의 남은 틱, 아니면 이 객체의 칸 — 칸(생성기가 내는 거울)은 손 코드도 접근자로만 만진다.
 */
class ExpirableValue {

    private static final String TTL = "ExpirableValue#timeToLive";

    private final T value;

    public ExpirableValue(T value, long timeToLive) {
        this.value = value;
        ttl(timeToLive);
    }

    private long ttl() { return (Long) org.domi.furnace.compat.nms.NmsBoundFields.named(this, ExpirableValue.class, "timeToLive", TTL); }

    private void ttl(long v) { org.domi.furnace.compat.nms.NmsBoundFields.setNamed(this, ExpirableValue.class, "timeToLive", TTL, v); }

    public static <T> ExpirableValue<T> of(T value) { return new ExpirableValue<>(value, Long.MAX_VALUE); }

    public static <T> ExpirableValue<T> of(T value, long timeToLive) { return new ExpirableValue<>(value, timeToLive); }

    public void tick() {
        if (canExpire()) ttl(ttl() - 1);
    }

    public long getTimeToLive() { return ttl(); }

    public T getValue() { return value; }

    public boolean hasExpired() { return ttl() <= 0L; }

    public boolean canExpire() { return ttl() != Long.MAX_VALUE; }

    @Override
    public String toString() { return value + (canExpire() ? " (ttl: " + ttl() + ")" : ""); }
}
