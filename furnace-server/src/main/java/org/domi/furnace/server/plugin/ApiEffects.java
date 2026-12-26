// 플러그인 API 의 소리·입자 값 → 서버 패킷. WorldHandle(주변에 보내기)·PlayerHandle(한 사람에게)이 같이 쓴다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.audience.Sound;
import org.domi.furnace.api.world.ParticleEffect;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.LevelParticles;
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
            case ParticleEffect.Dust d -> new ParticleOptions.Dust(r(d.rgb()), g(d.rgb()), b(d.rgb()), d.size());
            case ParticleEffect.DustTransition d -> new ParticleOptions.DustTransition(r(d.fromRgb()), g(d.fromRgb()), b(d.fromRgb()),
                    r(d.toRgb()), g(d.toRgb()), b(d.toRgb()), d.size());
            case ParticleEffect.ColorEffect c -> new ParticleOptions.Color(c.argb());
            case ParticleEffect.Item i -> new ParticleOptions.Item(ApiConvert.item(i.item(), items));
            case ParticleEffect.SculkCharge c -> new ParticleOptions.SculkCharge(c.roll());
            case ParticleEffect.Shriek s -> new ParticleOptions.Shriek(s.delay());
            case ParticleEffect.Vibration v -> v.block() != null
                    ? ParticleOptions.Vibration.toBlock(v.block().x(), v.block().y(), v.block().z(), v.arrivalTicks())
                    : ParticleOptions.Vibration.toEntity(v.entityId(), v.entityYOffset(), v.arrivalTicks());
        };
    }

    /**
     * 입자 뿌리기 한 번 → 보낼 패킷들. 색 있는 entity_effect 는 1.20.1 에서 패킷 하나에 하나씩만 나간다(count 0, 색은 xDist·yDist·zDist, 속도 1).
     * 그때 흩뿌리기는 클라이언트 대신 서버가 한다(클라이언트처럼 정규 분포 × offset).
     */
    static java.util.List<LevelParticles> packets(ParticleEffect e, BlockRegistry blocks, ItemRegistry items, boolean force,
                                                  double x, double y, double z, int count, double ox, double oy, double oz, double speed) {
        ParticleOptions opts = particle(e, blocks, items);
        if (!(e instanceof ParticleEffect.ColorEffect c)) {
            return java.util.List.of(new LevelParticles(force, x, y, z, (float) ox, (float) oy, (float) oz, (float) speed, count, opts));
        }
        int n = Math.max(1, count);
        var rnd = java.util.concurrent.ThreadLocalRandom.current();
        java.util.List<LevelParticles> l = new java.util.ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double dx = count > 0 ? rnd.nextGaussian() * ox : 0, dy = count > 0 ? rnd.nextGaussian() * oy : 0, dz = count > 0 ? rnd.nextGaussian() * oz : 0;
            l.add(new LevelParticles(force, x + dx, y + dy, z + dz, r(c.argb()), g(c.argb()), b(c.argb()), 1.0F, 0, opts));
        }
        return l;
    }

    /** API 입자(엔티티 데이터·입자 패킷 꼴) → 와이어 옵션. 모르는 종류·블록·아이템이면 IllegalArgumentException. */
    public static ParticleOptions particleOf(org.domi.furnace.api.particle.Particle p, BlockRegistry blocks, ItemRegistry items) {
        java.util.Objects.requireNonNull(p, "particle");
        if (!ParticleOptions.Registry.has(p.type())) throw new IllegalArgumentException("unknown particle type: " + p.type());
        return switch (p) {
            case org.domi.furnace.api.particle.Particle.Simple s -> new ParticleOptions.Simple(s.type());
            case org.domi.furnace.api.particle.Particle.Block bl -> new ParticleOptions.Block(bl.type(), ApiConvert.stateId(bl.block(), blocks));
            case org.domi.furnace.api.particle.Particle.Dust d -> new ParticleOptions.Dust(d.red(), d.green(), d.blue(), d.scale());
            case org.domi.furnace.api.particle.Particle.DustTransition d ->
                    new ParticleOptions.DustTransition(d.fromRed(), d.fromGreen(), d.fromBlue(), d.toRed(), d.toGreen(), d.toBlue(), d.scale());
            case org.domi.furnace.api.particle.Particle.Color c -> throw new UnsupportedOperationException("particles do not carry a color in this Minecraft version");
            case org.domi.furnace.api.particle.Particle.Item i -> new ParticleOptions.Item(ApiConvert.item(i.item(), items));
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

    // Vector3f.fromRGB24 과 같은 나눗셈(0~255 → 0~1)
    private static float r(int rgb) { return ((rgb >> 16) & 0xFF) / 255.0F; }

    private static float g(int rgb) { return ((rgb >> 8) & 0xFF) / 255.0F; }

    private static float b(int rgb) { return (rgb & 0xFF) / 255.0F; }
}
