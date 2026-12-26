package net.minecraft.world.level.entity;

/** 바닐라: 월드가 엔티티를 넣고 빼고 틱·추적을 시작하고 끝낼 때 듣는 자리. */
public interface LevelCallback<T> {

    void onCreated(T entity);

    void onDestroyed(T entity);

    void onTickingStart(T entity);

    void onTickingEnd(T entity);

    void onTrackingStart(T entity);

    void onTrackingEnd(T entity);

    void onSectionChange(T entity);
}
