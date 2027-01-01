# 1.20.1 의 Bukkit API·플러그인 고침을 1.21.1 로 옮기기

대상: PR 1718·1720·1727·1729·1731·1733·1736·1737 (//regen 1753·1771 은 새 서버 설정 옮기기 뒤에 따로).

## 옮기지 않은 것과 까닭 (Paper 1.21.1 jar 로 확인)

- 모르는 명령 문구(1720): 1.21.1 Paper 는 바닐라 brigadier 오류를 낸다. 1.20.1 의 `UnknownCommandText` 는 넣지 않았다.
- 점수 기준 오류 문구(1729): 1.21.1 바닐라는 자리 표시(`createWithContext`)가 있다. 그대로 둔다.
- 16진 색을 16색 이름으로 보내기(1729): 1.21.1 Paper `CraftChatMessage` 는 16진 그대로다. 글 변환기(§ 해석)는 Paper 와 같게 옮겼고,
  표본 32가지에서 Paper jar 가 낸 JSON 과 같았다.
- 탭 목록 패킷의 public 필드(1729): 1.21.1 에서는 record 라 자바 소스로 필드를 열 수 없다. 접근자 `header()`·`footer()` 는 있다.
- 기본 설정 값(1731): 1.20.1 전용이다. 1.21.1 기본값은 바꾸지 않았다.
- 코드 상속 마법 부여(1733·1737): 1.21 의 마법 부여는 데이터라 상속할 수 없다. 서버 핵심에 넣는 길도 옮기지 않았다.
- `canChangeDimensions()` 재정의(1736): 1.21.1 `Entity` 에 이 메서드가 없다. GSit 1.21 좌석은 `handlePortal()` 을 덮고, 그 걸개는 이미 있다.

## 함정

- `SynchedEntityData` 는 1.21.1 에서 생성자가 공개라 플러그인이 사본을 직접 만든다. 호환 모듈이 만든 객체만 `furnaceBacked()` 로 표시해야
  서버에 쓰기가 닿는다.
- `EntityStates.read` 는 이제 플러그인 스레드에서 소유 스레드에 부탁해 돈다. 값을 바꾸는 호출은 `change` 를 써야 한다.
- 연결 명세(`src/shimspec/*.spec`)에 줄을 더하면 `tools/compat/sig-tables.sh` 뒤 `:furnace-compat-paper:shimLock` 이 필요하다.
  Paper 서버 jar 가 닿지 않으면 `-PsigJar=<paperclip 이 푼 versions jar>` 로 `paper-server` 표를 손으로 만든다.
