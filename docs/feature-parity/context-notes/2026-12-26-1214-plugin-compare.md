# 1.21.4 플러그인 비교의 남은 차이 (2026-12-26)

플러그인 74개를 Paper 1.21.4 와 나란히 돌린 `diff.txt` 를 모두 읽었다(13개는 플러그인 jar 가 없어 건너뜀). 먼저 `2026-12-25-1213-plugin-compare.md` 의 무해 목록과 견줬다. 아래 고친 것은 모두 1.21.1·1.21.3 에도 있던 차이다.

## 고친 것

| 어디서 보였나 | 원인 | 고침 |
|---|---|---|
| ItemEdit | Paper 판별용 이름(`PaperConfig`, `VersionHistoryManager$VersionData`)이 없어 Paper 가 아니라고 봄 | 같은 이름의 클래스. `version_history.json` 은 실제로 쓸 때만 만든다 |
| SkBee | `CraftCriteria.DEFAULTS` 를 리플렉션으로 읽음 | 같은 이름의 필드. 이름 있는 기준과 사용자 통계 |
| LifeStealZ·SmartSpawner | 숨김 표시(HIDE_ENCHANTS·HIDE_ATTRIBUTES)만 있는 아이템에 빈 마법·속성 컴포넌트를 붙임 | Paper 처럼 그 칸이 있을 때만 숨김을 적용한다 |
| 모르는 명령 | 문구를 빨강으로 두 번 쌈 | `sendFailure(글, false)` |
| `/gamerule` 등 이름 자동완성 | 권한이 없는 명령 이름도 제안 | 이름 자리에서만 `canUse` 로 거른다 |
| CrazyEnchantments | 메뉴가 열린 동안 플러그인이 바꾼 인벤토리 칸이 메뉴를 닫을 때까지 안 보임 | 그 칸을 0번 창으로 바로 보낸다(Paper `CraftInventoryPlayer#setItem`) |
| EssentialsX `/enderchest` | `closeInventory()` 뒤 바로 엔더 상자를 열면, 닫기만 창 대기열로 가서 늦게 돌아 새 창을 닫음. `InventoryCloseEvent` 를 듣는 플러그인이 있을 때만 | 엔더 상자 열기도 같은 대기열로 |
| FAWE | `co.aikar.timings.TimingsManager#recheckEnabled` 를 리플렉션으로 찾음 | 손 클래스(시간 측정은 늘 꺼짐) |

함정: 창을 여닫는 새 길을 만들 때는 `ConnectionHandler.queueMenuTask` 로 보낸다. 이벤트 루프에 바로 넣으면 듣는 플러그인이 있을 때 앞서 부른 닫기보다 먼저 돈다.

## 무해한 차이 (다시 볼 필요 없음)

- ViaRewind 1.8 접속에서 `/give` 뒤 `undefined @0,0,0`: 1.21.4 봇으로 같은 서버를 보면 스폰·데이터·이동·지우기 순서가 맞다. ViaRewind 를 거칠 때만 지우기 뒤에 속도 패킷이 하나 더 온다. Paper 는 지우기가 다음 틱이라 순서가 안 뒤집힌다.
- CoreProtect 조사 모드에서 막힌 채굴: Furnace 는 막힌 칸을 다시 보내고 Paper 는 순번 확인(ack)만 보낸다. mineflayer 는 ack 로 되돌리지 않아 Paper 쪽에만 유령 칸이 남는다. 진짜 클라이언트는 둘 다 되돌린다.
- StringDupers 의 물 칸 수: 물에 밀리는 봇의 자리가 칸 경계에 걸려 세는 범위가 한 칸 다르다. 다음 단계의 모양은 같다.
- LetMeDespawn 의 좀비 불: 햇빛에 불이 붙는 것은 무작위다.
- SmartSpawner: YAML 줄 접기, 시각. LagFixer: 숫자와 빈 주석 줄. GSit: 빈 주석 줄. SkBee: YAML 의 `==` 따옴표.
- Multiverse: 새 월드의 씨앗이 무작위라 마을과 동물이 다르다. TAB: 이름 색 나누기, 시각, 메모리. GrimAC: 봇 패킷의 순서와 개수.
- `moved too quickly`: 같은 기계의 봇은 텔레포트 확인이 같은 틱 사이에 와서 Paper 에만 찍힌다. 도착한 자리는 같다.
- SkBee 의 Skript 오류 스택은 Paper 에서도 난다.
- CrazyEnchantments 책의 확률: 무작위.
