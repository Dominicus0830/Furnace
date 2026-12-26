# 플러그인이 NMS 필드로 하는 일: VarHandle·레지스트리 표·onLoad 의 레벨 데이터 (2026-12-26)

1.21.4 에서 CommandAPI·Terra 가 안 켜진 까닭 가운데 1.21.1 에도 있던 것을 고쳤다. 특정 플러그인을 보는 코드는 없다.

| 원인 | 고침 |
|---|---|
| 접근자로 이어 둔 NMS 필드의 `VarHandle` 을 거절했다(`Field`·`MethodHandle` 만 됐다) | `NmsVarHandles`: 플러그인 코드의 `get`·`set` 류 호출을 접근자로 돌린다. 원자성을 지킬 수 없는 `compareAndSet`·`getAndAdd` 류와 변환되지 않은 코드의 접근은 예외 |
| onLoad 에서 `getWorldData`·`getWorldPath` 가 "no world is loaded yet" | 월드는 이미 있고 Bukkit 목록에서만 감춰져 있다. `CraftServer.furnaceMainWorld()` 로 읽는다 |
| 서버 월드의 `getDataConfiguration` 이 늘 기본값이었다 | 지금 켜진·꺼진 데이터팩과 서버에 켜진 기능을 준다 |
| `MappedRegistry` 의 비공개 표(`byKey`·`byId`·`tags`…)가 비어 있었다 | `NmsRegistryFields`: 서버 레지스트리를 비추는 읽기 전용 보기 |
| `HolderSet.Named.bind`·`Holder.Reference.bindTags` 가 서버 태그와 따로 놀거나 거절됐다 | 바이옴은 서버 태그가 바뀐다. 다른 레지스트리는 같은 내용이면 받고, 바꾸려 하면 예외 |
| 생성기를 바꾼 월드의 `/locate biome` 이 원래 생성기의 바이옴만 찾을 수 있다고 봤다 | `possibleBiomeIds` 가 바꿔 끼운 생성기의 바이옴을 준다 |
| `LateBiomeTags`: 뺐다가 되돌린 바이옴이 "더한 것"에도 남아 다시 빼도 안 빠졌다 | 되돌리면 뺀 기록만 지운다 |

함정: `MethodHandles.filterCoordinates` 는 Java 21 에서 미리 보기 API 라 리플렉션으로 부른다. ref 틀에 멤버를 더하면 `:furnace-compat-paper:shimLock` 으로 잠금 파일을 다시 쓴다.

1.21.3·1.21.4 로 올릴 때: 1.21.4 에는 PR 1707 로 같은 고침이 이미 있다(그쪽 것을 고른다). 1.21.3 의 레지스트리 필드 이름은 `tags` 가 아니라 `frozenTags`·`allTags` 이고, `MinecraftServer.fuelValues` 쓰기도 있어야 한다(1.21.2 부터 생긴 필드).
