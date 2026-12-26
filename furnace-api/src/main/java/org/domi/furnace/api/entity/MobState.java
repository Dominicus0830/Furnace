// AI 가 있는 몹의 지금 상태 손잡이(바닐라 Mob·AgeableMob 필드 + Paper aware·ageLocked). 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

public interface MobState extends LivingEntityState, LeashableState {

    /** Paper Mob.aware: 거짓이면 AI 를 건너뛴다. */
    default boolean aware() { throw new UnsupportedOperationException("aware"); }

    default void setAware(boolean aware) { throw new UnsupportedOperationException("setAware"); }

    /** 바닐라 Mob 깃발 4(공격 자세). */
    default boolean aggressive() { throw new UnsupportedOperationException("aggressive"); }

    default void setAggressive(boolean aggressive) { throw new UnsupportedOperationException("setAggressive"); }

    /** 바닐라 Mob 깃발 2(왼손잡이). */
    default boolean leftHanded() { throw new UnsupportedOperationException("leftHanded"); }

    default void setLeftHanded(boolean leftHanded) { throw new UnsupportedOperationException("setLeftHanded"); }

    /** 바닐라 Mob.isSunBurnTick(몹 난수를 쓴다 — Paper isInDaylight). */
    default boolean sunBurnTick() { throw new UnsupportedOperationException("sunBurnTick"); }

    /** 바닐라 getHeadRotSpeed·getMaxHeadXRot(종류별). */
    default int headRotSpeed() { throw new UnsupportedOperationException("headRotSpeed"); }

    default int maxHeadXRot() { throw new UnsupportedOperationException("maxHeadXRot"); }

    /** 바닐라 LookControl.setLookAt(x, y, z, yMax, xMax). */
    default void lookAt(double x, double y, double z, float yawSpeed, float pitchSpeed) { throw new UnsupportedOperationException("lookAt"); }

    /** 바닐라 LookControl.setLookAt(entity, yMax, xMax) — 같은 월드의 엔티티(살아 있는 것은 눈 높이, 아니면 몸 가운데). 없으면 false. */
    default boolean lookAtEntity(java.util.UUID entity, float yawSpeed, float pitchSpeed) { throw new UnsupportedOperationException("lookAtEntity"); }

    /** 바닐라 getExperienceReward(죽인 자 없음 — 장비 덤은 몹 난수). */
    default int experienceReward() { throw new UnsupportedOperationException("experienceReward"); }

    /** 바닐라 AgeableMob 인가(아래 나이 메서드는 이때만). */
    default boolean ageable() { throw new UnsupportedOperationException("ageable"); }

    /** 바닐라 AgeableMob.getAge(음수 = 아기). 나이 없는 몹이면 IllegalStateException. */
    default int age() { throw new UnsupportedOperationException("age"); }

    /** 바닐라 AgeableMob.setAge(아기 ↔ 어른이 바뀌면 크기·데이터 갱신). */
    default void setAge(int age) { throw new UnsupportedOperationException("setAge"); }

    /** Paper AgeableMob.ageLocked. */
    default boolean ageLocked() { throw new UnsupportedOperationException("ageLocked"); }

    default void setAgeLocked(boolean locked) { throw new UnsupportedOperationException("setAgeLocked"); }

    /** 바닐라 Animal.inLove(사랑 모드 남은 틱). 동물이 아니면 IllegalStateException. */
    default int loveTicks() { throw new UnsupportedOperationException("loveTicks"); }

    default void setLoveTicks(int ticks) { throw new UnsupportedOperationException("setLoveTicks"); }

    /** 바닐라 Animal.loveCause(사랑 모드를 건 플레이어 UUID, 없으면 null). */
    default java.util.UUID loveCause() { throw new UnsupportedOperationException("loveCause"); }

    default void setLoveCause(java.util.UUID player) { throw new UnsupportedOperationException("setLoveCause"); }

    /** 바닐라 Animal.isFood(번식 먹이인가). */
    default boolean breedItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("breedItem"); }

    /** 주인 UUID(길들이는 동물·말 무리, 없으면 null). 그 밖이면 IllegalStateException. */
    default java.util.UUID ownerUuid() { throw new UnsupportedOperationException("ownerUuid"); }

    default void setOwnerUuid(java.util.UUID owner) { throw new UnsupportedOperationException("setOwnerUuid"); }

    /** 길들임 깃발을 바꾼다(길들이는 동물은 바닐라 setTame(값, false) — 체력·속성 부수효과 없이, 말 무리는 setTamed). */
    default void setTamed(boolean tamed) { throw new UnsupportedOperationException("setTamed"); }

    /** 바닐라 isBaby(나이 없는 몹은 좀비·조글린·피글린의 아기 깃발). */
    default boolean baby() { throw new UnsupportedOperationException("baby"); }

    /** 바닐라 Mob.setBaby(좀비·조글린·피글린의 깃발, 나이 있는 몹은 나이 -24000/0, 나머지는 아무 일도 없음). */
    default void setBaby(boolean baby) { throw new UnsupportedOperationException("setBaby"); }

    // 크리퍼(그 밖의 몹이면 IllegalStateException)

    /** 충전됐는가. */
    default boolean creeperPowered() { throw new UnsupportedOperationException("creeperPowered"); }

    /** 충전을 바꾼다: 구조물 생성 중이 아니면 CreeperPowerEvent(SET_ON·SET_OFF)를 내고 취소면 그대로(Paper CraftCreeper.setPowered). */
    default void setCreeperPowered(boolean powered) { throw new UnsupportedOperationException("setCreeperPowered"); }

    /** 도화선 길이(바닐라 maxSwell, 기본 30틱). */
    default int creeperMaxFuse() { throw new UnsupportedOperationException("creeperMaxFuse"); }

    default void setCreeperMaxFuse(int ticks) { throw new UnsupportedOperationException("setCreeperMaxFuse"); }

    /** 지금까지 탄 도화선(바닐라 swell). */
    default int creeperFuse() { throw new UnsupportedOperationException("creeperFuse"); }

    default void setCreeperFuse(int ticks) { throw new UnsupportedOperationException("setCreeperFuse"); }

    /** 폭발 세기(충전이면 두 배로 터진다, 기본 3). */
    default int creeperExplosionRadius() { throw new UnsupportedOperationException("creeperExplosionRadius"); }

    default void setCreeperExplosionRadius(int radius) { throw new UnsupportedOperationException("setCreeperExplosionRadius"); }

    /** 바로 터뜨린다(바닐라 explodeCreeper — ExplosionPrimeEvent 를 낸다). */
    default void creeperExplode() { throw new UnsupportedOperationException("creeperExplode"); }

    /** 점화한다(igniter 가 null 이 아니면 그 엔티티를 점화한 쪽으로 남긴다 — Paper entityIgniter). */
    default void creeperIgnite(java.util.UUID igniter) { throw new UnsupportedOperationException("creeperIgnite"); }

    /** 점화한 엔티티 UUID(없으면 null). */
    default java.util.UUID creeperIgniter() { throw new UnsupportedOperationException("creeperIgniter"); }

    default boolean creeperIgnited() { throw new UnsupportedOperationException("creeperIgnited"); }

    /** 점화 상태를 바꾼다(바뀔 때 CreeperIgniteEvent). */
    default void setCreeperIgnited(boolean ignited) { throw new UnsupportedOperationException("setCreeperIgnited"); }

    // 좀비 계열(그 밖의 몹이면 IllegalStateException)

    /** 문을 부술 수 있는가(바닐라 canBreakDoors). */
    default boolean zombieCanBreakDoors() { throw new UnsupportedOperationException("zombieCanBreakDoors"); }

    /** 바닐라 setCanBreakDoors(문 부수기를 지원하고 땅 길찾기일 때만 켜진다). */
    default void setZombieCanBreakDoors(boolean flag) { throw new UnsupportedOperationException("setZombieCanBreakDoors"); }

    /** 문 부수기 목표를 지원하는 종류인가(드라운드만 거짓). */
    default boolean zombieSupportsBreakingDoors() { throw new UnsupportedOperationException("zombieSupportsBreakingDoors"); }

    /** 물속 변환 중인가(드라운드·좀비로). */
    default boolean zombieDrowning() { throw new UnsupportedOperationException("zombieDrowning"); }

    /** 물속 변환까지 남은 틱. */
    default int zombieConversionTime() { throw new UnsupportedOperationException("zombieConversionTime"); }

    /** 물속 변환을 그 틱으로 시작한다. */
    default void startZombieDrowning(int ticks) { throw new UnsupportedOperationException("startZombieDrowning"); }

    /** 물속 변환을 멈춘다. */
    default void stopZombieDrowning() { throw new UnsupportedOperationException("stopZombieDrowning"); }

    /** 낮에 타는가(Paper shouldBurnInDay, 허스크는 늘 거짓). */
    default boolean zombieBurnsInDay() { throw new UnsupportedOperationException("zombieBurnsInDay"); }

    default void setZombieBurnsInDay(boolean burn) { throw new UnsupportedOperationException("setZombieBurnsInDay"); }

    /** 좀비 주민이 치료 중인가. */
    default boolean villagerCureConverting() { throw new UnsupportedOperationException("villagerCureConverting"); }

    /** 좀비 주민 치료까지 남은 틱. */
    default int villagerCureTime() { throw new UnsupportedOperationException("villagerCureTime"); }

    /** 음수면 치료를 멈추고(힘 효과 지움), 아니면 그 틱으로 치료를 시작한다(broadcast 가 거짓이면 소리 없이). */
    default void setVillagerCureTime(int ticks, boolean broadcast) { throw new UnsupportedOperationException("setVillagerCureTime"); }

    /** 치료를 시작한 플레이어 UUID(없으면 null). */
    default java.util.UUID villagerCurePlayer() { throw new UnsupportedOperationException("villagerCurePlayer"); }

    default void setVillagerCurePlayer(java.util.UUID player) { throw new UnsupportedOperationException("setVillagerCurePlayer"); }

    /** 중립 몹의 남은 화남 틱(바닐라 remainingPersistentAngerTime — 좀비 피글린·늑대·벌·엔더맨 등). */
    default int angerTime() { throw new UnsupportedOperationException("angerTime"); }

    default void setAngerTime(int ticks) { throw new UnsupportedOperationException("setAngerTime"); }

    /** 화를 낸다(바닐라 startPersistentAngerTimer — 시간은 바닐라 범위에서 뽑는다) 또는 푼다(stopBeingAngry — 대상도 지움). 중립 몹. */
    default void setAngry(boolean angry) { throw new UnsupportedOperationException("setAngry"); }

    /** 주민·좀비 주민의 직업 키(예: minecraft:farmer). */
    default String villagerProfession() { throw new UnsupportedOperationException("villagerProfession"); }

    default void setVillagerProfession(String key) { throw new UnsupportedOperationException("setVillagerProfession"); }

    /** 주민·좀비 주민의 종류 키(예: minecraft:plains). */
    default String villagerType() { throw new UnsupportedOperationException("villagerType"); }

    default void setVillagerType(String key) { throw new UnsupportedOperationException("setVillagerType"); }

    /** 주민 단계(1~5). */
    default int villagerLevel() { throw new UnsupportedOperationException("villagerLevel"); }

    default void setVillagerLevel(int level) { throw new UnsupportedOperationException("setVillagerLevel"); }

    /** 주민 경험치. */
    /** 상인(주민·떠돌이 상인)의 거래 목록 복사본. 상인이 아니면 IllegalStateException. */
    default java.util.List<MerchantRecipe> merchantRecipes() { throw new UnsupportedOperationException("merchantRecipes"); }

    /** 거래 목록을 통째로 바꾼다(비어 있어도 다시 채우지 않는다). */
    default void setMerchantRecipes(java.util.List<MerchantRecipe> recipes) { throw new UnsupportedOperationException("setMerchantRecipes"); }

    /** 거래 목록을 버리고 처음 열 때처럼 직업·레벨에 맞게 다시 만든다(Paper AbstractVillager.resetOffers). */
    default void resetMerchantOffers() { throw new UnsupportedOperationException("resetMerchantOffers"); }

    /** 지금 이 상인과 거래 중인 플레이어의 UUID. 없으면 null. */
    default java.util.UUID merchantTrader() { throw new UnsupportedOperationException("merchantTrader"); }

    default int villagerXp() { throw new UnsupportedOperationException("villagerXp"); }

    default void setVillagerXp(int xp) { throw new UnsupportedOperationException("setVillagerXp"); }

    /** 늑대·고양이 목걸이 색 번호(바닐라 DyeColor id). */
    default int collarColor() { throw new UnsupportedOperationException("collarColor"); }

    default void setCollarColor(int color) { throw new UnsupportedOperationException("setCollarColor"); }

    /** 고양이 변종 키(예: minecraft:tabby). */
    default String catVariant() { throw new UnsupportedOperationException("catVariant"); }

    default void setCatVariant(String key) { throw new UnsupportedOperationException("setCatVariant"); }

    /** 고양이가 누워 있는가. */
    default boolean catLying() { throw new UnsupportedOperationException("catLying"); }

    default void setCatLying(boolean lying) { throw new UnsupportedOperationException("setCatLying"); }

    /** 고양이 머리 듦(바닐라 relaxStateOne). */
    default boolean catHeadUp() { throw new UnsupportedOperationException("catHeadUp"); }

    default void setCatHeadUp(boolean up) { throw new UnsupportedOperationException("setCatHeadUp"); }

    /** 늑대 변종 키(wolf_variant 레지스트리, 예: minecraft:pale). */
    default String wolfVariant() { throw new UnsupportedOperationException("wolfVariant"); }

    /** 레지스트리에 없는 키면 IllegalArgumentException. */
    default void setWolfVariant(String key) { throw new UnsupportedOperationException("setWolfVariant"); }

    /** 늑대가 젖었는가. */
    default boolean wolfWet() { throw new UnsupportedOperationException("wolfWet"); }

    /** 늑대 꼬리 각도(바닐라 getTailAngle). */
    default float wolfTailAngle() { throw new UnsupportedOperationException("wolfTailAngle"); }

    /** 늑대가 고개를 갸웃하는가(바닐라 isInterested). */
    default boolean wolfInterested() { throw new UnsupportedOperationException("wolfInterested"); }

    default void setWolfInterested(boolean interested) { throw new UnsupportedOperationException("setWolfInterested"); }

    /**
     * 앉아 있는가: 길들인 동물은 앉은 자세(isInSittingPose), 여우·판다는 앉음 표시, 낙타는 SITTING 자세.
     */
    default boolean sitting() { throw new UnsupportedOperationException("sitting"); }

    /**
     * 앉히거나 일으킨다(Paper Sittable#setSitting): 길들인 동물은 앉은 자세 + 앉으라는 명령(EntityToggleSitEvent), 여우·판다는 앉음 표시(이벤트),
     * 낙타는 sitDown·standUp(이벤트, 이미 그 상태면 아무것도 안 함).
     */
    default void setSitting(boolean sitting) { throw new UnsupportedOperationException("setSitting"); }

    /** 판다 주 유전자(Paper Panda.Gene 차례 0~6). */
    default int pandaMainGene() { throw new UnsupportedOperationException("pandaMainGene"); }

    default void setPandaMainGene(int gene) { throw new UnsupportedOperationException("setPandaMainGene"); }

    /** 판다 숨은 유전자. */
    default int pandaHiddenGene() { throw new UnsupportedOperationException("pandaHiddenGene"); }

    default void setPandaHiddenGene(int gene) { throw new UnsupportedOperationException("setPandaHiddenGene"); }

    /** 판다 겉 유전자(두 유전자로 정해진 것). */
    default int pandaCombinedGene() { throw new UnsupportedOperationException("pandaCombinedGene"); }

    /** 판다 재채기 틱. */
    default int pandaSneezeTicks() { throw new UnsupportedOperationException("pandaSneezeTicks"); }

    default void setPandaSneezeTicks(int ticks) { throw new UnsupportedOperationException("setPandaSneezeTicks"); }

    /** 판다 먹기 틱. */
    default int pandaEatTicks() { throw new UnsupportedOperationException("pandaEatTicks"); }

    default void setPandaEatTicks(int ticks) { throw new UnsupportedOperationException("setPandaEatTicks"); }

    /** 판다 언짢음 틱. */
    default int pandaUnhappyTicks() { throw new UnsupportedOperationException("pandaUnhappyTicks"); }

    default void setPandaUnhappyTicks(int ticks) { throw new UnsupportedOperationException("setPandaUnhappyTicks"); }

    /** 판다 구르기. */
    default boolean pandaRolling() { throw new UnsupportedOperationException("pandaRolling"); }

    default void setPandaRolling(boolean on) { throw new UnsupportedOperationException("setPandaRolling"); }

    /** 판다 재채기 중. */
    default boolean pandaSneezing() { throw new UnsupportedOperationException("pandaSneezing"); }

    default void setPandaSneezing(boolean on) { throw new UnsupportedOperationException("setPandaSneezing"); }

    /** 판다 등 대고 눕기. */
    default boolean pandaOnBack() { throw new UnsupportedOperationException("pandaOnBack"); }

    default void setPandaOnBack(boolean on) { throw new UnsupportedOperationException("setPandaOnBack"); }

    /** 판다 먹는 중. */
    default boolean pandaEating() { throw new UnsupportedOperationException("pandaEating"); }

    default void setPandaEating(boolean on) { throw new UnsupportedOperationException("setPandaEating"); }

    /** 판다 겁먹음(걱정 유전자 + 천둥). */
    default boolean pandaScared() { throw new UnsupportedOperationException("pandaScared"); }

    /** 벌집 위치(없으면 null). */
    default org.domi.furnace.api.world.BlockPos beeHive() { throw new UnsupportedOperationException("beeHive"); }

    default void setBeeHive(org.domi.furnace.api.world.BlockPos pos) { throw new UnsupportedOperationException("setBeeHive"); }

    /** 기억한 꽃 위치(없으면 null). */
    default org.domi.furnace.api.world.BlockPos beeFlower() { throw new UnsupportedOperationException("beeFlower"); }

    default void setBeeFlower(org.domi.furnace.api.world.BlockPos pos) { throw new UnsupportedOperationException("setBeeFlower"); }

    /** 꿀가루. */
    default boolean beeNectar() { throw new UnsupportedOperationException("beeNectar"); }

    default void setBeeNectar(boolean on) { throw new UnsupportedOperationException("setBeeNectar"); }

    /** 쏜 적 있음. */
    default boolean beeStung() { throw new UnsupportedOperationException("beeStung"); }

    default void setBeeStung(boolean on) { throw new UnsupportedOperationException("setBeeStung"); }

    /** 벌집에 못 들어가는 남은 틱. */
    default int beeHiveCooldown() { throw new UnsupportedOperationException("beeHiveCooldown"); }

    default void setBeeHiveCooldown(int ticks) { throw new UnsupportedOperationException("setBeeHiveCooldown"); }

    /** 구르기 고정(Paper rollingOverride — null 이면 바닐라대로). */
    default Boolean beeRollingOverride() { throw new UnsupportedOperationException("beeRollingOverride"); }

    default void setBeeRollingOverride(Boolean value) { throw new UnsupportedOperationException("setBeeRollingOverride"); }

    /** 구르기 표시. */
    default boolean beeRolling() { throw new UnsupportedOperationException("beeRolling"); }

    /** 수분 뒤 자란 작물 수. */
    default int beeCropsGrown() { throw new UnsupportedOperationException("beeCropsGrown"); }

    default void setBeeCropsGrown(int n) { throw new UnsupportedOperationException("setBeeCropsGrown"); }

    /** 꿀가루 없이 벌집 밖에서 지난 틱. */
    default int beeTicksSincePollination() { throw new UnsupportedOperationException("beeTicksSincePollination"); }

    default void setBeeTicksSincePollination(int ticks) { throw new UnsupportedOperationException("setBeeTicksSincePollination"); }

    /** 여우 종류(0 빨강, 1 눈). */
    default int foxType() { throw new UnsupportedOperationException("foxType"); }

    default void setFoxType(int type) { throw new UnsupportedOperationException("setFoxType"); }

    /** 여우 웅크림. */
    default boolean foxCrouching() { throw new UnsupportedOperationException("foxCrouching"); }

    default void setFoxCrouching(boolean on) { throw new UnsupportedOperationException("setFoxCrouching"); }

    /** 여우 잠. */
    default boolean foxSleeping() { throw new UnsupportedOperationException("foxSleeping"); }

    default void setFoxSleeping(boolean on) { throw new UnsupportedOperationException("setFoxSleeping"); }

    /** 여우가 믿는 플레이어 칸 i(0·1, 없으면 null). */
    default java.util.UUID foxTrusted(int slot) { throw new UnsupportedOperationException("foxTrusted"); }

    /** 믿는 플레이어 칸 쓰기(Paper 순서 검사는 호출 쪽). */
    default void setFoxTrusted(int slot, java.util.UUID id) { throw new UnsupportedOperationException("setFoxTrusted"); }

    /** 여우 얼굴 박기. */
    default boolean foxFaceplanted() { throw new UnsupportedOperationException("foxFaceplanted"); }

    default void setFoxFaceplanted(boolean on) { throw new UnsupportedOperationException("setFoxFaceplanted"); }

    /** 여우 관심. */
    default boolean foxInterested() { throw new UnsupportedOperationException("foxInterested"); }

    default void setFoxInterested(boolean on) { throw new UnsupportedOperationException("setFoxInterested"); }

    /** 여우 덮치기. */
    default boolean foxLeaping() { throw new UnsupportedOperationException("foxLeaping"); }

    default void setFoxLeaping(boolean on) { throw new UnsupportedOperationException("setFoxLeaping"); }

    /** 여우 지키기. */
    default boolean foxDefending() { throw new UnsupportedOperationException("foxDefending"); }

    default void setFoxDefending(boolean on) { throw new UnsupportedOperationException("setFoxDefending"); }

    /** 엔더맨이 든 블록(없으면 null). */
    default org.domi.furnace.api.world.BlockData endermanCarried() { throw new UnsupportedOperationException("endermanCarried"); }

    default void setEndermanCarried(org.domi.furnace.api.world.BlockData data) { throw new UnsupportedOperationException("setEndermanCarried"); }

    /** 엔더맨 비명 표시. */
    default boolean endermanScreaming() { throw new UnsupportedOperationException("endermanScreaming"); }

    default void setEndermanScreaming(boolean on) { throw new UnsupportedOperationException("setEndermanScreaming"); }

    /** 엔더맨이 쳐다봄을 당함. */
    default boolean endermanStaredAt() { throw new UnsupportedOperationException("endermanStaredAt"); }

    default void setEndermanStaredAt(boolean on) { throw new UnsupportedOperationException("setEndermanStaredAt"); }

    /** 엔더맨 아무 데로 순간이동(바닐라 teleport). */
    default boolean endermanTeleport() { throw new UnsupportedOperationException("endermanTeleport"); }

    /** 엔더맨이 엔티티 쪽으로 순간이동(바닐라 teleportTowards). */
    default boolean endermanTeleportTowards(java.util.UUID target) { throw new UnsupportedOperationException("endermanTeleportTowards"); }

    /** IronGolem 의 ironGolemPlayerCreated (Paper 같은 이름 멤버가 읽고 쓴다). */
    default boolean ironGolemPlayerCreated() { throw new UnsupportedOperationException("ironGolemPlayerCreated"); }

    default void setIronGolemPlayerCreated(boolean value) { throw new UnsupportedOperationException("setIronGolemPlayerCreated"); }

    /** GlowSquid 의 glowSquidDarkTicks (Paper 같은 이름 멤버가 읽고 쓴다). */
    default int glowSquidDarkTicks() { throw new UnsupportedOperationException("glowSquidDarkTicks"); }

    default void setGlowSquidDarkTicks(int value) { throw new UnsupportedOperationException("setGlowSquidDarkTicks"); }

    /** Camel 의 camelDashing (Paper 같은 이름 멤버가 읽고 쓴다). */
    default boolean camelDashing() { throw new UnsupportedOperationException("camelDashing"); }

    default void setCamelDashing(boolean value) { throw new UnsupportedOperationException("setCamelDashing"); }

    /** PolarBear 의 polarBearStanding (Paper 같은 이름 멤버가 읽고 쓴다). */
    default boolean polarBearStanding() { throw new UnsupportedOperationException("polarBearStanding"); }

    default void setPolarBearStanding(boolean value) { throw new UnsupportedOperationException("setPolarBearStanding"); }

    /** Pufferfish 의 pufferfishPuffState (Paper 같은 이름 멤버가 읽고 쓴다). */
    default int pufferfishPuffState() { throw new UnsupportedOperationException("pufferfishPuffState"); }

    default void setPufferfishPuffState(int value) { throw new UnsupportedOperationException("setPufferfishPuffState"); }

    /** SnowGolem 의 snowGolemDerp (Paper 같은 이름 멤버가 읽고 쓴다). */
    default boolean snowGolemDerp() { throw new UnsupportedOperationException("snowGolemDerp"); }

    default void setSnowGolemDerp(boolean value) { throw new UnsupportedOperationException("setSnowGolemDerp"); }

    /** Strider 의 striderShivering (Paper 같은 이름 멤버가 읽고 쓴다). */
    default boolean striderShivering() { throw new UnsupportedOperationException("striderShivering"); }

    default void setStriderShivering(boolean value) { throw new UnsupportedOperationException("setStriderShivering"); }

    /** Vindicator 의 vindicatorJohnny (Paper 같은 이름 멤버가 읽고 쓴다). */
    default boolean vindicatorJohnny() { throw new UnsupportedOperationException("vindicatorJohnny"); }

    default void setVindicatorJohnny(boolean value) { throw new UnsupportedOperationException("setVindicatorJohnny"); }

    /** Zoglin 의 zoglinBaby (Paper 같은 이름 멤버가 읽고 쓴다). */
    default boolean zoglinBaby() { throw new UnsupportedOperationException("zoglinBaby"); }

    default void setZoglinBaby(boolean value) { throw new UnsupportedOperationException("setZoglinBaby"); }

    default int chickenEggLayTime() { throw new UnsupportedOperationException("chickenEggLayTime"); }

    default void setChickenEggLayTime(int value) { throw new UnsupportedOperationException("setChickenEggLayTime"); }

    default boolean chickenJockey() { throw new UnsupportedOperationException("chickenJockey"); }

    default void setChickenJockey(boolean value) { throw new UnsupportedOperationException("setChickenJockey"); }

    default int endermiteLifetime() { throw new UnsupportedOperationException("endermiteLifetime"); }

    default void setEndermiteLifetime(int value) { throw new UnsupportedOperationException("setEndermiteLifetime"); }

    default int ghastExplosionPower() { throw new UnsupportedOperationException("ghastExplosionPower"); }

    default void setGhastExplosionPower(int value) { throw new UnsupportedOperationException("setGhastExplosionPower"); }

    default boolean ghastCharging() { throw new UnsupportedOperationException("ghastCharging"); }

    default void setGhastCharging(boolean value) { throw new UnsupportedOperationException("setGhastCharging"); }

    default boolean ocelotTrusting() { throw new UnsupportedOperationException("ocelotTrusting"); }

    default void setOcelotTrusting(boolean value) { throw new UnsupportedOperationException("setOcelotTrusting"); }

    default int rabbitMoreCarrotTicks() { throw new UnsupportedOperationException("rabbitMoreCarrotTicks"); }

    default void setRabbitMoreCarrotTicks(int value) { throw new UnsupportedOperationException("setRabbitMoreCarrotTicks"); }

    default int rabbitVariant() { throw new UnsupportedOperationException("rabbitVariant"); }

    default void setRabbitVariant(int value) { throw new UnsupportedOperationException("setRabbitVariant"); }

    /** Paper Parrot.isDancing(바닐라 isPartyParrot — 서버에선 늘 false). */
    default boolean parrotDancing() { throw new UnsupportedOperationException("parrotDancing"); }

    default int parrotVariant() { throw new UnsupportedOperationException("parrotVariant"); }

    default void setParrotVariant(int value) { throw new UnsupportedOperationException("setParrotVariant"); }

    /** 일러저 주문(SpellcasterIllager.currentSpell)의 ordinal: 0 NONE, 1 SUMMON_VEX, 2 FANGS, 3 WOLOLO, 4 DISAPPEAR, 5 BLINDNESS. */
    default int spellcasterSpell() { throw new UnsupportedOperationException("spellcasterSpell"); }

    default void setSpellcasterSpell(int ordinal) { throw new UnsupportedOperationException("setSpellcasterSpell"); }

    /** 소환사가 양을 파랗게 바꾸려 노리는 양의 UUID(없으면 null). */
    default java.util.UUID evokerWololoTarget() { throw new UnsupportedOperationException("evokerWololoTarget"); }

    default void setEvokerWololoTarget(java.util.UUID sheep) { throw new UnsupportedOperationException("setEvokerWololoTarget"); }

    default int slimeSize() { throw new UnsupportedOperationException("slimeSize"); }

    default void setSlimeSize(int value) { throw new UnsupportedOperationException("setSlimeSize"); }

    default boolean slimeCanWander() { throw new UnsupportedOperationException("slimeCanWander"); }

    default void setSlimeCanWander(boolean value) { throw new UnsupportedOperationException("setSlimeCanWander"); }

    default int tadpoleAge() { throw new UnsupportedOperationException("tadpoleAge"); }

    default void setTadpoleAge(int value) { throw new UnsupportedOperationException("setTadpoleAge"); }

    default boolean tadpoleAgeLocked() { throw new UnsupportedOperationException("tadpoleAgeLocked"); }

    default void setTadpoleAgeLocked(boolean value) { throw new UnsupportedOperationException("setTadpoleAgeLocked"); }

    default boolean axolotlPlayingDead() { throw new UnsupportedOperationException("axolotlPlayingDead"); }

    default void setAxolotlPlayingDead(boolean value) { throw new UnsupportedOperationException("setAxolotlPlayingDead"); }

    /** 연어 크기 변종의 저장 이름(small·medium·large). */
    default String salmonVariant() { throw new UnsupportedOperationException("salmonVariant"); }

    default void setSalmonVariant(String name) { throw new UnsupportedOperationException("setSalmonVariant"); }

    default int axolotlVariant() { throw new UnsupportedOperationException("axolotlVariant"); }

    default void setAxolotlVariant(int value) { throw new UnsupportedOperationException("setAxolotlVariant"); }

    default boolean batAwake() { throw new UnsupportedOperationException("batAwake"); }

    default void setBatAwake(boolean value) { throw new UnsupportedOperationException("setBatAwake"); }

    default org.domi.furnace.api.world.BlockPos batTarget() { throw new UnsupportedOperationException("batTarget"); }

    default void setBatTarget(org.domi.furnace.api.world.BlockPos value) { throw new UnsupportedOperationException("setBatTarget"); }

    default boolean skeletonShouldBurnInDay() { throw new UnsupportedOperationException("skeletonShouldBurnInDay"); }

    default void setSkeletonShouldBurnInDay(boolean value) { throw new UnsupportedOperationException("setSkeletonShouldBurnInDay"); }

    default boolean skeletonConverting() { throw new UnsupportedOperationException("skeletonConverting"); }

    default int skeletonConversionTime() { throw new UnsupportedOperationException("skeletonConversionTime"); }

    default void setSkeletonConversionTime(int value) { throw new UnsupportedOperationException("setSkeletonConversionTime"); }

    default int skeletonInPowderedSnowTime() { throw new UnsupportedOperationException("skeletonInPowderedSnowTime"); }

    default int shulkerColor() { throw new UnsupportedOperationException("shulkerColor"); }

    default void setShulkerColor(int value) { throw new UnsupportedOperationException("setShulkerColor"); }

    default int shulkerPeek() { throw new UnsupportedOperationException("shulkerPeek"); }

    default void setShulkerPeek(int value) { throw new UnsupportedOperationException("setShulkerPeek"); }

    default int shulkerAttachFace() { throw new UnsupportedOperationException("shulkerAttachFace"); }

    default void setShulkerAttachFace(int value) { throw new UnsupportedOperationException("setShulkerAttachFace"); }

    default java.util.UUID vexSummoner() { throw new UnsupportedOperationException("vexSummoner"); }

    default void setVexSummoner(java.util.UUID value) { throw new UnsupportedOperationException("setVexSummoner"); }

    default org.domi.furnace.api.world.BlockPos vexBound() { throw new UnsupportedOperationException("vexBound"); }

    default void setVexBound(org.domi.furnace.api.world.BlockPos value) { throw new UnsupportedOperationException("setVexBound"); }

    default boolean vexCharging() { throw new UnsupportedOperationException("vexCharging"); }

    default void setVexCharging(boolean value) { throw new UnsupportedOperationException("setVexCharging"); }

    default boolean vexHasLimitedLife() { throw new UnsupportedOperationException("vexHasLimitedLife"); }

    default void setVexHasLimitedLife(boolean value) { throw new UnsupportedOperationException("setVexHasLimitedLife"); }

    default int vexLimitedLifeTicks() { throw new UnsupportedOperationException("vexLimitedLifeTicks"); }

    default void setVexLimitedLifeTicks(int value) { throw new UnsupportedOperationException("setVexLimitedLifeTicks"); }

    default int vexLifeTicks() { throw new UnsupportedOperationException("vexLifeTicks"); }

    default void setVexLifeTicks(int value) { throw new UnsupportedOperationException("setVexLifeTicks"); }

    default int ravagerAttackTicks() { throw new UnsupportedOperationException("ravagerAttackTicks"); }

    default void setRavagerAttackTicks(int value) { throw new UnsupportedOperationException("setRavagerAttackTicks"); }

    default int ravagerRoarTicks() { throw new UnsupportedOperationException("ravagerRoarTicks"); }

    default void setRavagerRoarTicks(int value) { throw new UnsupportedOperationException("setRavagerRoarTicks"); }

    default int ravagerStunnedTicks() { throw new UnsupportedOperationException("ravagerStunnedTicks"); }

    default void setRavagerStunnedTicks(int value) { throw new UnsupportedOperationException("setRavagerStunnedTicks"); }

    default boolean goatLeftHorn() { throw new UnsupportedOperationException("goatLeftHorn"); }

    default void setGoatLeftHorn(boolean value) { throw new UnsupportedOperationException("setGoatLeftHorn"); }

    default boolean goatRightHorn() { throw new UnsupportedOperationException("goatRightHorn"); }

    default void setGoatRightHorn(boolean value) { throw new UnsupportedOperationException("setGoatRightHorn"); }

    default boolean goatScreaming() { throw new UnsupportedOperationException("goatScreaming"); }

    default void setGoatScreaming(boolean value) { throw new UnsupportedOperationException("setGoatScreaming"); }

    default boolean hoglinImmune() { throw new UnsupportedOperationException("hoglinImmune"); }

    default void setHoglinImmune(boolean value) { throw new UnsupportedOperationException("setHoglinImmune"); }

    default boolean hoglinCannotBeHunted() { throw new UnsupportedOperationException("hoglinCannotBeHunted"); }

    default void setHoglinCannotBeHunted(boolean value) { throw new UnsupportedOperationException("setHoglinCannotBeHunted"); }

    default int hoglinConversionTime() { throw new UnsupportedOperationException("hoglinConversionTime"); }

    default void setHoglinConversionTime(int value) { throw new UnsupportedOperationException("setHoglinConversionTime"); }

    default boolean hoglinConverting() { throw new UnsupportedOperationException("hoglinConverting"); }

    default boolean piglinImmune() { throw new UnsupportedOperationException("piglinImmune"); }

    default void setPiglinImmune(boolean value) { throw new UnsupportedOperationException("setPiglinImmune"); }

    default int piglinConversionTime() { throw new UnsupportedOperationException("piglinConversionTime"); }

    default void setPiglinConversionTime(int value) { throw new UnsupportedOperationException("setPiglinConversionTime"); }

    default boolean piglinConverting() { throw new UnsupportedOperationException("piglinConverting"); }

    default boolean piglinBaby() { throw new UnsupportedOperationException("piglinBaby"); }

    default void setPiglinBaby(boolean value) { throw new UnsupportedOperationException("setPiglinBaby"); }

    default boolean witchDrinking() { throw new UnsupportedOperationException("witchDrinking"); }

    default int witchPotionUseTime() { throw new UnsupportedOperationException("witchPotionUseTime"); }

    default void setWitchPotionUseTime(int value) { throw new UnsupportedOperationException("setWitchPotionUseTime"); }

    default org.domi.furnace.api.item.ItemStack witchDrinkingPotion() { throw new UnsupportedOperationException("witchDrinkingPotion"); }

    default void setWitchDrinkingPotion(org.domi.furnace.api.item.ItemStack value) { throw new UnsupportedOperationException("setWitchDrinkingPotion"); }

    default int phantomSize() { throw new UnsupportedOperationException("phantomSize"); }

    default void setPhantomSize(int value) { throw new UnsupportedOperationException("setPhantomSize"); }

    default java.util.UUID phantomSpawningEntity() { throw new UnsupportedOperationException("phantomSpawningEntity"); }

    default boolean phantomShouldBurnInDay() { throw new UnsupportedOperationException("phantomShouldBurnInDay"); }

    default void setPhantomShouldBurnInDay(boolean value) { throw new UnsupportedOperationException("setPhantomShouldBurnInDay"); }

    default org.domi.furnace.api.world.BlockPos phantomAnchor() { throw new UnsupportedOperationException("phantomAnchor"); }

    default void setPhantomAnchor(org.domi.furnace.api.world.BlockPos value) { throw new UnsupportedOperationException("setPhantomAnchor"); }

    default boolean turtleHasEgg() { throw new UnsupportedOperationException("turtleHasEgg"); }

    default void setTurtleHasEgg(boolean value) { throw new UnsupportedOperationException("setTurtleHasEgg"); }

    default boolean turtleLayingEgg() { throw new UnsupportedOperationException("turtleLayingEgg"); }

    default boolean turtleGoingHome() { throw new UnsupportedOperationException("turtleGoingHome"); }

    default org.domi.furnace.api.world.BlockPos turtleHome() { throw new UnsupportedOperationException("turtleHome"); }

    default void setTurtleHome(org.domi.furnace.api.world.BlockPos value) { throw new UnsupportedOperationException("setTurtleHome"); }

    default int dolphinMoistness() { throw new UnsupportedOperationException("dolphinMoistness"); }

    default void setDolphinMoistness(int value) { throw new UnsupportedOperationException("setDolphinMoistness"); }

    default boolean dolphinHasFish() { throw new UnsupportedOperationException("dolphinHasFish"); }

    default void setDolphinHasFish(boolean value) { throw new UnsupportedOperationException("setDolphinHasFish"); }

    default org.domi.furnace.api.world.BlockPos dolphinTreasure() { throw new UnsupportedOperationException("dolphinTreasure"); }

    default void setDolphinTreasure(org.domi.furnace.api.world.BlockPos value) { throw new UnsupportedOperationException("setDolphinTreasure"); }

    default int horseTemper() { throw new UnsupportedOperationException("horseTemper"); }

    default void setHorseTemper(int value) { throw new UnsupportedOperationException("setHorseTemper"); }

    default int horseMaxTemper() { throw new UnsupportedOperationException("horseMaxTemper"); }

    default void setHorseMaxTemper(int value) { throw new UnsupportedOperationException("setHorseMaxTemper"); }

    default boolean horseMouthOpen() { throw new UnsupportedOperationException("horseMouthOpen"); }

    default void setHorseMouthOpen(boolean value) { throw new UnsupportedOperationException("setHorseMouthOpen"); }

    default boolean horseEating() { throw new UnsupportedOperationException("horseEating"); }

    default void setHorseEating(boolean value) { throw new UnsupportedOperationException("setHorseEating"); }

    default boolean horseRearing() { throw new UnsupportedOperationException("horseRearing"); }

    default void setHorseRearing(boolean value) { throw new UnsupportedOperationException("setHorseRearing"); }

    default double horseJumpStrength() { throw new UnsupportedOperationException("horseJumpStrength"); }

    default void setHorseJumpStrength(double value) { throw new UnsupportedOperationException("setHorseJumpStrength"); }

    default int horseColor() { throw new UnsupportedOperationException("horseColor"); }

    default void setHorseColor(int value) { throw new UnsupportedOperationException("setHorseColor"); }

    default int horseStyle() { throw new UnsupportedOperationException("horseStyle"); }

    default void setHorseStyle(int value) { throw new UnsupportedOperationException("setHorseStyle"); }

    default boolean skeletonHorseTrap() { throw new UnsupportedOperationException("skeletonHorseTrap"); }

    default void setSkeletonHorseTrap(boolean value) { throw new UnsupportedOperationException("setSkeletonHorseTrap"); }

    default int skeletonHorseTrapTime() { throw new UnsupportedOperationException("skeletonHorseTrapTime"); }

    default void setSkeletonHorseTrapTime(int value) { throw new UnsupportedOperationException("setSkeletonHorseTrapTime"); }

    default boolean chestedHorseChest() { throw new UnsupportedOperationException("chestedHorseChest"); }

    default void setChestedHorseChest(boolean value) { throw new UnsupportedOperationException("setChestedHorseChest"); }

    default int llamaStrength() { throw new UnsupportedOperationException("llamaStrength"); }

    default void setLlamaStrength(int value) { throw new UnsupportedOperationException("setLlamaStrength"); }

    default int llamaColor() { throw new UnsupportedOperationException("llamaColor"); }

    default void setLlamaColor(int value) { throw new UnsupportedOperationException("setLlamaColor"); }

    default boolean llamaInCaravan() { throw new UnsupportedOperationException("llamaInCaravan"); }

    default boolean llamaHasCaravanTail() { throw new UnsupportedOperationException("llamaHasCaravanTail"); }

    default java.util.UUID llamaCaravanHead() { throw new UnsupportedOperationException("llamaCaravanHead"); }

    default void setLlamaCaravanHead(java.util.UUID value) { throw new UnsupportedOperationException("setLlamaCaravanHead"); }

    default java.util.UUID llamaCaravanTail() { throw new UnsupportedOperationException("llamaCaravanTail"); }

    default int guardianLaserDuration() { throw new UnsupportedOperationException("guardianLaserDuration"); }

    default int guardianLaserTicks() { throw new UnsupportedOperationException("guardianLaserTicks"); }

    default void setGuardianLaserTicks(int value) { throw new UnsupportedOperationException("setGuardianLaserTicks"); }

    default boolean guardianHasLaser() { throw new UnsupportedOperationException("guardianHasLaser"); }

    default boolean guardianMoving() { throw new UnsupportedOperationException("guardianMoving"); }

    default int guardianActiveTarget() { throw new UnsupportedOperationException("guardianActiveTarget"); }

    default void setGuardianActiveTarget(int value) { throw new UnsupportedOperationException("setGuardianActiveTarget"); }

    default void goatRam(double x, double y, double z) { throw new UnsupportedOperationException("goatRam"); }

    /** 크리킹이 깨어 있는가(Paper Creaking.isActive). */
    default boolean creakingActive() { throw new UnsupportedOperationException("creakingActive"); }

    /** 크리킹을 불러낸 심장 자리(Paper Creaking.getHome). 없으면 null. */
    default org.domi.furnace.api.world.BlockPos creakingHome() { throw new UnsupportedOperationException("creakingHome"); }

    /** 그 플레이어를 표적으로 깨운다(Paper Creaking.activate). */
    default void creakingActivate(java.util.UUID player) { throw new UnsupportedOperationException("creakingActivate"); }

    default void creakingDeactivate() { throw new UnsupportedOperationException("creakingDeactivate"); }

    default int wardenAnger(java.util.UUID id) { throw new UnsupportedOperationException("wardenAnger"); }

    default int wardenTargetAnger() { throw new UnsupportedOperationException("wardenTargetAnger"); }

    default int wardenHighestAnger() { throw new UnsupportedOperationException("wardenHighestAnger"); }

    default int wardenAngerLevel() { throw new UnsupportedOperationException("wardenAngerLevel"); }

    default java.util.UUID wardenAngryAt() { throw new UnsupportedOperationException("wardenAngryAt"); }

    default void wardenClearAnger(java.util.UUID id) { throw new UnsupportedOperationException("wardenClearAnger"); }

    default void wardenIncreaseAnger(java.util.UUID id, int amount) { throw new UnsupportedOperationException("wardenIncreaseAnger"); }

    default void wardenSetAnger(java.util.UUID id, int amount) { throw new UnsupportedOperationException("wardenSetAnger"); }

    default void wardenDisturbance(org.domi.furnace.api.world.BlockPos pos) { throw new UnsupportedOperationException("wardenDisturbance"); }

    default boolean allayCanDuplicate() { throw new UnsupportedOperationException("allayCanDuplicate"); }

    default void setAllayCanDuplicate(boolean v) { throw new UnsupportedOperationException("setAllayCanDuplicate"); }

    default long allayDuplicationCooldown() { throw new UnsupportedOperationException("allayDuplicationCooldown"); }

    default void setAllayDuplicationCooldown(long v) { throw new UnsupportedOperationException("setAllayDuplicationCooldown"); }

    default org.domi.furnace.api.world.BlockPos allayJukebox() { throw new UnsupportedOperationException("allayJukebox"); }

    default boolean allayDancing() { throw new UnsupportedOperationException("allayDancing"); }

    default void allayResetDuplicationCooldown() { throw new UnsupportedOperationException("allayResetDuplicationCooldown"); }

    default java.util.UUID allayDuplicate() { throw new UnsupportedOperationException("allayDuplicate"); }

    default void allayStartDancing() { throw new UnsupportedOperationException("allayStartDancing"); }

    default void allayStartDancingAt(org.domi.furnace.api.world.BlockPos pos) { throw new UnsupportedOperationException("allayStartDancingAt"); }

    default void allayStopDancing() { throw new UnsupportedOperationException("allayStopDancing"); }

    default boolean piglinChargingCrossbow() { throw new UnsupportedOperationException("piglinChargingCrossbow"); }

    default void setPiglinChargingCrossbow(boolean v) { throw new UnsupportedOperationException("setPiglinChargingCrossbow"); }

    default boolean piglinDancing() { throw new UnsupportedOperationException("piglinDancing"); }

    default boolean piglinAbleToHunt() { throw new UnsupportedOperationException("piglinAbleToHunt"); }

    default void setPiglinAbleToHunt(boolean v) { throw new UnsupportedOperationException("setPiglinAbleToHunt"); }

    default java.util.Set<String> piglinBarterItems() { throw new UnsupportedOperationException("piglinBarterItems"); }

    default java.util.Set<String> piglinInterestItems() { throw new UnsupportedOperationException("piglinInterestItems"); }

    default boolean piglinAddBarterItem(String key) { throw new UnsupportedOperationException("piglinAddBarterItem"); }

    default boolean piglinRemoveBarterItem(String key) { throw new UnsupportedOperationException("piglinRemoveBarterItem"); }

    default boolean piglinAddInterestItem(String key) { throw new UnsupportedOperationException("piglinAddInterestItem"); }

    default boolean piglinRemoveInterestItem(String key) { throw new UnsupportedOperationException("piglinRemoveInterestItem"); }

    default void piglinDance(boolean dancing) { throw new UnsupportedOperationException("piglinDance"); }

    default void piglinDanceFor(long ticks) { throw new UnsupportedOperationException("piglinDanceFor"); }

    default boolean wanderingTraderCanDrinkMilk() { throw new UnsupportedOperationException("wanderingTraderCanDrinkMilk"); }

    default void setWanderingTraderCanDrinkMilk(boolean value) { throw new UnsupportedOperationException("setWanderingTraderCanDrinkMilk"); }

    default boolean wanderingTraderCanDrinkPotion() { throw new UnsupportedOperationException("wanderingTraderCanDrinkPotion"); }

    default void setWanderingTraderCanDrinkPotion(boolean value) { throw new UnsupportedOperationException("setWanderingTraderCanDrinkPotion"); }

    default int wanderingTraderDespawnDelay() { throw new UnsupportedOperationException("wanderingTraderDespawnDelay"); }

    default void setWanderingTraderDespawnDelay(int value) { throw new UnsupportedOperationException("setWanderingTraderDespawnDelay"); }

    default org.domi.furnace.api.world.BlockPos wanderingTraderWanderTarget() { throw new UnsupportedOperationException("wanderingTraderWanderTarget"); }

    default void setWanderingTraderWanderTarget(org.domi.furnace.api.world.BlockPos value) { throw new UnsupportedOperationException("setWanderingTraderWanderTarget"); }

    default int witherInvulnerableTicks() { throw new UnsupportedOperationException("witherInvulnerableTicks"); }

    default void setWitherInvulnerableTicks(int value) { throw new UnsupportedOperationException("setWitherInvulnerableTicks"); }

    default boolean witherCharged() { throw new UnsupportedOperationException("witherCharged"); }

    default boolean witherCanTravelThroughPortals() { throw new UnsupportedOperationException("witherCanTravelThroughPortals"); }

    default void setWitherCanTravelThroughPortals(boolean value) { throw new UnsupportedOperationException("setWitherCanTravelThroughPortals"); }

    default int witherHeadTarget0() { throw new UnsupportedOperationException("witherHeadTarget0"); }

    default void setWitherHeadTarget0(int value) { throw new UnsupportedOperationException("setWitherHeadTarget0"); }

    default int witherHeadTarget1() { throw new UnsupportedOperationException("witherHeadTarget1"); }

    default void setWitherHeadTarget1(int value) { throw new UnsupportedOperationException("setWitherHeadTarget1"); }

    default int witherHeadTarget2() { throw new UnsupportedOperationException("witherHeadTarget2"); }

    default void setWitherHeadTarget2(int value) { throw new UnsupportedOperationException("setWitherHeadTarget2"); }

    default boolean witherEnterInvulnerability() { throw new UnsupportedOperationException("witherEnterInvulnerability"); }

    default void setWitherEnterInvulnerability(boolean value) { throw new UnsupportedOperationException("setWitherEnterInvulnerability"); }

    default java.util.UUID witherHeadTargetUuid(int head) { throw new UnsupportedOperationException("witherHeadTargetUuid"); }

    /** 위더의 보스바(바닐라 WitherBoss.bossEvent)를 이 상태의 소유 스레드에서 그대로 읽고 고치는 접근 객체 — Paper Wither#getBossBar. */
    default org.domi.furnace.api.bossbar.LiveBossBar witherBossBar() { throw new UnsupportedOperationException("witherBossBar"); }

    default int snifferState() { throw new UnsupportedOperationException("snifferState"); }

    default void setSnifferState(int v) { throw new UnsupportedOperationException("setSnifferState"); }

    default boolean snifferCanDig() { throw new UnsupportedOperationException("snifferCanDig"); }

    default java.util.List<org.domi.furnace.api.world.BlockPos> snifferExplored() { throw new UnsupportedOperationException("snifferExplored"); }

    default org.domi.furnace.api.world.BlockPos snifferDigLocation() { throw new UnsupportedOperationException("snifferDigLocation"); }

    default void snifferAddExplored(org.domi.furnace.api.world.BlockPos pos) { throw new UnsupportedOperationException("snifferAddExplored"); }

    default void snifferRemoveExplored(org.domi.furnace.api.world.BlockPos pos) { throw new UnsupportedOperationException("snifferRemoveExplored"); }

    /** Paper EnderDragon.getParts: 몸통 상자 8개(머리·목·몸통·꼬리 3·날개 2, 바닐라 subEntities 순서). */
    default java.util.List<org.domi.furnace.api.world.Aabb> dragonPartBoxes() { throw new UnsupportedOperationException("dragonPartBoxes"); }

    default int dragonPhase() { throw new UnsupportedOperationException("dragonPhase"); }

    default void setDragonPhase(int v) { throw new UnsupportedOperationException("setDragonPhase"); }

    default int dragonDeathTicks() { throw new UnsupportedOperationException("dragonDeathTicks"); }

    /** 이 드래곤이 그 월드 드래곤 전투의 드래곤인지(바닐라 EnderDragon.getDragonFight() != null). */
    default boolean dragonHasFight() { throw new UnsupportedOperationException("dragonHasFight"); }

    default org.domi.furnace.api.world.BlockPos dragonPodium() { throw new UnsupportedOperationException("dragonPodium"); }

    default void setDragonPodium(org.domi.furnace.api.world.BlockPos pos) { throw new UnsupportedOperationException("setDragonPodium"); }

    default boolean mushroomCowBrown() { throw new UnsupportedOperationException("mushroomCowBrown"); }

    default void setMushroomCowBrown(boolean value) { throw new UnsupportedOperationException("setMushroomCowBrown"); }

    default java.util.List<java.util.Map.Entry<String, Integer>> mushroomCowStew() { throw new UnsupportedOperationException("mushroomCowStew"); }

    default void setMushroomCowStew(java.util.List<java.util.Map.Entry<String, Integer>> value) { throw new UnsupportedOperationException("setMushroomCowStew"); }

    default String frogVariant() { throw new UnsupportedOperationException("frogVariant"); }

    default void setFrogVariant(String value) { throw new UnsupportedOperationException("setFrogVariant"); }

    default java.util.UUID frogTongueTarget() { throw new UnsupportedOperationException("frogTongueTarget"); }

    default void setFrogTongueTarget(java.util.UUID value) { throw new UnsupportedOperationException("setFrogTongueTarget"); }

    default int raiderWave() { throw new UnsupportedOperationException("raiderWave"); }

    default void setRaiderWave(int value) { throw new UnsupportedOperationException("setRaiderWave"); }

    default boolean raiderCanJoinRaid() { throw new UnsupportedOperationException("raiderCanJoinRaid"); }

    default void setRaiderCanJoinRaid(boolean value) { throw new UnsupportedOperationException("setRaiderCanJoinRaid"); }

    default boolean raiderPatrolLeader() { throw new UnsupportedOperationException("raiderPatrolLeader"); }

    default void setRaiderPatrolLeader(boolean value) { throw new UnsupportedOperationException("setRaiderPatrolLeader"); }

    default org.domi.furnace.api.world.BlockPos raiderPatrolTarget() { throw new UnsupportedOperationException("raiderPatrolTarget"); }

    default void setRaiderPatrolTarget(org.domi.furnace.api.world.BlockPos value) { throw new UnsupportedOperationException("setRaiderPatrolTarget"); }

    default boolean raiderCelebrating() { throw new UnsupportedOperationException("raiderCelebrating"); }

    default void setRaiderCelebrating(boolean value) { throw new UnsupportedOperationException("setRaiderCelebrating"); }

    default int raiderTicksOutsideRaid() { throw new UnsupportedOperationException("raiderTicksOutsideRaid"); }

    default void setRaiderTicksOutsideRaid(int value) { throw new UnsupportedOperationException("setRaiderTicksOutsideRaid"); }

    default int raiderRaidId() { throw new UnsupportedOperationException("raiderRaidId"); }

    default void setRaiderRaidId(int value) { throw new UnsupportedOperationException("setRaiderRaidId"); }

    default String raiderCelebrateSound() { throw new UnsupportedOperationException("raiderCelebrateSound"); }

    // ---- 주민 거래·평판·잠(Paper CraftVillager)

    /** 오늘 보충한 횟수. */
    default int villagerRestocksToday() { throw new UnsupportedOperationException("villagerRestocksToday"); }

    default void setVillagerRestocksToday(int count) { throw new UnsupportedOperationException("setVillagerRestocksToday"); }

    /** Paper increaseLevel: 레벨을 n 올리며 거래를 더한다. 이 직업에 거래표가 없으면 레벨만 바꾸고 false. */
    default boolean villagerIncreaseLevel(int levels) { throw new UnsupportedOperationException("villagerIncreaseLevel"); }

    /** Paper addTrades: 지금 레벨의 거래를 n 개 더한다. 거래표가 없으면 false. */
    default boolean villagerAddTrades(int count) { throw new UnsupportedOperationException("villagerAddTrades"); }

    /** Paper sleep: 그 칸이 침대면 거기서 자기 시작해 true. */
    default boolean villagerSleep(int x, int y, int z) { throw new UnsupportedOperationException("villagerSleep"); }

    default void villagerWakeup() { throw new UnsupportedOperationException("villagerWakeup"); }

    default void villagerShakeHead() { throw new UnsupportedOperationException("villagerShakeHead"); }

    /** Paper zombify: 좀비 주민으로 바꾸고 그 엔티티의 UUID(못 바꾸면 null). */
    default java.util.UUID villagerZombify() { throw new UnsupportedOperationException("villagerZombify"); }

    /** 대상별 평판: 종류 서수(MAJOR_NEGATIVE 0·MINOR_NEGATIVE 1·MINOR_POSITIVE 2·MAJOR_POSITIVE 3·TRADING 4) → 값. */
    default java.util.Map<java.util.UUID, java.util.Map<Integer, Integer>> villagerReputations() { throw new UnsupportedOperationException("villagerReputations"); }

    /** Paper setReputation: 값이 있는 종류만 덮는다(0 이면 지움). */
    default void setVillagerReputation(java.util.UUID target, java.util.Map<Integer, Integer> values) { throw new UnsupportedOperationException("setVillagerReputation"); }

    default void clearVillagerReputations() { throw new UnsupportedOperationException("clearVillagerReputations"); }

    /** 열대어 변종 정수(바닐라 TropicalFish 의 DATA_ID_TYPE_VARIANT, Paper getPackedVariant). */
    default int tropicalFishVariant() { throw new UnsupportedOperationException("tropicalFishVariant"); }

    default void setTropicalFishVariant(int v) { throw new UnsupportedOperationException("setTropicalFishVariant"); }

    /** 돼지·스트라이더 안장(Paper Steerable.hasSaddle). */
    default boolean steerSaddle() { throw new UnsupportedOperationException("steerSaddle"); }

    default void setSteerSaddle(boolean v) { throw new UnsupportedOperationException("setSteerSaddle"); }

    /** 가속 총 틱(가속 중이 아니면 0). */
    default int steerBoostTicks() { throw new UnsupportedOperationException("steerBoostTicks"); }

    /** 가속을 켜고 총 틱을 정한다. */
    default void setSteerBoostTicks(int v) { throw new UnsupportedOperationException("setSteerBoostTicks"); }

    /** 가속 경과 틱(가속 중이 아니면 0). */
    default int steerCurrentBoostTicks() { throw new UnsupportedOperationException("steerCurrentBoostTicks"); }

    /** 가속 중일 때만 경과를 정한다. 범위는 0~총 틱, 아니면 IllegalArgumentException. */
    default void setSteerCurrentBoostTicks(int v) { throw new UnsupportedOperationException("setSteerCurrentBoostTicks"); }

    /** 양·늪지 해골 깎인 상태(Shearable.isSheared). */
    default boolean shearSheared() { throw new UnsupportedOperationException("shearSheared"); }

    default void setShearSheared(boolean v) { throw new UnsupportedOperationException("setShearSheared"); }

    /** 깎을 수 있는지(Paper readyToBeSheared: 양·늪지 해골·무쇼·눈사람). */
    default boolean shearReady() { throw new UnsupportedOperationException("shearReady"); }

    /** 깎는다. source 는 소리 출처 이름(소문자 Adventure Sound.Source). */
    default void shearMob(String source) { throw new UnsupportedOperationException("shearMob"); }

    /** 양 색(양털 번호 0~15). */
    default int sheepColor() { throw new UnsupportedOperationException("sheepColor"); }

    default void setSheepColor(int id) { throw new UnsupportedOperationException("setSheepColor"); }

    /** 몹의 주변 소리 키(Paper getAmbientSound: 없으면 null). */
    default String mobAmbientSound() { throw new UnsupportedOperationException("mobAmbientSound"); }

    /** 양동이로 잡은 몹인지(Bucketable.fromBucket: 물고기·아홀로틀·올챙이). */
    default boolean bucketFromBucket() { throw new UnsupportedOperationException("bucketFromBucket"); }

    default void setBucketFromBucket(boolean v) { throw new UnsupportedOperationException("setBucketFromBucket"); }

    /** 기본 양동이 아이템(getBucketItemStack). */
    default org.domi.furnace.api.item.ItemStack bucketItem() { throw new UnsupportedOperationException("bucketItem"); }

    /** 잡을 때 나는 소리의 키(getPickupSound). */
    default String bucketPickupSound() { throw new UnsupportedOperationException("bucketPickupSound"); }

    /** Paper RangedEntity#rangedAttack: 원거리 공격 몹이 대상(UUID)에게 charge 세기로 쏜다. 대상이 없으면 무시. */
    default void rangedAttack(java.util.UUID target, float charge) { throw new UnsupportedOperationException("rangedAttack"); }

    // ---- 길찾기(Paper Pathfinder — 바닐라 PathNavigation)

    /** 지금 따라가는 길(없거나 끝났으면 null). */
    default MobPath currentPath() { throw new UnsupportedOperationException("currentPath"); }

    /** 그 자리까지 길을 만든다(바닐라 createPath(x, y, z, 0)). 못 만들면 null. */
    default MobPath findPath(double x, double y, double z) { throw new UnsupportedOperationException("findPath"); }

    /** 그 엔티티까지 길을 만든다(바닐라 createPath(entity, 0)). 대상이 없거나 못 만들면 null. */
    default MobPath findPathTo(java.util.UUID target) { throw new UnsupportedOperationException("findPathTo"); }

    /** 이 몹의 findPath·currentPath 가 준 길을 그 빠르기로 따라간다(바닐라 moveTo(path, speed)). */
    default boolean followPath(MobPath path, double speed) { throw new UnsupportedOperationException("followPath"); }

    default void stopPathfinding() { throw new UnsupportedOperationException("stopPathfinding"); }

    /** 길찾기 노드 평가기 설정 — 0 문 열기, 1 문 지나기, 2 물에 뜨기. */
    default boolean pathOption(int option) { throw new UnsupportedOperationException("pathOption"); }

    default void setPathOption(int option, boolean value) { throw new UnsupportedOperationException("setPathOption"); }

    /** Paper Leashable#getLeashHolder: 목줄을 쥔 쪽의 UUID(안 매였으면 null). */
    default java.util.UUID leashHolder() { throw new UnsupportedOperationException("leashHolder"); }

    /** Paper PaperLeashable#setLeashHolder: 먼저 풀고(끈 아이템은 떨구지 않는다) holder 에 맨다. 쥘 수 없으면 false. */
    default boolean leashTo(java.util.UUID holder) { throw new UnsupportedOperationException("leashTo"); }

    /** Paper PaperLeashable#unleash: 매여 있으면 끈 아이템 없이 풀고 true. */
    default boolean unleash() { throw new UnsupportedOperationException("unleash"); }

    /** Paper Lootable#getLootTable(몹): 전리품 표 키(몹은 정해 두지 않았으면 종류 기본 표, 수레·배는 없으면 null). */
    default String lootTable() { throw new UnsupportedOperationException("lootTable"); }

    /** Paper Lootable#setLootTable: 표 키를 바꾼다(null 이면 지운다). */
    default void setLootTable(String key) { throw new UnsupportedOperationException("setLootTable"); }

    default long lootSeed() { throw new UnsupportedOperationException("lootSeed"); }

    default void setLootSeed(long seed) { throw new UnsupportedOperationException("setLootSeed"); }
}
