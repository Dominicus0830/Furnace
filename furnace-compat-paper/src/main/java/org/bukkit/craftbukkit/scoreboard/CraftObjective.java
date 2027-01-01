package org.bukkit.craftbukkit.scoreboard;

import com.google.common.base.Preconditions;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.RenderType;
import org.bukkit.scoreboard.Score;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.api.text.Text;

/** Paper CraftObjective 와 같은 동작. 지워진 목표는 "Unregistered scoreboard component"(IllegalStateException). */
final class CraftObjective extends CraftScoreboardComponent implements Objective {

    private final ScoreboardInternals.Objective objective;
    private final CraftCriteria criteria;

    CraftObjective(CraftScoreboard scoreboard, net.minecraft.world.scores.Objective objective) {
        this(scoreboard, org.domi.furnace.compat.nms.NmsLinkedScoreboard.handleOf(objective));
    }

    CraftObjective(CraftScoreboard scoreboard, ScoreboardInternals.Objective objective) {
        super(scoreboard);
        this.objective = objective;
        this.criteria = CraftCriteria.getFromNMS(objective);
    }

    ScoreboardInternals.Objective handle() { return objective; }

    /** Paper getHandle: 같은 서버 목표에 잇는 NMS 목표. */
    net.minecraft.world.scores.Objective getHandle() { return org.domi.furnace.compat.nms.NmsLinkedScoreboard.of(getScoreboard().board).wrap(objective); }

    @Override
    CraftScoreboard checkState() {
        Preconditions.checkState(getScoreboard().board.objective(objective.name()) != null, "Unregistered scoreboard component");
        return getScoreboard();
    }

    @Override
    public String getName() {
        checkState();
        return objective.name();
    }

    @Override
    public Component displayName() {
        checkState();
        return CraftScoreboard.adventure(objective.displayName());
    }

    @Override
    public void displayName(Component displayName) {
        checkState();
        objective.displayName(displayName == null ? Text.empty() : CraftScoreboard.text(displayName));
    }

    @Override
    public String getDisplayName() {
        checkState();
        return CraftScoreboard.legacy(objective.displayName());
    }

    @Override
    public void setDisplayName(String displayName) {
        Preconditions.checkArgument(displayName != null, "Display name cannot be null");
        checkState();
        objective.displayName(CraftScoreboard.legacyFirstLine(displayName));
    }

    @Override
    public String getCriteria() {
        checkState();
        return criteria.bukkitName;
    }

    @Override
    public Criteria getTrackedCriteria() {
        checkState();
        return criteria;
    }

    @Override
    public boolean isModifiable() {
        checkState();
        return !objective.criteriaReadOnly();
    }

    /** Paper: 이 목표가 걸린 칸을 모두 비운 뒤 새 칸에 건다(null 이면 비우기만). */
    @Override
    public void setDisplaySlot(DisplaySlot slot) {
        CraftScoreboard sb = checkState();
        ScoreboardInternals.Board board = sb.board;
        for (int i = 0; i < CraftScoreboard.SLOT_COUNT; i++) {
            ScoreboardInternals.Objective o = board.displayObjective(i);
            if (same(o)) board.setDisplayObjective(i, null);
        }
        if (slot != null) board.setDisplayObjective(CraftScoreboard.slot(slot), objective);
    }

    @Override
    public DisplaySlot getDisplaySlot() {
        CraftScoreboard sb = checkState();
        for (int i = 0; i < CraftScoreboard.SLOT_COUNT; i++) {
            if (same(sb.board.displayObjective(i))) return CraftScoreboard.slot(i);
        }
        return null;
    }

    private boolean same(ScoreboardInternals.Objective o) { return o == objective; }

    @Override
    public void setRenderType(RenderType renderType) {
        Preconditions.checkArgument(renderType != null, "RenderType cannot be null");
        checkState();
        objective.renderType(CraftCriteria.render(renderType));
    }

    @Override
    public RenderType getRenderType() {
        checkState();
        return CraftCriteria.render(objective.renderType());
    }

    @Override
    public Score getScore(OfflinePlayer player) {
        checkState();
        return new CraftScore(this, CraftScoreboard.holder(player));
    }

    @Override
    public Score getScore(String entry) {
        Preconditions.checkArgument(entry != null, "Entry cannot be null");
        Preconditions.checkArgument(entry.length() <= Short.MAX_VALUE, "Score '" + entry + "' is longer than the limit of 32767 characters");
        checkState();
        return new CraftScore(this, entry);
    }

    @Override
    public Score getScoreFor(Entity entity) {
        Preconditions.checkArgument(entity != null, "Entity cannot be null");
        checkState();
        return new CraftScore(this, CraftScoreboard.holder(entity));
    }

    @Override
    public void unregister() {
        CraftScoreboard sb = checkState();
        sb.board.removeObjective(objective);
    }

    @Override
    public boolean willAutoUpdateDisplay() {
        checkState();
        return objective.displayAutoUpdate();
    }

    @Override
    public void setAutoUpdateDisplay(boolean autoUpdateDisplay) {
        checkState();
        objective.displayAutoUpdate(autoUpdateDisplay);
    }

    @Override
    public io.papermc.paper.scoreboard.numbers.NumberFormat numberFormat() {
        checkState();
        ScoreboardInternals.NumberFormat f = objective.numberFormat();
        return f == null ? null : CraftScoreboard.toPaper(f);
    }

    @Override
    public void numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat format) {
        checkState();
        objective.numberFormat(format == null ? null : CraftScoreboard.toServer(format));
    }

    @Override
    public int hashCode() { return 31 * 7 + objective.hashCode(); }

    @Override
    public boolean equals(Object obj) {
        if (obj == null || getClass() != obj.getClass()) return false;
        return objective == ((CraftObjective) obj).objective;
    }
}
