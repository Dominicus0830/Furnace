package org.bukkit.craftbukkit.advancement;

import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.domi.furnace.api.advancement.Advancements;
import org.domi.furnace.api.entity.Player;

/** Paper CraftAdvancementProgress: 한 플레이어의 한 과제 진행. 달성·취소는 /advancement 와 같은 길로 간다. */
public class CraftAdvancementProgress implements AdvancementProgress {

    private final CraftAdvancement advancement;
    private final Player player;
    private final Advancements.Progress handle;
    /** 플러그인이 NMS 진행을 감싼 것이면 그 둘(서버 진행 보기면 null). */
    private final net.minecraft.server.PlayerAdvancements playerData;
    private final net.minecraft.advancements.AdvancementProgress nms;

    public CraftAdvancementProgress(CraftAdvancement advancement, Player player, Advancements.Progress handle) {
        this.advancement = advancement;
        this.player = player;
        this.handle = handle;
        this.playerData = null;
        this.nms = null;
    }

    /** Paper 생성자: 플러그인이 건넨 NMS 진행을 그대로 감싼다. */
    public CraftAdvancementProgress(CraftAdvancement advancement, net.minecraft.server.PlayerAdvancements player, net.minecraft.advancements.AdvancementProgress handle) {
        this.advancement = advancement;
        this.player = null;
        this.handle = null;
        this.playerData = player;
        this.nms = handle;
    }

    @Override
    public Advancement getAdvancement() { return advancement; }

    @Override
    public boolean isDone() { return nms != null ? nms.isDone() : handle.isDone(); }

    @Override
    public boolean awardCriteria(String criteria) { return nms != null ? playerData.award(advancement.getHandle(), criteria) : handle.award(criteria); }

    @Override
    public boolean revokeCriteria(String criteria) { return nms != null ? playerData.revoke(advancement.getHandle(), criteria) : handle.revoke(criteria); }

    @Override
    public Date getDateAwarded(String criteria) {
        if (nms != null) {
            var criterion = nms.getCriterion(criteria);
            return criterion == null || criterion.getObtained() == null ? null : Date.from(criterion.getObtained());
        }
        var at = handle.dateAwarded(criteria);
        return at == null ? null : Date.from(at);
    }

    @Override
    public Collection<String> getRemainingCriteria() { return copy(nms != null ? nms.getRemainingCriteria() : handle.remainingCriteria()); }

    @Override
    public Collection<String> getAwardedCriteria() { return copy(nms != null ? nms.getCompletedCriteria() : handle.awardedCriteria()); }

    private static Collection<String> copy(Iterable<String> names) {
        java.util.List<String> out = new java.util.ArrayList<>();
        names.forEach(out::add);
        return Collections.unmodifiableCollection(out);
    }
}
