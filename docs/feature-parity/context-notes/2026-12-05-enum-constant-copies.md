# 껍데기 열거형 상수를 Paper 생성자로 (12-05)

## 무엇
몸통 복사(BodyCopies)는 열거형 생성자를 건너뛰었다(생성 `<clinit>` 이 이름·서수만 넣는 생성자로 상수를 만듦). 그래서 상수의 인스턴스 필드가
비어 있었고, 그 필드를 읽는 메서드(Direction.Plane 의 iterator·test·getRandomDirection, Rarity.color 등)가 "생성자를 옮길 수 없는 클래스의 인스턴스 필드"로 막혔다(생성자 사슬 빼고 약 420).

## 어떻게
- Paper `<clinit>` 을 스택 빈 자리로 자를 때, `new 자기; dup; 이름; 서수; 인자…; invokespecial 자기.<init>; putstatic 자기.상수` 꼴 조각을 상수 조각(`#e<서수>`)으로 모은다.
- 상수 조각이 껍데기 상수와 이름·서수까지 하나씩 맞고, 열거형의 생성자가 전부 `(String,int…)` 껍데기일 때만 생성자들을 후보로 올린다. 생성자는 상수 조각 전부를 필요로 한다(하나라도 못 옮기면 아무것도 안 옮김 — 빈 필드 상수와 채운 상수가 섞이지 않게).
- 생성 `<clinit>` 의 상수 만들기를 `try { Paper 조각 } catch (Throwable) { staticValueFailed; new 자기(이름, 서수, (ShimCtor) null) }` 로 바꾼다. 비상 생성자는 private 합성 `(String,int,ShimCtor)` — Enum(이름, 서수)만. 처음에는 비상 때 Paper 생성자에 빈 인자를 넘겼는데, Paper 생성자가 인자를 부르는 열거형(MineshaftStructure$Type: `log.defaultBlockState()`)에서 서버 없는 적재 시험이 NPE 로 클래스 초기화 실패 → 비상 생성자로 바꿈.
- 상수 몸통이 있는 열거형(`new 자기$1`, 예 AdvancementCommands$Action)은 아직 안 한다.

## 숫자
상수 218개, 몸통 복사 메서드 16,675 → 17,071. 정답기 EnumConstOracleTest(full-shells): 바닐라와 견준 열거형 43개·상수 212개·필드 447개 같음, 다름 0
(Paper 가 상수를 더한 열거형 2개는 둘 다 있는 상수만 견줌 — Paper 를 따른다).

## 덤
EntityType.builtInRegistryHolder 를 ENTITY_TYPE 레지스트리의 같은 이름 손잡이로 리다이렉트(NmsRegistryHolders) → +58.
