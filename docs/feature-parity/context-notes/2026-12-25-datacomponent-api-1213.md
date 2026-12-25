# 1.21.3 데이터 구성 요소 API (Paper io.papermc.paper.datacomponent)

- 값은 아이템에 따로 두지 않고 Furnace 컴포넌트(SNBT)를 그대로 읽고 쓴다. 변환은 `compat/paper/datacomponent/ComponentCodecTable` 하나, 기본값·패치 규칙은 서버 `ItemSupport`.
  그래서 ItemMeta 와 늘 같은 값을 본다. 새 판에서 컴포넌트 저장 꼴이 바뀌면 서버 `DataComponents` 와 이 표를 같이 고친다.
- `map_post_processing` 은 저장하지 않는(transient) 종류라 `ItemSupport.get/set` 이 거절한다. `ComponentAccess` 가 컴포넌트 맵을 직접 다룬다.
- Paper 1.21.3 의 `getDataTypes` 는 API 가 내놓지 않는 컴포넌트(custom_data 등)가 있으면 IllegalArgumentException 이 난다(코드로 확인, 실행 확인은 안 함). Furnace 는 그 종류를 빼고 준다.
- `DataComponentTypes` 상수는 59개다(인계 문서의 58 은 잘못 센 것).
- `BlockItemDataProperties.Builder` 에는 값을 넣는 메서드가 없다(Paper 와 같음).
- 관문: `ItemType` 에 default 메서드를 더하면 `craft-live-api-methods-<판>.txt` 의 CraftItemType 줄이 늘어 `fullShellsTest` 가 실패한다. `--tests '*CraftLiveMethodsTest' -Dfurnace.craftLive.write=true` 로 2분이면 다시 적는다.
- `ItemStack` 에 공개 메서드를 더하면 `T076LazyEventContentTest` 의 변경/읽기 분류표와 `ops` 목록·개수에 적어야 한다.
