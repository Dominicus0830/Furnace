# 인스턴스 필드 리다이렉트 2단계 — PR D: 거울 필드·리플렉션 (2026-12-04)

설계: `docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md` 4.4. 형식: `furnace-compat-paper/src/shimspec/README.md` "인스턴스 필드 리다이렉트".

- 거울은 값 통로가 아니다. 원래 `Field.get*`/`set*` 은 플러그인 메서드에서 그대로 부르고(호출자 민감 접근 검사·final 거절·null·형식 오류가 Paper 와 같다) 뒤에서 값을 바꾼다. 쓰기는 **넘긴 인자 값**을 접근자로 보낸다 — 거울을 다시 읽으면 다른 스레드의 리플렉션 쓰기와 섞여 값이 사라진다(검토 5, `NmsFieldReflectTest.concurrentReflectiveWritesAreNotLost`).
- 짐 섞기: 범주 1 값 `[f,t,v]` 를 지역 변수 없이 두 벌로 — `DUP2_X1 POP DUP2_X2 POP DUP2_X1 POP`. 지역 변수를 쓰면 스트림 변환에서 최대 지역 수를 미리 모르고, LocalVariablesSorter 는 EXPAND_FRAMES 가 필요해 모든 클래스가 비싸진다. 그래서 범주 2(`setLong`·`setDouble`)는 걸지 않고, 그 값이 닿을 수 있는 `long`·`double`·`float` 리다이렉트는 생성기가 막는다(`float` 필드는 `setLong` 이 넓히기로 닿는다 — 놓치기 쉬움).
- 함정: `final` 거울을 `final int x = 0;` 로 내면 상수 변수가 되어 javac 가 호환 코드의 읽기를 접고 `ConstantValue` 가 붙는다. 선언에 값을 주지 않고 초기화 블록 `{ x = 0; }` 에서 넣는다. 이 PUTFIELD 는 거울 검사(`RedirectFieldChecks`)의 유일한 예외(선언 클래스의 `<init>`).
- 걸개는 리다이렉트가 하나라도 있을 때만 붙는다(`NmsSymbols.hasRedirects`). 그때는 `java/lang/reflect/Field`·`MethodHandles$Lookup` 을 상수 풀에 가진 모든 플러그인 클래스를 연다(로드 비용 — 줄이 들어오는 PR E 에서 기동 시간을 한 번 잰다). 대상 판정은 선언 클래스 `ClassValue` 한 번.
- 함정(검토 조건 1): PR C 까지는 `libraries:` 클래스가 리다이렉트 필드를 만지면 `NoSuchFieldError` 였지만, 거울이 생기면 **조용히 기본값**이 된다. 그래서 후속 PR 에서 `PluginClassLoader` 가 libraries jar 클래스도 같은 변환기를 거치게 했다(바꿀 것이 없으면 URLClassLoader 그대로 — 코드 출처·패키지는 그 라이브러리 jar).
- 한계(가정): `Field::getInt` 메서드 참조, `Unsafe` 는 걸개가 닿지 않는다. 표본 100개(149,129클래스)에서 리다이렉트 필드 이름과 같은 클래스에 함께 있는 곳 0건(설계 4.4).
- 함정: Python 3.12+ zipfile 은 겹친 항목("Overlapped entries")이 있는 jar 를 거부한다(FancyNpcs·HuskHomes·packetevents). 훑기 도구는 그 검사만 끄고 다시 읽는다.
- 이 클라우드에서 Maven Central 이 429 를 주면 gradle 이 내려받기 실패를 기억해 `--offline` 도 실패한다(받아 둔 jar 가 있어도). 이 PR 의 시험은 CI 로 확인한다.
