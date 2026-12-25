package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.ChatVisiblity;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * NMS shim 3번 묶음 뒷부분: 속성 상수(바닐라 1.21.1 Attributes 31개)와 {@code LivingEntity#getAttribute(Holder)} 의 보기(VeinMiner 채굴 속도 수정자,
 * squaremap 방어 수치). 주인 스레드면 바닐라처럼 곧바로, 다른 스레드의 쓰기는 주인 스레드로 넘긴다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsAttributeTest {

    static final ResourceLocation SPEED_ID = ResourceLocation.parse("veinminer:speed");

    FurnaceTestServer server;
    TestPlayer tp;
    CraftPlayer bukkit;
    ServerPlayer handle;
    org.domi.furnace.api.world.BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Digger");
        server.tick(3);
        server.awaitPlayersTicking();
        bukkit = (CraftPlayer) Compat.player(tp.player());
        handle = bukkit.getHandle();
        var loc = tp.player().location();
        at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(at, task); }

    @Test
    void constantsMatchVanilla() {
        assertEquals(31, BuiltInRegistries.ATTRIBUTE.size());
        var speed = (RangedAttribute) Attributes.BLOCK_BREAK_SPEED.value();
        assertEquals(1.0, speed.getDefaultValue());
        assertEquals(0.0, speed.getMinValue());
        assertEquals(1024.0, speed.getMaxValue());
        assertEquals("attribute.name.block_break_speed", speed.getDescriptionId());
        assertTrue(speed.isClientSyncable());
        assertFalse(Attributes.ATTACK_DAMAGE.value().isClientSyncable(), "바닐라는 공격력을 클라이언트에 동기하지 않는다");
        assertEquals(0.41999998688697815, Attributes.JUMP_STRENGTH.value().getDefaultValue());
        assertEquals("minecraft:spawn_reinforcements", Attributes.SPAWN_REINFORCEMENTS_CHANCE.getRegisteredName());
        assertSame(Attributes.ARMOR, BuiltInRegistries.ATTRIBUTE.getHolder(0).orElseThrow(), "등록 순서 0 은 방어");
        assertEquals(30.0, Attributes.ARMOR.value().sanitizeValue(99));
        assertEquals(0.0, Attributes.ARMOR.value().sanitizeValue(Double.NaN), "NaN 은 최솟값");
    }

    @Test
    void miningSpeedModifierAppliesAtOnceOnTheOwnerThread() {
        owner(() -> {
            AttributeInstance speed = handle.getAttribute(Attributes.BLOCK_BREAK_SPEED);
            assertNotNull(speed);
            assertSame(Attributes.BLOCK_BREAK_SPEED, speed.getAttribute());
            assertEquals(1.0, speed.getValue());
            speed.addTransientModifier(new AttributeModifier(SPEED_ID, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            assertEquals(1.5, speed.getValue(), "바닐라처럼 곧바로");
            assertTrue(speed.hasModifier(SPEED_ID));
            assertEquals(0.5, speed.getModifier(SPEED_ID).amount());
            var dup = assertThrows(IllegalArgumentException.class,
                    () -> speed.addTransientModifier(new AttributeModifier(SPEED_ID, 1, AttributeModifier.Operation.ADD_VALUE)));
            assertEquals("Modifier is already applied on this attribute!", dup.getMessage());
            assertTrue(speed.removeModifier(SPEED_ID));
            assertFalse(speed.removeModifier(SPEED_ID), "없으면 거짓");
            assertEquals(1.0, speed.getValue(), "떼면 원래대로");
            return null;
        });
    }

    @Test
    void anotherThreadHandsTheWriteToTheOwner() {
        AttributeInstance speed = handle.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        speed.addTransientModifier(new AttributeModifier(SPEED_ID, 1.0, AttributeModifier.Operation.ADD_VALUE));
        for (int i = 0; i < 20 && speed.getValue() != 2.0; i++) server.tick(1);
        assertEquals(2.0, speed.getValue());
        assertTrue(speed.removeModifier(SPEED_ID), "부른 순간의 목록으로 답한다");
        for (int i = 0; i < 20 && speed.getValue() != 1.0; i++) server.tick(1);
        assertEquals(1.0, speed.getValue());
    }

    @Test
    void aDuplicateAddFromAnotherThreadThrowsAndHandsNothingOff() {
        ResourceLocation dup = ResourceLocation.parse("test:dup");
        ResourceLocation other = ResourceLocation.parse("test:other");
        AttributeInstance speed = handle.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        owner(() -> {
            speed.addTransientModifier(new AttributeModifier(dup, 1.0, AttributeModifier.Operation.ADD_VALUE));
            return null;
        });
        server.tick(1);   // 다른 스레드는 최근 값(틱 끝에 내는 보기)을 본다
        try {
            // 시험 스레드(틱 스레드 아님): 부른 순간의 목록에 이미 있으니 바닐라처럼 예외만 던지고 주인에게 아무것도 넘기지 않는다
            var e = assertThrows(IllegalArgumentException.class,
                    () -> speed.addTransientModifier(new AttributeModifier(dup, 5.0, AttributeModifier.Operation.ADD_VALUE)));
            assertEquals("Modifier is already applied on this attribute!", e.getMessage());
            // 넘긴 작업이 줄에 있으면 주인 스레드의 다음 쓰기도 그 뒤로 밀린다 — 없으니 바닐라처럼 곧바로
            assertEquals(2.5, owner(() -> {
                speed.addTransientModifier(new AttributeModifier(other, 0.5, AttributeModifier.Operation.ADD_VALUE));
                return speed.getValue();
            }));
        } finally {
            owner(() -> {
                speed.removeModifier(dup);
                speed.removeModifier(other);
                return null;
            });
            server.tick(1);
        }
    }

    @Test
    void armorAndMissingAttributes() {
        assertEquals(0.0, handle.getAttributeValue(Attributes.ARMOR), "squaremap: 맨몸 방어 0");
        assertEquals(0.0, handle.getAttributeBaseValue(Attributes.ARMOR));
        var mob = owner(() -> (CraftLivingEntity) bukkit.getWorld().spawnEntity(bukkit.getLocation(), org.bukkit.entity.EntityType.COW));
        var cow = mob.getHandle();
        owner(() -> {
            assertNull(cow.getAttribute(Attributes.BLOCK_BREAK_SPEED), "소는 채굴 속도가 없다");
            var e = assertThrows(IllegalArgumentException.class, () -> cow.getAttributeValue(Attributes.ATTACK_DAMAGE));
            assertEquals("Can't find attribute minecraft:attack_damage", e.getMessage());
            AttributeInstance hp = cow.getAttribute(Attributes.MAX_HEALTH);
            assertEquals(10.0, hp.getBaseValue(), "소의 최대 체력");
            hp.setBaseValue(12.0);
            assertEquals(12.0, hp.getValue(), "몹의 주인 스레드도 곧바로");
            hp.addPermanentModifier(new AttributeModifier(SPEED_ID, 2.0, AttributeModifier.Operation.ADD_VALUE));
            assertEquals(14.0, hp.getValue());
            hp.removeModifiers();
            assertEquals(12.0, hp.getValue());
            assertTrue(hp.getModifiers().isEmpty());
            mob.remove();
            return null;
        });
    }

    @Test
    void detachedPlayerAttributesWorkOnTheCallingThread() {
        ServerLevel level = ((CraftWorld) bukkit.getWorld()).getHandle();
        var fake = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.nameUUIDFromBytes("attr".getBytes()), "[Attr]"),
                new ClientInformation("en_US", 16, ChatVisiblity.FULL, true, 0, HumanoidArm.RIGHT, false, false, net.minecraft.server.level.ParticleStatus.ALL)) {};
        AttributeInstance speed = fake.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED_ID, 3.0, AttributeModifier.Operation.ADD_VALUE));
        assertEquals(4.0, speed.getValue(), "어느 region 에도 없어 부른 스레드가 바로 쓴다");
        speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED_ID, 1.0, AttributeModifier.Operation.ADD_VALUE));
        assertEquals(2.0, speed.getValue(), "같은 id 는 바꾼다");
        speed.removeModifier(new AttributeModifier(SPEED_ID, 1.0, AttributeModifier.Operation.ADD_VALUE));
        assertEquals(1.0, speed.getValue());
    }

    @Test
    void detachedAttributeInstanceComputesLikeVanilla() {
        int[] dirty = {0};
        AttributeInstance inst = new AttributeInstance(Attributes.ARMOR, x -> dirty[0]++);
        assertEquals(0.0, inst.getBaseValue(), "처음 값은 속성 기본값");
        inst.setBaseValue(10);
        inst.setBaseValue(10);   // 같은 값이면 알리지 않는다
        assertEquals(1, dirty[0]);
        ResourceLocation a = ResourceLocation.parse("test:a"), b = ResourceLocation.parse("test:b"), c = ResourceLocation.parse("test:c");
        inst.addTransientModifier(new AttributeModifier(a, 5, AttributeModifier.Operation.ADD_VALUE));
        inst.addPermanentModifier(new AttributeModifier(b, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        inst.addTransientModifier(new AttributeModifier(c, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        assertEquals(3, dirty[0] - 1);
        assertEquals(27.0, inst.getValue(), 1e-9, "(10+5)=15 → 15+15*0.5=22.5 → ×1.2");
        assertEquals(3, inst.getModifiers().size());
        assertThrows(IllegalArgumentException.class, () -> inst.addTransientModifier(new AttributeModifier(a, 1, AttributeModifier.Operation.ADD_VALUE)));
        assertTrue(inst.removeModifier(c));
        assertFalse(inst.removeModifier(c));
        assertEquals(22.5, inst.getValue(), 1e-9);
        inst.setBaseValue(100);
        assertEquals(30.0, inst.getValue(), "방어는 30 으로 자른다");
        inst.removeModifiers();
        assertEquals(0, inst.getModifiers().size());
        assertEquals(30.0, inst.getValue());
    }
}
