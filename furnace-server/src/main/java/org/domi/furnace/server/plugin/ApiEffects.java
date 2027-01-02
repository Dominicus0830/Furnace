// 플러그인 API 의 소리·입자 값 → 서버 패킷. WorldHandle(주변에 보내기)·PlayerHandle(한 사람에게)이 같이 쓴다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.audience.Sound;
import org.domi.furnace.api.world.ParticleEffect;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.net.protocol.play.SoundEntity;
import org.domi.furnace.server.net.protocol.play.SoundPacket;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ItemRegistry;

public final class ApiEffects {

    private ApiEffects() {}

    static String soundKey(String key) { return key.indexOf(':') < 0 ? "minecraft:" + key : key; }

    /** 레지스트리에 있는 소리면 번호(참조 형식), 아니면 -1(이름을 직접 싣는다) — ChunkLevel.playSeededSound 와 같다. */
    private static int soundId(String key) {
        Integer id = ItemContext.installed() ? ItemContext.id("minecraft:sound_event", key) : null;
        return id == null ? -1 : id;
    }

    public static SoundPacket soundAt(Sound s, double x, double y, double z, long seed) {
        String key = soundKey(s.key());
        return new SoundPacket(soundId(key), key, s.source().ordinal(), x, y, z, s.volume(), s.pitch(), seed);
    }

    static SoundEntity soundOn(Sound s, int entityId, long seed) {
        String key = soundKey(s.key());
        return new SoundEntity(soundId(key), key, s.source().ordinal(), entityId, s.volume(), s.pitch(), seed);
    }

    /** SoundEvent.getRange(volume): 바닐라 소리는 모두 가변 거리 — 크기 1 이하 16칸, 넘으면 16×크기. */
    static double range(float volume) { return volume > 1.0F ? 16.0 * volume : 16.0; }

    /** API 입자 값 → 와이어 옵션. 모르는 종류·블록·아이템이면 IllegalArgumentException. */
    static ParticleOptions particle(ParticleEffect e, BlockRegistry blocks, ItemRegistry items) {
        java.util.Objects.requireNonNull(e, "particle");
        if (!ParticleOptions.Registry.has(e.type())) throw new IllegalArgumentException("unknown particle type: " + e.type());
        return switch (e) {
            case ParticleEffect.Simple s -> new ParticleOptions.Simple(s.type());
            case ParticleEffect.BlockState b -> new ParticleOptions.Block(b.type(), ApiConvert.stateId(b.block(), blocks));
            case ParticleEffect.Dust d -> new ParticleOptions.Dust(d.rgb() & 0xFFFFFF, d.size());
            case ParticleEffect.DustTransition d -> new ParticleOptions.DustTransition(d.fromRgb() & 0xFFFFFF, d.toRgb() & 0xFFFFFF, d.size());
            case ParticleEffect.ColorEffect c -> new ParticleOptions.Color(c.type(), c.argb());
            case ParticleEffect.Spell c -> new ParticleOptions.Spell(c.type(), c.rgb(), c.power());
            case ParticleEffect.Power c -> new ParticleOptions.Power(c.type(), c.power());
            case ParticleEffect.Item i -> new ParticleOptions.Item(ApiConvert.item(i.item(), items));
            case ParticleEffect.SculkCharge c -> new ParticleOptions.SculkCharge(c.roll());
            case ParticleEffect.Shriek s -> new ParticleOptions.Shriek(s.delay());
            case ParticleEffect.Trail t -> new ParticleOptions.Trail(t.x(), t.y(), t.z(), t.rgb(), t.duration());
            case ParticleEffect.Vibration v -> v.block() != null
                    ? ParticleOptions.Vibration.toBlock(v.block().x(), v.block().y(), v.block().z(), v.arrivalTicks())
                    : ParticleOptions.Vibration.toEntity(v.entityId(), v.entityYOffset(), v.arrivalTicks());
        };
    }

    /** API 입자(엔티티 데이터·폭발 패킷 꼴) → 와이어 옵션. 모르는 종류·블록·아이템이면 IllegalArgumentException. */
    public static ParticleOptions particleOf(org.domi.furnace.api.particle.Particle p, BlockRegistry blocks, ItemRegistry items) {
        java.util.Objects.requireNonNull(p, "particle");
        if (!ParticleOptions.Registry.has(p.type())) throw new IllegalArgumentException("unknown particle type: " + p.type());
        return switch (p) {
            case org.domi.furnace.api.particle.Particle.Simple s -> new ParticleOptions.Simple(s.type());
            case org.domi.furnace.api.particle.Particle.Block bl -> new ParticleOptions.Block(bl.type(), ApiConvert.stateId(bl.block(), blocks));
            case org.domi.furnace.api.particle.Particle.Dust d -> new ParticleOptions.Dust(d.red(), d.green(), d.blue(), d.scale());
            case org.domi.furnace.api.particle.Particle.DustTransition d ->
                    new ParticleOptions.DustTransition(d.fromRed(), d.fromGreen(), d.fromBlue(), d.toRed(), d.toGreen(), d.toBlue(), d.scale());
            case org.domi.furnace.api.particle.Particle.Color c -> new ParticleOptions.Color(c.type(), c.argb());
            case org.domi.furnace.api.particle.Particle.Spell c -> new ParticleOptions.Spell(c.type(), c.color(), c.power());
            case org.domi.furnace.api.particle.Particle.Power c -> new ParticleOptions.Power(c.type(), c.power());
            case org.domi.furnace.api.particle.Particle.Item i -> new ParticleOptions.Item(ApiConvert.item(i.item(), items));
            case org.domi.furnace.api.particle.Particle.Trail t -> new ParticleOptions.Trail(t.targetX(), t.targetY(), t.targetZ(), t.color(), t.duration());
            case org.domi.furnace.api.particle.Particle.SculkCharge s -> new ParticleOptions.SculkCharge(s.roll());
            case org.domi.furnace.api.particle.Particle.Shriek s -> new ParticleOptions.Shriek(s.delay());
            case org.domi.furnace.api.particle.Particle.Vibration v -> switch (v.destination()) {
                case org.domi.furnace.api.particle.Particle.Vibration.BlockDestination bd ->
                        ParticleOptions.Vibration.toBlock(bd.pos().x(), bd.pos().y(), bd.pos().z(), v.arrivalTicks());
                case org.domi.furnace.api.particle.Particle.Vibration.EntityDestination ed ->
                        ParticleOptions.Vibration.toEntity(ed.entityId(), ed.yOffset(), v.arrivalTicks());
            };
        };
    }
}
