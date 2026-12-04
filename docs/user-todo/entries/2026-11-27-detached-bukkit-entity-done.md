# 월드 밖 NMS 엔티티의 Bukkit 엔티티 — 구현 끝, 남은 빈칸 (2026-11-27)

**코디네이터 확정(도미니코 위임): Paper 처럼 맞춘다**(`2026-11-27-entity-detached-bukkit.md`)를 구현했습니다. 이제 `EntityType#create` 로 만들어 아직 월드에 넣지 않은 엔티티에서 `getBukkitEntity()` 를 꺼내면 그 종류의 Bukkit 엔티티가 나옵니다(이름·무적·갑옷 거치대 크기 같은 쓰기를 기록해 두었다가 월드에 넣을 때 그대로 적용, 넣은 뒤에도 같은 객체).

| 무엇 | Paper 는 | Furnace 는 | 추천 |
|---|---|---|---|
| 월드 밖 엔티티에 물약 효과를 걸거나 지울 때 `EntityPotionEffectEvent` | 낸다(월드 밖도) | 월드 안(PR 678)·월드 밖(2026-12-04) 모두 낸다 | 끝남 |
| `remove()` 의 `EntityRemoveEvent` | 낸다 | 월드 안(2026-12-04 PR 685)·월드 밖(같은 날) 모두 낸다 | 끝남 |
| 월드 밖 엔티티끼리의 탑승(`addPassenger`·`removePassenger`·`eject`·`leaveVehicle`·`getPassengers`·`getVehicle`)과 탄 묶음의 `save`(Passengers)·`teleport` | 된다(탑승·내림 이벤트는 valid 가 아니라 없다) | 2026-12-04 에 끝남 | 끝남 |
| 월드 밖 엔티티끼리 강제 없는 `startRiding`(보트 둘·수레 하나·다시 타기 기다림) | 규칙대로 | 2026-12-04 에 같게 함(서버 샌드박스에 연결을 거울처럼 둠) | 끝남 |
| 월드 밖 엔티티와 월드 안 엔티티를 서로 태우기 | 막지 않지만 뜻이 정해진 동작이 아님(월드에 없는 엔티티가 탈것의 승객 목록에 낌) | 분명한 오류 | 그대로 두는 것을 추천 — 필요한 플러그인이 나오면 모양을 따로 정함(`2026-12-04-detached-mounting-rules.md`) |
| 월드 밖 엔티티의 스케줄러(`getScheduler()`) | 쌓아 두었다가 넣은 뒤부터 돈다, 넣지 않고 지우면 retired 콜백 | 2026-12-04 에 같게 함 | 끝남 |
| 월드 밖 엔티티의 `readNbt`·`editNbt`(Furnace API) | Bukkit 에 대응 호출 없음 | 분명한 오류(NMS `save`·`load` 는 됨) | Paper 와 같게 두는 것이 맞음 |
| 월드 밖 엔티티의 `teleportAsync`·다른 월드로 teleport | teleportAsync 는 칸을 읽고 옮김, 다른 월드는 경고만 하고 안 옮기며 참 | 2026-12-04 에 같게 함 | 끝남 |

- 안 하면? 플러그인이 이 값을 부르면 조용히 틀린 값이 아니라 무엇이 빠졌는지 알려 주는 오류를 받습니다. 이벤트가 안 나가는 두 가지는 월드 안 엔티티도 같아 새로 생긴 차이는 아닙니다.
- 근거·표: `docs/feature-parity/context-notes/2026-11-27-detached-bukkit-entity.md`.
