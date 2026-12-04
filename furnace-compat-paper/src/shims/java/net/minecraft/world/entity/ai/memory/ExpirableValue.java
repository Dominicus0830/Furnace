package net.minecraft.world.entity.ai.memory;

/** 기억 값과 남은 유효 틱(바닐라 1.21.1 ExpirableValue — 값만 든 클래스라 서버 상태가 없다. Long.MAX_VALUE = 영구). */
class ExpirableValue {

    private final T value;
    private long timeToLive;

    public ExpirableValue(T value, long timeToLive) {
        this.value = value;
        this.timeToLive = timeToLive;
    }

    public static <T> ExpirableValue<T> of(T value) { return new ExpirableValue<>(value, Long.MAX_VALUE); }

    public static <T> ExpirableValue<T> of(T value, long timeToLive) { return new ExpirableValue<>(value, timeToLive); }

    public void tick() {
        if (canExpire()) timeToLive--;
    }

    public long getTimeToLive() { return timeToLive; }

    public T getValue() { return value; }

    public boolean hasExpired() { return timeToLive <= 0L; }

    public boolean canExpire() { return timeToLive != Long.MAX_VALUE; }

    @Override
    public String toString() { return value + (canExpire() ? " (ttl: " + timeToLive + ")" : ""); }
}
