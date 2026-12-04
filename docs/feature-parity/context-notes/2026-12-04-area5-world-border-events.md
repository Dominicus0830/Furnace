# 2026-12-04 영역5: Paper WorldBorder 변경 이벤트 이식 (Center / Bounds / BoundsFinish)

Paper 1.21.1 서버 jar 바이트코드로 확인한 동작:
- `WorldBorder.world != null` 인 경계(월드 자신의 경계 — Level 생성자가 단다)에서만 이벤트를 부른다. 개인 보더·복사본은 이벤트 없음.
- `setCenter(x, z)`: 이벤트(old = getCenterX/Z(좌표 비로 나눈 값), new = 받은 x·z 그대로, y 0) → 취소면 return → 처리기가 고친 새 중심을 저장.
- `setSize(size)`: BoundsChange(INSTANT_MOVE, old = getSize(), new, 시간 0) → 취소면 return. 유형이 STARTED 이고 시간>0 이면 lerp 로 넘기지만 INSTANT 는 고칠 수 없어 실제로는 새 크기만 쓰인다.
- `lerpSizeBetween(from, to, ms)`: from == to 면 INSTANT_MOVE, 아니면 STARTED_MOVE → 취소면 return → 처리기가 고친 to·ms 를 쓴다(from 은 그대로).
- `MovingBorderExtent.update()`: 남은 시간 ≤ 0 이면 완료 이벤트(from, to, lerpDuration)를 정적 크기로 바꾸기 직전에 부른다(취소 없음).
- `applySettings`·위임 따라가기 보더(네더 등)도 각자 자기 `world` 가 있어 같은 설정자를 거치며 이벤트가 불린다.

구현:
- 서버 `WorldBorder.Events` 고리(월드가 없으면 null — 복사본·개인 보더는 이벤트 없음). 이벤트는 잠금 밖에서 부른다(처리기가 잠금을 쥔 채 막히지 않게). 완료는 tick 이 옛 extent 로 update 를 부르는 Paper 순서 그대로.
- `ServerCore.bindBorderEvents`(생성자·attachWorld) → `GameEvents.border*` → `PluginGameEvents` → API 이벤트 3개 → 호환 `Mappings` → Paper `WorldBorder*Event`.
- 호환에 Bukkit `WorldBorder`·`CraftWorldBorder`(Paper 본체 그대로)·`World.getWorldBorder()`(월드마다 하나)가 없어서 함께 넣었다.

남은 틈:
- Bukkit `Bukkit.createWorldBorder()`(가상 경계)는 아직 없다.
- NMS `WorldBorder.tick`·`applySettings`·듣는 이 등록은 shim 이 아직 던진다.

검토 필요: `craft-live-api-methods-1.21.1.txt` 재기록(CraftWorld 203→204, CraftWorldBorder 0→20, 살아있는 메서드만 늘었다).
