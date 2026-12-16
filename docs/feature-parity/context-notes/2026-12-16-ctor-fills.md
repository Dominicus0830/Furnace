# 2026-12-16 생성자 필드 채우기(CtorFills, Fable 연구 제안 나)

## 무엇
손 shim 에 없는 Paper 인스턴스 필드 가운데 증명되는 것만 손 shim 에 더하고, 손 생성자가 Paper 생성자의 그 필드 조각을 돌려 Paper 와 같은 값을 넣는다.
그러면 그 필드를 읽는 Paper 몸통을 몸통 복사(BodyCopies)가 옮길 수 있다. 코드: `shimgen/CtorFills.java`(증명), `BodyCopies` 의 "생성자 필드 채우기" 절(계획·고정점·쓰기).
빌드 보고: `build/full-shells/body-copies-ctor-fills.tsv`(필드마다 filled / 조각이 안 옮겨져 접음 / 거절 까닭). Mojang 이름이라 커밋하지 않는다.

## 증명(셋 다 맞을 때만)
1. Paper 전체에서 그 필드를 쓰는 곳(PUTFIELD·쓰기 핸들)이 선언 클래스 생성자뿐. 그리고 this(…) 로 넘기는 Paper 생성자가 넘겨받은 뒤 다시 쓰지 않는다
   (BreakDoorGoal.doorBreakTime 이 C 상수 −1 로 잘못 잡힌 구멍을 이걸로 막음).
2. 값 형식 불변: 원시형·허용 목록(String·UUID·ResourceLocation·ResourceKey·Codec 등)·함수형·열거형·성분 전부 불변인 레코드·final 필드만 가진 final 클래스,
   형식 인자 전부 불변인 Optional·Guava Immutable*.
3. 같은 입력: A) 손 생성자 서술자 = Paper 생성자 서술자(손 this(…) 생성자는 Paper 와 같은 인자 코드여야), E) 손 열거형 상수 이름·순서 = Paper → 서수로 Paper 정적 초기화 인자,
   C) Paper 모든 생성자가 같은 상수 조각.
- 조각: 곧은 코드(분기·try 밖), 인자 칸을 바꾸기 전, this 는 받는 쪽·람다 붙잡기로만, PUTSTATIC·throw·return·monitor 없음, 레지스트리 쓰기·스레드 시작 없음.
- 쓰기: 필드는 Paper 접근 그대로(final 포함), 값은 `private static synthetic $furnace$ctorFill$<필드>` 도우미가 계산해 손 생성자의 super(…) 바로 뒤에 넣는다.
  도우미가 던지면 `NmsShell.ctorValueFailed`(클래스당 경고 한 번) + 기본값 — 손 객체 만들기는 실패하지 않고 그 필드를 읽는 몸통만 다르게 될 수 있다(Paper 에선 생성자가 던졌을 경우).
- 채운 필드는 instance-fields.tsv(색인만 필드) 에서 빠진다.

## 숫자(기준 322de5fce, 클라우드 재셈)
- 채움 33필드 {A=14, C=6, E=14} / 손 shim 에 없는 Paper 필드 2,082.
- 던지는 메서드: T-263 all 8,705 → 8,659, 안정 기준(nosyn-noclinit) 8,699 → 8,653 (−46). 살아 있는 메서드 안정 기준 36,807 → 36,853.
- 거절: 생성자 밖에서도 씀 1,168 · 불변 증명 안 됨 654 · 손 생성자 인자가 Paper 와 다름 161 · 이미 손 접근자로 읽힘 57 · 기타 3.
- 조각까지 계획했으나 다른 막힘으로 접은 것: FriendlyByteBuf.adventure$locale(계층 다름), ServerboundInteractPacket$ActionType.reader(nest private),
  Mirror·Rotation(OctahedralGroup 클래스 초기화 던짐), Property.id(ID_GENERATOR 정적 값 없음).

## 연구 어림(138필드 ≈ 630메서드)보다 훨씬 작은 까닭
- 연구의 "생성자에서만 쓰는 값 불변 형식"은 바닐라 필드 쓰기만 셌다. 대부분이 엔티티·살아 있는 서버 객체 같은 감싸개 손 shim 의 필드인데,
  감싸개 손 생성자는 Paper 생성자 입력(Level·EntityType·서버 객체 등)을 받지 않거나(161) 다른 꼴로 받아 같은 입력을 증명할 수 없다.
- 남은 것도 대개 그 필드를 읽는 몸통이 다른 막힘(다른 필드·메서드)도 같이 가져서 필드 하나로는 풀리지 않는다.
- "인자 그대로 넘기기"(불변 증명 없이 손 생성자 인자를 필드에 넣기)도 시험해 봤으나 +1 필드, 메서드 증가 0 → 버림.
