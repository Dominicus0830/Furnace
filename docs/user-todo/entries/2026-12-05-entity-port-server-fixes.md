# 서버 몸통을 Paper/바닐라대로 맞춘 세 건 (영역 2 이식 줄 작업 중 발견)

코디네이터 확정(도미니코 위임): "Paper≠바닐라면 호환 면은 Paper". 각 항목은 Paper 1.21.1 javap 와 서버 소스를 견줘 확인했다.

1. **포털 대기 틱**(`Entity.getDimensionChangingDelay`): 서버는 늘 300 이었는데 Paper·바닐라는 첫 승객이 플레이어면 플레이어 값(10). 플레이어가 탄 탈것의 포털 대기가 짧아진다(바닐라와 같음).
2. **좀비 낮에 타기**(`Zombie.isSunSensitive`): Paper 의 `shouldBurnInDay` 필드(기본 참 = 바닐라와 같음, `setShouldBurnInDay`). 허스크·드라운드는 거짓 그대로.
   - 저장: Paper 는 `Paper.ShouldBurnInDay` 를 늘 쓰지만, 늘 쓰면 모든 좀비의 저장 데이터가 바닐라와 달라져 장면 금 파일 5개(explosion·mobs·chase·farm·activation)의 해시가 바뀐다(실제로 CI 에서 확인). 금 파일 갱신은 바닐라 근거와 독립 검토가 필요하므로 **거짓일 때만 쓰고, 읽기는 Paper 와 같게** 했다.
   - **결정 필요(코디네이터가 "늘 쓰기"를 요청했으나 금 파일 규칙과 충돌)**: 늘 쓰려면 금 파일 5개 bless + 독립 검토가 따로 필요하다. 추천: 지금처럼 거짓일 때만. 안 하면? Paper 서버가 이 월드를 읽을 때 키가 없으면 기본 참으로 읽으므로 동작은 같다.
3. **화살 noPhysics**(`AbstractArrow.setNoPhysics/isNoPhysics`): 서버는 깃발 비트만 쓰고 읽었는데 바닐라 서버 쪽은 `Entity.noPhysics` 필드를 함께 쓰고 읽는다. 충성 삼지창 귀환 중에 밀침·충돌 검사가 바닐라처럼 바뀐다.

4. **몹 햇빛에 타는 판정**(`Mob.isSunBurnTick`): 바닐라 바이트코드는 `isInPowderSnow` 뿐 아니라 `wasInPowderSnow`(방금 가루눈에서 나옴)도 젖은 것으로 본다. 서버는 앞의 것만 봤다. 카드 시범(`research-2026-12-05/pair-cards.md` 카드 B)이 찾았고 바이트코드로 확인했다.

시험: `VanillaDivergenceFixesTest`.
