# 엔티티가 쥔 부품과 플러그인이 만드는 엔티티 (2026-12-22)

## 문제
Paper 몸통 몇 개는 엔티티가 생성자에서 만들어 계속 쥐는 부품을 읽는다(알레이·워든의 진동 자료, 익사체의 물·땅 길찾기, 스포너 수레의 스포너). 서버 엔티티에도 같은 부품이 있지만 껍데기 세계에서는
보이지 않아 그 몸통이 던졌다. 플러그인이 `new Villager(…)`, `new FishingHook(…)` 처럼 직접 만드는 엔티티도 생성자가 그 부품을 건드려 만들지 못했다.

## 부품을 보는 길

| 부품 | 껍데기 쪽 | 값 |
|---|---|---|
| 알레이·워든 `vibrationData`, 듣개, 사용자 | `NmsEntityVibrations` | 서버 진동 자료의 필드. 후보(`selectionStrategy`)와 지금 진동은 읽을 때마다 서버 값으로 만든다 |
| 익사체 `waterNavigation`·`groundNavigation` | `NmsLinkedNavigation.water/ground` | 서버 익사체가 쥔 두 길찾기. 조작은 `NavEdit.On(필드, 조작)` 으로 그 길찾기에 한다 |
| `Mob.navigation` 대입 | `NmsLinkedNavigation.use` | 그 몹이 쥔 길찾기만 받는다(`NavEdit.Select`). 플러그인이 만든 길찾기는 서버 몹이 쓸 수 없어 `UnsupportedNmsCall` |
| 워든 자세 애니메이션 4개 | `NmsEntityFields.warden…` | 서버 워든이 그 자세로 바뀐 틱(`Warden.poseStarts`) |
| 스포너·명령 블록 수레의 `spawner`·`ticker`·`commandBlock` | 묶인 보기 | 서버 수레의 것. 생성자의 대입은 버린다(이미 묶여 있다) |

`VillagerTrades.TRADES` 는 Paper 표를 그대로 쓴다(값은 바닐라 정적 초기화가 만든다). 플러그인이 이 표를 바꾸면 껍데기 쪽 `updateTrades` 만 바뀌고 서버가 스스로 레벨을 올릴 때의 거래는 안 바뀐다.

## 명세 낱말 `write-final`
Paper 가 `final` 로 둔 필드인데 생성자가 인자로 정하는 것(`FishingHook.luck`·`lureSpeed`, `ItemEntity.bobOffs`)이다. 생성자 안의 대입을 서버로 보낸다. 증명기가 보는 짝은 그대로다.

## 월드에 넣기 전
- **길찾기:** 길찾기 자신의 값(문 열기, 물에 뜨기, 속도, 재는 노드 수)은 샌드박스 몹에서 읽고, 쓰기는 기록했다가 넣을 때 잇는다(`EntityEdit.OnNav` 가 `EntityOp` 이기도 하다). 길을 찾거나 움직이는 조작은
  월드가 있어야 해서 전과 같이 던진다.
- **낚시찌:** 종류만으로는 못 만들지만(바닐라 공장이 null) 생성자는 공개다. 서버가 빈 낚시찌를 만들고 주인·자리·속도는 기록한 조작이 정한다. Paper 는 생성자에서 바로 `player.fishing` 을 채우지만
  우리는 월드에 넣을 때 채운다.
- **`moveTo`:** 전에는 `absMoveTo` 로 기록해 각도가 잘리고 아래 규칙이 빠졌다. 이제 `EntityOp.MoveTo` 다.
- **아이템 엔티티(고친 잘못):** 넣기 전의 `ItemEntity.getItem()` 이 늘 빈 스택이었다. 이제 엔티티 데이터 칸의 스택이다. 월드에 있을 때도 만든 순간의 복사본이 아니라 살아 있는 스택을 준다(주인 스레드에서.
  Bukkit `Item#getItemStack` 과 같은 길). 다른 스레드에서는 전과 같이 복사본이다.

## 순간이동하면 멈춘다 (`Entity.preserveMotion`)
Paper 의 `Entity.moveTo(x, y, z, yRot, xRot)` 는 처음 한 번만 속도를 남기고, 그 뒤에는 부를 때마다 속도를 지운다. 바닐라는 지우지 않는다. 서버도 Paper 를 따른다.
스포너와 드래곤처럼 Paper 가 `preserveMotion = true` 를 먼저 켜는 자리는 똑같이 켠다.

이 규칙 때문에 `LivingEntity.randomTeleport`(엔더맨, 후렴과)의 순서가 중요해졌다. 바닐라·Paper 는 자리를 잴 때 `setPos` 만 쓰고 성공했을 때만 `teleportTo` 를 부른다. 우리는 잴 때도 `moveTo` 를 써서, 실패한
순간이동이 이전 자리(`xo`)를 바꾸고 있었다. 순서를 맞췄다.

## 시험
`HeldPartsShellTest`(전체 껍데기) → `ShimHeldPartsProbe`.
