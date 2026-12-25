package net.minecraft.world.entity.ai.memory;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.world.entity.LivingEntity;

/**
 * 바닐라 {@code NearestVisibleLivingEntities}(손 shim, 2026-12-05 몹 두뇌): 가까운 생물 목록과 "보이는가" 시험. 플러그인이 만든 것은 바닐라처럼
 * {@code Sensor.isEntityTargetable} 를 처음 물을 때 한 번 재 둔다. 서버 몹 두뇌에서 읽은 값({@link #furnaceOf})은 서버가 잰 보이는 목록 그대로다.
 */
public class NearestVisibleLivingEntities {
    private static final NearestVisibleLivingEntities EMPTY = new NearestVisibleLivingEntities();
    private final List<LivingEntity> nearbyEntities;
    private final Predicate<LivingEntity> lineOfSightTest;

    private NearestVisibleLivingEntities() {
        this.nearbyEntities = List.of();
        this.lineOfSightTest = e -> false;
    }

    public NearestVisibleLivingEntities(net.minecraft.server.level.ServerLevel level, LivingEntity owner, List<LivingEntity> entities) {
        this.nearbyEntities = entities;
        var cache = new it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap<LivingEntity>(entities.size());
        Predicate<LivingEntity> test = e -> net.minecraft.world.entity.ai.sensing.Sensor.isEntityTargetable(level, owner, e);
        this.lineOfSightTest = e -> cache.computeIfAbsent(e, test);
    }

    private NearestVisibleLivingEntities(List<LivingEntity> nearby, java.util.Set<LivingEntity> visible) {
        this.nearbyEntities = nearby;
        this.lineOfSightTest = visible::contains;
    }

    /** 호환 모듈 전용: 서버 몹 두뇌에서 읽은 값(가까운 것 전부, 그 가운데 서버가 본 것). */
    public static NearestVisibleLivingEntities furnaceOf(List<LivingEntity> nearby, java.util.Set<LivingEntity> visible) {
        return new NearestVisibleLivingEntities(nearby, visible);
    }

    /** 호환 모듈 전용: 가까운 것 전부(보이는지와 상관없이, 바닐라 순서). */
    public List<LivingEntity> furnaceNearby() { return nearbyEntities; }

    public static NearestVisibleLivingEntities empty() { return EMPTY; }

    public Optional<LivingEntity> findClosest(Predicate<LivingEntity> predicate) {
        for (LivingEntity e : nearbyEntities) {
            if (predicate.test(e) && lineOfSightTest.test(e)) return Optional.of(e);
        }
        return Optional.empty();
    }

    public Iterable<LivingEntity> findAll(Predicate<LivingEntity> predicate) {
        return com.google.common.collect.Iterables.filter(nearbyEntities, e -> predicate.test(e) && lineOfSightTest.test(e));
    }

    public Stream<LivingEntity> find(Predicate<LivingEntity> predicate) {
        return nearbyEntities.stream().filter(e -> predicate.test(e) && lineOfSightTest.test(e));
    }

    public boolean contains(LivingEntity entity) {
        return nearbyEntities.contains(entity) && lineOfSightTest.test(entity);
    }

    public boolean contains(Predicate<LivingEntity> predicate) {
        for (LivingEntity e : nearbyEntities) {
            if (predicate.test(e) && lineOfSightTest.test(e)) return true;
        }
        return false;
    }
}
