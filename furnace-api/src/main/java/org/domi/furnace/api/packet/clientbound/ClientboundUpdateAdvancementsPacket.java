// 발전 과제 갱신: 더한 과제(added, 항목은 {id, parent, display, requirements, sends_telemetry_event} 구조체), 뺀 과제 id, 진행도.
// reset 이면 클라이언트가 기존 목록을 비운다. showAdvancements 면 새로 이룬 과제를 알림 창으로 띄운다. 같은 id·기준 이름 두 번은 보낼 때 코덱이 거절한다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundUpdateAdvancementsPacket(boolean reset, List<PacketStruct> added, List<String> removed, List<Progress> progress,
        boolean showAdvancements)
        implements ClientboundPacket, FieldBacked {

    /** 기준 하나의 진행. obtained 는 달성 시각(epoch ms), 없으면 아직 못 했다. */
    public record Criterion(String name, Optional<Long> obtained) {
        public Criterion {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(obtained, "obtained");
        }
    }

    /** 과제 하나의 진행도. */
    public record Progress(String id, List<Criterion> criteria) {
        public Progress {
            Objects.requireNonNull(id, "id");
            criteria = List.copyOf(criteria);
        }
    }

    public ClientboundUpdateAdvancementsPacket {
        added = List.copyOf(added);
        removed = List.copyOf(removed);
        progress = List.copyOf(progress);
    }

    @Override
    public PacketType<ClientboundUpdateAdvancementsPacket> type() { return PacketTypes.Clientbound.UPDATE_ADVANCEMENTS; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> prog = new ArrayList<>();
        for (Progress p : progress) {
            List<PacketStruct> cs = new ArrayList<>();
            for (Criterion c : p.criteria()) {
                var m = new LinkedHashMap<String, Object>();
                m.put("name", c.name());
                m.put("obtained", c.obtained());
                cs.add(PacketStruct.of(m));
            }
            var m = new LinkedHashMap<String, Object>();
            m.put("id", p.id());
            m.put("criteria", cs);
            prog.add(PacketStruct.of(m));
        }
        return PacketStruct.of().with("reset", reset).with("added", added).with("removed", removed).with("progress", prog).with("show_advancements", showAdvancements);
    }

    @SuppressWarnings("unchecked")
    public static ClientboundUpdateAdvancementsPacket of(PacketStruct f) {
        List<Progress> prog = new ArrayList<>();
        for (Object o : (List<?>) f.get("progress")) {
            PacketStruct p = (PacketStruct) o;
            List<Criterion> cs = new ArrayList<>();
            for (Object c : (List<?>) p.get("criteria")) {
                PacketStruct s = (PacketStruct) c;
                cs.add(new Criterion((String) s.get("name"), (Optional<Long>) s.get("obtained")));
            }
            prog.add(new Progress((String) p.get("id"), cs));
        }
        return new ClientboundUpdateAdvancementsPacket((Boolean) f.get("reset"), (List<PacketStruct>) f.get("added"), (List<String>) f.get("removed"), prog,
                (Boolean) f.get("show_advancements"));
    }
}
