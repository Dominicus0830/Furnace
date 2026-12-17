// 디버그 표본(틱 시간 그래프). 표본 종류는 바닐라 RemoteDebugSampleType 이름이다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Arrays;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundDebugSamplePacket(long[] sample, Type sampleType) implements ClientboundPacket, FieldBacked {

    /** 바닐라 RemoteDebugSampleType. */
    public enum Type { TICK_TIME }

    public ClientboundDebugSamplePacket {
        sample = Objects.requireNonNull(sample, "sample").clone();
        Objects.requireNonNull(sampleType, "sampleType");
    }

    @Override
    public long[] sample() { return sample.clone(); }

    @Override
    public boolean equals(Object o) { return o instanceof ClientboundDebugSamplePacket p && sampleType == p.sampleType && Arrays.equals(sample, p.sample); }

    @Override
    public int hashCode() { return 31 * Arrays.hashCode(sample) + sampleType.hashCode(); }

    @Override
    public String toString() { return "ClientboundDebugSamplePacket[sample=" + Arrays.toString(sample) + ", sampleType=" + sampleType + "]"; }

    @Override
    public PacketType<ClientboundDebugSamplePacket> type() { return PacketTypes.Clientbound.DEBUG_SAMPLE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("sample", sample).with("debug_sample_type", sampleType.name()); }

    public static ClientboundDebugSamplePacket of(PacketStruct f) { return new ClientboundDebugSamplePacket((long[]) f.get("sample"), Type.valueOf((String) f.get("debug_sample_type"))); }
}
