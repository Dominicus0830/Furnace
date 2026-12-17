# Server·UnsafeValues API 채우기 3 — Paper 와 다른 점(확인용, 결정 대기 없음)

- **commands.yml 별칭이 바닐라 이름과 겹칠 때**: Paper 는 별칭이 바닐라 명령을 덮어쓰지만, Furnace 는 별칭 주인이 가짜 플러그인("minecraft")이라 바닐라 이름이 이긴다(별칭은 안 올라가고 경고). 다른 이름의 별칭(예: `icanhasbukkit`, `hello`)은 Paper 와 같다. 덮어쓰기까지 맞추려면 서버 명령 트리에 "별칭이 이긴다" 등록 경로가 따로 필요하다.
- `commands.yml` 은 처음 읽을 때 서버 폴더에 Paper 기본 내용(`icanhasbukkit → version $1-`)으로 만든다. 쓸 수 없는 폴더면 파일 없이 빈 설정으로 돈다. `command-block-overrides`·`ignore-vanilla-permissions` 는 읽지만 아직 쓰지 않는다.
- `UnsafeValues.processClass`: Paper 는 옛 api-version 플러그인의 바이트코드를 올릴 때 고친다(Commodore). Furnace 는 그 단계가 없어 바이트를 그대로 돌려준다.
- `UnsafeValues.getTimingsServerName`: Paper 설정 기본값 "Unknown Server". `reportTimings` 는 timings 가 꺼진 Paper 와 같게 아무것도 안 한다.
- `getLootTable`: 데이터 팩에 없는 키는 null, 있으면 표를 돌려준다(Paper 와 같다).
