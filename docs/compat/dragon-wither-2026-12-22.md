# 드래곤 전투·드래곤 부위·위더 보스바 (2026-12-22)

## 문제
`EnderDragon.dragonFight`, `ServerLevel.dragonFight`, `WitherBoss.bossEvent`, 드래곤의 부위 8개, 위더 머리 각도 배열이 껍데기 세계에 없었다. 드래곤·위더 클래스와 드래곤
행동 단계(phase), 엔드 전투 클래스의 Paper 몸통이 거의 다 던졌다.

## 전투: Paper 객체 하나를 서버 전투에 묶기
- `NmsDragonFight` 가 레벨마다 Paper `EndDragonFight` 를 하나 만들어 서버 전투에 묶는다. `ServerLevel.dragonFight` 와 드래곤의 `dragonFight` 는 같은 객체다.
- 값 필드는 `=> bound`(서버 값), 상태를 바꾸는 메서드(`tick`·`setRespawnStage`·`spawnExitPortal`…)는 `-> @bound`(서버 메서드 한 번). 읽기만 하는 나머지는 Paper 몸통이 돈다.
- 관문 목록은 서버와 같은 객체를 나눠 쓴다(`shareGateways`). 플러그인이 목록을 고치면 서버 전투가 그대로 본다.
- 다리는 `ChunkInternals.dragonFight*Now` → 서버 `DragonFightCalls`. 전투의 주인 region(엔드 0,0 청크)에서만 부를 수 있다.
- 플러그인이 `new EndDragonFight(…)` 로 만든 전투는 자기 필드로 돈다. 그것을 레벨이나 드래곤에 다는 것은 던진다(서버 전투가 둘이 될 수 없다).

## 보스바: `NmsLiveBossEvent`
- 위더·드래곤·습격의 막대가 서버 막대 하나를 비춘다. 읽기는 서버 값, 쓰기는 서버로 가고 패킷은 서버가 보낸다.
- 월드 밖 위더의 막대에 쓴 것은 모아 두었다가 월드에 들어갈 때 바꾼 것만 옮긴다.

## 배열 필드
바닐라에서 `final` 인 배열(`positions`·`xRotHeads`…)은 서버 배열 그 자체를 준다. 복사본을 주면 플러그인이 칸을 고쳐도 서버가 모른다. 월드 밖에서 고친 배열은 월드에
들어갈 때 서버 배열로 옮긴다(`furnaceArrayField`·`furnaceFlushDetached`).

## 남은 것
`EnderDragonPart` 생성자·`getPickResult`, `PrimaryLevelData.endDragonFightData`(저장은 서버가 따로 한다).

시험: `o3/DragonWitherShellTest`(`ShimDragonWitherProbe`).
