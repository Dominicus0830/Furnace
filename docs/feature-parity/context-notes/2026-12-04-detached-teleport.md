# 월드 밖 NMS 엔티티의 teleport (2026-12-04)

근거: Paper 1.21.1 `CraftEntity#teleport(Location, TeleportCause, TeleportFlag...)`(패치 소스). 월드 밖 엔티티도 월드 검사 없이 같은 코드를 탄다.

## Paper 순서와 Furnace
1. 승객이 있거나(`isVehicle`) 지워졌으면(`isRemoved`) 거짓 → 지워졌으면 거짓. 월드 밖에서 서로 태운 탈것·승객이 달린 경우는 탑승 묶음이 끝날 때까지 `UnsupportedFeature`(조용히 틀리지 않게).
2. `EntityTeleportEvent(this, getLocation(), to)`: 취소하거나 `getTo()==null` 이면 거짓. 이벤트가 도착 위치를 바꿀 수 있다 → 바뀐 위치를 쓴다. 월드 밖에서도 Bukkit 이벤트를 shim(`CraftEntity#teleportDetached`)이 직접 낸다(월드 안은 서버 이벤트가 다리로 Bukkit 이벤트가 된다).
3. 탈것에서 내린다(`stopRiding`), 다른 월드면 `changeDimension` — 월드 밖 엔티티는 새 엔티티를 만드는 월드의 일이라 `UnsupportedFeature`(이벤트 전에 먼저 거른다).
4. `moveTo(x,y,z,yaw,pitch)` + `setYHeadRot(yaw)`(SPIGOT-619): shim `Entity#moveTo`·`setYHeadRot` 이 월드 밖에서는 기록해 넣을 때 재생한다.

## 아직 안 되는 것
`teleportAsync`(월드 밖 엔티티는 지금처럼 `UnsupportedFeature` 실패 future — Paper 는 도착 청크를 읽은 뒤 옮기는 월드의 일), 다른 월드로, `TeleportFlag`(승객 유지).
