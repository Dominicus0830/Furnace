# 필드 짝 증명기 1단계(2026-12-06)

연구 문서: 공유 폴더 `furnace/research-2026-12-06/auto-blockers-research.md` 2장.

- `tools/runner/proof/FieldProof.java`: 명세의 `=> server` 줄마다 Paper 필드와 서버 엔티티 필드가 늘 같은 값인지 바이트코드로 증명한다.
  관문 0(거부 규칙: @VanillaPort 짝·같은 이름·같은 형식·인스턴스·쓰기면 둘 다 final 아님·Paper 필드 핸들 없음·정렬이 다른 필드를 가리키지 않음),
  관문 1(쓰기 닫힘: Paper 의 쓰기 메서드와 서버 쓰기 메서드가 짝지어지고 쓰는 상수 모음·생성자 상수가 같음). 하나라도 못 보이면 "못함".
- 모드 `check <줄 목록>`(관문, 못함이 있으면 종료 1), `all`(명세 전부), `suggest`(아직 없는 증명 가능 줄을 명세 꼴로).
- 러너 관문(`gate.sh` 2b): 명세에 새 `=> server` 줄(`new-redirects.py` — 클래스 블록이 다른 .spec 으로 옮겨 간 줄은 새 줄이 아님)이 있으면
  러너 사본 `$G/proof/FieldProof.java` 로 증명한다. 증명기는 PR 사본을 쓰지 않는다(PR 이 증명기를 고쳐 스스로 통과하지 못하게) — 러너 사본 갱신 필요.
- `=> server=별칭`: 서버 클래스 이름이 바닐라와 다를 때(MushroomCow→Mooshroom, EnderMan→Enderman). 생성기 색인 키가 `별칭#필드`.
- 숫자: 증명 줄 153/259(12-05 손 줄 74 + 새 줄 79). 증명 못 한 옛 줄 106 은 대부분 정렬 모호(같은 메서드에서 여러 필드)·메서드 구조 다름(Bee.aiStep) — 틀린 줄이라는 뜻은 아니다.

## 함정
- 잠금(shim-1.21.1.lock) F 줄은 클라우드에서 `shimLock` 을 못 돌린다(서명표 없음) → Paper jar 의 접근 플래그를 그대로 옮겨 이름순으로 넣었다(`F 소유 이름 서술자 접근 -`).
- 하위 클래스가 같은 이름 필드를 선언하면(LivingEntity.speed ↔ Squid.speed) `ShimSpecBuildTest` 의 가림 검사가 걸린다.
  하위 필드도 리다이렉트면 해석이 하위 접근자에서 멈추므로(Paper 에서도 하위로 부른 GETFIELD 는 하위 필드) 가림이 아니다 — 검사를 그렇게 고쳤다.
- entity-data.spec 의 클래스 블록을 다른 .spec 으로 옮길 때는 표지(>>> … <<<) 줄을 `class` 줄 바로 뒤에 그대로 두면 `entity-data-spec.py` 가 그 자리에서 다시 쓴다.
