# 엔티티 AI 영역(영역 3) 손 shim 이전(2026-11-27): 속성·관심 지점 클래스. 머리는 잠금 파일, 몸통은 src/shims/java 조각.
class net.minecraft.world.entity.ai.attributes.Attribute
class net.minecraft.world.entity.ai.attributes.RangedAttribute
class net.minecraft.world.entity.ai.attributes.Attributes
class net.minecraft.world.entity.ai.attributes.AttributeMap
class net.minecraft.world.entity.ai.attributes.AttributeInstance
class net.minecraft.world.entity.ai.village.poi.PoiTypes
# PoiManager 는 바닐라 상위 SectionStorage(영역 5 사슬)가 생기면 옮긴다 — 지금 옮기면 생성 상위의 ShimCtor 생성자·close 가 필요하다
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
