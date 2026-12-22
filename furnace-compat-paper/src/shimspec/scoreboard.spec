# 점수판(2026-12-05): MinecraftServer#getScoreboard 는 서버 주 점수판에 잇는 손 하위 클래스(NmsLinkedScoreboard) — 목표·점수·팀·표시 칸은
# 서버 값이고 바뀌면 서버가 바닐라처럼 패킷을 보낸다. 목표·팀도 서버 객체에 잇는 손 하위 클래스. 하위 클래스가 껍데기의 진짜 생성자를 부르고
# 같은 서술자로 덮어쓰므로 덮는 멤버를 전부 적는다.
class net.minecraft.world.scores.DisplaySlot
  LIST = (0, "list")
  SIDEBAR = (1, "sidebar")
  BELOW_NAME = (2, "below_name")
  TEAM_BLACK = (3, "sidebar.team.black")
  TEAM_DARK_BLUE = (4, "sidebar.team.dark_blue")
  TEAM_DARK_GREEN = (5, "sidebar.team.dark_green")
  TEAM_DARK_AQUA = (6, "sidebar.team.dark_aqua")
  TEAM_DARK_RED = (7, "sidebar.team.dark_red")
  TEAM_DARK_PURPLE = (8, "sidebar.team.dark_purple")
  TEAM_GOLD = (9, "sidebar.team.gold")
  TEAM_GRAY = (10, "sidebar.team.gray")
  TEAM_DARK_GRAY = (11, "sidebar.team.dark_gray")
  TEAM_BLUE = (12, "sidebar.team.blue")
  TEAM_GREEN = (13, "sidebar.team.green")
  TEAM_AQUA = (14, "sidebar.team.aqua")
  TEAM_RED = (15, "sidebar.team.red")
  TEAM_LIGHT_PURPLE = (16, "sidebar.team.light_purple")
  TEAM_YELLOW = (17, "sidebar.team.yellow")
  TEAM_WHITE = (18, "sidebar.team.white")
ref net.minecraft.world.scores.Scoreboard
  objectivesByCriteria:Lit/unimi/dsi/fastutil/objects/Reference2ObjectMap; => bound port   # 서버 점수판 보기는 서버 목표로 만든 표(12-22)
  forAllObjectives
  <init>
  addObjective
  addPlayerTeam
  addPlayerToTeam
  getDisplayObjective
  getObjective
  getObjectiveNames
  getObjectives
  getOrCreatePlayerScore(Lnet/minecraft/world/scores/ScoreHolder;Lnet/minecraft/world/scores/Objective;)Lnet/minecraft/world/scores/ScoreAccess;
  getOrCreatePlayerScore(Lnet/minecraft/world/scores/ScoreHolder;Lnet/minecraft/world/scores/Objective;Z)Lnet/minecraft/world/scores/ScoreAccess;
  getPlayerScoreInfo
  getPlayerTeam
  getPlayerTeams
  getPlayersTeam
  getTeamNames
  getTrackedPlayers
  listPlayerScores(Lnet/minecraft/world/scores/Objective;)Ljava/util/Collection;
  listPlayerScores(Lnet/minecraft/world/scores/ScoreHolder;)Lit/unimi/dsi/fastutil/objects/Object2IntMap;
  onObjectiveAdded
  onObjectiveChanged
  onObjectiveRemoved
  onPlayerRemoved
  onPlayerScoreRemoved
  onScoreChanged
  onScoreLockChanged
  onTeamAdded
  onTeamChanged
  onTeamRemoved
  removeObjective
  removePlayerFromTeam(Ljava/lang/String;)Z
  removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/world/scores/PlayerTeam;)V
  removePlayerTeam
  resetAllPlayerScores
  resetSinglePlayerScore
  setDisplayObjective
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
  onScoreLockChanged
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
  displayAutoUpdate()Z
  numberFormat()Lnet/minecraft/network/chat/numbers/NumberFormat;
  numberFormatOrDefault
  getRenderType
  setDisplayName
  setRenderType
  setDisplayAutoUpdate
  setNumberFormat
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
ref net.minecraft.world.scores.ScoreAccess
  get
  set
  add
  increment
  reset
  locked
  unlock
  lock
  display(Lnet/minecraft/network/chat/Component;)V
  display()Lnet/minecraft/network/chat/Component;
  numberFormatOverride
ref net.minecraft.world.scores.ReadOnlyScoreInfo
  value
  isLocked
  numberFormat
ref net.minecraft.world.scores.Score
  <init>
  value(I)V
  setLocked
  display(Lnet/minecraft/network/chat/Component;)V
  numberFormat(Lnet/minecraft/network/chat/numbers/NumberFormat;)V
class net.minecraft.world.scores.PlayerScoreEntry
