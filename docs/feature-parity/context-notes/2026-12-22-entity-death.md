# 죽음 처리 잇기에서 배운 것 (2026-12-22)

- NMS `LivingEntity.setHealth` 와 Bukkit `CraftLivingEntity.setHealth` 는 다르다. Bukkit 쪽만 0 일 때 `die(generic)` 를 부른다. 서버도 `setHealth`(값만)와 `dieFromApi`(값 + 죽음)를 나눠 쓴다.
- Paper `ServerPlayer.die` 는 `dead` 를 보지 않는다. 두 번 부르면 사망 이벤트도 두 번 난다. 몹은 `isRemoved() || dead` 에서 끝난다.
- 사망 소리는 피해 처리가 아니라 `CraftEventFactory.callEntityDeathEvent` 안의 `playDeathSound` 가 낸다. 피해를 거치지 않은 죽음에도 난다.
- 손 몸통 하나로 막힌 몸통 수십 개가 풀리는 자리는 "여러 클래스가 재정의하지만 서버도 같은 재정의를 가진" 메서드다. 이때 하위 재정의는 껍데기에서 지우고 서버 가상 호출에 맡긴다.
