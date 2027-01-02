// 바닐라 CopperGolem: 구리 상자의 아이템을 나무 상자로 옮기는 골렘(체력 12). 시간이 지나면 산화하고, 다 산화하면 조각상이 된다.
package org.domi.furnace.server.entity;

import java.util.UUID;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.CopperGolemStatueBlockEntity;
import org.domi.furnace.server.block.types.ChestBlock;
import org.domi.furnace.server.entity.ai.behavior.BehaviorUtils;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.navigation.PathType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.coppergolem.CopperGolem")
public class CopperGolem extends AbstractGolem implements ContainerUser {

    /** 바닐라 CopperGolemState(번호 = 순서). */
    public enum State { IDLE, GETTING_ITEM, GETTING_NO_ITEM, DROPPING_ITEM, DROPPING_NO_ITEM }

    private static final int DATA_WEATHER_STATE = EntityDataIds.CopperGolem_DATA_WEATHER_STATE;
    private static final int DATA_GOLEM_STATE = EntityDataIds.CopperGolem_COPPER_GOLEM_STATE;
    /** 산화 단계 이름(번호 = WeatherState 순서). */
    private static final String[] WEATHER = {"unaffected", "exposed", "weathered", "oxidized"};
    private static final int OXIDIZED = 3;
    private static final long IGNORE_WEATHERING_TICK = -2L, UNSET_WEATHERING_TICK = -1L;
    public static final EquipmentSlot ANTENNA_SLOT = EquipmentSlot.SADDLE;

    private Pos openedChestPos;
    private UUID lastLightningBolt;
    private long nextWeatheringTick = UNSET_WEATHERING_TICK;

    public CopperGolem(ChunkLevel level, int id) {
        super(EntityType.COPPER_GOLEM, level, id);
        brain = CopperGolemAi.makeBrain();
        getNavigation().setRequiredPathLength(48.0F);
        if (getNavigation() instanceof org.domi.furnace.server.entity.ai.navigation.GroundPathNavigation nav) nav.setCanOpenDoors(true);
        setPersistenceRequired();
        setState(State.IDLE);
        setPathfindingMalus(PathType.DANGER_FIRE, 16.0F);
        setPathfindingMalus(PathType.DANGER_OTHER, 16.0F);
        setPathfindingMalus(PathType.DAMAGE_FIRE, -1.0F);
        getBrain().setMemory(MemoryModuleType.TRANSPORT_ITEMS_COOLDOWN_TICKS, 60 + random.nextInt(40));
    }

    @SuppressWarnings("unchecked")
    public Brain<CopperGolem> golemBrain() { return (Brain<CopperGolem>) brain; }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MOVEMENT_SPEED, 0.2F).add(Attribute.STEP_HEIGHT, 1.0).add(Attribute.MAX_HEALTH, 12.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_WEATHER_STATE, SetEntityData.SERIALIZER_WEATHERING_COPPER_STATE, 0);
        entityData.define(DATA_GOLEM_STATE, SetEntityData.SERIALIZER_COPPER_GOLEM_STATE, 0);
    }

    public State getState() { return State.values()[(Integer) entityData.get(DATA_GOLEM_STATE)]; }

    public void setState(State state) { entityData.set(DATA_GOLEM_STATE, state.ordinal()); }

    /** 산화 단계(0 unaffected … 3 oxidized). */
    public int getWeatherState() { return (Integer) entityData.get(DATA_WEATHER_STATE); }

    public void setWeatherState(int state) { entityData.set(DATA_WEATHER_STATE, state); }

    public void setOpenedChestPos(Pos pos) { openedChestPos = pos; }

    public void clearOpenedChestPos() { openedChestPos = null; }

    @Override
    public boolean hasContainerOpen(Pos pos) {
        if (openedChestPos == null) return false;
        if (openedChestPos.equals(pos)) return true;
        int s = level.getBlockState(openedChestPos);
        return BlockBehaviors.of(s) instanceof ChestBlock chest && !chest.isSingle(s) && chest.connectedPos(s, openedChestPos).equals(pos);
    }

    @Override
    public double getContainerInteractionRange() { return 3.0; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("next_weather_age", nextWeatheringTick);
        tag.putString("weather_state", WEATHER[getWeatherState()]);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        nextWeatheringTick = tag.tags().containsKey("next_weather_age") ? tag.getLong("next_weather_age") : UNSET_WEATHERING_TICK;
        int w = 0;
        for (int i = 0; i < WEATHER.length; i++) if (WEATHER[i].equals(tag.tags().get("weather_state"))) w = i;
        setWeatherState(w);
    }

    @Override
    protected void customServerAiStep() {
        golemBrain().tick(level, this);
        CopperGolemAi.updateActivity(this);
        super.customServerAiStep();
    }

    @Override
    public void tick() {
        super.tick();
        updateWeathering();
    }

    private void updateWeathering() {
        if (nextWeatheringTick == IGNORE_WEATHERING_TICK) return;
        if (nextWeatheringTick == UNSET_WEATHERING_TICK) {
            nextWeatheringTick = level.gameTime() + 504000 + level.random().nextInt(48001);
            return;
        }
        int weather = getWeatherState();
        boolean oxidized = weather == OXIDIZED;
        if (level.gameTime() >= nextWeatheringTick && !oxidized) {
            setWeatherState(weather + 1);
            nextWeatheringTick = weather + 1 == OXIDIZED ? 0L : nextWeatheringTick + 504000 + level.random().nextInt(48001);
        }
        if (oxidized && B.is(level.getBlockState(blockPosition()), "air") && level.random().nextFloat() <= 0.0058F) turnToStatue();
    }

    private void turnToStatue() {
        Pos pos = blockPosition();
        int state = B.defaultState("oxidized_copper_golem_statue");
        state = B.prop("copper_golem_pose").with(state, random.nextInt(4));
        state = B.prop("facing").with(state, Dir.NAME[Dir.fromYRot(yRot())]);
        if (!B.entityChange(level, this, pos, state)) return;   // Paper EntityChangeBlockEvent
        level.setBlock(pos, state, 3);
        if (level.getBlockEntity(pos) instanceof CopperGolemStatueBlockEntity statue) {
            statue.createStatue(this, level);
            dropPreservedEquipment();
            discard();
            playSound("minecraft:entity.copper_golem_become_statue", 1.0F, 1.0F);
            if (isLeashed()) dropLeash(true, level.gameRule("doEntityDrops"));
        }
    }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        if (held.isEmpty()) {
            ItemStack mine = getMainHandItem();
            if (!mine.isEmpty()) {
                BehaviorUtils.throwItem(this, mine, new double[] {p.x(), p.y(), p.z()});
                setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                return true;
            }
            return super.interact(p, hand, held, region);
        }
        String item = ItemTools.itemName(held);
        boolean axe = ItemContext.isInTag("minecraft:item", "minecraft:axes", held.itemId());
        if (item.equals("minecraft:shears") && readyForShearing()) {
            if (!level.gameEvents().playerShearEntity(p, this, held, hand)) return false;
            shear();
            gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SHEAR, p);
            hurtHeldItem(p, hand, held, 1);
            return true;
        }
        if (item.equals("minecraft:honeycomb") && nextWeatheringTick != IGNORE_WEATHERING_TICK) {
            level.levelEvent(null, 3003, blockPosition(), 0);
            nextWeatheringTick = IGNORE_WEATHERING_TICK;
            usePlayerItem(p, hand, held);
            return true;
        }
        if (axe && nextWeatheringTick == IGNORE_WEATHERING_TICK) {
            playSound("minecraft:item.axe.scrape", 1.0F, 1.0F);
            level.levelEvent(null, 3004, blockPosition(), 0);
            nextWeatheringTick = UNSET_WEATHERING_TICK;
            hurtHeldItem(p, hand, held, 1);
            return true;
        }
        if (axe && getWeatherState() != 0) {
            playSound("minecraft:item.axe.scrape", 1.0F, 1.0F);
            level.levelEvent(null, 3005, blockPosition(), 0);
            nextWeatheringTick = UNSET_WEATHERING_TICK;
            setWeatherState(getWeatherState() - 1);
            hurtHeldItem(p, hand, held, 1);
            return true;
        }
        return super.interact(p, hand, held, region);
    }

    public boolean readyForShearing() {
        ItemStack antenna = getItemBySlot(ANTENNA_SLOT);
        return isAlive() && !antenna.isEmpty() && ItemContext.isInTag("minecraft:item", "minecraft:shearable_from_copper_golem", antenna.itemId());
    }

    private void shear() {
        playSound("minecraft:entity.copper_golem.shear", 1.0F, 1.0F);
        ItemStack antenna = getItemBySlot(ANTENNA_SLOT);
        setItemSlot(ANTENNA_SLOT, ItemStack.EMPTY);
        spawnAtLocation(antenna, 1.5F);
    }

    /** 구리 골렘을 블록 모양에서 만들 때(CarvedPumpkinBlock). */
    public void spawn(int weather) {
        setWeatherState(weather);
        playSpawnSound();
    }

    public void playSpawnSound() { playSound("minecraft:entity.copper_golem.spawn", 1.0F, 1.0F); }

    @Override
    public void finalizeSpawn(org.domi.furnace.server.block.RandomSource levelRandom, DifficultyInstance difficulty) {
        playSpawnSound();
        super.finalizeSpawn(levelRandom, difficulty);
    }

    private String soundGroup() {
        return getWeatherState() == OXIDIZED ? "minecraft:entity.copper_golem_oxidized"
                : getWeatherState() == 2 ? "minecraft:entity.copper_golem_weathered" : "minecraft:entity.copper_golem";
    }

    @Override protected String getHurtSound(Damage source) { return soundGroup() + ".hurt"; }

    @Override protected String getDeathSound() { return soundGroup() + ".death"; }

    @Override
    protected void playStepSound(Pos pos, int state) { playSound(soundGroup() + ".step", 1.0F, 1.0F); }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        dropPreservedEquipment();
    }

    @Override
    protected boolean actuallyHurt(Damage source, float amount) {
        boolean hurt = super.actuallyHurt(source, amount);
        setState(State.IDLE);
        return hurt;
    }

    @Override
    public void thunderHit(ChunkLevel level, LightningBolt bolt) {
        super.thunderHit(level, bolt);
        UUID uuid = bolt.uuid();
        if (!uuid.equals(lastLightningBolt)) {
            lastLightningBolt = uuid;
            if (getWeatherState() != 0) {
                nextWeatheringTick = UNSET_WEATHERING_TICK;
                setWeatherState(getWeatherState() - 1);
            }
        }
    }
}
