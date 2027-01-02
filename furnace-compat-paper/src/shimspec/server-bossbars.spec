# 서버 보스바(2026-12-18): MinecraftServer.customBossEvents 는 서버 보스바 목록을 비추는 NmsCustomBossEvents, 보스바마다
# NmsCustomBossEvent(읽기는 서버 값, 쓰기는 서버로). 덮는 메서드와 생성자를 틀에 적는다(나머지는 Paper 몸통 그대로).
# BossEvent 는 틀에 적지 않는다 — 적으면 손 BossEvent 에 빈 생성자가 붙어 "감싸는 손 shim" 이 되고 그 몸통 복사가 빠진다(ServerBossEvent 는 dragon-fight.spec 에 생성자만).
ref net.minecraft.server.bossevents.CustomBossEvents
  <init>
  get
  create
  remove
  getIds
  getEvents
  save
  load
  onPlayerConnect
  onPlayerDisconnect
ref net.minecraft.server.bossevents.CustomBossEvent$Packed
  <init>
ref net.minecraft.server.bossevents.CustomBossEvent
  <init>
  getBukkitEntity
  getTextId
  addPlayer
  addOfflinePlayer
  removePlayer
  removeAllPlayers
  getValue
  getMax
  setValue
  setMax
  setPlayers
  pack
  onPlayerConnect
  onPlayerDisconnect
