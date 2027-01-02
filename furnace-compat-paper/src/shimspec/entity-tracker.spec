# 엔티티 추적 E3(2026-12-18): ChunkMap$TrackedEntity.serverEntity 는 껍데기 ServerEntity(Paper 몸통)의 하위 클래스 NmsServerEntity 가
# 서버 추적기를 비춘다(docs/compat/entity-tracker-shim-2026-12-18.md). 덮는 공개 메서드와 생성자를 틀에 적는다.
ref net.minecraft.server.level.ServerEntity$Synchronizer
ref net.minecraft.server.level.ServerEntity
  <init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;IZLnet/minecraft/server/level/ServerEntity$Synchronizer;Ljava/util/Set;)V
  sendChanges
  removePairing
  addPairing
  sendPairingData
  getPositionBase
  getLastSentMovement
  getLastSentXRot
  getLastSentYRot
  getLastSentYHeadRot
