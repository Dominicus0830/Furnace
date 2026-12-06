# Paper 추상 되돌리기(2026-12-06, 남은 shim 자동화 2단계)

- 원인표의 "Paper 추상 654" 는 Paper 에서 추상인 메서드가 껍데기·합친 사본에서 던지는 몸통(NmsShell.unsupported)으로 남은 것이다.
  대부분 인터페이스 기본 메서드(패킷 듣는 쪽 ClientGamePacketListener 109·ServerGamePacketListener 48 등)와 추상 클래스 메서드.
- `shimgen/AbstractRestore.java`(BodyCopies 뒤): 호환 세계(껍데기 jar + 호환 클래스)를 닫힌 세계로 보고, 하위 구체 클래스마다 JVM 메서드 선택
  (클래스 사슬 → 가장 구체적인 비추상 기본 메서드)을 따라가 그 몸통이 뽑히지 않고 invokespecial 로도 안 불리면 Paper 처럼 추상 선언으로 바꾼다.
  플러그인 클래스는 Paper 에 맞춰 컴파일되므로 Paper 추상 메서드를 스스로 구현한다. 선택이 모호하거나 사슬이 라이브러리로 나가면 닿는다고 본다.
  열거형·구체 클래스는 손대지 않는다(상수·객체가 그 클래스 자신이라 늘 닿는다).
- 결과(12-06, 이 브랜치): 633개 추상으로, 36개는 닿아서 남김(보고서 `build/full-shells/report.md` 끝 절에 고르는 클래스와 함께 — 손 레지스트리가 물려받는
  Registry 기본 메서드, FurnaceFeature/FurnaceStructure, CraftBlockEntityState.copy 등). 추상 열거형 9개도 남는다. 이 45개가 진짜 할 일.
- 셈: 추상 메서드는 ShimMethodCount 가 세지 않으므로 분모가 준다(55,481 → 54,860, 남은 던짐 9,874 → 9,253, 살아 있음은 그대로).
- 껍데기 표지(@NmsShellMember)도 뗀다 — 추상 선언은 Paper 와 같은 "있음"이라 플러그인 호출 자리에 덫을 걸지 않는다(가상 호출은 구현 클래스로 간다).
- 함정: `CraftBridgeTest.THROWING_ROOTS` 에서 CraftRegionAccessor 를 뺐다(getHandle 이 Paper 처럼 추상이 됨).
- 클라우드에서도 전체 껍데기를 만들 수 있다: `-I mirror.gradle` 로 `:vanilla-extract:run -Pmode=sig-table`(바닐라·`-PsigPaperApi=true`),
  paperclip 을 `java -Dpaperclip.patchonly=true -jar` 로 푼 jar 를 `-PsigJar=` 로 paper-server 표·fill-table, 그 jar 를 `work/paper-server-mojmap.jar` 로.
