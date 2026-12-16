# 손 참조 틀(@NmsShellRef 손 클래스) — MappedRegistry (2026-12-16, Terra 지원)

배경: Terra 는 `(MappedRegistry<?>) registry` 로 캐스팅하고 `frozen` 필드를 리플렉션으로 풀어 바이옴을 늦게 넣는다. 그래서 Furnace 레지스트리 shim
(`NmsMappedRegistry`)이 `MappedRegistry` 의 하위여야 한다. 처음에는 손 `MappedRegistry`(추상, 필드 `frozen` 하나)를 두었더니 전체 껍데기에서
Paper `MappedRegistry` 가 손 클래스로 바뀌어 Paper 몸통 복사 48개와 그것에 기대던 다른 클래스의 채움 14개(DefaultedMappedRegistry·RegistryLayer 등)가
사라졌다 — 러너 관문의 채움 기준선 검사(`fills-baseline-1.21.1`)가 잡았다.

해결 — 손 참조 틀:
- 손 shim 최상위 클래스에 `@NmsShellRef` 를 붙이면 `ShimGenerator.handRefs` 가 그 클래스를 명세 ref 줄과 같은 색인(`META-INF/furnace/shell-refs.txt`)에 넣는다.
  전체 껍데기 생성기는 그 클래스를 "이미 있음"으로 보지 않고 Paper 껍데기를 그대로 만든다(실행 때 껍데기 jar 가 앞이라 Paper 클래스가 이긴다).
  손 클래스는 껍데기 jar 가 없는 축소 빌드·평소 시험의 대체물이다(명세 ref 틀과 달리 생성자가 던지지 않는다).
- 손 하위 클래스는 Paper 와 같은 서술자의 생성자(`MappedRegistry(ResourceKey, Lifecycle)`)를 부르고, 바닐라 이름 필드는 리플렉션(VarHandle)으로만 만진다 —
  손 틀에만 있는 멤버를 부르면 실행 때 NoSuchMethodError(껍데기 참조 검사 `ShellRefChecks` 가 호환 클래스의 쓰임을 껍데기에서 살아 있는지 본다).
- 손 하위가 덮지 않은 Paper 메서드는 Paper 몸통이 빈 Paper 상태로 돈다 — 하위가 공개 메서드를 전부 덮어야 한다(NmsMappedRegistry: freeze·validateWrite·
  getRandom·registrationInfo·holderOwner·registryLifecycle·asLookup·getTags·clearIntrusiveHolder).
- `ShellMerge.decl` 은 참조 틀의 상위 사슬을 껍데기 바이트로 푼다 — 안 그러면 손 하위(NmsDefaultedRegistry)의 상위 사슬을 몰라 `Registry` 기본 메서드
  (`registryLifecycle`·`getRandom`·`registrationInfo`)를 합치지 않았다("a hand subtype inherits it as a default from another interface").
- 서명 관문 기준선에 손 틀의 abstract·Keyable 차이 두 줄을 이유와 함께 넣었다.
- 시험: `FullShellsLoadTest.handSubclassOfAHandRefRunsOnThePaperShell`(껍데기 로더에서 NmsMappedRegistry 가 Paper MappedRegistry 하위로 뜨고 frozen 이 그 필드).

같은 묶음: 손 `MobSpawnSettings` 에 바닐라 필드·생성자(float, Map, Map)를 같은 서술자로 두어 Paper `MobSpawnSettings$Builder.build` 몸통 복사가 다시 산다.
