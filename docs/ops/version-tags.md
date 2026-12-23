# 깃 태그와 버전 규칙 (2026-11-16, 같은 날 단순화)

목적: 마크 버전(1.21.1 → 1.21.2 → … → 26.x)이 바뀌어도 "어느 버전의 어느 시점 코드인가"를 **태그**로 말하고, 공개 빌드를 이름으로 구별한다. 계획 배경: `docs/roadmap/version-upgrade-plan-2026-11-16.md`(1-4).

**원칙(도미니코 12-23, 11-16 의 "Furnace 자체 번호 없음"을 대신한다):** 브랜치·태그는 Paper 를 따르고, 공개 빌드에는 Furnace 만의 이름(단계와 빌드 번호)을 붙인다. **적용과 첫 릴리스는 SHIM 100% 에 도달한 뒤**다(배포 저장소의 옛 `1.21.1` 태그·브랜치 정리 포함, `release.md`).

도구: `tools/release/furnace-tag.sh`(이름 검사·다음 번호·태그 만들기). 태그가 올라오면 `.github/workflows/tag-check.yml` 이 이름 형식을 다시 검사한다.

## 1. 공개 빌드 이름

| 단계 | 이름 | 예 | 뜻 |
|---|---|---|---|
| ember (불씨) | `<MC>-ember.<번호>` | `1.21.1-ember.12` | 시험용, 문제가 있을 수 있음 |
| smelt (제련 중) | `<MC>-smelt.<번호>` | `1.21.1-smelt.140` | 웬만큼 안정적, 써 보고 알려 주기 |
| 안정 | `<MC>-<번호>` | `1.21.1-305` | 아무것도 붙이지 않음 |

- 번호는 공개할 때마다 1씩 늘고, 단계가 바뀌어도 이어진다. 마크 버전이 바뀌면 1 부터, 단계는 ember 부터 다시 시작한다.
- **새것인지는 빌드 번호 숫자로만 가린다.** 글자 순서나 의미 버전(semver) 비교는 `305` 를 `ember.12` 보다 옛것으로 본다.
- 단계를 올리는 때는 도미니코가 정한다.

## 2. 태그

모두 **주석 태그**(`git tag -a`)이고 한 번 만든 태그는 옮기거나 지우지 않는다(잘못 만들었으면 새 이름으로 찍고 문서에 적는다. 예외는 12-23 에 정한 옛 `1.21.1` 정리 한 번).

| 종류 | 이름 | 언제 | 어디에 |
|---|---|---|---|
| 공개 빌드 | 위 빌드 이름 그대로 | 빌드를 공개할 때마다 | 배포 저장소(Furnace-MC/Furnace) `main`, 옛 버전 고침은 `ver/<MC>` |
| 마크 버전 | `<MC>` 예: `1.21.1` | **다음 마크 버전으로 넘어갈 때** 마지막 커밋에 한 번(Paper 와 같음) | 같은 곳 |
| 마일스톤 | `ms/<MC>/<슬러그>` | 로드맵 항목 하나가 끝난 시점 | 개발 저장소 기준 브랜치 |
| 병합 묶음 | `base/<MC>/<YYYYMMDD>-<N>` (UTC) | 기준 브랜치 전체 시험이 초록인 체크포인트, 하루 1~3개 이하 | 개발 저장소 기준 브랜치 |

- 슬러그는 소문자·숫자·하이픈만. 태그 앞에 `v` 를 붙이지 않는다.

## 3. 빌드에 나타나는 모습

- 빌드 버전은 이 마크 버전의 가장 가까운 **공개 빌드 태그**에서 읽는다(루트 `build.gradle.kts` 의 `furnaceBuildVersion`): 태그 위 = `1.21.1-ember.12`, 태그 뒤 n 커밋 = `1.21.1-ember.12+14.gabc1234`, 태그 없음 = `1.21.1-DEV-abc1234`. `-PfurnaceBuildVersion=<이름>` 으로 직접 줄 수 있다.
- `Bukkit.getVersion()` = `1.21.1-ember.12 (MC: 1.21.1)`. Paper 처럼 `-` 앞이 마크 버전이다. 서버 이름(`getName()`)은 `Furnace`.
- `Bukkit.getBukkitVersion()` = `1.21.1-R0.1-SNAPSHOT` (Paper 1.21.1 과 같게, 바꾸지 않는다).
- `ServerBuildInfo.buildNumber()` = 빌드 번호, `gitCommit()` = 서버 jar 매니페스트의 `Git-Commit`.
- `/version` = `Furnace 1.21.1-ember.12 (Minecraft 1.21.1, a2b8286)`. 공개 빌드에서는 배포 저장소의 GitHub 릴리스를 확인해 같은 마크 버전에 더 큰 번호가 있으면 알린다(`-Dfurnace.update-check=false` 로 끔).
- jar 이름: 개발 산출물 `furnace-server.jar` 는 그대로, 공개 jar 는 `releaseJar` 작업이 `furnace-1.21.1-ember.12.jar` 로 만든다.
- Maven 좌표(헤드리스 시험·플러그인용)는 `1.21.1-SNAPSHOT` 그대로.

## 4. 태그 찍는 법

```
git fetch origin --tags
tools/release/furnace-tag.sh next-base 1.21.1          # 오늘의 다음 base 이름
tools/release/furnace-tag.sh next-build 1.21.1         # 다음 공개 빌드 번호(배포 저장소 태그 기준)
tools/release/furnace-tag.sh create base/1.21.1/20261116-1 <커밋> -m "6조각+light 초록, PR #417 까지" --push
```
스크립트는 (1) 이름 형식, (2) 같은 이름이 없는지, (3) 커밋이 기준 브랜치·`ver/<MC>`(공개 빌드·마크 버전 태그는 `main` 도)에 있는지를 검사한다. 푸시 전에 **그 커밋의 기준 브랜치 실행이 초록인지**(체크 `test`) 직접 확인한다 — 초록이 아닌 커밋에는 찍지 않는다.

## 5. 스레드가 따를 것

- 병합 보고서에는 가능하면 가장 가까운 `base/…` 태그를 함께 적는다.
- 마일스톤을 끝내는 PR 의 스레드는 병합 뒤 `ms/…` 태그를 찍고 코디네이터에게 알린다(푸시가 막히면 코디네이터/도미니코가 찍는다).
- 공개 빌드·마크 버전 태그는 **도미니코의 판단 없이 찍지 않는다.** base·ms 태그는 스레드가 알아서.
- 태그가 있다고 브랜치 규칙(기준 브랜치 병합, main 은 FAWE PR 병합·실서버 시험 뒤 한 번에)이 바뀌지 않는다.

## 6. 브랜치 이름 (Paper 를 따름)
- `main`: 지금 개발하는 마크 버전(배포 저장소). 개발 저장소는 기준 브랜치가 그 자리다.
- `ver/<MC>`(예: `ver/1.21.1`): 다음 마크 버전으로 넘어갈 때 만들고 급한 고침만 받는다. 그때 `<MC>` 태그도 찍는다. 그 전에는 만들지 않는다.
- 배포 저장소의 `oracle`, `tools` 브랜치는 그대로 둔다.
- 새 버전 포팅 작업은 기준 브랜치 위에서 한다. 필요하면 `dev/<MC>`.

## 7. 배포 빌드 (전체 껍데기 포함, T-260 — 2026-11-23)
- 배포·출시용 서버 jar(배포 저장소에 올리는 것, 장비 스레드가 만드는 것 포함)는 **반드시** 아래 순서로 만든다. 서명표가 없는 PC 에서 그냥 빌드하면 경고 한 줄만 남기고 Paper 내부 클래스 껍데기가 빠진 jar 가 나온다.
  1. `tools/compat/sig-tables.sh` — 서명표 셋(바닐라·Paper 서버·paper-api)을 캐시에 만든다(Paper 서버 칸은 오라클을 켠다).
  2. `./gradlew -PrequireFullShells :furnace-server:fatJar` — 표가 없거나 지문(`furnace-compat-paper/src/shimspec/full-shells-<판>.fp`)과 다르면 **실패**한다.
  3. 확인: `unzip -l furnace-server/build/libs/furnace-server.jar | grep furnace-compat-shells.jar` 이 한 줄 나와야 한다.
- 개발 실행(`start.sh`·`installDist`)·CI `light` 는 표가 없으면 껍데기 없이 빌드된다(그 서버는 껍데기 없던 때와 같다). 설계 `docs/roadmap/full-shells-2026-11-23.md`.
