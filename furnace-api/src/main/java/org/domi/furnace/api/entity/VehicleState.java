// 탈것(보트·광산 수레)의 지금 상태 손잡이(Paper Boat·Minecart 멤버용). 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

import org.domi.furnace.api.world.BlockData;

public interface VehicleState extends EntityState, LeashableState {

    // ---- 보트

    /** 보트 종류 순번(oak, spruce, birch, jungle, acacia, cherry, dark_oak, mangrove, bamboo). */
    default int boatType() { throw new UnsupportedOperationException("boatType"); }

    default void setBoatType(int ordinal) { throw new UnsupportedOperationException("setBoatType"); }

    /** 떨어뜨리는 아이템 이름(minecraft:oak_boat, 대나무는 bamboo_raft). */
    default String boatDropItem() { throw new UnsupportedOperationException("boatDropItem"); }

    /** 상태 순번: 0 월드 밖, 1 물 위, 2 물속, 3 흐르는 물속, 4 땅, 5 공중(Bukkit Boat.Status 순서). */
    default int boatStatus() { throw new UnsupportedOperationException("boatStatus"); }

    default double boatMaxSpeed() { throw new UnsupportedOperationException("boatMaxSpeed"); }

    default void setBoatMaxSpeed(double v) { throw new UnsupportedOperationException("setBoatMaxSpeed"); }

    default double boatOccupiedDeceleration() { throw new UnsupportedOperationException("boatOccupiedDeceleration"); }

    default void setBoatOccupiedDeceleration(double v) { throw new UnsupportedOperationException("setBoatOccupiedDeceleration"); }

    default double boatUnoccupiedDeceleration() { throw new UnsupportedOperationException("boatUnoccupiedDeceleration"); }

    default void setBoatUnoccupiedDeceleration(double v) { throw new UnsupportedOperationException("setBoatUnoccupiedDeceleration"); }

    default boolean boatWorkOnLand() { throw new UnsupportedOperationException("boatWorkOnLand"); }

    default void setBoatWorkOnLand(boolean v) { throw new UnsupportedOperationException("setBoatWorkOnLand"); }

    // ---- 광산 수레

    default double minecartDamage() { throw new UnsupportedOperationException("minecartDamage"); }

    default void setMinecartDamage(double v) { throw new UnsupportedOperationException("setMinecartDamage"); }

    default double minecartMaxSpeed() { throw new UnsupportedOperationException("minecartMaxSpeed"); }

    default void setMinecartMaxSpeed(double v) { throw new UnsupportedOperationException("setMinecartMaxSpeed"); }

    default boolean minecartSlowWhenEmpty() { throw new UnsupportedOperationException("minecartSlowWhenEmpty"); }

    default void setMinecartSlowWhenEmpty(boolean v) { throw new UnsupportedOperationException("setMinecartSlowWhenEmpty"); }

    /** Paper Frictional.frictionState(0 NOT_SET, 1 FALSE, 2 TRUE). FALSE 면 레일 위에서 느려지지 않는다. */
    default int minecartFrictionState() { throw new UnsupportedOperationException("minecartFrictionState"); }

    default void setMinecartFrictionState(int state) { throw new UnsupportedOperationException("setMinecartFrictionState"); }

    /** 탈선했을 때 땅 위 속도 배율 x,y,z. */
    default double[] minecartDerailedMod() { throw new UnsupportedOperationException("minecartDerailedMod"); }

    default void setMinecartDerailedMod(double x, double y, double z) { throw new UnsupportedOperationException("setMinecartDerailedMod"); }

    /** 탈선해 공중일 때 속도 배율 x,y,z. */
    default double[] minecartFlyingMod() { throw new UnsupportedOperationException("minecartFlyingMod"); }

    default void setMinecartFlyingMod(double x, double y, double z) { throw new UnsupportedOperationException("setMinecartFlyingMod"); }

    /** 보이는 블록(사용자 지정이 없으면 종류 기본). */
    default BlockData minecartDisplayBlock() { throw new UnsupportedOperationException("minecartDisplayBlock"); }

    /** 보이는 블록을 바꾼다. null 이면 공기로 두고 사용자 지정을 끈다. */
    default void setMinecartDisplayBlock(BlockData data) { throw new UnsupportedOperationException("setMinecartDisplayBlock"); }

    default int minecartDisplayOffset() { throw new UnsupportedOperationException("minecartDisplayOffset"); }

    default void setMinecartDisplayOffset(int v) { throw new UnsupportedOperationException("setMinecartDisplayOffset"); }

    /** 종류에 따른 아이템 이름(Paper CraftMinecart.getMinecartMaterial: 상자·화로·TNT·호퍼·명령 블록, 그 밖엔 minecart). */
    default String minecartItem() { throw new UnsupportedOperationException("minecartItem"); }

    /** 화로 수레 연료 틱(Paper PoweredMinecart.getFuel). */
    default int minecartFuel() { throw new UnsupportedOperationException("minecartFuel"); }

    default void setMinecartFuel(int v) { throw new UnsupportedOperationException("setMinecartFuel"); }

    /** 화로 수레 미는 방향 {x, z}(Paper getPushX·getPushZ). */
    default double[] minecartPush() { throw new UnsupportedOperationException("minecartPush"); }

    default void setMinecartPush(double x, double z) { throw new UnsupportedOperationException("setMinecartPush"); }

    /** TNT 수레 남은 심지(Paper ExplosiveMinecart.getFuseTicks). */
    default int minecartFuse() { throw new UnsupportedOperationException("minecartFuse"); }

    default void setMinecartFuse(int v) { throw new UnsupportedOperationException("setMinecartFuse"); }

    /** TNT 수레 폭발 세기 바탕(Paper ExplosiveMinecart.getYield). */
    default float minecartYield() { throw new UnsupportedOperationException("minecartYield"); }

    default void setMinecartYield(float v) { throw new UnsupportedOperationException("setMinecartYield"); }

    /** TNT 수레 폭발 세기에 속도를 곱하는 계수(Paper ExplosiveMinecart.getExplosionSpeedFactor). */
    default float minecartExplosionSpeedFactor() { throw new UnsupportedOperationException("minecartExplosionSpeedFactor"); }

    default void setMinecartExplosionSpeedFactor(float v) { throw new UnsupportedOperationException("setMinecartExplosionSpeedFactor"); }

    /** TNT 수레가 터질 때 불을 붙이는가(Paper ExplosiveMinecart.isIncendiary). */
    default boolean minecartIncendiary() { throw new UnsupportedOperationException("minecartIncendiary"); }

    default void setMinecartIncendiary(boolean v) { throw new UnsupportedOperationException("setMinecartIncendiary"); }

    default boolean minecartPrimed() { throw new UnsupportedOperationException("minecartPrimed"); }

    default void primeMinecart() { throw new UnsupportedOperationException("primeMinecart"); }

    /** power 가 음수면 수레 속도 제곱(Paper explode()), 아니면 그 세기(explode(double)). */
    default void explodeMinecart(double power) { throw new UnsupportedOperationException("explodeMinecart"); }

    /** 호퍼 수레 켜짐(Paper HopperMinecart.isEnabled). */
    default boolean minecartHopperEnabled() { throw new UnsupportedOperationException("minecartHopperEnabled"); }

    default void setMinecartHopperEnabled(boolean v) { throw new UnsupportedOperationException("setMinecartHopperEnabled"); }

    /** Paper Lootable#getLootTable(상자 배·상자/깔때기 수레): 전리품 표 키(몹은 정해 두지 않았으면 종류 기본 표, 수레·배는 없으면 null). */
    default String lootTable() { throw new UnsupportedOperationException("lootTable"); }

    /** Paper Lootable#setLootTable: 표 키를 바꾼다(null 이면 지운다). */
    default void setLootTable(String key) { throw new UnsupportedOperationException("setLootTable"); }

    default long lootSeed() { throw new UnsupportedOperationException("lootSeed"); }

    default void setLootSeed(long seed) { throw new UnsupportedOperationException("setLootSeed"); }

    /** Paper LootableInventory#getLastFilled: 마지막으로 채운 때(벽시계 밀리초, 채운 적 없으면 -1). */
    default long lootLastFill() { throw new UnsupportedOperationException("lootLastFill"); }

    /** Paper getNextRefill: 다음에 다시 채울 수 있는 때(밀리초, 없으면 -1). */
    default long lootNextRefill() { throw new UnsupportedOperationException("lootNextRefill"); }

    /** Paper setNextRefill: 바꾸고 이전 값을 돌려준다. */
    default long setLootNextRefill(long at) { throw new UnsupportedOperationException("setLootNextRefill"); }

    /** Paper getLastLooted: 그 플레이어가 마지막으로 턴 때(없으면 null). */
    default Long lootLastLooted(java.util.UUID player) { throw new UnsupportedOperationException("lootLastLooted"); }

    /** Paper setPlayerLootedState: 털어 간 사람 목록에 넣거나(지금 시각) 뺀다. */
    default void setLootLooted(java.util.UUID player, boolean looted) { throw new UnsupportedOperationException("setLootLooted"); }

    // ---- 명령 블록 수레(Paper CommandMinecart·CommandBlockHolder)

    /** 실행할 명령(없으면 빈 문자열). */
    default String minecartCommand() { throw new UnsupportedOperationException("minecartCommand"); }

    /** 명령을 바꾼다(성공 횟수 0, 명령 칸 데이터 동기화 — Paper CraftMinecartCommand#setCommand). */
    default void setMinecartCommand(String command) { throw new UnsupportedOperationException("setMinecartCommand"); }

    /** 명령 블록 이름(사용자 지정 이름, 없으면 "@"). */
    default org.domi.furnace.api.text.Text minecartCommandName() { throw new UnsupportedOperationException("minecartCommandName"); }

    /** 명령 블록 사용자 지정 이름(null 이면 뗀다). */
    default void setMinecartCommandName(org.domi.furnace.api.text.Text name) { throw new UnsupportedOperationException("setMinecartCommandName"); }

    /** 마지막 출력(없으면 빈 글). */
    default org.domi.furnace.api.text.Text minecartLastOutput() { throw new UnsupportedOperationException("minecartLastOutput"); }

    /** 마지막 출력을 바꾸고 명령·출력 칸 데이터를 동기화한다(Paper lastOutput(Component) + onUpdated). */
    default void setMinecartLastOutput(org.domi.furnace.api.text.Text output) { throw new UnsupportedOperationException("setMinecartLastOutput"); }

    default int minecartSuccessCount() { throw new UnsupportedOperationException("minecartSuccessCount"); }

    default void setMinecartSuccessCount(int count) { throw new UnsupportedOperationException("setMinecartSuccessCount"); }

    // ---- 스포너 수레(Paper SpawnerMinecart·Spawner)

    /** 스포너 정수 값 — 키는 저장 키 이름(Delay·MinSpawnDelay·MaxSpawnDelay·SpawnCount·MaxNearbyEntities·RequiredPlayerRange·SpawnRange). */
    default int minecartSpawnerInt(String key) { throw new UnsupportedOperationException("minecartSpawnerInt"); }

    /** 스포너 정수 값을 그대로 바꾼다(범위 검사는 부르는 쪽 몫). */
    default void setMinecartSpawnerInt(String key, int value) { throw new UnsupportedOperationException("setMinecartSpawnerInt"); }

    /** 다음 스폰 데이터의 엔티티 id(다음 데이터가 없으면 null, id 가 없으면 빈 문자열). */
    default String minecartSpawnedType() { throw new UnsupportedOperationException("minecartSpawnedType"); }

    /** 다음 스폰 데이터의 엔티티 id 를 바꾼다(바닐라 setEntityId). null 이면 후보를 비우고 빈 다음 데이터. */
    default void setMinecartSpawnedType(String entityId) { throw new UnsupportedOperationException("setMinecartSpawnedType"); }

    /** 다음 스폰 데이터를 이 엔티티 태그로(빛 조건 없음, 장비는 이전 것 — Paper setSpawnedItem). */
    default void setMinecartSpawnedEntity(org.domi.furnace.api.nbt.NbtCompound entity) { throw new UnsupportedOperationException("setMinecartSpawnedEntity"); }

    /** 스포너 저장 꼴 사본(SpawnData·SpawnPotentials 와 정수 값들, 바닐라 BaseSpawner.save). */
    default org.domi.furnace.api.nbt.NbtCompound minecartSpawnerNbt() { throw new UnsupportedOperationException("minecartSpawnerNbt"); }

    /** 스포너 저장 꼴을 싣는다(바닐라 BaseSpawner.load — 들어 있는 키만 바뀐다). */
    default void setMinecartSpawnerNbt(org.domi.furnace.api.nbt.NbtCompound tag) { throw new UnsupportedOperationException("setMinecartSpawnerNbt"); }

    /** 근처에 스폰을 일으키는 살아 있는 플레이어가 있는지(바닐라 isNearPlayer, 수레 칸 기준). */
    default boolean minecartSpawnerActivated() { throw new UnsupportedOperationException("minecartSpawnerActivated"); }

    /** 지연을 새로 고르고 후보에서 다음 데이터를 뽑은 뒤 이벤트 1(바닐라 delay, 레벨 난수). */
    default void resetMinecartSpawnerTimer() { throw new UnsupportedOperationException("resetMinecartSpawnerTimer"); }
}
