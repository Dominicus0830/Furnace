# 해도 되는지 묻기, 누가 취소했나, 전투·사망 정보

## 해도 되는지 묻기 — `Furnace.protection()`
```java
var r = server().protection().canBreak(player, "minecraft:overworld", pos);
if (!r.allowed()) player.sendMessage(Text.text("막힘: " + r.rule() + " " + r.plugin()));
```
`canBreak`·`canPlace`·`canAttack` 은 아무것도 바꾸지 않는다. 그 칸(대상)을 가진 region 스레드에서 부른다.

서버 규칙(게임 모드, 높이, 월드 보더, 스폰 보호, PvP·팀, 무적)을 먼저 보고, 통과하면 같은 동작의 이벤트를 시험용으로 낸다.
그래서 기존 보호 플러그인(Bukkit 플러그인 포함)은 고치지 않아도 답한다.

시험용 이벤트의 약속:
- `event.isSimulated()` 가 true.
- MONITOR 처리기는 불리지 않는다(기록 플러그인에 없던 일이 남지 않게).
- LOWEST~HIGHEST 처리기가 취소 말고 다른 일(보상 지급 등)을 하면 그 일은 일어난다. `isSimulated()` 면 건너뛴다.

## 누가 취소했나 — `event.cancelledBy()`
취소 상태로 만든 플러그인 이름. 풀렸거나 서버가 처음부터 취소한 채 낸 이벤트면 null.
```java
events.subscribe(this, BlockBreakEvent.class, EventPriority.MONITOR, false,
        e -> { if (e.isCancelled()) log(e.pos() + " <- " + e.cancelledBy()); });
```

## 전투·사망
- `PlayerCriticalHitEvent`: 근접 치명타를 켜고 끄고 배율을 바꾼다. 처리기가 없으면 바닐라 그대로.
- `EntityDamageEvent#weapon()`: 주 손 아이템, 화살이면 쏜 활·쇠뇌, 삼지창이면 그 삼지창.
- `DeathDropsSpawnedEvent`: 죽으며 떨어진 아이템 개체(몹·플레이어). 무덤 플러그인이 주변을 뒤지지 않아도 된다.
