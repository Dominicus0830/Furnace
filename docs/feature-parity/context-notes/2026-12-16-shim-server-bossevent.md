# 서버·명령·네트워크 shim 채우기: BossEvent 손 shim (2026-12-16)

- 클라우드에서 껍데기를 직접 만드는 법(러너 없이): paperclip(fill API 의 paper-1.21.1 빌드 133)을 `furnace/scripts/paperclip-bspatch.py` 로 풀고 `-Pmode=sig-table/fill-table` 네 번 → `:furnace-compat-paper:shimLock :fullShellsJar :jar` (약 4분). 던지는 메서드는 `ShimThrowList` 로 센다.
- 던지는 메서드 전체 9,107 → 9,071(−36). 나머지 영역 작업도 같은 방법으로 잰다.
- BossEvent 는 서버 상태가 없는 값 객체라 손 shim(필드 선언 + 생성자 + 안쪽 열거형 BossBarColor·BossBarOverlay)만 두면 몸통 복사가 나머지를 채운다. 열거형 생성자 인자가 ChatFormatting 이라 명세 줄(`= (인자)`)로는 못 쓰고 조각 안의 손 열거형으로 썼다.
- 남은 9개(getName·setName·getColor·setColor·getOverlay·setOverlay·setDarkenScreen·setPlayBossMusic·setCreateWorldFog)는 몸통이 `PaperAdventure`(io.papermc, shim 세계에 없음)를 불러서 복사되지 않는다. adventure 막대가 붙었을 때의 Adventure↔바닐라 변환은 손으로 써야 한다.

## AdvancementHolder (같은 PR)
- 레코드 손 shim: 머리 `record AdvancementHolder {` (구성 요소는 잠금에서), 바닐라가 직접 쓰는 equals·hashCode·toString 은 조각에 손으로(번호만 봄). 값 형식 Advancement·AdvancementRewards·AdvancementRequirements 를 명세 줄로 더해야 shimLock 이 풀린다(AdvancementRequirements.toString 도 손).
- 던짐 9,071 → 9,041(−30). 금 파일 scene-compat-asm-prefilter 는 shim 표면이 바뀌어 1줄 갱신(선례: 36ff9519f).
- CommandSourceStack 에 필드 둘(bypassSelectorPermissions·currentCommand)만 달면 +0: with*·callback 은 resultCallback·anchor·signingContext·chatMessageChainer 타입이 shim 세계에 먼저 있어야 한다.

## CommandSourceStack 선행 타입 (두 번째 PR)
- 명세에 CommandResultCallback·CommandSigningContext·TaskChainer·EntityAnchorArgument(+조각 안 손 열거형 Anchor, parse 는 DimensionArgument 처럼 UnsupportedNmsCall)를 더하고 손 shim 에 필드 5개. 던짐 9,041 → 9,022(−19).
- with*·facing 은 아직 못 푼다(생성자가 리다이렉트 필드에 씀, chatMessageChainer 필드 필요). 길은 furnace/tools-shim-server/next-roots.md.
- 손 조각에서 인터페이스 정적 상수(EMPTY·ANONYMOUS)는 컴파일 때 안 보인다 → 리플렉션 도우미, 전체 껍데기 없는 단위 시험 클래스패스에선 null.

## CommandSourceStack with*·facing (세 번째 PR)
- 덮어쓰기 모델: 손 shim 이 보낸이·실행 자리를 그대로 두고, with* 가 바꾼 칸(위치·시선·월드·엔티티·이름·권한·출처·조용함)만 복사본에 덮어쓴다. NmsServerFields.stack* 가 덮어쓰기를 먼저 본다. 바닐라 수치: withMaximumPermission 은 더 높은 값일 때만 바뀐다(이름과 반대로 보이지만 바이트코드가 그렇다), withLevel 은 coordinateScale 비율을 x·z 에 곱한다.
- 엔티티를 바꿔도 표시 이름(팀 꾸밈·호버)은 서버에 없어 stackDisplayName 이 거절한다(콘솔 보낸이라도 엔티티로 덮어썼으면 "Server" 를 주지 않는다).
- facing·getAnchor·callback·getSigningContext·getChatMessageChainer 는 with* 가 살아나면서 몸통 복사로 채워졌다.
- 남은 CommandSourceStack 던짐: 생성자 2(리다이렉트 필드에 씀), dispatcher·getRecipeNames(MinecraftServer 멤버 필요), getSelectedEntities(ServerPlayer.getCamera), hasPermission×2(CraftServer.ignoreVanillaPermissions), sendChatMessage(ChatType$Bound.decorate).
