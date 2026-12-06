package org.bukkit.craftbukkit.scoreboard;

/** Paper CraftScoreboardComponent: 목표·팀의 공통 상위(점수판과 지워졌는지 검사). */
abstract class CraftScoreboardComponent {

    private CraftScoreboard scoreboard;   // Paper 와 같이 final 아님

    CraftScoreboardComponent(CraftScoreboard scoreboard) { this.scoreboard = scoreboard; }

    abstract CraftScoreboard checkState();

    public CraftScoreboard getScoreboard() { return scoreboard; }

    abstract void unregister();
}
