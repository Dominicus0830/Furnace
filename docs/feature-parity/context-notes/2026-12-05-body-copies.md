# 몸통 복사(BodyCopies) — 던지는 껍데기 메서드를 Paper 몸통으로 한꺼번에 채우기 (2026-12-05)

도미니코 "원칙 일부 완화"(12-05): 서버 몸통이 바닐라와 다르거나 없는 메서드는 바닐라 동작을 그대로 옮긴 코드로 채워도 된다.
영역 스레드가 손으로 줄을 쓰는 속도(하루 수백 개)로는 남은 약 29,000개를 끝낼 수 없어, 이 완화를 **기계로** 적용한다.

## 무엇을 하나
- `generateFullShells`(그리고 같은 세계를 보는 `inferLinks`·`adoptLinks`)가 껍데기·합치기를 마친 뒤 `BodyCopies` 를 돈다.
- 후보 = 아직 `@NmsShellMember`(던지는 몸통)인 NMS·Mojang 수학 메서드. CraftBukkit 은 T-264 규칙(살아 있는 API 기록)을 따로 거치므로 뺐다.
- 몸통은 캐시의 **Mojang 이름 Paper 서버 jar**(`work/paper-server-mojmap.jar`, `tools/compat/sig-tables.sh` 가 둠)에서 그대로 옮긴다.
  Paper 가 바닐라를 고친 곳은 Paper 동작(호환 면은 Paper), 같은 곳은 바닐라 동작 그대로. 디버그 정보는 버리고 프레임은 그대로.
- 저장소에는 이름·몸통을 커밋하지 않는다. 커밋되는 것은 이름 없는 기준선(`fills-baseline-<판>/`, 클래스 해시별 채운 수)뿐 — 복사가 줄면 CI 가 잡는다.
- 끄기: `-PnoBodyCopies=true`(그러면 기준선 검사가 "채운 수가 줄었다"로 멈추므로 기준선도 함께 다시 써야 한다).

## 언제 옮기나(전부 만족해야 함, 가장 큰 고정점)
1. 부르는 메서드가 전부 살아 있다: 손 shim·T-262 채움·연결 줄·JDK·라이브러리, 또는 이번에 같이 옮겨지는 메서드(서로 부르는 것도 함께).
   추상 메서드 호출은 받는 쪽이 정하므로 허용(받는 쪽이 껍데기면 거기서 던진다 — 틀린 답이 아니라 큰 실패).
2. 정적 필드는 값이 있는 것만. 인스턴스 필드는 객체가 바닐라 생성자로만 만들어지는 클래스의 것만:
   - 껍데기 클래스: 손 shim 이 상속하지 않고(감싸개 객체는 그 필드가 비어 있다) 생성자가 전부 살아 있을 때.
   - 손 shim: 손으로 선언한 필드이고 그 클래스에 `ShimCtor` 생성자가 없을 때(감싸개가 아닐 때). 필드 리다이렉트 거울은 안 됨.
3. 쓰는 클래스가 shim 세계에 있고, **상위 클래스 사슬이 Paper 와 같다**(다르면 검증기가 클래스 전체를 거절 — `MerchantOffers` 가 그랬다).
4. 다른 클래스의 private 멤버를 만지지 않는다(껍데기에는 nest 속성이 없다).
5. invokedynamic 은 문자열 잇기·람다·switch 부트스트랩만. 같은 클래스의 합성 람다는 `lambda$copy$…` 로 이름을 바꿔 같이 옮긴다(손 shim 의 javac 람다와 겹치지 않게).
6. 프로세스 전역 JDK 호출(`System.exit`·`Runtime.halt`·`System.setProperty` 등, `BodyCopies.DENIED`)이 없다 — 첫 실행에서 `ServerWatchdog.exit` 가 시험 JVM 을 껐다.
7. **덮어쓰기 구멍**: Paper 에서 하위 클래스가 이 메서드를 덮는데 shim 하위 클래스는 선언하지 않으면 옮기지 않는다(옮기면 하위 객체가 상위 몸통을 탄다).

## 숫자(12-05, 기준 브랜치 11668291 + 이 PR, 클라우드에서 만든 서명표·Paper jar — 지문 같음)
- 후보 28,055 → 옮김 9,002(껍데기 6,828 + 손 shim 합치기 2,174) + 람다 몸통 1,249.
- 껍데기 jar 의 NMS 메서드(합성·정적 초기화 제외) 55,655 중 살아 있는 것 18,641 → 27,632(+8,991). 같은 jar 를 `-PnoBodyCopies` 로 만들어 같은 셈법으로 잰 값.
- 못 옮긴 이유 상위(보고서 `build/full-shells/report.md` 의 body copies 절): 못 옮긴 다른 메서드에 기댐 > shim 에 없는 필드 > 값 없는 정적 필드(대부분 `LOGGER`).
  막는 멤버 순위는 `build/full-shells/body-copies-blockers.tsv`(이름 들어감 — 커밋 금지). 영역 스레드가 이 순위 위쪽을 살리면 복사가 저절로 더 퍼진다.

## 검증
- `fullShellsTest`: 전부 올리기·초기화(검증기 통과), 모양·상태·엔티티 정답기, 채움 대조. 복사 멤버는 `FillParityTest` 의 채움 대조에서 뺀다(목록 `META-INF/furnace/full-shells/body-copies.txt`).
- `BodyCopiesTest`: 작은 가짜 표·가짜 Paper jar 로 값 클래스(생성자·필드·람다)는 옮겨져 돌고, 값 없는 정적 필드·감싸개 상속 필드·그것에 기대는 메서드는 던지는 몸통으로 남는지.

## 다음(이 PR 밖)
- `LOGGER = LogUtils.getLogger()` 꼴 정적 필드 채우기 — 값 없는 정적 필드 6천여 건의 대부분이라 복사가 크게 늘 것(가정).
- 복사 멤버 대조 시험(같은 입력을 바닐라 jar 와 shim 에 넣어 견줌) — 지금은 바이트코드가 Paper 와 같다는 것과 부르는 멤버가 살아 있다는 것에 기댄다.
- CraftBukkit 범위로 넓히기(T-264 살아 있는 API 기록을 함께 갱신).

## 2차: 값 없는 정적 필드(정적 초기화 조각, 12-05)
- Paper `<clinit>` 을 스택이 빈 자리마다 자른다(asm-analysis 로 깊이를 잼). 분기가 건너가는 자리·try 안은 경계가 아니다(삼항 연산의 한 가지만 잘리던 것을 시험이 잡았다).
- 조각을 옮기는 조건: 곧다(분기·지역 변수·throw·return 없음), 자기 클래스에 넣는 필드가 전부 값 없는 껍데기 필드이고 Paper `<clinit>` 에서 한 번만 넣어진다,
  필드 형식이 바뀌는 상태가 아니다(모음·`java.util.concurrent`·ThreadLocal·StringBuilder — 바닐라는 초기화 뒤에 채우거나 바꾼다. `RedStoneWireBlock.SHAPES_CACHE`
  가 빈 지도로 들어가 모양 정적 필드 정답기가 잡았다), Paper 의 다른 메서드가 그 필드에 다시 넣지 않는다.
- 클래스 초기화 때 도는 코드라 더 막는다(Paper 몸통을 따라가며): 게임 레지스트리 등록(`Registry.register*` — 그런 값은 서버 객체에 잇는 연결 줄 몫),
  스레드·실행기, **서버가 늘 싣지 않는 라이브러리**(Guava·fastutil·DFU·Brigadier 등은 쓰는 플러그인이 있을 때만 붙는다 — JDK·slf4j·Gson·Netty 만 허용).
  `LogUtils.getLogger()` 는 같은 뜻인 `LoggerFactory.getLogger(자기 클래스)` 로 바꿔 쓴다.
- 조각마다 `try { … } catch (Throwable t) { NmsShell.staticValueFailed(클래스, t); }` 로 감싼다 — 한 조각이 던져도(서버 준비 전 등) 클래스 초기화는 이어지고 그 필드만
  옮기기 전처럼 빈 채다(클래스마다 한 번 경고, 말 `compat.nms-static-value-failed`). 서버 없는 시험 로더에서는 447 조각이 던진다(소리·레지스트리 등 서버 값을 읽음).
  주의: 플러그인이 서버 준비 전(`onLoad`)에 그 클래스를 처음 건드리면 그 필드는 이번 실행 내내 비어 있다.
- 숫자: 정적 값 3,213(후보 6,317), 메서드 8,997 → 10,894, 람다 1,683. 껍데기 jar NMS 메서드 살아 있음 27,632 → 29,618(같은 셈법).
- 한 번에 가장 큰 고정점까지 가므로 생성기를 다시 돌려도 더 늘지 않는다 — 더 늘리려면 막는 멤버(보고서 순위)를 손·연결 줄로 살려야 한다.
- 시험: `BodyCopiesStaticsTest`(옮김·기댐·바뀌는 모음 제외·던진 조각은 빈 채·분기 조각 제외), `FullShellsLoadTest` 보고에 던진 조각 수.
- 남은 것: 다른 클래스 private 접근(껍데기에 Paper nest 속성 옮기기, 약 200), shim 에 없는 인스턴스 필드(`Entity.random`·`entityData` 등 — 손 리다이렉트 몫).

## 3차: 같은 nest 의 private, 호환 핵심 라이브러리(12-05)
- 다른 클래스의 private 멤버: Paper 에서 같은 nest(바깥 클래스·안쪽 클래스)이고 바깥·둘 다 순수 껍데기(손 shim·합친 것·이미 nest 속성 있는 것 아님)면 허용,
  쓸 때 바깥에 NestMembers·안쪽에 NestHost 를 Paper 와 같게 붙인다. 실제 JVM 접근은 `BodyCopiesStaticsTest.privateAccessInsideTheSameNest`.
- 정적 조각의 라이브러리 허용을 "호환 핵심"으로 넓혔다: 호환 jar 자신이 닿는 묶음(DFU·Brigadier·authlib·Guava·fastutil·JOML·Adventure)은 서버가 Bukkit 플러그인이
  있으면 늘 붙인다(`PluginBootstrapper.compatCore` — 호환 jar 를 `ServerLibraries` 표지로 훑음). 생성기는 손 클래스 바이트에서 같은 표지를 찾아 같은 묶음을 허용한다.
  Mojang logging·jopt 처럼 묶음이 없는 것은 여전히 막는다.
- 정답기(o3) 시험의 shim 로더는 시험 경로의 손 대역 DFU 보다 진짜 DFU·Brigadier·authlib 을 앞에 둔다(`ShimLoaderUrls`) — 대역에 없는 `kinds/App` 을 검증이
  찾다가 클래스 전체가 깨졌다(실행 때는 진짜 jar 라 생기지 않는 일).
- 숫자: 정적 값 3,216 → 3,894, 메서드 10,863 → 11,270, 람다 2,627. 껍데기 jar NMS 살아 있음 29,618 → 30,078.
- 배포: 도미니코 결정(12-05) — 공개 배포판도 복사 껍데기를 그대로 싣는다(`docs/user-todo/entries/2026-12-05-body-copies.md`).
- 합성 인스턴스 필드: 서명표에 없는 Paper 합성 필드(안쪽 클래스의 `this$0`, 지역·익명 클래스의 `val$…`)를 순수 껍데기에 더한다(604개) — 복사한 생성자가
  넣고 복사한 메서드가 읽는다. "shim 에 없는 필드" 막힘 가운데 껍데기 몫이 거의 이것이었다(나머지 2,500여 건은 손 shim 의 필드 — 리다이렉트 몫).
- 합성 필드까지: 메서드 12,875, 정적 값 4,033, 껍데기 jar NMS 살아 있음 31,689(같은 셈법).

## 4차: 손 shim 필드를 Paper 의 단순 접근자로(12-05)
- 필드 접근이 곧바로는 못 쓰일 때("shim 에 없는 필드"·"인스턴스 필드"·필드 리다이렉트 거울) Paper 의 같은 클래스에 그 필드만 돌려주는 getter
  (`aload0; getfield; xreturn`) 나 넣는 setter(`aload0; xload1; putfield; return`) 가 있으면 그 호출로 바꿔 복사한다. 조건: 접근자가 이미 shim 에
  살아 있음(손·연결·라이브러리 — 복사 후보면 같은 필드 길이 죽었거나 자기 자신을 불러 무한 재귀), Paper 하위 클래스가 재정의 안 함, public 이거나 같은
  패키지, 생성자·정적 조각 안이 아님. 시험 `BodyCopiesStaticsTest.missingHandFieldReadThroughTheTrivialGetter`.
- 함정: 처음엔 접근자가 복사 후보여도 받아서 `readF` 처럼 자기 자신이 getter 인 메서드가 자기를 부르는 몸통으로 복사됐다(BodyCopiesTest 가 잡음).
- 숫자: 접근자로 바꾼 필드 접근 456, 메서드 12,875 → 13,082, 정적 값 4,041. 껍데기 jar NMS 살아 있음 31,689 → 31,901.

## 5차: 열거형 정적 값, switch 표, 불변·초기화만 채우는 모음(12-05)
- 뿌리 원인 보고서: 빌드 폴더 `build/full-shells/body-copies-roots.tsv`(커밋 안 함) — "복사 안 된 멤버 의존" 사슬을 거슬러 처음 막힌 멤버로 모은다.
  직접 원인 표(blockers)보다 무엇을 풀면 몇 개가 함께 풀리는지 잘 보인다.
- 열거형도 정적 조각을 고른다: 상수·`$VALUES` 는 이미 값이 있어 그 조각은 안 고르고 뒤의 CODEC·찾기표만(정적 값 +173).
- 열거형 switch 표 클래스(`X$1` 의 `$SwitchMap$…`)는 서명표에 없어 빈 껍데기였다. Paper 초기화가 values()·상수·ordinal()·배열 쓰기뿐이고
  values() 가 살아 있으면 클래스째 채운다(98개). 상수가 없으면 원래대로 NoSuchFieldError 를 받아 건너뛴다.
- 모음 형식 필드라도 값이 불변 모음(Guava Immutable*·List/Set/Map.of·unmodifiable·Stream.toList)이거나 다른 클래스 정적 필드를 그대로 옮기는 조각이면 옮긴다.
- 바뀌는 모음(register 가 채우는 HashMap 등)은 Paper 에서 채우는 곳이 전부 자기 클래스 초기화일 때만: 그 필드에 닿는 클래스가 자기뿐, 바꾸거나 내보내는
  메서드(쓰는 쪽)는 자기 초기화(나 다른 쓰는 쪽)에서만 불림, 인스턴스 메서드가 바꾸지 않음, 초기화 안 바꾸는 자리가 전부 조각 안. 그러면 모음 조각은
  그 조각들·쓰는 쪽 메서드와 함께 살거나 함께 죽는다(덜 찬 모음 방지). 읽기 판정은 값이 꺼내지는 명령의 받는 쪽 이름(get·values·stream…)과 `F::get` 꼴.
  63개 통과. 시험 `BodyCopiesStaticsTest.collectionFilledOnlyByItsStaticInitializer`.
- 숫자: 메서드 13,082 → 13,513, 정적 값 4,041 → 4,584. 껍데기 jar NMS 살아 있음 31,901 → 32,353.

## 6차: 생성자 안 접근자, 넣는 곳 없는 정적 필드, 레코드 메서드(12-05)
- 빌드 폴더 `body-copies-sole-roots.tsv`: 뿌리가 하나뿐인 후보만 센다(그 뿌리를 풀면 실제로 풀리는 수). roots.tsv 는 여러 뿌리에 걸린 것도 세어 부풀었다.
- 생성자 안 GETFIELD 도 접근자 호출로 바꾼다(검증기상 GETFIELD 는 상위 생성자 호출 뒤라 안전, PUTFIELD 는 여전히 안 됨). 손 shim 의 private 필드
  (예: 손 Block 의 stateDefinition)도 같은 접근자 길로 — 블록 하위 클래스 생성자들이 풀렸다.
- Paper 어디서도(초기화 포함) 넣지 않고 상수 값도 없는 정적 필드는 Paper 값이 늘 JVM 기본값이라 껍데기 필드 그대로 읽어도 같다(예: SharedConstants.IS_RUNNING_IN_IDE).
- 레코드 equals·hashCode·toString 의 `ObjectMethods` 부트스트랩: 자기 클래스·자기 필드 읽기 핸들만이면 허용(핸들은 접근자로 못 바꾸니 필드가 곧바로 살아 있어야).
- 숫자: 메서드 13,513 → 13,600, 껍데기 jar NMS 살아 있음 32,353 → 32,440.
- 남은 뿌리(뿌리 하나뿐 기준): shim 에 없는 필드 ~5,100(Entity.random·BlockStateBase.cache·AttributeInstance — 손 감싸개 몫), 레지스트리 등록 값 ~1,700
  (DataComponents·CriteriaTriggers·StructurePieceType — 손 BuiltInRegistries 에 그 레지스트리가 없음, 레지스트리 연결 설계 몫), 던지는 껍데기 호출 ~1,550
  (Registry.createIntrusiveHolder·LevelAccessor.getFluidTicks).
