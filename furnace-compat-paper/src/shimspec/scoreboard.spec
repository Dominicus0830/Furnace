# 점수판(2026-12-05): MinecraftServer#getScoreboard 는 서버 주 점수판에 잇는 손 하위 클래스(NmsLinkedScoreboard) — 목표·점수·팀·표시 칸은
# 서버 값이고 바뀌면 서버가 바닐라처럼 패킷을 보낸다. 목표·팀도 서버 객체에 잇는 손 하위 클래스. 하위 클래스가 껍데기의 진짜 생성자를 부르고
# 같은 서술자로 덮어쓰므로 덮는 멤버를 전부 적는다.
ref net.minecraft.world.scores.Scoreboard
  <init>
  addObjective
  addPlayerTeam
  addPlayerToTeam
  getDisplayObjective
  getObjective
  hasObjective
  hasPlayerScore
  getObjectiveNames
  getObjectives
  getOrCreatePlayerScore
  getPlayerTeam
  getPlayerTeams
  getPlayersTeam
  getTeamNames
  getTrackedPlayers
  getPlayerScores(Lnet/minecraft/world/scores/Objective;)Ljava/util/Collection;
  getPlayerScores(Ljava/lang/String;)Ljava/util/Map;
  onObjectiveAdded
  onObjectiveChanged
  onObjectiveRemoved
  onPlayerRemoved
  onPlayerScoreRemoved
  onScoreChanged
  onTeamAdded
  onTeamChanged
  onTeamRemoved
  removeObjective
  removePlayerFromTeam(Ljava/lang/String;)Z
  removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/world/scores/PlayerTeam;)V
  removePlayerTeam
  resetPlayerScore
  setDisplayObjective
ref net.minecraft.server.ServerScoreboard$Method
  CHANGE
  REMOVE
ref net.minecraft.server.ServerScoreboard
  <init>
  addPlayerToTeam
  addPlayersToTeam
  removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/world/scores/PlayerTeam;)V
  removePlayersFromTeam
  setDisplayObjective
  getObjectiveDisplaySlotCount
  onObjectiveAdded
  onObjectiveChanged
  onObjectiveRemoved
  onPlayerRemoved
  onPlayerScoreRemoved
  onScoreChanged
  onTeamAdded
  onTeamChanged
  onTeamRemoved
ref net.minecraft.world.scores.Objective
  <init>
  getScoreboard
  getName
  getCriteria
  getDisplayName
  getFormattedDisplayName
  getRenderType
  setDisplayName
  setRenderType
ref net.minecraft.world.scores.Score
  <init>
  getScore
  setScore
  getOwner
  isLocked
  setLocked
ref net.minecraft.world.scores.Team
  isAlliedTo
ref net.minecraft.world.scores.Team$Visibility
  ALWAYS
  NEVER
  HIDE_FOR_OTHER_TEAMS
  HIDE_FOR_OWN_TEAM
ref net.minecraft.world.scores.Team$CollisionRule
  ALWAYS
  NEVER
  PUSH_OTHER_TEAMS
  PUSH_OWN_TEAM
ref net.minecraft.world.scores.PlayerTeam
  <init>
  getScoreboard
  getName
  getDisplayName
  setDisplayName
  getPlayers
  getFormattedDisplayName
  setPlayerPrefix
  getPlayerPrefix
  setPlayerSuffix
  getPlayerSuffix
  getFormattedName
  setAllowFriendlyFire
  isAllowFriendlyFire
  setSeeFriendlyInvisibles
  canSeeFriendlyInvisibles
  getNameTagVisibility
  getDeathMessageVisibility
  setNameTagVisibility
  setDeathMessageVisibility
  getCollisionRule
  setCollisionRule
  packOptions
  unpackOptions
  setColor
  getColor
