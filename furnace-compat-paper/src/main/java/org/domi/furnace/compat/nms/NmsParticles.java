package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SculkChargeParticleOptions;
import net.minecraft.core.particles.ShriekParticleOption;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.particle.Particle;

/**
 * 입자 shim(엔티티 데이터 칸 particle). 내장 레지스트리 {@code minecraft:particle_type} 은 {@link ParticleTypes} 초기화가 차례로 채우고,
 * 그 순서가 서버 내장 목록(바닐라 reports/registries.json)과 같은지 처음 꺼낼 때 본다. 값은 Furnace {@link Particle} 과 성분 그대로 바꾼다
 * (색 벡터·스택은 바닐라처럼 새 객체 — 서버 값과 나누지 않는다). 진동 입자는 위치 원천 shim 이 없어 두 방향 모두 UnsupportedNmsCall.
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
        REGISTRY.add(new ResourceLocation(name), type);
        return type;
    }

    /** 내장 입자 종류 레지스트리. 처음 꺼낼 때 상수를 다 등록시키고 번호 순서가 서버 목록과 같은지 본다(다르면 조용히 틀린 번호를 주지 않는다). */
    public static Registry<ParticleType<?>> registry() { return REGISTRY; }

    /** 상수를 다 등록시키고 번호 순서가 서버 목록과 같은지 본다. 클래스 초기화 도중(마지막 상수가 아직 없다)이면 false. */
    private static boolean check() {
        if (checked) return true;
        if (ParticleTypes.EGG_CRACK == null) return false;
        synchronized (NmsParticles.class) {
            if (checked) return true;
            List<String> have = new java.util.ArrayList<>();
            REGISTRY.holders().forEach(h -> have.add(h.key().location().toString()));
            List<String> want = Furnace.server().gameRegistries().builtIn("minecraft:particle_type");
            if (!have.equals(want)) throw new IllegalStateException("minecraft:particle_type differs from the server list: " + have + " vs " + want);
            checked = true;
        }
        return true;
    }

    /**
     * 옵션 있는 종류의 코덱: 옵션 클래스의 정적 메서드 {@code codec(ParticleType)} 이나 상수 {@code CODEC}(바닐라도 종류마다 이 둘 가운데 하나를 준다).
     * 몸통은 전체 껍데기에만 있다 — 얇은 호환 모듈에서는 UnsupportedNmsCall.
     */
    @SuppressWarnings("unchecked")
    public static <C> C optionCodec(ParticleType<?> type, Class<?> options) {
        try {
            for (var m : options.getMethods()) {
                if (m.getName().equals("codec") && m.getParameterCount() == 1 && m.getParameterTypes()[0] == ParticleType.class) return (C) m.invoke(null, type);
            }
            return (C) options.getField("CODEC").get(null);
        } catch (NoSuchFieldException e) {
            throw new UnsupportedNmsCall("ParticleType#codec(" + options.getSimpleName() + ")", "particle codecs come with the full shells only - convert through the Furnace particle value");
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
            case DustParticleOptions d -> new Particle.Dust(d.getColor().x, d.getColor().y, d.getColor().z, d.getScale());
            case DustColorTransitionOptions d -> new Particle.DustTransition(d.getFromColor().x, d.getFromColor().y, d.getFromColor().z,
                    d.getToColor().x, d.getToColor().y, d.getToColor().z, d.getScale());
            case ItemParticleOption i -> new Particle.Item(i.getItem().furnaceValue());
            case SculkChargeParticleOptions s -> new Particle.SculkCharge(s.roll());
            case ShriekParticleOption s -> new Particle.Shriek(s.getDelay());
            case net.minecraft.core.particles.VibrationParticleOption v -> vibration(v, at);
            default -> throw new UnsupportedNmsCall(at, "the " + type + " particle cannot be converted to Furnace yet (" + p.getClass().getName() + ")");
        };
    }

    /** Furnace 입자 → shim 입자. 옵션 없는 종류는 바닐라처럼 종류 상수 그 자체다. */
    @SuppressWarnings("unchecked")
    public static ParticleOptions fromApi(Particle p, String at) {
        if (p == null) throw new NullPointerException(at + ": null particle");
        ParticleType<?> type = registry().getOptional(new ResourceLocation(p.type()))
                .orElseThrow(() -> new IllegalArgumentException(at + ": no " + p.type() + " in registry minecraft:particle_type"));
        return switch (p) {
            case Particle.Simple s -> {
                if (!(type instanceof SimpleParticleType simple)) throw new IllegalArgumentException(at + ": " + p.type() + " is a particle that needs options");
                yield simple;
            }
            case Particle.Block b -> new BlockParticleOption((ParticleType<BlockParticleOption>) type, SchemaPacketReverse.blockState(b.block(), at));
            case Particle.Dust d -> new DustParticleOptions(new org.joml.Vector3f(d.red(), d.green(), d.blue()), d.scale());
            case Particle.DustTransition d -> new DustColorTransitionOptions(new org.joml.Vector3f(d.fromRed(), d.fromGreen(), d.fromBlue()),
                    new org.joml.Vector3f(d.toRed(), d.toGreen(), d.toBlue()), d.scale());
            case Particle.Color c -> (SimpleParticleType) type;   // 1.20.1 의 색은 입자 값이 아니라 칸·패킷의 다른 자리로 간다
            case Particle.Item i -> new ItemParticleOption((ParticleType<ItemParticleOption>) type,
                    (net.minecraft.world.item.ItemStack) SchemaPacketReverse.itemStack(i.item(), at));
            case Particle.SculkCharge s -> new SculkChargeParticleOptions(s.roll());
            case Particle.Shriek s -> new ShriekParticleOption(s.delay());
            case Particle.Vibration v -> vibration(v);
        };
    }

    // 진동의 목적지는 종류마다 공개 접근자가 달라(엔티티는 번호를 숨긴다) 바닐라 본문 바이트로 옮긴다: 종류 이름, 블록 칸이나 엔티티 번호·높이, 도착 틱.

    /** 진동 입자를 바꿀 수 있나 — 목적지 형식({@code PositionSource})의 몸통은 전체 껍데기에만 있다. */
    static boolean vibrations() { return Vibrations.READY; }

    private static final class Vibrations {
        static final boolean READY = ready();

        private static boolean ready() {
            try {
                vibration(Particle.Vibration.toEntity(0, 0, 0));
                return true;
            } catch (UnsupportedNmsCall thin) {
                return false;
            }
        }
    }

    private static Particle vibration(net.minecraft.core.particles.VibrationParticleOption v, String at) {
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        v.writeToNetwork(buf);
        String kind = buf.readResourceLocation().toString();
        switch (kind) {
            case "minecraft:block" -> {
                var pos = buf.readBlockPos();
                return Particle.Vibration.toBlock(new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ()), buf.readVarInt());
            }
            case "minecraft:entity" -> {
                int id = buf.readVarInt();
                float yOffset = buf.readFloat();
                return Particle.Vibration.toEntity(id, yOffset, buf.readVarInt());
            }
            default -> throw new IllegalArgumentException(at + ": unknown position source type " + kind);
        }
    }

    private static ParticleOptions vibration(Particle.Vibration v) {
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        switch (v.destination()) {
            case Particle.Vibration.BlockDestination b -> {
                buf.writeResourceLocation(new ResourceLocation("minecraft:block"));
                buf.writeBlockPos(new net.minecraft.core.BlockPos(b.pos().x(), b.pos().y(), b.pos().z()));
            }
            case Particle.Vibration.EntityDestination e -> {
                buf.writeResourceLocation(new ResourceLocation("minecraft:entity"));
                buf.writeVarInt(e.entityId());
                buf.writeFloat(e.yOffset());
            }
        }
        buf.writeVarInt(v.arrivalTicks());
        return net.minecraft.core.particles.VibrationParticleOption.DESERIALIZER.fromNetwork(net.minecraft.core.particles.ParticleTypes.VIBRATION, buf);
    }
}
