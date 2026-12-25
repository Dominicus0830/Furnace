# 1.21.1 폭발에서 바닐라와 어긋나 있던 넷 (2026-12-25)

1.21.3 폭발을 옮기며 두 본문을 견주다 찾았다. 1.21.1 바닐라 본문(`BlockBehaviour.onExplosionHit`·`Explosion.addOrAppendStack`·
`Explosion.canTriggerBlocks`·`SimpleExplosionDamageCalculator`)으로 다시 확인했고, `ver/1.21.3` 에는 이미 들어 있다.

- **부서진 블록의 `spawnAfterBreak`** 를 부르지 않아 벌레 먹은 돌이 폭발로 부서져도 좀벌레가 나오지 않았고, 플레이어가 일으킨 폭발(TNT·엔드 수정)로
  부순 광석이 경험치를 주지 않았다. 전리품을 뽑기 **앞**에 부른다. 경험치 여부는 `getIndirectSourceEntity() instanceof Player` 이다.
- **떨군 스택 합치기**: 바닐라는 두 스택의 합이 최대 개수를 넘으면 아예 합치지 않는다(`ItemEntity.areMergable`). 우리는 채울 수 있는 만큼 나누어 담았다.
  최대 16개짜리(눈덩이·표지판)에서만 갈린다.
- **브리즈의 윈드 차지**는 `mobGriefing` 이 꺼져 있으면 문·버튼·종·촛불을 움직이지 않는다. 플레이어의 것은 규칙과 무관하다.
- **나는 플레이어**(`abilities.flying`)는 윈드 차지·바람 충전 효과·돌풍 마법 부여에 밀리지 않는다(밀림 배수 0).

시험: `ExplosionBlockDropsTest`.
