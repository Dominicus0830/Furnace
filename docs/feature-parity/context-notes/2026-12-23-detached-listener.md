# 떨어진 접속 처리기의 tick·keep-alive·채팅 서명 칸 (2026-12-23)

- 바닐라 4인자 생성자로 만든 처리기(`furnaceOwn`)는 서버 접속이 없다. keep-alive·지연·닫힘 값과 채팅 서명 칸은 처리기가 직접 든다.
- `tick()` 은 떨어진 처리기에서만 Paper `keepConnectionAlive` 몸통을 돌린다(이동 검증 없음). 서버 접속의 처리기는 Furnace 가 돌리므로 그대로 빈 몸통이다.
- `keepConnectionAlive` 는 전체 껍데기에만 있어 시험은 `full-shells` 로 돈다(`DetachedListenerShellTest`).
- Paper 와 다른 점: 채팅 사슬의 실행기는 서버 채팅 실행기 대신 공용 풀이다.
