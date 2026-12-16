# 서버·명령·네트워크 shim 채우기: BossEvent 손 shim (2026-12-16)

- 클라우드에서 껍데기를 직접 만드는 법(러너 없이): paperclip(fill API 의 paper-1.21.1 빌드 133)을 `furnace/scripts/paperclip-bspatch.py` 로 풀고 `-Pmode=sig-table/fill-table` 네 번 → `:furnace-compat-paper:shimLock :fullShellsJar :jar` (약 4분). 던지는 메서드는 `ShimThrowList` 로 센다.
- 던지는 메서드 전체 9,107 → 9,071(−36). 나머지 영역 작업도 같은 방법으로 잰다.
- BossEvent 는 서버 상태가 없는 값 객체라 손 shim(필드 선언 + 생성자 + 안쪽 열거형 BossBarColor·BossBarOverlay)만 두면 몸통 복사가 나머지를 채운다. 열거형 생성자 인자가 ChatFormatting 이라 명세 줄(`= (인자)`)로는 못 쓰고 조각 안의 손 열거형으로 썼다.
- 남은 9개(getName·setName·getColor·setColor·getOverlay·setOverlay·setDarkenScreen·setPlayBossMusic·setCreateWorldFog)는 몸통이 `PaperAdventure`(io.papermc, shim 세계에 없음)를 불러서 복사되지 않는다. adventure 막대가 붙었을 때의 Adventure↔바닐라 변환은 손으로 써야 한다.

## AdvancementHolder (같은 PR)
- 레코드 손 shim: 머리 `record AdvancementHolder {` (구성 요소는 잠금에서), 바닐라가 직접 쓰는 equals·hashCode·toString 은 조각에 손으로(번호만 봄). 값 형식 Advancement·AdvancementRewards·AdvancementRequirements 를 명세 줄로 더해야 shimLock 이 풀린다(AdvancementRequirements.toString 도 손).
- 던짐 9,071 → 9,041(−30). 금 파일 scene-compat-asm-prefilter 는 shim 표면이 바뀌어 1줄 갱신(선례: 36ff9519f).
- CommandSourceStack 에 필드 둘(bypassSelectorPermissions·currentCommand)만 달면 +0: with*·callback 은 resultCallback·anchor·signingContext·chatMessageChainer 타입이 shim 세계에 먼저 있어야 한다.
