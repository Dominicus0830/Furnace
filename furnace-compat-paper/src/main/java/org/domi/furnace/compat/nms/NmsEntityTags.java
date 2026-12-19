package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.Entity;

/**
 * 필드 리다이렉트 대상(명세 {@code =>} 줄): {@code Entity.tags}(명령 태그·선택자 {@code tag=} 가 읽는 문자열 집합).
 * 바닐라 필드는 엔티티가 들고 있는 변경 가능한 집합이다 — Bukkit 스코어보드 태그 보기({@code getScoreboardTags})가 바로 그것이다(읽기는 지금 태그, 더하기·빼기는 엔티티에 쓴다).
 */
public final class NmsEntityTags {

    private NmsEntityTags() {}

    /** {@code Entity.tags}: 그 엔티티의 태그 집합 보기. */
    public static java.util.Set<String> tags(Entity self) { return self.getBukkitEntity().getScoreboardTags(); }
}
