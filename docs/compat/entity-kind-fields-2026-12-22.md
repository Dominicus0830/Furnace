# 엔티티 종류별 필드, 갑옷 거치대, 습격 (2026-12-22)

## 문제
Paper 몸통을 그대로 복사하려면 그 몸통이 읽고 쓰는 필드가 껍데기 세계에 있어야 한다. 엔티티 종류마다 하나씩 있는 필드(약 270개)가 없어 메서드 약 480개가 던지고 있었다.

## 해법: 필드마다 "값이 어디 있나"로 가른다

| 갈래 | 명세 | 값 |
|---|---|---|
| 서버가 같은 이름으로 든다 | `=> server`(증명기가 증명하는 칸) 또는 `NmsEntityServerFields` 손 접근자 | 서버 엔티티의 필드 |
| Paper 서버에서도 늘 처음 값이다(화면 쪽에서만 바뀐다) | `=> client [= 처음 값]` | shim 객체가 스스로 든다 |
| 서버 값에서 바로 나온다 | 접근자 이름 | `NmsEntityFields` 의 손 접근자 |
| 서버 틱이 바꾸는데 우리 서버에는 없다 | (줄 없음) | 던진 채 둔다 |

마지막 갈래가 중요하다. 닭 날개·앵무새 날개·늑대 고개·말 입 모양처럼 **Paper 서버도 틱마다 바꾸는** 값을 "처음 값"으로 채우면 틀린 값이 조용히 나간다.

### 손 접근자가 다루는 형 (`NmsEntityServerFields`)
러너의 필드 짝 증명기는 원시형·UUID·열거형만 증명한다. 아래 형은 손 접근자로 잇는다(까닭: `../feature-parity/context-notes/2026-12-22-unproven-field-pairs.md`).
위치(`BlockPos`)·벡터(`Vec3`)·방향(`Direction`, 서버는 0~5, 없으면 -1)·엔티티(UUID 로 오간다)·피해 원인(`DamageSource`)·몹이 쥔 목표(`Goal`).

- 엔티티·피해 원인 쓰기는 이 region 이 보는 엔티티만 받는다. 아니면 `UnsupportedNmsCall`(null 로 바꿔 넣지 않는다).
- 목표는 선택기에 든 것과 같은 shim 객체가 나온다. 다른 몹의 목표는 거부한다.
- 피해 원인은 읽을 때마다 새 객체다. Paper 는 맞을 때의 그 객체를 준다(`==` 비교만 다르다).

### `=> client`
`isClientSide` 안이나 서버가 부르지 않는 메서드에서만 쓰이는 필드만 넣는다(Paper 바이트코드의 PUTFIELD 를 모두 보고 골랐다). 땅속에서 나오는 워든의 애니메이션처럼 서버 쪽에서도
시작되는 것은 뺐다. 명세: `entity-client.spec`.

## 갑옷 거치대
- 자세 필드 6개는 동기화 칸(`DATA_*_POSE`)을 그대로 읽고 쓴다. Paper 의 `noTickPoseDirty` 는 "틱을 끈 거치대의 밀린 자세" 표시인데 우리는 밀리지 않아 늘 거짓이다.
- `handItems`·`armorItems` 는 몹과 같은 묶인 목록(`NmsLinkedEquipment`)이다.
- **서버 고침:** 거치대의 투명은 투명 효과가 아니라 마지막으로 정한 값(`invisible`)이다. 전에는 효과가 바뀌면 투명이 풀렸다.

## 월드 밖 장비 (고친 잘못)
월드에 넣기 전 몹에게 `setItemSlot` 으로 준 장비가 넣을 때 사라졌다. 이제 월드 밖 상태에 기록되고, 놓은 뒤 고친 스택도 넣기 직전에 기록한다(`Entity` 의 넣기 경로 → `furnaceFlushEquipment`).

## 마지막 피해 원인
서버 생물은 종류와 때린 쪽만 들고 있었다. 이제 바닐라 `lastDamageSource` 처럼 원인·직접·위치까지 든다. 접속한 플레이어도 같다(`PlayerVitals.LastDamage`, 부활하면 없어진다).

## 습격
`Raid`·`Raids` 의 메서드를 서버 습격의 같은 메서드로 보낸다(`ChunkInternals.RaidCall` → `RaidCalls`). 습격은 중심 칸의 소유 스레드에서만 만진다.

던지는 것: 플러그인이 만든 `new Raid(…)`, 목록 밖 습격을 새로 만드는 `getOrCreateRaid` 갈래, 월드 밖 습격자의 합류, 이 region 밖으로 중심 옮기기, `Raids.tick`(서버 틱이 돌린다).

## 결과 (로컬)
던지는 메서드 3,125 → 2,889(−236). 시험: `o3/EntityKindFieldsShellTest`(`ShimEntityKindFieldsProbe`).

## 남은 것
벌·오실롯·마녀의 안쪽 목표 클래스, 드래곤 부위·전투, 상자 수레·배의 보관함, 말 보관함, 전투 기록(`combatTracker`), 엔티티 추적기, `spawnReason`.
