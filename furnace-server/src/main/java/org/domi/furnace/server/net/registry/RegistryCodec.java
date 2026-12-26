// 게임 시작 패킷(login)에 통째로 싣는 동기화 레지스트리 NBT(바닐라 RegistrySynchronization.NETWORK_CODEC):
// {레지스트리: {type, value: [{name, id, element}...]}}. 1.20.1 클라이언트는 아는 팩을 묻지 않으므로 바닐라 항목도 내용까지 보낸다.
package org.domi.furnace.server.net.registry;

import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort({"net.minecraft.core.RegistrySynchronization", "net.minecraft.core.RegistryCodecs"})
public final class RegistryCodec {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    /** RegistrySynchronization.NETWORKABLE_REGISTRIES(넣은 순서). */
    public static final List<String> NETWORKABLE = List.of("minecraft:worldgen/biome", "minecraft:chat_type", "minecraft:trim_pattern",
            "minecraft:trim_material", "minecraft:dimension_type", "minecraft:damage_type");

    private RegistryCodec() {}

    /** 세트 전체. 내용을 모르는 항목(바닐라 데이터를 읽지 못한 환경)은 빈 element 로 두고 오류를 남긴다. */
    static NbtCompound encode(RegistrySet set) {
        NbtCompound root = new NbtCompound();
        int missing = 0;
        for (String registry : NETWORKABLE) {
            NbtList value = new NbtList(NbtIo.TAG_COMPOUND);
            List<String> entries = set.entries(registry);
            for (int i = 0; i < entries.size(); i++) {
                String entry = entries.get(i);
                NbtCompound element = set.fullData(registry, entry);
                if (element == null) missing++;
                NbtCompound e = new NbtCompound();
                e.putString("name", entry);
                e.putInt("id", i);
                e.putCompound("element", element == null ? new NbtCompound() : element);
                value.add(e);
            }
            NbtCompound r = new NbtCompound();
            r.putString("type", registry);
            r.putList("value", value);
            root.putCompound(registry, r);
        }
        if (missing > 0) log.error(Lang.t("registry.codec.missing", missing));
        return root;
    }
}
