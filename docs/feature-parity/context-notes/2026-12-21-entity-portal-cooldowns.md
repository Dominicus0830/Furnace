# 2026-12-21 엔티티 shim: portalProcess·cooldowns 연결, 뿌리 목록의 "redirect mirror" 까닭

## 한 일
- `Entity.portalProcess`(플레이어 포함) → `NmsLinkedPortalProcessor`(서버 PortalProcessor 하나에 묶인 보기, 표지=서버 처리기 정체). 쓰기는 Paper 생성자로 만든 처리기의 상태(포털 블록 이름·칸·시간·이번 틱 표시)를 서버 처리기로 옮긴다. 서버 조작 `EntityEdit.OnPortal`(`PortalEdits`).
- `Player.cooldowns` → `NmsLinkedItemCooldowns`(Paper 처럼 `ServerItemCooldowns`, `addCooldown` 은 `PlayerItemCooldownEvent` 먼저). 서버 조작 `EntityEdit.OnCooldowns`(`PlayerCooldownEdits`, 서버 `Player` 의 대기 표). `cooldowns` 지도는 읽을 때의 고칠 수 없는 사본.
- 몸통 복사 22,781 → 22,790(+9: setAsInsidePortal·NetherPortalBlock.entityInside·getCooldowns·disableShield 2·blockUsingShield·useItem 2·wasBlockPlacementAttempt). 시험 `PortalCooldownsShimTest`(fullShellsTest).

## 함정·사실
- 뿌리 목록(sole-roots)의 `gain` 은 몸통의 **첫 이유만** 센다(분석이 첫 막힘에서 멈춤). 그래서 `Projectile.hitCancelled`(22)·`AbstractArrow.pickupItemStack`(20)·`Entity.xo`(17) "field redirect mirror" 는 실제 효과 0: 셋 다 Paper 엔티티 **생성자** 안의 쓰기이고(필드 초기값 `hitCancelled = false`, 하위 생성자의 `this.xo = x`), 그 생성자 사슬 끝 `Entity.<init>(EntityType, Level)` 이 50곳 넘게 막혀 있다(플러그인이 엔티티를 상속해 만드는 길 — 설계 등급 C).
- `MoveToBlockGoal.blockPos`(28)도 대부분 `MoveToBlockGoal.<init>` 과 하위 목표 생성자 사슬(다른 goal port 필드 쓰기로도 막힘)이라 실제는 약 3. 이번엔 하지 않았다.
- 미리 재려면 `-PbodyCopiesAllReasons` 로 generateFullShells 를 돌리면 `build/full-shells/body-copies-all-reasons.txt` 에 막힌 몸통마다 모든 이유(DEAD)·못 옮긴 의존(NEED)이 나온다(옮긴 결과는 같다 — 22,790 으로 확인).
- 포털 다음 뿌리: `Entity.changeDimension` 은 `CraftEndGateway(World, TheEndGatewayBlockEntity)` 생성자, `NetherPortalBlock.getPortalDestination` 은 `CraftPortalEvent.getTo`, 플레이어 `setAsInsidePortal` 은 `Entity.isOnPortalCooldown` 이 플레이어 줄(kind=player)이라 막힌다.
- 플레이어 서버 상태는 `onRegion` 으로는 주인이 아니다 — 시험은 `Internals.withEntity` + 틱 돌리기 안에서 한 번에.
- `PlayerItemCooldownEvent` 는 Bukkit `setCooldown` 길에서는 아직 안 불린다(이번 NMS 보기만 Paper 처럼 부른다).
