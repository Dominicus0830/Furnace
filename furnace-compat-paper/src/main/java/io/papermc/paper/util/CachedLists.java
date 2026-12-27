package io.papermc.paper.util;

import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.bukkit.craftbukkit.util.UnsafeList;

/**
 * Paper 의 잠깐 쓰는 목록 빌려 주기. Paper 는 주 스레드 하나가 목록 한 벌을 돌려 쓰지만, 여기서는 여러 region 스레드가 함께 "주 스레드"라 한 벌을
 * 나눠 쓰면 섞인다 — 주 스레드가 아닐 때의 Paper 처럼 늘 새 목록을 준다(보이는 결과는 같다).
 */
public final class CachedLists {

    public CachedLists() {}

    public static UnsafeList<AABB> getTempCollisionList() { return new UnsafeList<>(16); }

    /** 빌려준 것이 없으니 할 일이 없다(Paper 도 자기 목록이 아니면 그냥 돌아간다). */
    public static void returnTempCollisionList(List<AABB> list) {}

    public static UnsafeList<Entity> getTempGetEntitiesList() { return new UnsafeList<>(16); }

    public static void returnTempGetEntitiesList(List<Entity> list) {}

    public static void reset() {}
}
