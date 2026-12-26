package net.minecraft.nbt;

/**
 * NBT 읽기 한도(Mojang 이름, 바닐라 1.20.1 모양). 바이트만 세고, 넘으면 바닐라와 같은 문구의 RuntimeException. 깊이는 {@link TagType#load} 의 인자로 센다.
 * ProtocolLib StructureCache 는 {@code getNBTReadLimiterClass()} 로 이 클래스를 이름으로 찾는다(PR #399 검토 R1). 패킷 청크 NBT 읽기는 compat NbtWire 가 따로 한다.
 */
public class NbtAccounter {

    /** 바닐라: 한도 없이 읽는다(세지도 않는다). */
    public static final NbtAccounter UNLIMITED = new NbtAccounter(0L) {
        @Override
        public void accountBytes(long bytes) {}
    };

    private final long quota;
    private long usage;

    public NbtAccounter(long quota) { this.quota = quota; }

    public void accountBytes(long bytes) {
        usage += bytes;
        if (usage > quota) {
            throw new RuntimeException("Tried to read NBT tag that was too big; tried to allocate: " + usage + "bytes where max allowed: " + quota);
        }
    }

    public long getUsage() { return usage; }
}
