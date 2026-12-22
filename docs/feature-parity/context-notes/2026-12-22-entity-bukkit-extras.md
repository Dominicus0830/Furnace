# 엔티티 Bukkit 빈칸 채우기에서 배운 것 (2026-12-22)

- Paper `saveAsPassenger(tag, false)` 가 빼는 칸은 `Pos`·`UUID`·`WorldUUID*` 와, 재정의한 두 곳(`BlockAttachedEntity` 의 `TileX/Y/Z`, `Bee` 의 `hive_pos`·`flower_pos`)뿐이다. `Motion`·`Rotation` 은 남는다.
- `isCollidable` 이 꺼진 엔티티는 예외 목록에 있어도 밀리지 않는다. `EntitySelector.pushableBy` 가 `isCollidable` 을 먼저 보기 때문이다. Javadoc 의 "예외면 반대로" 와 다르다.
- `CraftPlayer.sendHurtAnimation` 은 보내기 전에 90 을 더한다(바이트코드). `playHurtAnimation` 과 같다.
- 월드 밖 엔티티의 세션에는 블록이 없다. 겹침 검사를 세션에서 읽으면 늘 "안 걸림" 이므로 던진다.
- 살아 있는 목록을 그대로 돌려주면 월드 밖에서 넣은 것이 기록되지 않는다. 넣기·빼기를 메서드로 두고 호환 쪽은 그것을 부르는 보기를 준다.
- `ugrep` 은 클래스 파일을 이진 파일로 보고 건너뛴다(`grep -rl` 이 빈 결과). 클래스에서 이름을 찾을 때는 바이트를 직접 읽는다.
