# 2026-12-05 이식 다리: 엔티티 인자 kind (check=pos 줄)

- 블록 영역 `fallOn`·`stepOn`·`entityInside` 같은 줄이 `(Level, BlockPos, BlockState, Entity…)` 를 받는다. 그 줄은 칸의 주인 region 스레드에서 돈다. 인자 엔티티도 그 스레드가 주인이어야 한다(다른 region 이면 거절 — 서로 기다리면 교착).
- 첫 줄: `HayBlock#fallOn`, `SlimeBlock#stepOn`. 바닐라 식은 소스 기억으로 서버 몸통과 견줌 — **javap 대조 필요(러너)**: HayBlock.fallOn = `entity.causeFallDamage(f, 0.2F, fall())`, SlimeBlock.stepOn = |vy|<0.1 이고 조심스럽지 않으면 수평 × (0.4+|vy|*0.2) 뒤 super.stepOn.
- 시험 함정: 낙하 피해를 두 번 비교하려면 피격 무적 시간(틱)이 지나야 한다. 바닐라 `calculateFallDamage` 는 `ceil(10 × 0.2F)` 가 3(double 곱)이라 "2" 로 예측하면 틀린다 — 서버 직접 호출과 견주자.
- 못 한 것: 플레이어 인자(Player 핸들 변환), 엔티티를 돌려주는 줄, 엔티티가 받는 쪽이면서 다른 엔티티를 인자로 받는 줄(check=entity — 두 주인 스레드가 달라질 수 있어 따로 설계).
