// 팀 보임·밀기 규칙(바닐라 Team.Visibility·Team.CollisionRule 의 네 값). 보임에서는 OTHER_TEAMS = hideForOtherTeams, OWN_TEAM = hideForOwnTeam.
package org.domi.furnace.api.scoreboard;

public enum TeamOption {
    ALWAYS, NEVER, OTHER_TEAMS, OWN_TEAM
}
