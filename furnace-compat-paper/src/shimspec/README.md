# 연결 명세(shim spec) 형식 — T-229·T-232 (2026-11-20)

NMS shim(`net.minecraft.*` Mojang 이름 클래스)을 손으로 다 쓰지 않고, **겉모양은 기계가, 연결은 사람이 한 줄로** 적는다.
설계 근거: `docs/roadmap/broad-support-version-scaling-2026-11-20.md` 4.3·4.6, 이번 구현 기록: `docs/feature-parity/compat-shim-generator-2026-11-20.md`.

## 파일 셋

| 파일 | 누가 쓰나 | 커밋 | 내용 |
|---|---|---|---|
| `src/shimspec/*.spec` | 사람 | 함 | 어떤 클래스·멤버를 무엇에 잇는지. 판과 무관(서술자·상속을 적지 않는다) |
| `src/shimspec/shim-<판>.lock` | `:furnace-compat-paper:shimLock` | 함 | 명세의 클래스·멤버와 그 상위 사슬의 선언(접근·상위·인터페이스·서술자·제네릭 서명, 열거형 상수 개수)을 서명표에서 푼 것. 손으로 고치지 않는다(줄바꿈은 CRLF 여도 같은 파일로 본다) |
| `src/shimspec/kind-classes-<판>.txt` | `:vanilla-extract:run -Pmode=install -Ptools=kind-classes` | 함 | 블록·아이템·엔티티 종류 → 바닐라 클래스(T-231, 바닐라를 부트스트랩해 레지스트리 객체의 클래스를 읽음. 엔티티는 T-232 — `EntityType` 상수의 형식 인자). 판마다 하나 |
| `src/shims/java/<패키지>/<클래스>.java` | 사람 | 함 | 손 몸통(`@hand`·`@fast`)이 필요한 클래스의 "조각". 머리는 생성기가 붙인다 |
| `build/generated/sources/nms-shims/java` | `generateNmsShims`(컴파일 때 자동) | 안 함 | 완성된 shim 소스 |
| `build/generated/resources/nms-shims/META-INF/furnace/shim-*.txt` | 같음 | 안 함 | 구현 없는 추상 메서드 색인(`NmsSymbols` 가 읽는다), 생성·합친 클래스 목록 |

빌드는 잠금 파일만 읽으므로 **바닐라 jar·네트워크 없이** 돈다. 잠금 파일은 shim 이 실제로 갖는 이름만 담는다(명세 멤버·그 클래스·상위 사슬, 이미 shim 에 있는 형식).
제네릭 서명이 shim 에 없는 `net.minecraft` 형식을 가리키면 그 서명은 적지 않는다(서술자는 같다). 서명 관문 기준선과 같은 원칙이다.

## 명령

```
tools/compat/sig-tables.sh                                         # 서명표 셋(Paper 서버·바닐라·라이브러리)을 캐시에 — 처음 한 번
./gradlew -PskipOracle=true :furnace-compat-paper:shimLock         # 명세를 고친 뒤 잠금 파일 다시 쓰기
./gradlew -PskipOracle=true :furnace-compat-paper:shimLockCheck    # 잠금 파일이 서명표·명세와 같은지(CI vanilla-gates)
./gradlew -PskipOracle=true :furnace-compat-paper:compileJava      # 생성은 컴파일에 딸려 자동
```

## 명세 문법

```
# '#' 뒤는 주석. 줄 맨 앞에는 import, class 또는 ref(껍데기 참조 틀 — 아래 절) 만.
import org.domi.furnace.compat.bind.EntityOps          # 아래에서 단순 이름으로 쓴다(완전 이름도 된다)

class net.minecraft.world.entity.Entity  owner=org.domi.furnace.compat.bind.EntityOwner
  getX            -> EntityOps.x            read=snapshot  # 정적 위임: EntityOps.x(this)
  discard         -> EntityOps.discard      write          # 위임 전에 EntityOwner.write(this, "Entity#discard")
  setPos(DDD)     -> EntityOps.setPos       write          # 같은 이름이 여럿이면 인자 서술자를 적는다(반환형은 생략 가능)
  position        -> this.getPosition       read=any       # 같은 클래스의 다른 메서드로(바닐라 별칭)
  save            -> @hand  read=owner                     # 손 조각이 몸통을 쓴다(첫 호출이 EntityOwner.read 인지 빌드 시험이 본다)
  getBlockState   -> @fast(docs/…/hot-path-block-read.md) read=snapshot  # 핫 경로 맞춤 설계(설계 4.6) — 손 조각 + 근거 문서
  tick            -> @empty write                          # 빈 몸통(void·생성자만). write 면 소유 검사만 있는 몸통
  <init>          -> @empty                                # 생성자는 검사 종류를 적지 않는다(아직 주인이 없다)
  getType -> @each(EntityOps.type) read=any                # 상위 공통 연결(T-231): 바닐라가 추상인 메서드를 추상 그대로 두고, 물려받는 생성 구체 클래스마다 위임 몸통
  getType                                                  # 이름만: 바닐라가 추상인 메서드 = 추상 선언
  MAX_UP_STEP     = 0.6F                                   # 필드 값(자바 식, 완전 이름으로)
  CODEC           = @hand                                  # 필드를 손 조각이 선언
class net.minecraft.world.InteractionHand                  # 열거형: 상수를 "전부" 바닐라 순서대로(서명표는 이름 순이라 명세가 순서를 정한다)
  MAIN_HAND                                                # 하나라도 빠지면 빌드 실패(잠금 파일의 상수 개수와 견준다)
  OFF_HAND
class net.minecraft.world.level.block.CropBlock            # 멤버 없이 클래스만: instanceof·상속 사슬용 선언
```

- 멤버 이름은 바닐라(Mojang) 이름 그대로. 생성자는 `<init>`. 필드 서술자를 굳이 적을 때는 `NAME:I`.
- **메서드 연결 줄(`->`)은 전부 검사 종류를 하나 적는다 — 위임·별칭뿐 아니라 `@hand`·`@fast`·`@empty` 도(생성자 `<init>` 만 빼고):**
  `pure`(공유 상태 없음), `read=any`(어느 스레드든), `read=snapshot`(공개 스냅샷), `read=owner`(주인 스레드에서만 — 몸통 첫 호출 `owner.read(this, "C#m")`),
  `write`(쓰기 — 몸통 첫 호출 `owner.write(this, "C#m")`).
  - 생성 몸통(위임·별칭·`@empty`)은 생성기가 그 검사를 첫 줄에 넣는다.
  - 손 몸통(`@hand`·`@fast`)은 조각에서 사람이 첫 줄에 쓰고, `ShimSpecBuildTest` 가 컴파일된 몸통의 첫 호출이 그 검사인지 본다(빠뜨리면 시험 실패).
  - 쓰기 메서드에 `pure`·`read=any` 를 잘못 적는 것은 기계가 못 막는다 — 검토가 본다.
  `read=owner`·`write` 는 class 줄의 `owner=` 가 있어야 하고, 정적 메서드에는 못 붙인다(빌드 실패 — 대상이 스스로 검사).
- 소유 규칙 클래스(`owner=`)는 `static void read(Object self, String what)`·`static void write(Object self, String what)` 를 가진 핵심 층 클래스다.
  주인이 아니면 무엇을 할지(던지기·주인에게 넘기기)는 그 클래스가 정한다 — 생성기는 "검사가 위임보다 먼저"만 보장한다.
- 위임 대상 `C.m` 은 정적 메서드다. 인스턴스 멤버면 `this` 가 첫 인자로 간다. 생성 몸통에는 리플렉션·`invokedynamic` 이 없다(시험이 본다).
- **명세에 없는 멤버는 만들지 않는다.** 클래스 파일에 없으니 플러그인 호출은 지금처럼 `NmsLinker` 덫이 잡는다(던지는 빈 껍데기를 만들지 않는다 — 기능 감지 보존).
  단 **전체 껍데기(T-260)** 는 별도 jar(`furnace-compat-shells.jar`)로, 호환 계층에 없는 Paper 클래스 전부의 모양을 서명표에서 바로 만든다. 그 멤버는 `@NmsShellMember` 표지가 있어
  `NmsSymbols` 가 "없음"으로 보므로 정적 참조는 그대로 덫이 잡고, 리플렉션 호출은 몸통이 같은 오류를 던진다. 손·생성 shim 이 있는 클래스는 껍데기를 만들지 않는다(손이 이김).
  설계·결정: `docs/roadmap/full-shells-2026-11-23.md`.

- `@each(C.m)`(상위 공통 연결, T-231)은 바닐라가 추상인 인스턴스 메서드에만 쓴다. 그 클래스·인터페이스에는 추상 선언이 남고, 그것을 물려받는 **생성** 구체 클래스마다
  (스스로 잇지 않았으면) `C.m(this, …)` 위임 몸통이 생긴다 — 상위 사슬에 손 shim 이 있어도 만든다. 단 그 손 shim 소스에 같은 이름의 메서드 선언이 있으면
  생성 몸통이 그것을 말없이 가리므로 생성기 오류로 멈춘다(손 메서드를 지우거나 `@each` 대신 명세로 잇는다).
  예: `EntityBlock#newBlockEntity` 하나로 블록 엔티티 있는 블록 클래스 전부, `BeaconBeamBlock#getColor` 하나로 색유리·색유리판·신호기.

## 레코드 (T-230)

`class` 줄이 가리키는 클래스가 바닐라에서 `record` 면 생성기는 머리를 **잠금 파일의 `R` 줄(성분 이름·서술자·제네릭 서명, 바닐라 선언 순서)** 에서 만든다:
`public record Name<T>(T value, int count) implements Iface {`. 표준 생성자·성분 접근자·`equals`/`hashCode`/`toString` 은 컴파일러가 만들므로 명세에 적지 않는다(적으면 오류 —
다른 몸통이면 바닐라 레코드가 아니다). 생성기 전용 생성자 `C(ShimCtor)` 는 레코드에 만들지 않는다. 안쪽 레코드는 `static` 을 적지 않는다(암묵).
손 몸통(정적 필드·보조 메서드·compact 생성자)이 있는 레코드는 `src/shims/java` 조각이고 머리는 `record 이름 {` 로 쓴다.
바닐라가 `equals`·`hashCode`·`toString` 을 직접 쓴 레코드(서명표에서 final 이 아닌 것 — 잠금 파일 `X` 줄)는 그 메서드를 조각에 손으로 써야 한다(자동 생성은 `final` 이라 모양·동작이 다르다. 예: `RecipeHolder` 는 id 만으로 같음을 본다). 안 쓰면 생성기가 멈춘다.
성분 표는 서명표 형식 2(`recordComponents`)에서 온다 — 서명표를 새로 만들고 `shimLock` 을 다시 돌린다. 애노테이션 형식은 아직 손 shim 이다.
이전 증명: 손 레코드 27개를 명세로 옮기고 `tools/ci/javap-same.sh` 로 전후 호환 계층 클래스 폴더 전체(2851개)를 견줬다 — 다름은 `Unbreakable` 하나뿐이다(Paper 의 `TooltipProvider` 구현이 새로 붙음. 바닐라와 같아지는 방향).

## 던지는 몸통과 손 상위 (T-229)

생성 구체 클래스가 생성 인터페이스·상위의 추상 메서드를 안 갖추면 던지는 몸통을 만든다(`shim-unimplemented.txt` 색인). 상위 사슬에 손 shim 이 끼어 있어도(예: 손 `BlockEntity` 아래 생성 `Container` 가족)
그 손 shim 들의 소스에 같은 이름의 메서드 선언이 **하나도 없을 때** 만든다. 손 상위나 손 조각(추상을 선언한 조각 자신은 제외)이 이미 구현했으면 가리지 않고 건너뛴다.

## 애노테이션·중첩 열거형

- 바닐라 클래스의 런타임 보이는 **값 없는** 애노테이션 중 `java.lang` 의 `@FunctionalInterface`·`@Deprecated` 는 잠금 파일 `A` 줄로 옮겨 생성 머리에 붙는다(반사 결과가 바닐라와 같게). 손 조각이 머리 앞에 이미 쓰면 겹치지 않는다. 값 있는 애노테이션과 라이브러리 애노테이션은 복사하지 않는다(서명표 형식 3 — `tools/compat/sig-tables.sh` 다시).
- 중첩 열거형을 가진 클래스(`CommandBlockEntity$Mode` 등): 바깥 클래스를 손 조각으로 옮기고 명세에 `class 바깥$Mode` 와 상수 전부를 함께 적는다(패킷 생성물이 아닌 명세가 안쪽 클래스를 만든다).
  - **순서**: 명세에 `class 바깥$Mode` 를 더한 뒤 먼저 `shimLock` 을 돌려 잠금에 올린 다음 컴파일한다. 패킷 생성기는 잠금을 보고 "명세가 만든다" 를 판단하므로, 잠금이 낡았으면 패킷이 쓰는 안쪽 열거형(직소 `JointType` 류)을 라이브러리 타입처럼 지워 버린다(`shimLockCheck` 가 낡음을 잡는다). 바깥 조각 머리는 `class 바깥 {` 로 쓴다. 인자(이름 값 등)가 있는 안쪽 열거형은 바깥 조각 안의 손 열거형으로 둔다(증명 예: `JigsawBlockEntity` 조각 안의 `JointType` — 바닐라처럼 `StringRepresentable` 구현·`getSerializedName` 값 보유). 인자 없는 상수만 있는 안쪽 열거형은 명세 `class 바깥$Mode` 로 만들 수 있다.
- **명세에 없는 손 인터페이스의 추상 메서드**(예: 손 `CommandSource` 의 `shouldInformAdmins`)는 잠금 `H` 줄로 담긴다. 손 상위·조각이 구현하지 않은 생성 구체 클래스(Sign·Lectern 류)가 그 인터페이스를 구현하면 던지는 몸통을 붙인다.

## 생성자 인자가 있는 열거형

상수 줄을 `이름 = (자바 인자 식)` 로 적으면 `이름(인자)` 로 생성된다(상수는 전부 바닐라 순서로 — 개수는 잠금이 견준다). 생성자·필드·메서드는 `src/shims/java` 조각이 쓴다(조각 없이 인자 상수만 있으면 생성기 오류).
예: `src/shimspec/enums.spec` 의 `PacketFlow`.
상수 줄 끝에 ` {}` 를 붙이면(`이름 = (인자) {}`) 그 상수는 몸통이 있는 익명 하위 클래스가 된다(바닐라 `VaultState` 처럼 상수마다 몸통이 있는 열거형 — 바이트코드에 `X$1…` 이 생긴다). 몸통은 정확히 `{}` 만 허용한다(코드가 든 몸통은 생성기 오류).

## 종류 표 (T-231)

`kind-classes-<판>.txt` 의 줄 `B|I <레지스트리 이름> <클래스>` 는 바닐라에서 그 블록·아이템 객체의 클래스다. 생성기는 표의 클래스를 **멤버 없는 `class` 줄**로 더하고
(명세에 이미 있으면 명세 줄이 이긴다), 표를 `META-INF/furnace/shim-kinds.txt` 로 옮긴다. 실행 때 `NmsKinds` 가 그 표로 블록 표·`Item.byKey` 의 객체를
그 클래스로 만든다(생성기 전용 생성자 `C(ShimCtor)`, 재료는 `ShimCtor.carrying` 으로 실어 사슬 맨 위 손 shim `Block`·`Item` 이 받는다).
그래서 `Blocks.WHEAT instanceof CropBlock`·`Items.TORCH instanceof StandingAndWallBlockItem` 이 바닐라와 같다. 표에 없는 이름(바닐라에 없는 종류)은 `Block`·`Item`.
판을 올리면 표를 다시 뽑고 `shimLock` 을 다시 쓴다.

엔티티 종류 클래스는 바닐라 생성자 `(EntityType, Level)` 도 받는다(명세에 쓰지 않는다 — 몸통 종류 `FRESH`, 2026-11-23). 몸통은 재료를 표지에 실어 생성기 전용 생성자로 넘기므로 `new Shulker(EntityType.SHULKER, level)` 이 `EntityType#create` 와 같은 "아직 월드에 없는 엔티티" 가 된다.

엔티티(T-232): 줄 `E <엔티티 종류> <클래스>` 는 바닐라 `EntityType` 상수 필드의 형식 인자다(`EntityType<Zombie> ZOMBIE`). 도구는 그 클래스가 구체이고
`(EntityType, Level)` 생성자가 있는지, 레벨 없이 만들어지는 종류(1.21.1 은 46종)는 공장이 만든 객체의 클래스와 같은지 본다. 플레이어는 뺀다(늘 `ServerPlayer`).
실행 때 `NmsEntityKinds` 가 `CraftEntity#getHandle()`·`EntityType#create` 의 객체를 그 클래스로 만든다(재료는 Bukkit 객체 또는 아직 월드에 없는 엔티티의
종류·레벨 — 사슬 맨 위 조각 `Entity` 가 받는다). 그래서 `Entity`·`LivingEntity`·`Mob` 이 바닐라처럼 추상이고 `instanceof Mob`·`instanceof HangingEntity` 가 같다.

## 껍데기 참조 틀 — `ref` 줄 (2026-11-27)

손 코드(조각·`@LinkTarget` 대상)가 **전체 껍데기(T-260)에만 있는 형식**을 이름으로 써야 할 때(예: `Parrot$Variant`) `class` 줄 대신 `ref` 줄을 쓴다.
설계: `docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md` 2장.

```
ref net.minecraft.world.entity.animal.Parrot$Variant
  getId          # 손 코드가 쓰는 멤버 이름만(같은 이름이 여럿이면 서술자). 몸통(->, =)·owner= 는 오류
  RED_BLUE
ref net.minecraft.world.item.trading.MerchantOffer
  <init>(…)V     # 생성자(여럿이면 서술자)
  uses           # 인스턴스 필드(2026-12-17): 손 Craft 코드가 Paper 처럼 바로 읽고 쓴다
```

- 잠금: ref 클래스와 그 사슬 중 `class` 줄 사슬(만드는 클래스)에 없는 것은 `C` 줄 다음에 `Q <이름>` 줄이 붙는다.
- 생성자 `<init>`(2026-12-05): 손 코드가 `new` 하거나 손 하위 클래스가 `super(…)` 로 부른다. 실행 때는 껍데기의 Paper 생성자(몸통 복사)이므로 검사 2 가 그 생성자가 살아 있는지 본다.
- 인스턴스 필드(2026-12-17): 틀에는 Paper 와 같은 접근으로 선언된다(final 은 final 그대로 — 초기화 블록의 기본값이라 상수가 아니다. javac 가 Paper 에서도 막힌 쓰기를 막는다).
  실행 때는 껍데기 필드라 값은 그 객체를 만든 생성자가 넣는다. 그래서 검사 2 가 손 코드가 쓰는 인스턴스 필드마다 본다: 선언 클래스가 전체 껍데기이고,
  그 클래스의 Paper 생성자(생성기 전용 `(ShimCtor)` 빼고)가 **모두** 몸통 복사로 살아 있고, 호환 클래스가 그 클래스를 상속하지 않고(감싸개 객체는 필드가 비어 있다),
  리다이렉트·`@bound` 줄이 없다(묶인 보기는 Paper 생성자 없이 생긴다). 몸통 복사가 Paper 몸통의 필드 읽기에 쓰는 규칙과 같다.
  이미 손·패킷 shim 이거나 `class` 줄·종류 표 사슬로 만들어지는 클래스를 `ref` 로 적으면 오류(필요 없는 줄).
- 생성기: 컴파일용 **틀**만 낸다 — 클래스·멤버에 `@NmsShellRef @NmsShellMember`, 몸통은 전부 던지고, 정적 필드는 `final`·상수값 없이(손 코드에 값이 박히지 않게),
  열거형은 적은 상수만. 목록은 `META-INF/furnace/shell-refs.txt`. 안쪽 `ref` 는 바깥이 생성 shim·조각일 때만(바깥 소스 안에 들어간다).
- 틀은 호환 jar 에 들어가지만 실행 때는 앞에 실린 껍데기 jar 의 **진짜 껍데기가 이긴다**. 호환 계층 시작 때 `NmsShellRefCheck` 가 틀이 이긴 클래스를 찾으면 시작을 거부한다
  (껍데기 jar 없는 축소 빌드는 틀이 대체물이라 보지 않는다).
- 전체 껍데기 생성기(`FullShells`)는 틀을 "이미 있음"으로 보지 않고 껍데기를 만들며 합치지 않는다. 그리고 멈추는 검사 셋(`ShellRefChecks`):
  1. 틀 멤버가 껍데기(상위 포함)에 같은 이름·서술자·정적 여부·공개 범위로 있고 상위·종류가 같다. 안쪽이면 바깥과 `InnerClasses`·`NestHost`/`NestMembers` 가 서로 맞다.
  2. 호환 클래스 바이트코드가 ref 클래스를 소유로 부르는 멤버(명령·핸들·부트스트랩 인자)는 껍데기에서 던지지 않는다 — 던지면 그 멤버부터 채움·연결 줄로 살린다.
     인스턴스 필드는 위 "인스턴스 필드" 조건으로 본다(껍데기 필드는 늘 표지가 있으므로).
  3. ref 클래스의 껍데기가 만들어지고 클래스 초기화 덫이 아니다.
- 껍데기 멤버에 손 몸통이 필요하면 지금 연결 파일(`links-<판>/`)의 줄로 잇는다 — 대상 `@LinkTarget` 이 틀 덕분에 그 형식을 이름으로 받는다.

## 인스턴스 필드 리다이렉트 — `=>` 줄 (2026-12-04, PR C·D)

플러그인이 NMS 인스턴스 필드를 바로 읽고 쓰는 것(`zombie.hurtTime`, 가짜 플레이어의 `this.hurtMarked = true`)을 서버 값에 잇는다.
설계: `docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md` 4장.

```
class net.minecraft.world.entity.LivingEntity  owner=org.domi.furnace.compat.nms.NmsEntityOwner
  hurtTime => NmsEntityFields.hurtTime read=owner write     # 읽기 검사 하나(반드시) + 쓰기 허용(write, 없으면 읽기 전용)
  hurtMarked:Z => ItemPorts.hurtMarked port write           # port: 대상(이식 다리 생성 스텁)이 서버 쪽에서 검사 — 접근자에 검사 없음
```

- 대상 `C.m` 은 정적 메서드 한 쌍: 읽기 `m(Decl)T`, 쓰기 `m(Decl, T)V`. 읽기 검사는 `pure | read=any | read=snapshot | read=owner | port` 중 하나,
  쓰기는 `write`(검사 낱말 뒤에). `read=owner` 와 (`port` 아닌) `write` 는 class 줄 `owner=` 가 있어야 한다. `port` 는 필드 줄에만.
- 바닐라 `final` 필드는 `write` 대신 `write-final`(2026-12-22): 그 클래스의 Paper 생성자가 인자로 정하는 값(낚시찌의 `luck`·`lureSpeed`)을 서버 객체에 넣어야 할 때만.
- 인스턴스 필드만. 바닐라 `final` 에 `write`·정적 필드·열거형 상수·공개가 아닌 클래스는 빌드 실패. `long`·`double`·`float` 필드도 지금은 빌드 실패
  (리플렉션 쓰기 걸개가 범주 1 값만 다룬다 — `setLong`·`setDouble` 이 거울에만 써지지 않게, 그 꼴을 넣는 PR 이 함께 푼다). 손·패킷 shim 클래스에도 붙는다.
- 생성기: shim 에 **거울 필드**(Paper 와 같은 이름·형식·접근, 값 없음 — `final` 이면 상수가 되지 않게 초기화 블록에서 기본값)를 선언하고 접근자 클래스 `org.domi.furnace.compat.nms.gen.FieldRedirects` 에
  `get$<클래스>$<필드>(Decl)T`·`set$…(Decl,T)V` 를 낸다. 몸통: null 이면 `NullPointerException`(JVM 과 같게) → 소유 검사(`read=owner` 읽기는 `read`, `write` 쓰기는 `write`) → 대상.
  색인 `META-INF/furnace/field-redirects.tsv`(선언 클래스·이름·서술자·Paper 접근 플래그·접근자). `ShimSpecBuildTest` 가 첫 호출이 검사인지 본다.
- 연결기(`NmsLinker`): 이름·서술자가 색인에 있는 `GETFIELD`/`PUTFIELD` 는 소유가 플러그인 클래스여도 JVM 해석 순서(자기 → 상위 인터페이스 → 상위 클래스)로
  선언 클래스를 찾는다(플러그인 클래스는 jar 머리로). 리다이렉트면 접근자 `INVOKESTATIC`(스택 모양이 같아 프레임은 그대로), 플러그인·라이브러리가 스스로 선언했으면 그대로,
  jar·서버 밖 클래스를 지나 풀 수 없으면 `NoSuchFieldError` 덫, 읽기 전용에 쓰기면 같은 덫, Paper 에서 못 닿는 protected·private 면 `IllegalAccessError` 덫.
  필드 핸들 상수(`LDC`)·부트스트랩 인자 핸들은 소유가 선언 클래스일 때 접근자 핸들로, 아니면 덫. 이은 자리는 `NmsFieldLinks` 가 센다.
  플러그인 jar 밖 상위 클래스(libraries 라이브러리·다른 플러그인)는 서버가 변환기에 주는 클래스 파일 읽기(`ClassTransformer.ClassFiles`)로 따라간다 —
  어디에도 없을 때만 덫(Paper 에서도 그 클래스는 `NoClassDefFoundError`).
- 리플렉션(PR D, 설계 4.4): 거울 덕에 `getDeclaredField` 류는 Paper 와 같은 `Field` 를 준다. 거울은 값 통로가 아니다 — 리다이렉트가 하나라도 있으면 변환기가 **모든**
  플러그인 클래스(NMS 이름 문턱 없이)의 `Field.get*`·`set*`(범주 1 값) 뒤에 걸개(`NmsReflect.afterField*`)를 단다. 원래 호출을 플러그인 메서드에서 먼저 하므로
  접근 검사·`final` 거절·null·형식 오류가 Paper 와 같고, 읽기는 접근자 값(넓히기 포함)으로 바꾸고 쓰기는 넘긴 인자 값 그대로 접근자로 보낸다(거울을 다시 읽지 않는다).
  `findGetter`·`findSetter`·`unreflectGetter`·`unreflectSetter` 도 원래 호출 뒤 접근자 핸들(형식은 원래 핸들 그대로), `findVarHandle`·`unreflectVarHandle` 은
  거절(`UnsupportedNmsCall`, 구멍 표에 셈). 읽기 전용 리다이렉트에 리플렉션 쓰기도 같은 거절. 걸개 비용은 대상이 아니면 선언 클래스 `ClassValue` 조회 한 번.
- 대상 낱말 `goal`(2026-12-16): 몹 목표 shim 의 바닐라 원시형 필드를 그 shim 이 보는 서버 목표의 같은 이름 필드로 잇는다(`NmsGoalFields` → `NmsGoals` 의
  목표 호출 길 → `MobGoals.namedField`·`setNamedField` → 서버 `NamedGoalFields` VarHandle). 검사 낱말은 `port` 만(스레드 규칙은 목표 호출 길이 지킨다 — 월드 몹은 주인 스레드,
  다른 스레드는 몹 왕복), 쓰기는 월드 몹만(넣기 전 몹의 샌드박스 목표는 읽기만). 서버 클래스는 바닐라와 같은 단순 이름이어야 하고 그 클래스에 **선언된** 필드만 본다(하위 클래스가 같은 이름을 가려도 안 섞인다).
  원시형만(열거형·객체 필드는 안 된다). 증명기 `wide` 가 증명한 줄을 그대로 적는다(`tools/runner/proof/FieldProof.java`).
- 대상 낱말 `bound`(2026-12-16, `ref` 줄 전용): "묶였으면 서버, 아니면 자기 필드". 몹이 돌려준 보기(`NmsBoundView` — 길찾기 `NmsLinkedNavigation`, 제어 `NmsLinkedControls`)면
  서버 객체의 같은 이름 원시형 필드(서버 `NamedFields`), 플러그인이 `new` 로 만든 것이면 전체 껍데기의 진짜 필드(`NmsBoundFields`). 틀은 필드를 내지 않고, 몸통 복사는
  선언 클래스 자신의 생성자 `PUTFIELD` 만 그대로 둔다(Paper 생성자 몸통이 살아 있게). 설계 `docs/compat/bound-mob-ai-views-2026-12-16.md`, 시험 서버 `NamedFieldsSpecTest`·전체 껍데기 `MobControlShimTest`.
- 대상 낱말 `goal`·`goal-own`(2026-12-16·12-22, 몹 목표 클래스 전용, 설계 `docs/compat/plugin-built-goals-2026-12-22.md`): 플러그인이 Paper 몸통으로 만든 목표면
  자기 필드, 서버 목표의 보기면 서버 목표. `goal` 은 서버에 같은 이름 원시형 필드가 있어야 하고(`NmsGoalFieldTest`), `goal-own` 은 그 증명이 없는 필드다 —
  보기에서는 `NmsGoals#boundField` 가 주인 몹·엔티티·위치만 답하고 나머지는 이름을 밝혀 던진다.
- `=> server` 줄은 러너의 필드 짝 증명기가 스스로 증명하는 칸(원시형·UUID·열거형이고 쓰는 메서드·값 모양이 같은 칸)만 쓴다. 올리기 전에 로컬에서 돌린다:
  `new-redirects.py` 로 새 줄을 뽑아 `FieldProof.java … check` (tools/runner/proof). 못 하는 칸(형이 바뀌거나 서버 코드 모양이 다른 칸)은 Paper 바이트코드와 서버 소스를 직접
  견준 뒤 `NmsEntityServerFields` 손 접근자로 잇고 까닭을 `docs/feature-parity/context-notes/2026-12-22-unproven-field-pairs.md` 에 한 줄 적는다.
- 대상 낱말 `client [= 처음 값]`(2026-12-22, 설계 `docs/compat/entity-kind-fields-2026-12-22.md`): 리다이렉트가 아니라 shim 객체가 스스로 드는 진짜 필드(`@NmsClientField`).
  **Paper 서버에서도 플러그인이 쓰기 전까지 늘 처음 값인 필드만** 적는다. PUTFIELD 하는 Paper 메서드를 모두 보고 `isClientSide` 안이거나 서버가 부르지 않는 것인지 확인한다.
- 메서드 줄 `-> @bound`(2026-12-16, `ref` 줄 전용): 전체 껍데기 빌드(`BoundCalls`)가 그 몸통 앞에 "묶인 보기면 서버로"(`NmsBoundCalls`) 머리를 붙인다.
  바닐라에서 final 이라 보기 하위 클래스가 덮을 수 없는 메서드용(행동의 `tryStart` 등). 묶인 보기는 손 하위 클래스(`NmsBoundView`) 또는 생성자 없이 만든 바닐라 객체를
  `NmsBoundCalls.bind` 로 등록한 것. `bound` 필드는 공개 열거형도 된다(상수 이름으로 오감). 읽기 전용 객체 필드도 되는데, 값은 묶인 보기가 만든다(`Brain.sensors` — 두뇌 보기의 감지기 지도). 색인 `META-INF/furnace/bound-calls.tsv`.
- 거울 바로 읽기 금지(검토 9): 호환 계층 자신(`ShimSpecBuildTest.compatCodeNeverTouchesRedirectMirrors`)과 껍데기 jar(`generateFullShells` — `RedirectFieldChecks`)의
  바이트코드가 거울을 `GETFIELD`·`PUTFIELD`·핸들로 만지면 빌드가 멈춘다. 손 shim 은 거울을 직접 선언해야 한다(`ShimSpecBuildTest` 가 모양을 본다).
- 한계: `Unsafe.objectFieldOffset` 은 거울을 본다(`libraries:` 라이브러리 클래스는 서버가 같은 변환기를 거치므로 걸개가 붙는다). 람다·메서드 참조로 넘긴 `Field::getInt` 핸들은 걸개가 닿지 않는다.
  protected 필드의 핸들 상수는 늘 덫(Paper 에서는 하위 클래스가 만들 수 있지만 핸들 형식이 부르는 클래스로 좁혀져 접근자 형식과 달라진다 — javac 는 내지 않아 드묾).
  하위 shim 이 같은 필드를 선언하면 해석이 거기서 멈춰 접근자에 닿지 않는다 — `ShimSpecBuildTest.redirectAccessorsMatchTheSpec` 가 잠금의 하위 클래스로 막는다.

## 생성기가 만드는 것

- 명세 클래스 + 그 상위 사슬(바깥 클래스·상위·인터페이스)의 **선언**: 접근·`final`·`abstract`·종류·상속·제네릭 — 잠금 파일 그대로.
  손 shim(`src/main/java`)·패킷 생성물이 이미 있는 클래스는 만들지 않는다(사슬에 있어도 손 shim 이 이긴다).
- 생성 클래스(인터페이스·열거형 밖)는 `protected C(ShimCtor tag)` 만 갖는다 — 바닐라에 없는 기본 생성자 `public C()` 가 생기지 않게, 그리고 생성 하위 클래스가 부를 수 있게.
  **손 shim 이 생성 클래스의 상위이면 그 손 shim 도 `C(ShimCtor)` 생성자를 가져야 한다**(없으면 컴파일 오류가 알려 준다).
  조각이 `C(ShimCtor 이름)` 생성자를 스스로 쓰면(재료를 받는 사슬 맨 위 — 엔티티의 `Entity`) 생성기는 그 생성자를 만들지 않는다. 종류 표의 클래스는 조각이어도 이 생성자를 받는다.
- Paper 내부 패치 인터페이스(`ca/spottedleaf/` — moonrise 청크·추적 시스템, Paper `Entity` 가 구현)는 잠금 파일·선언에서 뺀다. 플러그인이 쓰는 형식이 아니고 shim 에 없다.
- 구체 클래스가 생성 상위(클래스·인터페이스)의 추상 메서드를 명세에 안 적었으면: 던지는 몸통 + 색인 한 줄 → `NmsSymbols` 가 "없음"으로 보고 링크 때 덫을 건다.
  형식 변수를 쓰는 메서드는 형식 인자를 갈아 끼울 수 없어 생성을 거절한다(명세에 이으라는 오류).
- 열거형은 명세가 상수를 **전부** 적어야 한다. 잠금 파일의 `E` 줄(상수 개수, 이름 아님)과 견줘 모자라면 빌드 실패(서수·`values()` 가 바닐라와 같아야 하므로).
  순서는 사람이 바닐라대로 적는다. 조각 열거형은 생성기가 상수를 머리 바로 뒤에 쓴다(조각에는 상수를 적지 않는다).
- 바닐라가 추상인 메서드(인터페이스의 `default` 없는 메서드 포함)는 이름만 적는다. 몸통(`->`)을 적으면 이름 있는 생성기 오류.
- 던지는 몸통은 링크 때만 "없음"이다. 리플렉션(`getMethod`·`getMethods()`) 기능 감지는 있다고 본다(바닐라도 있으니 모양은 같고, 부르면 `UnsupportedNmsCall`).
- 레코드·애노테이션은 아직 만들지 않는다(T-230 에서) — 손 shim 으로 둔다.

## 손 조각

```java
package net.minecraft.world.level.levelgen.feature;

import java.util.List;                       // 조각의 import 는 그대로 남는다

/** 문서 주석·애노테이션도 그대로. */
class CoralFeature {                         // 머리는 "class|interface|enum 이름 {" 꼴로만 — 접근·extends·implements 는 잠금 파일이 붙인다
    CoralFeature(String typeId) { super(typeId); }   // Furnace 전용 멤버도 둘 수 있다
}
```

- 생성기가 머리를 바닐라 선언으로 바꾸고, 생성 멤버·생성 안쪽 클래스를 마지막 `}` 앞에 끼운다. 조각 안에 손으로 쓴 안쪽 클래스는 손 shim 으로 본다.
- 조각 파일은 IDE 소스 폴더가 아니다(완성본은 `build/generated` 에 있다 — 그 파일을 고치지 말고 조각을 고친다).
- 같은 클래스가 조각과 `src/main/java` 에 다 있으면 오류다. 손 shim 을 옮길 때는 `git mv` 뒤 머리만 줄인다.

## 손 shim 을 옮기는 법(패키지 단위)

1. 명세에 `class` 줄을 쓰고, 기계적인 멤버(위임·상수·별칭·추상 선언)는 줄로, 나머지는 `@hand` 로 적는다.
2. 손 shim 을 `src/shims/java` 로 옮겨 머리를 `class 이름 {` 로 줄이고, 줄로 옮긴 멤버는 지운다. 몸통이 필요 없으면 조각도 지운다.
3. `shimLock` → `compileJava` → 옮기기 전·후 클래스 폴더를 `tools/ci/javap-same.sh` 로 견준다. 달라진 곳은 바닐라와 맞춘 곳(상속 구멍·바닐라에 없던 멤버)뿐이어야 하고 목록으로 남긴다.
4. `:vanilla-extract:signatureGate` — 바로잡힌 기준선 줄은 지운다.

## 전체 껍데기 채우기 — 공통 형식 (T-262, 2026-11-23)

전체 껍데기(T-260)의 던지는 멤버 가운데 **값만으로 정해지는 것**은 기계가 진짜로 채운다. 영역 스레드가 채우기를 늘릴 때 따르는 틀이다.
설명·측정: `docs/feature-parity/compat-shell-fills-t262-2026-11-23.md`.

| 파일 | 누가 | 커밋 | 내용 |
|---|---|---|---|
| `<캐시>/<판>/fill-table.tsv.gz`, `fill-table-paper.tsv.gz` | `tools/compat/sig-tables.sh`(`-Pmode=fill-table`) | 안 함(Mojang 이름) | 바닐라 jar·Paper 서버 jar 에서 값만 뽑은 채움 표. **두 표에서 줄이 같은 것만** 채운다(Paper 가 바꾼 클래스는 안 채움). 줄 `P`(단순 생성자) `G`(단순 읽기) `S`(정적 리터럴) `V`(열거형 상수 인자) `T`(레코드 기본 메서드) `M`(짧은 값 몸통) `H`·`X`(모양 정적 표, 아래). 형식은 `FillTable` |
| `full-shells-<판>.fp`, `fill-tables-<판>.fp` | `-PfullShellsFpWrite=true` | 함 | 서명표 셋의 sha256 / 채움 표 둘의 sha256(추출기를 바꾸는 PR 만 건드린다 — Paper 표가 있는 노트북에서 다시 씀) |
| `fill-areas.txt` | 사람 | 함 | 영역 번호·이름·접두(로드맵 8장 12개). 가장 긴 접두가 이긴다 |
| `fills-baseline-<판>/<영역>.txt` | `-PfullShellsBaselineWrite=true` | 함 | 영역 합계 + 클래스(이름 해시 앞 8자리)별 남은·채운 멤버 수. **이름 없음.** 영역마다 파일이 따로라 영역 PR 끼리 충돌하지 않는다. **채운 수가 줄 때만 CI 실패**(늘거나 손 shim 으로 빠진 클래스는 통과) — 다시 쓰기는 노트북 정리 때 몰아서 |

규칙(어기면 `FillParityTest` 가 잡는다):
- 모르면 채우지 않는다. 정적 리터럴은 정적 초기화의 **첫 분기·try 앞 직선 구간**에서만 받는다. 추출기는 정해진 몸통 모양(분기·호출·계산이 없는 것)에만 반응한다. 열거형은 상수 인자가 **전부** 리터럴이고 쓰는 생성자가 전부 채워질 때만 채운다(아니면 생성자·읽기도 껍데기).
- 상위 생성자가 채워져야(또는 `Object`·`Record`·`Enum`) 하위 생성자를 채운다. 읽기는 그 클래스의 채워진 생성자가 대입하는 필드만.
- 채운 멤버에는 `@NmsShellMember` 표지가 없다 → `NmsSymbols` 가 "있음"으로 본다. 그래서 값이 바닐라와 같아야 한다.
- 새 종류(예: 배열 리터럴, 상수 참조)를 더할 때는 (1) `FillExtractor` 에 모양 하나 + `FillExtractorTest`, (2) `FillTable` 줄 종류, (3) `Fills` 규칙·`FullShells` 몸통, (4) `FillParityTest.checkClass` 에 비교 하나, 이 네 곳을 한 PR 로.
- 영역 스레드의 손·추론 채우기(명세 줄 `->`)는 이 틀과 별개 길이다(손 shim 이 이긴다). 영역을 옮길 때는 `fills-baseline` 숫자가 줄어드는지로 진척을 본다.
- **정적 필드 하나가 터지면 클래스 전체가 죽는다**(PR 579 검토). `BuiltInRegistries`·`Registries`·`SoundEvents` 처럼 많은 영역이 기대는 상수 클래스에 레지스트리·값을 필드 초기화로 더할 때, 그 초기화가 던지면(서버 목록과 순서가 다름, 이름 누락) 그 클래스의 다른 필드(블록·아이템 레지스트리)까지 `NoClassDefFoundError` 로 모두 못 쓴다. 바닐라와 같은지는 **시험으로** 견주고, 실행 때는 서버 목록을 믿고 만든다. 실행 때 꼭 견줘야 하면 그 레지스트리를 처음 꺼낼 때(필드 초기화 밖) 본다(`NmsVillagers.check` 처럼).

- **모양 정적 표(T-263 S5, 2026-11-27)**: 블록 클래스의 모양 정적 필드(`VoxelShape`·`VoxelShape[]`·열거형·정수 열쇠 모양 지도)는 바닐라 jar 를
  따로 된 로더에 올려 부트스트랩한 뒤 **값을 읽어** 바닐라 채움 표에 `X` 줄로 싣는다(`ShapeValues` — 몸통은 옮기지 않고 상자 좌표·지도 열쇠·객체 번호만).
  Paper 는 띄우지 않고, 두 표의 `H` 줄(그 클래스 정적 초기화 + 거기서 부르는 같은 클래스 정적 메서드의 명령 해시)이 같은 클래스만 채운다.
  생성기는 손 shim 의 정적 초기화 맨 앞(껍데기면 정적 초기화)에 `NmsShapeTables.shape/array/map(번호, …)` 를 낸다 — 같은 번호는 같은 객체라
  바닐라의 별칭(`SHAPE = OTHER.SHAPE`, 배열 칸 공유)이 그대로다. 지도 열쇠 열거형이 손·명세 shim 이고 상수가 다 있을 때만 채운다(초기화 덫 방지).
  채운 필드는 연결기 세계에서 살아 있는 필드라 연결 줄 값(`#지문`)·값 몸통(G0 `R`)이 쓸 수 있다. 정답기 `ShapeTableOracleTest`(fullShellsTest)가
  바닐라 jar 의 모양 정적 필드 **전부**를 바닐라·shim 에서 초기화해 상자·지도 종류·돌기 순서·객체 같음까지 견준다.

```
tools/compat/sig-tables.sh                                          # 서명표 셋 + 채움 표
./gradlew -PskipOracle=true :furnace-compat-paper:generateFullShells # 지문·기준선 검사 후 껍데기 생성
./gradlew -PskipOracle=true :furnace-compat-paper:fullShellsTest    # 전부 올리기 + 바닐라 대조(FillParityTest)
```

## 몸통 복사 (2026-12-05 완화)

남은 던지는 껍데기 메서드 가운데 부르는 것·읽는 필드가 전부 살아 있는 것은 빌드 때 캐시의 Mojang 이름 Paper 서버 jar 몸통을 그대로 옮긴다(`BodyCopies`, 커밋 없음, 끄기 `-PnoBodyCopies=true`).
연결 줄·채움·손 shim 이 언제나 먼저다(이미 산 멤버는 건드리지 않는다). 규칙·숫자: `docs/feature-parity/context-notes/2026-12-05-body-copies.md`.
값 없는 정적 필드는 Paper `<clinit>` 의 곧은 조각을 껍데기 `<clinit>` 끝에 옮긴다(조각마다 잡아서 실패해도 클래스는 산다, 레지스트리 등록·바뀌는 모음·늘 없는 라이브러리는 제외).

## 연결 파일 — 동작 없는 껍데기 멤버를 있는 기능에 잇기 (T-263 S1, 2026-11-24)

설계: `docs/roadmap/link-inferrer-t263-2026-11-23.md` 3.5. 파일은 `links-<판>/<영역 번호>-<이름>.links`(영역은 `fill-areas.txt`). 줄이 있는 멤버는 `generateFullShells`(껍데기 클래스)와 합치기(T-261, 손 shim 에 덧붙이는 멤버)가 던지는 몸통 대신 **연결 몸통**을 쓴다: [소유 검사] → [인자 변환] → 대상 → [반환 변환] → 반환. 리플렉션·invokedynamic 없음, `@NmsShellMember` 표지 없음(연결기가 "있음"으로 본다).

```
#furnace-links 1 1.21.1 area=9
# "# " 로 시작하는 줄과 줄 끝 " # …" 는 주석. 지문(#ab12…)은 # 뒤에 빈칸이 없다.
class net.minecraft.world.entity.monster.Zombie
  isBaby()Z -> @idiom(entity-data-get, #16271d1c1b) read=owner via=G1 proof=O3
  #0123456789()I -> org.domi.furnace.compat.nms.NmsEntityOps.size pure     # private 멤버는 지문
  getLevel()I -> this.level pure                                           # 별칭: 같은 사슬의 살아 있는 멤버
```

- **이름**: 평문은 Paper 서버 서명표에서 공개·보호인 클래스·멤버·정적 필드뿐. private·패키지 멤버와 값은 `#<SHA-256("a.b.C.이름") 앞 10자리>`(`entity_data/ids-<판>.txt` 와 같은 꼴, `Links.fingerprint`). 어기면 멈춘다(공개 이름을 지문으로 써도 멈춘다).
- **대상**: `a.b.C.m` = `@LinkTarget` 을 단 공개 정적 메서드(인스턴스 멤버면 첫 인자가 받는 쪽 — 그 형식이 받는 쪽 클래스를 정한다), `this.m`(private·패키지 대상이면 `this.#지문`, 지문은 선언 클래스로) = 같은 사슬의 살아 있는 멤버(손 shim·JDK·T-262 채움; 껍데기·다른 연결 줄은 안 됨, 같은 인자·같은 정적 여부, 정적이면 같은 클래스), `@idiom(이름, 값…)` = `@LinkIdiom("이름")` 정적 메서드에 [받는 쪽] + 값 + 인자(같은 이름의 겹침은 한 클래스 안·같은 검사·소유 규칙이어야 하고, 멤버 꼴에 맞는 겹침이 꼭 하나여야 한다 — S4). 대상·변환·관용구·소유 규칙 클래스는 `org.domi.furnace.compat`·`org.domi.furnace.api` 아래만(어댑터 경계).
- **값**: 정수, `1.5F`, `2.0D`, `10L`, `true`, `"글"`, 공개 정적 필드 `a.b.C.F`, private·패키지 정적 필드 `#지문`. 필드는 값이 있어야 한다(상수·열거형 상수·T-262 채움·손 shim). 지문 필드는 줄의 클래스에서 읽을 수 있어야 하고(private 은 그 클래스 자신의 것만, 패키지 필드는 같은 패키지), 사슬에서 더 가까운 클래스가 같은 이름의 정적 필드를 가지면 멈춘다(이름은 같고 선언 클래스가 다른 지문).
- **형식 변환**: 인자·반환이 대입되지 않으면 `@LinkConvert` 정적 `(A)B` 를 찾는다(형식 쌍마다 하나). 없으면 그 겹침은 안 맞는다.
- **제네릭 관용구**: `@idiom` 대상에 한해 `Object` 자리의 원시 멤버 인자는 박싱(`Integer.valueOf` 등)하고, 관용구 반환이 `Object` 면 멤버 반환형으로 `CHECKCAST`(원시면 박스형 + `xxxValue()`)한다. 칸마다 형식이 다른 엔티티 데이터 칸 같은 관용구를 하나로 쓰기 위함이다. 관용구는 검토 받은 손 코드이고 틀 맞추기가 바닐라 몸통 모양을 정확히 보므로 형식은 바닐라가 보증한다. `@LinkTarget` 다리에는 적용하지 않는다(전역 `Object>Z` 변환을 두지 않는 이유 — 다른 줄의 형식 어긋남을 숨긴다).
- **검사 종류**: `pure | read=any | read=snapshot | read=owner | write | api` — 줄과 대상 표지가 같아야 한다. `read=owner`·`write` 는 표지의 `owner=` 클래스의 `read/write(Object, String)` 를 첫 호출로(`"단순이름#멤버"`), 정적 멤버엔 쓸 수 없다. 별칭 줄은 소유 검사를 못 단다(이어 받는 멤버가 스스로 검사).
- **멈추는 것**: 어긴 줄, 그리고 쓰이지 않은 줄(낡은 줄) — 멤버가 이미 T-262 로 채워졌거나, 손 shim(상위 사슬 포함)에 있거나, 클래스가 안 만들어졌거나, NMS 밖 껍데기라 클래스 초기화가 던질 때. 지우라는 뜻이다(손 shim 바이트를 덮어쓰지 않는다). 생성자·추상 멤버는 잇지 않는다.
- 기준선: 이은 멤버는 `fills-baseline-<판>` 의 "채운 수"에 들어간다(줄이 사라지면 CI 가 잡는다).
- **엔티티 데이터 칸 필드·관용구(엔티티 데이터 설계 D3, 2026-11-24)**: 바닐라 정적 `EntityDataAccessor` 칸 필드(대부분 private `DATA_*`)는 생성기가 값을 채운다 — 껍데기 클래스는 정적 초기화에서, 손 shim 은 합치기가 정적 초기화 맨 앞에 `NmsEntityData.accessor(클래스, "이름")` 를 끼운다. 이름은 생성 때 서명표에서 오고 커밋하지 않는다. 칸 번호표(`furnace-server/.../entity_data/ids-<판>.txt` A 줄)에 줄이 있고 shim `EntityDataSerializers` 에 그 값 종류 상수가 있는 칸만 채운다(없는 것은 껍데기 필드로 남아 초기화가 실패하지 않는다 — JOML 값이 들어온 뒤 지금은 없다). 그래서 연결 줄이 칸 필드를 `#지문` 값으로 받을 수 있다. 관용구는 `NmsEntityData` 의 `entity-data-get(칸)`·`entity-data-set(칸, 값)`·`entity-data-flag-get(바이트 칸, 마스크)`·`entity-data-flag-set(바이트 칸, 마스크, 불)`(읽기 `read=owner`, 쓰기 `write`, 소유 규칙 `NmsEntityOwner`). `fullShellsTest` 가 채운 칸 필드 전부를 번호표와 지문으로 견준다.
- 줄 속성 `via=`·`proof=`·`body=`·`target=` 는 지금 읽어 두기만 한다. 정답기로 증명해 줄을 채택하는 도구(`adoptLinks`)와 `body=`/`target=` 지문 검사는 다음 조각(S2)이다.
- **블록 상태 관용구(S4, 2026-11-27)**: `NmsBlockStateIdioms` 의 `block-state-get(속성)`·`block-state-pick-int(참거짓 속성, a, b)`·`block-state-not(참거짓 속성)`·`block-state-int-lt/eq/ne(정수 속성, n)`·`block-state-set(속성)`(멤버 인자로)·`block-state-set-int(속성, n)`·`block-state-cycle(속성)`, 모두 `pure`. 받은 상태 하나만 쓰는 바닐라 몸통 꼴이고, 멤버 인자 꼴(인스턴스 (상태)·(상태, x, y)·(상태, x, y, z)·(x, y, 상태), 정적 (상태))마다 겹침이 있다. 추론기는 상태 인자가 멤버의 **유일한** `BlockState` 인자일 때만 후보를 낸다(그래야 겹침의 상태 자리가 그 인자다). 속성 값은 블록 클래스의 정적 속성 필드 대신, 그 필드의 바닐라·Paper 클래스 초기화가 그대로 넣는 원래 공개 필드(`BlockStateProperties.X`, 손 shim)를 적는다 — 같은 객체이고, 껍데기의 블록 클래스 속성 필드는 아직 값이 없는 것이 많다. `fullShellsTest` 의 `BlockStateOracleTest`(O2 첫판)가 이 줄 전부를 블록의 모든 상태로 바닐라와 견준다.
- **상태 정의 짓기(T-263, 2026-12-04)**: `NmsBlockStateIdioms` 의 `block-state-define(속성1, …, 속성n)`(n ≤ 8, `pure`) — `createBlockStateDefinition(builder)` 몸통이 `builder.add(P1, …, Pn)` 하나뿐인 꼴(javac 가 내는 명령 그대로)만 후보다. 이름·서술자가 정확히 그 메서드여야 한다(유체의 같은 꼴은 증명 범위 밖이라 뺀다). 속성 값은 블록 상태 관용구와 같은 규칙. 손 shim `StateDefinition.Builder` 의 `add` 는 바닐라 검사(속성 이름 꼴·값 하나 이하·값 이름 꼴·중복)와 예외 문구까지 같게 이식했다(`create` 는 아직 없다). `fullShellsTest` 의 `StateDefinitionOracleTest` 가 이 줄 전부를 그 선언에 닿는 블록 모두에서 바닐라와 견준다(짓는 이에 든 속성의 지도 순서·이름·종류·값, 두 번째 부름의 중복 예외 문구). 선언을 가상 호출이 아니라 그 선언 그대로 부르고, 하위 클래스가 덮어써 super 로만 닿는 선언은 소유 클래스의 인스턴스 블록 모두로 잰다.
- **모양 표 찾기·중립 지도(T-263 BlockGetter 단계, 2026-12-04)**: `NmsBlockStateIdioms` 의 `block-shape-map(지도 필드, 속성)`(`F.get(state.getValue(P))`)·`block-shape-array(배열 필드, 정수 속성)`(`F[state.getValue(P)]`)·`block-shape-pick(참거짓 속성, A, B)`(`state.getValue(P) ? A : B`), 모두 `pure`, 블록 상태 관용구와 같은 멤버 인자 꼴 겹침. 필드는 S5 가 채운 모양 정적 표(공개면 이름, 아니면 `#지문`) — 안 채운 필드(Paper 가 바꾼 클래스)는 빌드 검사가 거른다. `BlockStateOracleTest` 가 이 줄도 모든 상태로 견주고 답은 상자 좌표로 비교한다. 상태가 아닌 참조 인자는 블록 위치면 고정 위치, `net.minecraft` 인터페이스(`BlockGetter` 류·`CollisionContext` 등)면 두 쪽이 같은 **중립 지도 Proxy**(그 자리는 받은 상태, 아래는 돌, 나머지 공기; 블록·유체 상태만 답하고 기본 메서드는 인터페이스 몸통 그대로, 그 밖은 곧바로 던짐 → 그 멤버는 증명 없음)를 받는다. 정답기가 Proxy 자체도 되짚는다(`neutralCheck`).
- **상수 모양(T-263, 2026-12-04)**: `block-shape-empty`·`block-shape-full`(`return Shapes.empty()` · `Shapes.block()`, 그 객체 그대로, `pure`). 답이 상태로 갈리지 않아 O2 의 "서로 다른 답 둘 이상" 규칙 대신 **상수 규칙**으로 증명한다: 모든 입력에서 두 쪽 답이 그 상수 객체(탐침이 `Shapes.empty()/block()` 와 같은 객체인지까지 보고 `shape:EMPTY`/`shape:BLOCK` 로 적음) 하나뿐. 구분력은 다른 증명된 줄과 섞인 틀린 연결 카나리로 본다. 탐침의 메서드 찾기는 메서드 핸들로 그 멤버 하나만 찾는다(리플렉션 목록은 shim 의 합친 Paper 멤버 형식을 못 풀어 `BlockBehaviour` 등에서 실패).
- **이웃 블록 읽기·가짜 월드 넓히기(T-263, 2026-12-04)**: `NmsBlockStateIdioms` 의 `block-neighbor-solid(D)`·`block-neighbor-air(D)`(`level.getBlockState(pos.below()|above()).isSolid()|isAir()`, D 는 `Direction.DOWN|UP`)·`block-neighbor-fluid-empty(D)`(`getFluidState(…).isEmpty()`)·`block-back-solid(P)`(`getBlockState(pos.relative(state.getValue(P).getOpposite())).isSolid()`), 검사 `read=any`(넘어온 읽기 인자가 스스로 규칙을 지킨다), 멤버 꼴 (상태, 읽기, 위치) · (읽기, 위치, 상태). 읽기 인자는 `BlockGetter`·`LevelReader`·`LevelAccessor`(인터페이스 — 정답기 Proxy 가 설 수 있는 것)만. 정답기의 중립 지도는 여섯 판(아래·위·옆에 돌·공기·물·흙·모래·유리·울타리, 한 판은 옆 넷이 달라 방향까지 가른다)이고, 지도 Proxy 를 받는 멤버는 판마다 견준다. `is(TagKey)` 꼴은 잇지 않는다 — 정답기의 바닐라 쪽(부트스트랩만)은 태그가 묶이지 않아 늘 거짓이다(정답기가 이 차이를 잡았다).
- **블록 태그(T-263, 2026-12-04)**: `block-state-tag(T)`(pure, `state.is(BlockTags.T)`)·`block-neighbor-tag(D, T)`(read=any, 아래·위 블록의 태그). 태그 값은 `BlockTags` 필드만. 이웃 읽기 관용구는 상태 인자 없는 (읽기, 위치) 꼴도 받는다. 블록 G1 관용구는 정적 멤버이거나 `BlockBehaviour` 사슬의 인스턴스 멤버만(정답기가 세울 받는 쪽이 블록뿐). 정답기 바닐라 쪽은 바닐라 팩 블록 태그를 묶고 두 쪽 태그를 먼저 견준다(184개 같음). 가짜 월드 판 6·7 은 아래만·위만 받은 상태, 태그 줄의 인스턴스 멤버는 모든 블록의 기본 상태도 넣는다.
- **후보 만들기 `inferLinks`(S1b, 2026-11-27)**: `ORG_GRADLE_PROJECT_skipOracle=true ./gradlew --offline :furnace-compat-paper:inferLinks`(서명표 캐시와 `work/server-mojmap.jar` 필요 — `tools/compat/sig-tables.sh`). 전체 껍데기를 만들어 아직 던지는 멤버를 모으고, 바닐라 몸통 **모양**으로 나눠(명령은 복사하지 않음) G1 엔티티 데이터 관용구(읽기·쓰기·깃발 읽기·깃발 쓰기 — javac 가 내는 꼴과 정확히 같을 때만)와 G3 별칭 후보를 낸다. 엔티티 데이터 후보는 칸 번호표의 값 종류(A 줄) → Paper 서명표 `EntityDataSerializers` 필드의 제네릭 값 형식이 멤버 반환·인자 형식과 같아야 한다(깃발은 BYTE 칸만). 그다음 후보 줄을 연결 파일로 만들어 생성기를 한 번 더 돌려 빌드 검사를 통과한 줄만 남긴다. 출력 `build/reports/link-infer/`: `candidates/<영역>.links`(이름이 있으므로 커밋하지 않는다 — 채택은 S2), `rejected.tsv`, `summary.md`(숫자만, 문서에 옮겨도 된다). 결정적이다(LLM 없음).
- **채택 `adoptLinks`(S2, 2026-11-27)**: `inferLinks` 와 같은 일을 한 뒤 **모양 증명** 줄을 `links-<판>/<영역>.auto.links` 로 통째로 다시 쓴다(줄이 없어진 영역 파일은 지운다, 손 줄 파일 `<영역>.links` 는 건드리지 않는다, 찾을 때 `*.auto.links` 는 빼고 손 줄만 본다 — 그래서 두 번 돌려도 같다). 모양 증명 = (1) 검토 받은 관용구(지금은 엔티티 데이터 네 개)의 javac 꼴과 바닐라 몸통이 정확히 같고 (2) **Mojang 이름 Paper 서버 jar 몸통도 같은 후보를 낸다**(Paper 가 고친 멤버는 빠진다 — T-262 채움과 같은 원칙) (3) 칸 값 종류가 멤버 형식과 같다(제네릭 값은 멤버 서명의 제네릭까지) (4) **쓰기는 반응 없는 칸만** — 바닐라·Paper 의 `onSyncedDataUpdated` 가 읽는 칸(값이 바뀌면 엔티티가 크기를 다시 재는 등)에 쓰는 줄은 빼서 따로 확인한다 (5) 생성기 빌드 검사 통과. Paper jar 는 `tools/compat/sig-tables.sh` 가 캐시 `work/paper-server-mojmap.jar` 에 둔다(없으면 두 도구 모두 멈춘다). 별칭(G3)은 아직 채택하지 않는다(정답기 필요). 반응 있는 칸의 쓰기는 반응을 따로 확인해 손 줄 `<영역>.links` 에 `proof=review` 로 넣는다(2026-11-27, `docs/feature-parity/context-notes/2026-11-27-t263-reacting-slots.md`).

## 조각 머리의 추가 인터페이스

조각 머리에 `class 이름 implements Furnace전용인터페이스 {` 처럼 인터페이스를 더 적으면(인터페이스 조각은 `interface 이름 extends ... {`) 생성 머리가 잠금의 인터페이스 뒤에 그것을 이어 쓴다(바닐라에 없는 Furnace 전용 인터페이스, 예: 패킷 shim 의 `NmsPacket`). 이미 잠금에 있는 것은 겹치지 않는다. 상위 클래스(`extends`)와 접근은 계속 잠금이 정하며, 조각 머리에서 바꾸려 하면 막는다. 짧은 이름은 조각의 import(없으면 같은 패키지)로 완전한 이름을 찾아 잠금의 인터페이스와 견준다. `net.minecraft`·`com.mojang` 아래 인터페이스는 잠금에 없으면 오류다(바닐라가 구현하지 않는 것을 붙이면 `instanceof` 결과가 Paper 와 달라진다) — Furnace 전용 인터페이스만 더할 수 있다.
