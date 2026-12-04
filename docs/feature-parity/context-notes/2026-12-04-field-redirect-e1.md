# 필드 리다이렉트 실제 줄 E1 — 몹 hurtTime·hurtDuration·hurtMarked·속도 (2026-12-04)

설계: `docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md` 4장. 장치(PR 680·683·690·692) 위에 처음으로 실제 필드를 이었다.

## 이은 것
- `LivingEntity.hurtTime`·`hurtDuration`(int), `Entity.hurtMarked`(boolean): `entity.spec` 의 `=>` 줄 → `NmsEntityFields` → shim `furnaceField`/`furnaceSetField`
  → `EntityEdit.GetField`/`SetField`(`ChunkInternals.EntityField`) → 서버 `ChunkInternalsImpl.readField`/`writeField` 가 바닐라 필드를 그대로 읽고 쓴다.
- `getDeltaMovement`·`setDeltaMovement(Vec3)`·`setDeltaMovement(DDD)`·`addDeltaMovement` 는 같은 길의 `DELTA_MOVEMENT`(`@hand`).
- 월드 밖(`EntityType.create`) 엔티티: `SetField` 가 EntityOp 라 기록·재생된다. 읽기는 모래상자 서버 엔티티(`DetachedEntityData.field`)에서.
- hurtMarked 는 바닐라처럼 필드만 세운다 — 다음 추적(`EntityTracker.sendHurtMarked`) 때 서버가 아는 속도로 한 번 보내고 끈다.
  시험은 같은 틱에 넣은 좀비 둘(플러그인 바이트코드 / 서버 직접)이 받는 속도 패킷이 같은지로 본다(정기 속도 추적 박자까지 같아야 해서 "한 번"이 아니라 "같음"으로 잰다).

## 남긴 것(가정 아님, 다음 PR)
- 접속한 플레이어는 `UnsupportedNmsCall`. 플레이어 hurtTime 은 `PlayerVitals` 쪽이고, hurtMarked 보내기 규칙(서버가 아는 플레이어 속도)이
  Paper 와 맞춰지기 전에 이으면 넉백 패킷 수가 달라진다(E2).
- long·double·float 필드는 생성기가 아직 막는다(F).

## 기동 시간(플러그인 클래스 변환) — 실제 플러그인 100개, 14만 6,354 클래스, 이 장비 한 번 재기
| | 리다이렉트 없음 | 리다이렉트 있음 |
|---|---|---|
| 고치기 전 | 약 13.6초 | 약 22초(+6할) |
| 리플렉션 걸개 거름 좁힌 뒤 | — | 약 17초 |
| 조각 찾기를 String.indexOf 로 바꾼 뒤 | 약 4.0초 | 약 4.9초 |

- 원인 1: 리다이렉트가 있으면 리플렉션 걸개(설계 4.4 검토 4) 때문에 상수 풀에 `java/lang/reflect/Field`·`MethodHandles$Lookup` 이름만 있어도
  클래스를 열었다 — 2만 3,563 클래스가 더 열렸고 그중 리다이렉트 필드 이름이 있는 것은 1개. 이제 상수 풀의 메서드 참조(Field 읽기·쓰기,
  Lookup 필드 핸들 메서드)가 있을 때만 연다(`NmsClassTransformer.callsReflectAccess`). 걸개가 붙는 클래스는 6,340 → 6,302(빠진 38개는 걸개 대상 호출이 없는 것).
- 원인 2: 문턱(조각 찾기)이 바이트 하나씩 조각마다 다시 훑어 변환 시간 대부분을 썼다. 바이트를 Latin-1 문자열로 보고 `String.indexOf`(JIT 벡터 내장)로 찾는다.
  바이트 하나 = 글자 하나라 결과는 같다(`SceneAsmPrefilter` 금 파일 무변경).
- jar 밖 클래스(라이브러리·다른 플러그인) 두 번 읽기: 100개 jar 에서 0번. 리다이렉트 이름 필드를 플러그인 상속 클래스로 접근하고 그 상위가 jar 밖일 때만 읽는다.
- 실제 기동에선 불러오는 클래스만 변환하므로 위 숫자는 jar 전체를 한 번에 변환한 위쪽 한계다.
