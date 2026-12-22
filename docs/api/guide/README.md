# Furnace API 안내

Furnace API 로 플러그인을 만드는 사람을 위한 안내 문서다. 웹(Furnace-Web)의 API 안내를 보충하려고 만들었고, `ko/` 의 파일은 웹의 `content/ko/api/` 와 같은 형식이다.

## 페이지

| 묶음 | 페이지 |
|---|---|
| 시작 | [플러그인 기본](ko/plugin-basics.md) · [스레드와 스케줄러](ko/threading.md) · [이벤트](ko/events.md) · [이벤트 전체 목록](ko/event-list.md) · [명령](ko/commands.md) · [테스트](ko/testing.md) |
| 월드·엔티티 | [월드](ko/worlds.md) · [블록](ko/blocks.md) · [엔티티](ko/entities.md) · [플레이어](ko/players.md) · [몹 AI](ko/mob-ai.md) · [플레이어별 화면](ko/views.md) |
| 아이템·화면 | [글자와 화면](ko/text.md) · [아이템·레시피·전리품](ko/items.md) · [메뉴](ko/menus.md) · [점수판·보스바·지도](ko/scoreboards.md) · [사용자 아이템·블록·엔티티](ko/custom-content.md) |
| 데이터·운영 | [데이터](ko/data.md) · [서비스와 접근 목록](ko/services.md) · [레지스트리와 데이터 팩](ko/registries.md) · [월드 생성](ko/worldgen.md) · [저장 백엔드](ko/storage.md) · [서버 운영](ko/server.md) |
| 저수준 | [패킷과 연결](ko/packets.md) · [패킷 목록](ko/packet-list.md) · [서버 내부와 도구](ko/internals.md) |

## 웹에 옮길 때

- `ko/*.md` 를 Furnace-Web 의 `content/ko/api/` 에 덮어쓴다.
- 웹에 없던 새 페이지 6개(`players`·`scoreboards`·`custom-content`·`server`·`storage`·`event-list`)는 `site.toml` 의 `[[nav]]` 에도 넣는다.
- 웹은 두 언어가 모두 있어야 빌드되므로 `content/en/api/` 의 영어 번역이 필요하다. 여기에는 한국어만 있다.
- `api:`·`ref:`·`guide:` 링크는 웹 형식이라 GitHub 에서는 열리지 않는다. 위 표의 링크를 쓴다.

## 고칠 때

- ```java 블록은 파일 하나로 컴파일되는 완전한 코드로 쓴다(서버 jar 나 JUnit 이 필요한 것만 ```java no-check).
- 내용의 기준은 `furnace-api` 소스다.
