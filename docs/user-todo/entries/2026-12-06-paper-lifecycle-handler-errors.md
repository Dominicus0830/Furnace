# 확인: Paper 수명주기 처리기가 오류를 내도 서버는 계속 켠다 (2026-12-06)

설계: `docs/roadmap/paper-lifecycle-bridge-2026-12-06.md` 2.4절. 지금은 추천안(계속 켜기)으로 구현했다. 바꾸려면 말해 주면 된다.

## 무엇
- Paper 플러그인은 `getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, …)` 로 명령을 올린다.
  서버는 모든 플러그인을 켠 직후 이 처리기들을 차례로 부른다.
- **Paper 1.21.1**: 처리기 하나가 예외를 던지면 `Could not run 'commands' lifecycle event handler from <플러그인>` 로 감싸 그대로 던진다.
  서버 시작이 그 자리에서 실패한다(남은 플러그인 명령도 안 올라간다).
- **Furnace**: 같은 문구로 콘솔에 오류를 남기고 다음 처리기를 계속 부른다. 그 플러그인의 다른 기능과 다른 플러그인 명령은 그대로 쓴다.

## 예
플러그인 A 가 명령을 올리다 설정 파일 오타로 `NullPointerException` 을 낸다.
- Paper: 서버가 안 켜진다.
- Furnace: A 의 그 명령만 없다. 서버와 다른 플러그인은 정상.

## 안 하면? (Paper 처럼 멈추면)
- 플러그인 버그 하나로 서버 전체가 못 켜진다. "플러그인을 실패시키지 않는 쪽" 방침과 반대라 추천하지 않는다.

## 추천
지금처럼 계속 켜기.
