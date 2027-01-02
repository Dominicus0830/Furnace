// 보낼 입자 하나의 종류와 옵션(바닐라 ParticleOptions). 종류마다 옵션 모양이 정해져 있고, 맞지 않으면 IllegalArgumentException 을 던진다.
package org.domi.furnace.api.world;

import java.util.Objects;
import java.util.Set;
import org.domi.furnace.api.item.ItemStack;

/**
 * 입자 종류(minecraft:flame)와 그 종류가 받는 옵션. 옵션이 없는 종류는 {@link #of(String)}, 나머지는 각 record 로 만든다.
 * 키는 1.21.3 particle_type 레지스트리 이름이다(모르는 이름은 보낼 때 IllegalArgumentException).
 */
public sealed interface ParticleEffect {

    /** "minecraft:..." 입자 종류 키. */
    String type();

    /** 블록 상태를 받는 종류(BlockParticleOption). */
    Set<String> BLOCK_TYPES = Set.of("minecraft:block", "minecraft:block_marker", "minecraft:falling_dust", "minecraft:dust_pillar",
            "minecraft:block_crumble");

    /** 옵션을 받는 종류 전부(이 밖의 종류는 옵션이 없다). */
    Set<String> WITH_OPTIONS = Set.of("minecraft:block", "minecraft:block_marker", "minecraft:falling_dust", "minecraft:dust_pillar",
            "minecraft:dust", "minecraft:dust_color_transition", "minecraft:entity_effect", "minecraft:item", "minecraft:vibration",
            "minecraft:sculk_charge", "minecraft:shriek", "minecraft:block_crumble", "minecraft:trail", "minecraft:flash",
            "minecraft:effect", "minecraft:instant_effect", "minecraft:dragon_breath");

    private static String key(String type) {
        Objects.requireNonNull(type, "type");
        return type.indexOf(':') < 0 ? "minecraft:" + type : type;
    }

    /** 옵션이 없는 종류(flame·smoke·heart …). 옵션이 필요한 종류면 IllegalArgumentException. */
    static ParticleEffect of(String type) { return new Simple(type); }

    record Simple(String type) implements ParticleEffect {
        public Simple {
            type = key(type);
            if (WITH_OPTIONS.contains(type)) throw new IllegalArgumentException(type + " needs options");
        }
    }

    /** block·block_marker·falling_dust·dust_pillar 의 옵션인 블록 상태. */
    record BlockState(String type, BlockData block) implements ParticleEffect {
        public BlockState {
            type = key(type);
            Objects.requireNonNull(block, "block");
            if (!BLOCK_TYPES.contains(type)) throw new IllegalArgumentException(type + " does not take a block state");
        }
    }

    /** dust 의 색(0xRRGGBB)과 크기. 크기는 바닐라처럼 0.01~4 로 죈다. */
    record Dust(int rgb, float size) implements ParticleEffect {
        public Dust { rgb &= 0xFFFFFF; }
        @Override public String type() { return "minecraft:dust"; }
    }

    /** dust_color_transition 의 시작색·끝색(0xRRGGBB)과 크기. */
    record DustTransition(int fromRgb, int toRgb, float size) implements ParticleEffect {
        public DustTransition { fromRgb &= 0xFFFFFF; toRgb &= 0xFFFFFF; }
        @Override public String type() { return "minecraft:dust_color_transition"; }
    }

    /** entity_effect·flash 의 알파 포함 색(0xAARRGGBB). */
    record ColorEffect(String type, int argb) implements ParticleEffect {
        public ColorEffect {
            type = key(type);
            if (!type.equals("minecraft:entity_effect") && !type.equals("minecraft:flash")) throw new IllegalArgumentException(type + " does not take a color");
        }
        public ColorEffect(int argb) { this("minecraft:entity_effect", argb); }
    }

    /** effect·instant_effect 의 색(0xRRGGBB)과 세기(바닐라 기본 1). */
    record Spell(String type, int rgb, float power) implements ParticleEffect {
        public Spell {
            type = key(type);
            if (!type.equals("minecraft:effect") && !type.equals("minecraft:instant_effect")) throw new IllegalArgumentException(type + " does not take a color and a power");
        }
    }

    /** dragon_breath 의 세기(바닐라 기본 1). */
    record Power(String type, float power) implements ParticleEffect {
        public Power {
            type = key(type);
            if (!type.equals("minecraft:dragon_breath")) throw new IllegalArgumentException(type + " does not take a power");
        }
    }

    /** item 의 아이템. 빈 칸이면 IllegalArgumentException 을 던진다(바닐라와 같다). */
    record Item(ItemStack item) implements ParticleEffect {
        public Item {
            Objects.requireNonNull(item, "item");
            if (item.isEmpty()) throw new IllegalArgumentException("an item particle cannot be made from an empty item");
        }
        @Override public String type() { return "minecraft:item"; }
    }

    /** sculk_charge 의 회전(라디안). */
    record SculkCharge(float roll) implements ParticleEffect {
        @Override public String type() { return "minecraft:sculk_charge"; }
    }

    /** shriek 의 나타나기까지 지연 틱. */
    record Shriek(int delay) implements ParticleEffect {
        @Override public String type() { return "minecraft:shriek"; }
    }

    /** trail 입자가 향하는 곳과 색(0xRRGGBB), 날아가는 틱(1 이상). */
    record Trail(double x, double y, double z, int rgb, int duration) implements ParticleEffect {
        public Trail {
            rgb &= 0xFFFFFF;
            if (duration < 1) throw new IllegalArgumentException("trail duration must be positive: " + duration);
        }
        @Override public String type() { return "minecraft:trail"; }
    }

    /**
     * vibration 의 진동이 날아갈 곳과 도착까지 틱. 곳은 블록 칸이나 엔티티다(엔티티 번호와 눈높이 보정).
     * 출발점은 입자를 내는 좌표다.
     */
    record Vibration(BlockPos block, int entityId, float entityYOffset, int arrivalTicks) implements ParticleEffect {
        public static Vibration toBlock(BlockPos block, int arrivalTicks) { return new Vibration(Objects.requireNonNull(block, "block"), -1, 0.0F, arrivalTicks); }
        public static Vibration toEntity(int entityId, float yOffset, int arrivalTicks) { return new Vibration(null, entityId, yOffset, arrivalTicks); }
        @Override public String type() { return "minecraft:vibration"; }
    }
}
