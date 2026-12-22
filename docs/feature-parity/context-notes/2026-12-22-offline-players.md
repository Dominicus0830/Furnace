# 접속하지 않은 플레이어·플러그인 창 (InvSee++) 함정

설계는 `docs/compat/offline-players-2026-12-22.md`.

- 플러그인에게 주는 칸 목록이 사본이면 조용한 복사가 된다. `NmsPlayerEnderChest.getContents` 가 안쪽 목록을 주고 있었고, 목록으로 꺼낸 아이템이 서버 칸에 남았다. 새 컨테이너는 `NmsContainerList` 를 쓴다.
- 접속 준비가 `Player.inventory` 를 바꿔 끼운다. 생성자에서 메뉴 잠금을 붙잡아 두면 다른 잠금을 쥐게 된다. 그때그때 묻는다(`this::menuLock`).
- 플러그인 창 안에서 다른 플레이어의 칸이 바쁘면 예전에는 R2 예외가 났고, 클릭 처리의 예외는 접속을 끊는다. `PluginWindowGate` 안에서는 기다리거나 클릭을 버린다.
- InvSee++ 로 마구 누르는 시험은 Paper 에서도 개수가 늘어 서버 판정에 쓸 수 없다. 바르게 쓴 작은 플러그인을 만들어 Paper·Furnace 양쪽에서 돌려야 서버 탓을 가른다.
- Paper 콘솔의 `data get` 출력에는 색 부호가 섞인다. 지우지 않고 세면 엔더 상자 몫이 0 으로 읽혀 거짓 실패가 난다.
- Bukkit `setItem` 은 그 플레이어의 region 이 적용한다. 시험에서 쓴 직후 접속을 끊으면 저장되지 않는다(`server.tick` 뒤에 끊는다).
- #1424 부터 region 스레드의 동기 이벤트에서 `Bukkit.isPrimaryThread()` 가 true 다. InvSee++ 는 이 값이 false 면 스케줄러로 넘겨 저장했는데(표시된 구간), 이제 창 닫기 이벤트 안에서 바로 저장한다. 구간이 아니라서 저장이 고치는 자리를 쥔 채, 저장 안에서 파일을 다시 읽는 가짜 플레이어가 그 자리를 5초 기다리다 실패했다("Error while saving offline inventory"). 고침 둘: 그런 플러그인의 이벤트 처리기를 한 구간으로, 구간 밖의 겹친 파일 일은 같은 주인으로.
- 이때 봇 확인의 개수 검사는 모두 통과했다. 접속하지 않은 플레이어의 시험은 개수만 보지 말고 콘솔의 ERROR 도 센다.
