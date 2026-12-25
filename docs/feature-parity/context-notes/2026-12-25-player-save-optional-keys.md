# 플레이어 저장: 있을 때만 쓰는 칸은 지울 목록에도 넣는다 (2026-12-25)

- 저장은 옛 파일(모르는 칸 보존) 위에 덧쓴다. `PlayerVitals.save` 가 자기 태그에서 `remove` 해도 옛 파일의 칸은 지워지지 않는다. 지우는 것은 `PlayerData.VITALS_KEYS` 뿐이다.
- `active_effects`·`ShoulderEntityLeft/Right`·`TicksFrozen`·`Glowing`·`Silent`·`NoGravity`·`CustomNameVisible`·`HasVisualFire`·`current_explosion_impact_pos` 와 `Bukkit.*`·`Paper.*` 일부가 빠져 있었다.
  효과가 걸린 채 한 번 저장되면, 효과가 끝나거나 `/effect clear` 로 지운 뒤 나갔다 들어와도 저장 때 남은 시간으로 되살아났다(오프라인 서버와 봇으로 확인).
- 바닐라 1.21.1 이 있을 때만 쓰는 칸과 모두 견주었다. Furnace 가 읽지도 쓰지도 않는 `enteredNetherPosition`·`CustomName` 은 모르는 칸으로 그대로 둔다. `Sleeping*` 은 바닐라로 돌아갔을 때 자는 상태가 되므로 지운다. `RootVehicle` 은 따로 덧쓰고 지운다.
- 새 칸을 "있을 때만" 쓰면 `VITALS_KEYS` 에도 넣는다.
