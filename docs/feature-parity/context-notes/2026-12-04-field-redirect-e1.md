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

## 변환 문턱 가속(뒤 PR, 금 파일 무변경)
- 조각 찾기: 클래스 바이트를 Latin-1 문자열로 한 번 만들고(`latin1`) `String.indexOf`(JIT 벡터 내장)로 찾는다. 바이트 하나 = 글자 하나라 결과 같음.
- 리다이렉트 문턱: Field·Lookup 이름이 있어도 상수 풀에 변환기가 바꾸는 메서드 참조(`ReflectionRewriter.REWRITTEN_CALLS` — 걸개 목록에서 생성,
  Class·Lookup 의 NMS 멤버 다리 포함)가 있을 때만 연다. 처음 시도는 다리 이름을 빠뜨려 XSeries·cloud-bukkit 의 클래스 5개가 덜 바뀌었다(검토가 잡음).
- 실제 플러그인 100개(146,354 클래스): 리다이렉트 없음 약 13.6초 → 약 2.4초, 있음 약 22초 → 약 3.0초. changed 6,340 은 그대로.

## PR F — long·double·float 필드 열기
- 생성기 막음을 풀었다. GETFIELD·PUTFIELD·핸들은 형식과 상관없이 같은 길이다.
- 리플렉션 `Field.setLong`·`setDouble`(범주 2 값)은 스택만으로 [f, t, v, f, t, v] 를 만들 수 없다(2칸 항목 두 개를 위아래로 바꾸는 명령이 없다).
  그 메서드의 원래 maxLocals 뒤 한 칸에 값을 잠시 둔다(`FIELD_WIDE_SETS`). 두 명령 사이에 분기 대상이 없어 기존 스택 맵 프레임과 충돌하지 않는다.
  maxLocals 는 그 참조가 상수 풀에 있는 클래스만 미리 읽는다(이름을 바꾼 뒤 이름 + 서술자로 — 껍데기 클래스는 메서드를 지워 순서가 어긋난다).
- `setLong` 은 long·float·double 필드에, `setDouble` 은 double 필드에만 닿는다(좁히기는 원래 호출이 던진다 — 걸개까지 가지 않음).

## E2 첫 단계 — 플레이어 hurtTime·hurtDuration
- 접속한 플레이어·월드 밖 가짜 플레이어(FAWE·NPC 꼴 `new ServerPlayer`) 모두 `ChunkInternals.playerField`/`setPlayerField` → `PlayerVitals` 잠금으로 어느 스레드에서든.
- `hurtDuration` 을 `PlayerVitals` 에 더했다: 바닐라 `LivingEntity.hurt` 처럼 새로 맞을 때 `hurtDuration = 10; hurtTime = hurtDuration`. 저장하지 않는다(바닐라 NBT 에 없음).
  `animateHurt`·`handleDamageEvent` 의 같은 대입은 클라이언트 쪽이다.
- 속도(`getDeltaMovement` 류)·`hurtMarked` 는 아직 `UnsupportedNmsCall`. Paper 는 서버가 플레이어 속도를 매 틱 스스로 계산한다(`LivingEntity.aiStep`·`travel`)
  — 근사 금지라 그 이식 설계 뒤에 잇는다(코디네이터 결정 12-04: C 지금, A 설계 뒤).
