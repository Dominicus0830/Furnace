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

    public CraftAdvancementProgress(CraftAdvancement advancement, Player player, Advancements.Progress handle) {
        this.advancement = advancement;
        this.player = player;
        this.handle = handle;
    }

    @Override
    public Advancement getAdvancement() { return advancement; }

    @Override
    public boolean isDone() { return handle.isDone(); }

    @Override
    public boolean awardCriteria(String criteria) { return handle.award(criteria); }

    @Override
    public boolean revokeCriteria(String criteria) { return handle.revoke(criteria); }

    @Override
    public Date getDateAwarded(String criteria) {
        var at = handle.dateAwarded(criteria);
        return at == null ? null : Date.from(at);
    }

    @Override
    public Collection<String> getRemainingCriteria() { return Collections.unmodifiableCollection(new java.util.ArrayList<>(handle.remainingCriteria())); }

    @Override
    public Collection<String> getAwardedCriteria() { return Collections.unmodifiableCollection(new java.util.ArrayList<>(handle.awardedCriteria())); }
}
