# 필드 리다이렉트 실제 줄 E1 — 몹 hurtTime·hurtDuration·hurtMarked·속도 (2026-12-04)

설계: `docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md` 4장. 장치(PR 680·683·690·692) 위에 처음으로 실제 필드를 이었다.

## 이은 것
- `LivingEntity.hurtTime`·`hurtDuration`(int), `Entity.hurtMarked`(boolean): `entity.spec` 의 `=>` 줄 → `NmsEntityFields` → shim `furnaceField`/`furnaceSetField`
  → `EntityEdit.GetField`/`SetField`(`ChunkInternals.EntityField`) → 서버 `ChunkInternalsImpl.readField`/`writeField` 가 바닐라 필드를 그대로 읽고 쓴다.
- `getDeltaMovement`·`setDeltaMovement(Vec3)`·`setDeltaMovement(DDD)`·`addDeltaMovement` 는 같은 길의 `DELTA_MOVEMENT`(`@hand`).
- 월드 밖(`EntityType.create`) 엔티티: `SetField` 가 EntityOp 라 기록·재생된다. 읽기는 모래상자 서버 엔티티(`DetachedEntityData.field`)에서.
- hurtMarked 는 바닐라처럼 필드만 세운다 — 다음 추적(`EntityTracker.sendHurtMarked`) 때 서버가 아는 속도로 한 번 보내고 끈다.
  시험은 같은 틱에 넣은 좀비 둘(플러그인 바이트코드 / 서버 직접)이 받는 속도 패킷이 같은지로 본다(정기 속도 추적 박자까지 같아야 해서 "한 번"이 아니라 "같음"으로 잰다).

## 함정
- 실제 리다이렉트가 생기면 `hasRedirects` 가 참이 되어 Field.set* 은 장벽 걸개 `afterFieldSet` 대신 리다이렉트 걸개(`afterFieldSetShort` 등, 장벽 알림 포함)로 간다.
  호출 이름을 세는 시험은 둘을 함께 센다(`NmsMirrorTest.transformerInstallsBarriers`).
- 리플렉션 걸개는 문턱 없이(설계 4.4 검토 4) `Field`·`Lookup` 이름만 있어도 클래스를 연다 → `scene-compat-asm-prefilter` 의 changed 수가 늘었다(금 파일 갱신).
  실제 플러그인 100개(14만 6,354 클래스)에서 변환 시간이 약 13.6초 → 약 22초. 문턱 가속은 따로 PR(결과 같은 조각 찾기 / 결과가 바뀌는 걸개 거름을 나눠서).
- jar 밖 클래스(라이브러리·다른 플러그인) 두 번 읽기: 100개 jar 에서 0번.

## 남긴 것(다음 PR)
- 접속한 플레이어(E2, NPC 가짜 플레이어 포함)는 `UnsupportedNmsCall`. hurtMarked 보내기 규칙(서버가 아는 플레이어 속도)을 Paper 와 맞춘 뒤 잇는다.
- long·double·float 필드(F).
