# PlayerAdvancements·Commands 생성자 (2026-12-23)

설계: `docs/compat/player-advancements-internals-2026-12-23.md`, `command-tree-internals-2026-12-23.md` 3장.

## PlayerAdvancements 생성자
- 접속한 플레이어로 부르면 서버를 비추는 객체, 월드 밖 플레이어면 스스로 든 객체(파일을 직접 읽고 씀)이며 그 플레이어의 `advancements` 가 된다.
- DFU 를 쓰지 않는다: `DataVersion` 3955 파일만 읽고, 못 읽은 파일은 덮어쓰지 않는다.
- 함정: `PlayerAdvancementCriterionGrantEvent` 생성자가 `player.getAdvancementProgress` 를 부른다. 월드 밖 플레이어에게 서버 진행을 묻던 길이 던져서 따로 냈다.

## Commands 생성자·validate
- `register` 를 Paper 차례로 이름으로 부른다. 서버에 같은 이름의 명령이 있으면 실행은 서버가 그 줄을 돌린다.
- `validate` 는 새 트리를 한 번 만들어 보는 것까지다. Paper 의 인자 형 검사는 바닐라만 담은 트리에 걸릴 것이 없고 호환 계층은 그 표를 채우지 않는다.

## /debugconfig
- Paper 도 IDE 가 아니면 이 명령을 등록하지 않는다. 플러그인이 `DebugConfigCommand.register` 를 직접 부를 때 `unconfig` 가 찾도록
  `getConnections()` 에 설정 단계에 잡아 둔 접속을 담는다(그 밖의 접속은 아직 담지 않는다).
