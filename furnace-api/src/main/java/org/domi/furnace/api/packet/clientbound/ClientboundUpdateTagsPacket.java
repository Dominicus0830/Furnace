// 서버 태그 전체(레지스트리별 태그와 그 항목의 레지스트리 번호). 같은 레지스트리·이름 두 번, 클라이언트에 없는 레지스트리는 보낼 때 코덱이 거절한다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundUpdateTagsPacket(List<RegistryTags> registries) implements ClientboundPacket, FieldBacked {

    /** 태그 하나: 이름과 항목(그 레지스트리 안의 번호). */
    public record Tag(String name, List<Integer> entries) {
        public Tag {
            Objects.requireNonNull(name, "name");
            entries = List.copyOf(entries);
        }
    }

    /** 한 레지스트리(예: minecraft:block)의 태그들. */
    public record RegistryTags(String registry, List<Tag> tags) {
        public RegistryTags {
            Objects.requireNonNull(registry, "registry");
            tags = List.copyOf(tags);
        }
    }

    public ClientboundUpdateTagsPacket { registries = List.copyOf(Objects.requireNonNull(registries, "registries")); }

    @Override
    public PacketType<ClientboundUpdateTagsPacket> type() { return PacketTypes.Clientbound.UPDATE_TAGS; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> regs = new ArrayList<>();
        for (RegistryTags r : registries) {
            List<PacketStruct> tags = new ArrayList<>();
            for (Tag t : r.tags()) {
                var m = new LinkedHashMap<String, Object>();
                m.put("name", t.name());
                m.put("entries", t.entries().stream().mapToInt(Integer::intValue).toArray());
                tags.add(PacketStruct.of(m));
            }
            var m = new LinkedHashMap<String, Object>();
            m.put("registry", r.registry());
            m.put("tags", tags);
            regs.add(PacketStruct.of(m));
        }
        return PacketStruct.of().with("tags", regs);
    }

    public static ClientboundUpdateTagsPacket of(PacketStruct f) {
        List<RegistryTags> regs = new ArrayList<>();
        for (Object o : (List<?>) f.get("tags")) {
            PacketStruct r = (PacketStruct) o;
            List<Tag> tags = new ArrayList<>();
            for (Object t : (List<?>) r.get("tags")) {
                PacketStruct s = (PacketStruct) t;
                List<Integer> e = new ArrayList<>();
                for (int i : (int[]) s.get("entries")) e.add(i);
                tags.add(new Tag((String) s.get("name"), e));
            }
            regs.add(new RegistryTags((String) r.get("registry"), tags));
        }
        return new ClientboundUpdateTagsPacket(regs);
    }
}
