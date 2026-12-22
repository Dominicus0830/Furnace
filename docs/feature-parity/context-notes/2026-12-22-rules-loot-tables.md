# 게임 규칙 표·전리품 표·데이터 팩 폴더 뿌리에서 배운 것 (rules-loot-tables) — 2026-12-22

- **손 필드가 Paper 와 이름은 같고 형이 다르면 전체 껍데기에 필드가 두 개 생긴다.** 복사한 Paper 몸통은 자기 형의 빈 필드를 읽어 조용히 틀린다. `LootContextParamSets.REGISTRY` 가 `Map` 이어서 전리품 표 코덱이 빈 `BiMap` 을 봤고, 표의 `type` 이 풀리지 않았다. 손 필드는 Paper 형 그대로 적는다.
- **반대로 Paper 몸통이 조용히 틀리게 될 필드는 이름을 다르게 둔다.** 월드에 묶인 `GameRules$BooleanValue` 는 값을 서버 월드에서 읽는다. 월드 밖 값을 `loose` 에 두면 `value` 를 바로 만지는 몸통은 복사되지 않고 막힌 채 남는다.
- **월드에 묶인 규칙 묶음은 `GameRules.furnaceOf(world)` 로 만든다.** 값 객체가 월드와 규칙 id 를 들고 읽고 쓴다. 바뀔 때 할 일(접속자에게 알리기 등)은 서버가 하므로 묶인 값의 `onChanged` 는 비어 있다.
- **데이터 팩의 표는 내용을 읽으면 던진다.** `pools`·`functions` 자리에 던지는 목록을 넣었다. 그래서 `VaultBlockEntity$Server` 처럼 표를 굴리는 Paper 몸통은 살아났지만 데이터 팩 표를 넘기면 여전히 `UnsupportedNmsCall` 이다. 굴리기는 서버로 간다.
- **전리품 이벤트 자리.** Paper `LootTable.fill` 은 굴리기 → `callLootGenerateEvent` → 빈 칸 섞기 → 나누기 순서다(바이트코드로 확인). PR #667 의 둘째 커밋이 나눈 뒤로 옮겨 둔 것을 되돌렸다.
- **람다가 라이브러리 형을 돌려주면 클래스 검증이 그 형을 읽는다.** `() -> IntegerArgumentType.integer(min, max)` 를 `ArgumentType<?>` 로 돌려주면 Brigadier 가 없는 서버에서 클래스가 안 올라간다. `(ArgumentType<?>) (Object)` 를 거치면 된다. `catch` 에 적은 예외 형도 검증 때 읽히니 `Exception` 으로 잡고 `instanceof` 로 가른다(`CompatLinkTest` 가 잡는다).
- **`AdventureCodecs` 를 몸통 복사 대상에 넣으면 막힌 수가 늘었다**(2,870 → 2,905). `PaperAdventure` 의 컴포넌트 변환과 `HoverEvent$ItemStackInfo` 칸이 먼저다.
