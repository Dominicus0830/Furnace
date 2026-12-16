# 값 클래스 전체 껍데기로 넘기기 (2026-12-16, 값·데이터 클래스 shim 교체)

배경: 11월에 만든 빈 틀(패킷 필드 형식 stub)·선언만 있는 명세 클래스는 호환 jar 에 "이미 있는 클래스"라서 껍데기 합치기(ShellMerge)가
인스턴스 필드를 넣지 않는다. 그래서 그 클래스의 Paper 필드를 읽는 몸통 복사가 전부 "필드 없음"으로 막혔다.
서버 상태를 감싸지 않는 값 클래스는 손 shim 이 필요 없으므로, 명세 `ref` 줄(컴파일용 틀)로 바꿔 실행 때는 전체 껍데기(Paper 생성자·몸통 복사)가 이기게 한다.

- 위치: `furnace-compat-paper/src/shimspec/paper-values.spec`(새 파일). 명세 `ref` 줄이 가리키는 클래스는 패킷 생성기도 빈 stub 을 만들지 않는다
  (`PacketShimGenerator` 새 인자 = 명세 폴더, `specRefs`). `StackedContents`(containers.spec)는 `class` 줄을 `ref` 줄로 바꿨다.
- 고르는 기준: ① 호환 jar 의 클래스가 빈 틀(멤버 없음·선언만)이고 ② 손·생성 하위 클래스가 없고 ③ 서버 객체를 감싸는 클래스가 아니며(엔티티·블록·창·레벨…)
  ④ 레코드 성분 형식이 shim 에 있어야 한다(`shimLock` 이 "not in the shim" 으로 알려 주면 그 형식도 ref 줄로).
- 막힘: `ref` 클래스가 인터페이스를 구현해 추상 메서드가 있으면 틀이 컴파일 안 된다(`AdvancementProgress` Comparable, `EntityAnchorArgument` ArgumentType) → 보류.
  손 코드가 부르는 멤버가 있는 틀은 그 멤버가 껍데기에서 던지면 `ShellRefChecks` 가 빌드를 멈춘다(`CrashReport`: 생성자가 Paper 전용
  `StacktraceDeobfuscator`→`SystemReport`(oshi)→`CraftCrashReport` 사슬에 막힘 → 손 shim 유지).
- 효과(껍데기 jar 다시 센 값, T-263 기준 `all`): 동작 (PR 899 합친 기준 45,860 → 46,022, +162; 던짐 9,041 → 8,911). 대상: FilterMask·StackedContents·ChatType(+Bound, ChatTypeDecoration)·ServerStatus·ServerLinks(+UntrustedEntry)·RecipeBookSettings·
  TagNetworkSerialization(+NetworkPayload)·RegistrySynchronization(+PackedRegistryEntry)·Explosion(+BlockInteraction).
- 금 파일 `scene-compat-asm-prefilter` 3줄 갱신(commandapi 두 줄과 TOTAL): 플러그인 바이트 재작성 결과가 shim 세계(필드가 생긴 클래스)에 따라 바뀌는 장면이라 의도한 변화.

- BossEvent·AdvancementHolder(+Requirements)는 PR 899(서버·네트워크 갈래)가 손 shim 으로 만들어 이 묶음에서 뺐다.

## 2차 (같은 날)
- `WorldDataConfiguration`(+`DataPackConfig`) 손 shim 을 걷어내고 ref 줄로: 동작 +29 (46,022 → 46,051, 던짐 8,911 → 8,890). 손 코드가 쓰는 `DEFAULT` 를 ref 줄에 적어야 한다(생성된 `LevelSettings` 가 부름).
- `FrontAndTop`(열거형)은 뺐다: 손 코드 `NmsBlockProperties.enumProperty` 가 `getSerializedName` 을 부르는데 껍데기에서 던져 블록 시험 270여 개가 깨졌다(`ShellRefChecks` 는 ref 줄에 이름을 적은 멤버만 검사해서 못 잡음).
  열거형 ref 는 손 코드가 부르는 모든 메서드가 껍데기에서 살아 있는지 먼저 봐야 한다. 금 파일은 이 묶음에서 안 변한다.
