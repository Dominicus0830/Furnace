package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SculkChargeParticleOptions;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.core.particles.ShriekParticleOption;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.SpellParticleOption;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.particle.Particle;

/**
 * 입자 shim(엔티티 데이터 칸 particle·particles). 내장 레지스트리 {@code minecraft:particle_type} 은 {@link ParticleTypes} 초기화가 차례로 채우고,
 * 그 순서가 서버 내장 목록(바닐라 reports/registries.json)과 같은지 처음 꺼낼 때 본다. 값은 Furnace {@link Particle} 과 성분 그대로 바꾼다
 * (스택은 바닐라처럼 새 객체 — 서버 값과 나누지 않는다). 진동 입자는 위치 원천 shim 이 없어 두 방향 모두 UnsupportedNmsCall.
 */
public final class NmsParticles {

    private NmsParticles() {}

    private static final NmsMappedRegistry<ParticleType<?>> REGISTRY = new NmsMappedRegistry<>(Registries.PARTICLE_TYPE);

    static {
        // 처음 읽을 때 ParticleTypes 를 초기화시켜(상수마다 register) 서버 목록과 견준다 — BuiltInRegistries 필드는 그 전에 생긴다
        REGISTRY.fillUntil(r -> check());
    }
    private static volatile boolean checked;

    /** ParticleTypes 초기화가 상수마다 부른다(바닐라 Registry.register). */
    public static <T extends ParticleType<?>> T register(String name, T type) {
        REGISTRY.add(ResourceLocation.withDefaultNamespace(name), type);
        return type;
    }

    /** 내장 입자 종류 레지스트리. 처음 꺼낼 때 상수를 다 등록시키고 번호 순서가 서버 목록과 같은지 본다(다르면 조용히 틀린 번호를 주지 않는다). */
    public static Registry<ParticleType<?>> registry() { return REGISTRY; }

    /** 상수를 다 등록시키고 번호 순서가 서버 목록과 같은지 본다. 클래스 초기화 도중(마지막 상수가 아직 없다)이면 false. */
    private static boolean check() {
        if (checked) return true;
        if (ParticleTypes.BLOCK_CRUMBLE == null) return false;
        synchronized (NmsParticles.class) {
            if (checked) return true;
            List<String> have = new java.util.ArrayList<>();
            REGISTRY.listElements().forEach(h -> have.add(h.key().location().toString()));
            List<String> want = Furnace.server().gameRegistries().builtIn("minecraft:particle_type");
            if (!have.equals(want)) throw new IllegalStateException("minecraft:particle_type differs from the server list: " + have + " vs " + want);
            checked = true;
        }
        return true;
    }

    /**
     * 옵션 있는 종류의 코덱: 옵션 클래스의 정적 메서드 {@code method(ParticleType)} 이나 상수 {@code field}(바닐라도 종류마다 이 둘 가운데 하나를 준다).
     * 몸통은 전체 껍데기에만 있다 — 얇은 호환 모듈에서는 UnsupportedNmsCall.
     */
    @SuppressWarnings("unchecked")
    public static <C> C optionCodec(ParticleType<?> type, Class<?> options, String method, String field) {
        try {
            for (var m : options.getMethods()) {
                if (m.getName().equals(method) && m.getParameterCount() == 1 && m.getParameterTypes()[0] == ParticleType.class) return (C) m.invoke(null, type);
            }
            return (C) options.getField(field).get(null);
        } catch (NoSuchFieldException e) {
            throw new UnsupportedNmsCall("ParticleType#" + method + "(" + options.getSimpleName() + ")", "particle codecs come with the full shells only - convert through the Furnace particle value instead");
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 종류 → "minecraft:…" 이름. 등록되지 않은 종류(플러그인이 만든 하위 클래스)면 IllegalArgumentException(바닐라 레지스트리 코덱과 같다). */
    public static String name(ParticleType<?> type, String at) {
        ResourceLocation l = registry().getKey(type);
        if (l == null) throw new IllegalArgumentException(at + ": can't find id for '" + type + "' in registry minecraft:particle_type");
        return l.toString();
    }

    /** shim 입자 → Furnace 입자. */
    public static Particle toApi(ParticleOptions p, String at) {
        if (p == null) throw new NullPointerException(at + ": null particle");
        String type = name(p.getType(), at);
        return switch (p) {
            case SimpleParticleType s -> Particle.of(type);
            case BlockParticleOption b -> Particle.block(type, EntityDataBridge.blockData(b.getState(), at));
            case DustParticleOptions d -> Particle.dust(d.furnaceColor(), d.getScale());
            case DustColorTransitionOptions d -> Particle.dustTransition(d.furnaceFromColor(), d.furnaceToColor(), d.getScale());
            case ColorParticleOption c -> new Particle.Color(type, c.furnaceColor());
            case SpellParticleOption s -> new Particle.Spell(type, s.color, s.getPower());
            case PowerParticleOption w -> new Particle.Power(type, w.getPower());
            case ItemParticleOption i -> new Particle.Item(i.getItem().furnaceValue());
            case SculkChargeParticleOptions s -> new Particle.SculkCharge(s.roll());
            case ShriekParticleOption s -> new Particle.Shriek(s.getDelay());
            case TrailParticleOption t -> new Particle.Trail(t.target().x, t.target().y, t.target().z, t.color(), t.duration());
            default -> throw new UnsupportedNmsCall(at, "the " + type + " particle cannot be converted to Furnace yet (" + p.getClass().getName() + ")");
        };
    }

    /** Furnace 입자 → shim 입자. 옵션 없는 종류는 바닐라처럼 종류 상수 그 자체다. */
    @SuppressWarnings("unchecked")
    public static ParticleOptions fromApi(Particle p, String at) {
        if (p == null) throw new NullPointerException(at + ": null particle");
        ParticleType<?> type = registry().getOptional(ResourceLocation.parse(p.type()))
                .orElseThrow(() -> new IllegalArgumentException(at + ": no " + p.type() + " in registry minecraft:particle_type"));
        return switch (p) {
            case Particle.Simple s -> {
                if (!(type instanceof SimpleParticleType simple)) throw new IllegalArgumentException(at + ": " + p.type() + " is a particle that needs options");
                yield simple;
            }
            case Particle.Block b -> new BlockParticleOption((ParticleType<BlockParticleOption>) type, SchemaPacketReverse.blockState(b.block(), at));
            case Particle.Dust d -> new DustParticleOptions(rgb(d.red(), d.green(), d.blue()), d.scale());
            case Particle.DustTransition d -> new DustColorTransitionOptions(rgb(d.fromRed(), d.fromGreen(), d.fromBlue()),
                    rgb(d.toRed(), d.toGreen(), d.toBlue()), d.scale());
            case Particle.Color c -> ColorParticleOption.create((ParticleType<ColorParticleOption>) type, c.argb());
            case Particle.Spell s -> SpellParticleOption.create((ParticleType<SpellParticleOption>) type, s.color(), s.power());
            case Particle.Power w -> PowerParticleOption.create((ParticleType<PowerParticleOption>) type, w.power());
            case Particle.Item i -> new ItemParticleOption((ParticleType<ItemParticleOption>) type,
                    (net.minecraft.world.item.ItemStack) SchemaPacketReverse.itemStack(i.item(), at));
            case Particle.SculkCharge s -> new SculkChargeParticleOptions(s.roll());
            case Particle.Shriek s -> new ShriekParticleOption(s.delay());
            case Particle.Trail t -> new TrailParticleOption(
                    new net.minecraft.world.phys.Vec3(t.targetX(), t.targetY(), t.targetZ()), t.color(), t.duration());
            case Particle.Vibration v -> throw new UnsupportedNmsCall(at, "vibration particles need position sources, which the shim does not have yet");
        };
    }

    /** 0~1 실수 셋 → 0xRRGGBB. 반올림이라 정수에서 온 값은 그대로 돌아온다. */
    private static int rgb(float r, float g, float b) { return channel(r) << 16 | channel(g) << 8 | channel(b); }

    private static int channel(float v) { return Math.clamp(Math.round(v * 255.0F), 0, 255); }
}
