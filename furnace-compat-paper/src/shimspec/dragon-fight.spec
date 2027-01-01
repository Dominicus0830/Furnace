# 엔더 드래곤 전투와 서버 보스바(2026-12-22, docs/compat/dragon-wither-2026-12-22.md): ServerLevel.dragonFight·EnderDragon.dragonFight 가 주는 Paper 전투 객체 하나를
# 서버 전투에 묶는다(NmsDragonFight). 값 필드는 => bound, 상태를 바꾸는 메서드는 -> @bound, 읽기만 하는 나머지는 Paper 몸통. 플러그인이 new 로 만든 전투는 자기 필드.
ref net.minecraft.world.level.dimension.end.EndDragonFight
  <init>(Lnet/minecraft/server/level/ServerLevel;JLnet/minecraft/world/level/dimension/end/EndDragonFight$Data;Lnet/minecraft/core/BlockPos;)V
  ticksSinceDragonSeen:I => bound port write
  crystalsAlive:I => bound port write
  ticksSinceCrystalsScanned:I => bound port write
  ticksSinceLastPlayerScan:I => bound port write
  dragonKilled:Z => bound port write
  previouslyKilled:Z => bound port write
  skipArenaLoadedCheck:Z => bound port write
  dragonUUID:Ljava/util/UUID; => bound port write
  needsStateScanning:Z => bound port write
  portalLocation:Lnet/minecraft/core/BlockPos; => bound port write
  respawnStage:Lnet/minecraft/world/level/dimension/end/DragonRespawnAnimation; => bound port write
  respawnTime:I => bound port write
  respawnCrystals:Ljava/util/List; => bound port write
  tick()V -> @bound
  scanState()V -> @bound
  findOrCreateDragon()V -> @bound
  setRespawnStage(Lnet/minecraft/world/level/dimension/end/DragonRespawnAnimation;)V -> @bound
  updatePlayers()V -> @bound
  updateCrystalCount()V -> @bound
  setDragonKilled(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V -> @bound
  spawnNewGateway()V -> @bound
  spawnNewGateway(Lnet/minecraft/core/BlockPos;)V -> @bound
  spawnExitPortal(Z)V -> @bound
  createNewDragon()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon; -> @bound
  updateDragon(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V -> @bound
  onCrystalDestroyed(Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;Lnet/minecraft/world/damagesource/DamageSource;)V -> @bound
  tryRespawn()Z -> @bound
  respawnDragon(Ljava/util/List;)Z -> @bound
  resetSpikeCrystals()V -> @bound
ref net.minecraft.world.level.dimension.end.EndDragonFight$Data
  DEFAULT
  CODEC
ref net.minecraft.world.level.dimension.end.DragonRespawnAnimation
  START
  PREPARING_TO_SUMMON_PILLARS
  SUMMONING_PILLARS
  SUMMONING_DRAGON
  END
# 서버가 가진 보스바의 보기(NmsLiveBossEvent)가 잇는 클래스 — 막대 값은 손 BossEvent 가, 몸통은 Paper 가 든다
ref net.minecraft.server.level.ServerBossEvent
  <init>(Lnet/minecraft/network/chat/Component;Lnet/minecraft/world/BossEvent$BossBarColor;Lnet/minecraft/world/BossEvent$BossBarOverlay;)V
  setName
  setProgress
  setColor
  setOverlay
  setDarkenScreen
  setPlayBossMusic
  setCreateWorldFog
  broadcast
  addPlayer
  removePlayer
  isVisible
  setVisible
  getPlayers
