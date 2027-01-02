# 엔티티 AI 영역(영역 3) 손 shim 이전(2026-11-27): 속성·관심 지점 클래스. 머리는 잠금 파일, 몸통은 src/shims/java 조각.
class net.minecraft.world.entity.ai.attributes.Attribute
ref net.minecraft.world.entity.ai.attributes.Attribute$Sentiment
  POSITIVE
  NEUTRAL
  NEGATIVE
class net.minecraft.world.entity.ai.attributes.RangedAttribute
class net.minecraft.world.entity.ai.attributes.Attributes
class net.minecraft.world.entity.ai.attributes.AttributeMap
class net.minecraft.world.entity.ai.attributes.AttributeInstance
class net.minecraft.world.entity.ai.attributes.AttributeSupplier
class net.minecraft.world.entity.ai.village.poi.PoiTypes
# 관심 지점 저장소(2026-12-18): Paper 처럼 SectionStorage(손 shim)를 상속한다. 칸 데이터는 서버가 들고 있어 조회·티켓은 서버 PoiManager 로 가고(손 조각),
# Paper 의 구역 칸은 늘 비어 있다. 기록·구역 형식은 껍데기(ref).
class net.minecraft.world.entity.ai.village.poi.PoiManager
  world => org.domi.furnace.compat.nms.NmsEntityFields.poiWorld pure
  add -> @hand read=any
  remove -> @hand read=any
  getCountInRange -> @hand read=any
  existsAtPosition -> @hand read=any
  getInSquare -> @hand read=any
  getInRange -> @hand read=any
  getInChunk -> @hand read=any
  findAll -> @hand read=any
  findAllWithType -> @hand read=any
  findAllClosestFirstWithType -> @hand read=any
  find -> @hand read=any
  findClosest(Ljava/util/function/Predicate;Lnet/minecraft/core/BlockPos;ILnet/minecraft/world/entity/ai/village/poi/PoiManager$Occupancy;)Ljava/util/Optional; -> @hand read=any
  findClosestWithType -> @hand read=any
  findClosest(Ljava/util/function/Predicate;Ljava/util/function/Predicate;Lnet/minecraft/core/BlockPos;ILnet/minecraft/world/entity/ai/village/poi/PoiManager$Occupancy;)Ljava/util/Optional; -> @hand read=any
  take -> @hand read=any
  getRandom -> @hand read=any
  release -> @hand read=any
  exists -> @hand read=any
  getType -> @hand read=any
  sectionsToVillage -> @hand read=any
  tick -> @hand read=any
  setDirty -> @hand read=any
  ensureLoadedAndValid -> @hand read=any
  checkConsistencyWithBlocks -> @hand read=any
ref net.minecraft.world.entity.ai.village.poi.PoiSection
  <init>(Ljava/lang/Runnable;)V
  pack
  getRecords
  add(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/entity/ai/village/poi/PoiRecord;
ref net.minecraft.world.entity.ai.village.poi.PoiSection$Packed
  CODEC
  unpack
ref net.minecraft.world.entity.ai.village.poi.PoiRecord
  <init>(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Holder;Ljava/lang/Runnable;)V
  acquireTicket
  hasSpace
  isOccupied
  getFreeTickets
  getPos
  getPoiType
# 순수 값 클래스(서버 상태 없음, 바닐라 몸통은 javap 로 확인) — 몸통은 조각, 대조는 vanilla-diff-targets.txt
class net.minecraft.world.entity.ai.memory.ExpirableValue
  # 남은 틱(2026-12-17, => bound): 두뇌 보기가 준 값이면 서버 기억 값, 아니면 제 칸 — 증명기 wide 통과 줄
  timeToLive:J => bound port write
  <init> -> @hand
  of(Ljava/lang/Object;)Lnet/minecraft/world/entity/ai/memory/ExpirableValue; -> @hand pure
  of(Ljava/lang/Object;J)Lnet/minecraft/world/entity/ai/memory/ExpirableValue; -> @hand pure
  tick -> @hand read=any
  getTimeToLive -> @hand read=any
  getValue -> @hand read=any
  hasExpired -> @hand read=any
  canExpire -> @hand read=any
  toString -> @hand read=any
