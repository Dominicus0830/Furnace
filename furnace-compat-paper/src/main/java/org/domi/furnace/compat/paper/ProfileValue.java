package org.domi.furnace.compat.paper;

import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;

/**
 * 머리 블록·아이템이 저장하는 프로필(SkullOwner)의 값. 이름·UUID 는 비어 있을 수 있고(null), 속성은 순서가 있다.
 * 1.20.1 의 저장 꼴은 바닐라 {@code NbtUtils.writeGameProfile} 의 {@code {Name?, Id?: int[4], Properties?: {이름: [{Value, Signature?}]}}} 이다.
 */
public record ProfileValue(UUID id, String name, List<ProfileProperty> properties) {

    public ProfileValue {
        properties = List.copyOf(properties);
    }

    /** 서버가 준 속성 목록(공개 API 형)을 Paper 속성으로. */
    public static List<ProfileProperty> fromApi(List<org.domi.furnace.api.entity.ProfileProperty> props) {
        List<ProfileProperty> out = new ArrayList<>(props.size());
        for (var p : props) out.add(new ProfileProperty(p.name(), p.value(), p.signature()));
        return out;
    }

    /** 속성을 공개 API 형으로. */
    public List<org.domi.furnace.api.entity.ProfileProperty> apiProperties() {
        List<org.domi.furnace.api.entity.ProfileProperty> out = new ArrayList<>(properties.size());
        for (ProfileProperty p : properties) out.add(new org.domi.furnace.api.entity.ProfileProperty(p.getName(), p.getValue(), p.getSignature()));
        return out;
    }

    /** SkullOwner 묶음 → 프로필. 이름도 UUID 도 없거나 UUID 글자가 틀렸으면 null(바닐라 readGameProfile). */
    public static ProfileValue fromNbt(NbtCompound c) {
        String name = c.get("Name") instanceof String s ? s : null;
        UUID id = null;
        if (c.get("Id") instanceof int[] a && a.length == 4) {
            id = new UUID((long) a[0] << 32 | a[1] & 0xFFFFFFFFL, (long) a[2] << 32 | a[3] & 0xFFFFFFFFL);
        } else if (c.get("Id") instanceof String s) {   // Spigot: 옛 글자 UUID 도 받는다
            try {
                id = UUID.fromString(s);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        if (id == null && (name == null || name.isBlank())) return null;
        List<ProfileProperty> props = new ArrayList<>();
        if (c.get("Properties") instanceof NbtCompound all) {
            for (String key : all.keys()) {
                for (Object o : all.getList(key).values()) {
                    if (o instanceof NbtCompound p) props.add(new ProfileProperty(key, p.getString("Value"), p.get("Signature") instanceof String sig ? sig : null));
                }
            }
        }
        return new ProfileValue(id, name, props);
    }

    /** 프로필 → SkullOwner 묶음. 빈 이름·없는 UUID·빈 속성은 적지 않는다. */
    public NbtCompound toNbt() {
        NbtCompound c = new NbtCompound();
        if (name != null && !name.isEmpty()) c.putString("Name", name);
        if (id != null) {
            long m = id.getMostSignificantBits(), l = id.getLeastSignificantBits();
            c.putIntArray("Id", new int[] {(int) (m >> 32), (int) m, (int) (l >> 32), (int) l});
        }
        if (properties.isEmpty()) return c;
        NbtCompound all = new NbtCompound();
        for (ProfileProperty p : properties) {
            NbtCompound e = new NbtCompound().putString("Value", p.getValue());
            if (p.getSignature() != null) e.putString("Signature", p.getSignature());
            NbtList list = all.contains(p.getName()) ? all.getList(p.getName()) : new NbtList();
            all.putList(p.getName(), list.add(e));
        }
        return c.putCompound("Properties", all);
    }
}
