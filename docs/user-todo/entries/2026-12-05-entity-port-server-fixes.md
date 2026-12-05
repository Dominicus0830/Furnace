# 서버 몸통을 Paper/바닐라대로 맞춘 세 건 (영역 2 이식 줄 작업 중 발견)

코디네이터 확정(도미니코 위임): "Paper≠바닐라면 호환 면은 Paper". 각 항목은 Paper 1.21.1 javap 와 서버 소스를 견줘 확인했다.

1. **포털 대기 틱**(`Entity.getDimensionChangingDelay`): 서버는 늘 300 이었는데 Paper·바닐라는 첫 승객이 플레이어면 플레이어 값(10). 플레이어가 탄 탈것의 포털 대기가 짧아진다(바닐라와 같음).
2. **좀비 낮에 타기**(`Zombie.isSunSensitive`): Paper 의 `shouldBurnInDay` 필드(기본 참 = 바닐라와 같음, `setShouldBurnInDay`). 허스크·드라운드는 거짓 그대로.
   - 저장: Paper 처럼 `Paper.ShouldBurnInDay` 를 늘 쓰고 읽는다 — **코디네이터 확정(도미니코 위임)**: "Paper≠바닐라면 호환 면은 Paper"(Paper 서버로 옮긴 월드와 같은 데이터).
3. **화살 noPhysics**(`AbstractArrow.setNoPhysics/isNoPhysics`): 서버는 깃발 비트만 쓰고 읽었는데 바닐라 서버 쪽은 `Entity.noPhysics` 필드를 함께 쓰고 읽는다. 충성 삼지창 귀환 중에 밀침·충돌 검사가 바닐라처럼 바뀐다.

시험: `VanillaDivergenceFixesTest`.
