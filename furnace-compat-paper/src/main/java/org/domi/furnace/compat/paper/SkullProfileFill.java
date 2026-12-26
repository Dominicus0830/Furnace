// 머리 아이템의 스킨 자동 채우기(Paper SPIGOT-6558). 이름·UUID 만 있는 머리가 인벤토리 칸에 쓰이면 비동기로 프로필(스킨)을 찾아,
// 그 칸이 아직 그 프로필을 들고 있을 때만 채운 프로필로 바꾼다.
//
// Paper 는 CraftMetaSkull#applyToItem(메타를 NMS 아이템에 적용할 때) 에서 텍스처가 없으면 PlayerProfile#update() 를 돌려 결과를 그 NMS 스택에 다시 쓴다 —
// 그 NMS 스택은 곧 인벤토리 칸에 들어가는 것이라 "머리가 칸에 들어간 뒤 스킨이 채워진다" 로 보인다. Furnace 의 ItemStack 은 불변이라 그 쓰기를 칸 하나를
// 소유 스레드에서 읽고-비교하고-쓰는 Inventory#update 로 한다(읽기와 쓰기 사이에 다른 쓰기가 끼지 않는다, 칸이 그새 바뀌었으면 건드리지 않는다).
// 인벤토리에 붙지 않은 평범한 ItemStack 은 Paper 도 채우지 않는다(NMS 로 옮겨지지 않으므로).
package org.domi.furnace.compat.paper;

import com.destroystokyo.paper.profile.CraftPlayerProfile;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;

public final class SkullProfileFill {

    /** 머리 아이템 태그의 주인 이름. */
    private static final String SKULL_OWNER = "SkullOwner";

    private static final System.Logger LOG = System.getLogger("FurnaceCompat");

    private SkullProfileFill() {}

    /**
     * 이 스택이 막 칸에 **쓰였다**(쓰기가 성공한 뒤에 부른다). 채울 것이 있으면 비동기로 채우기를 시작한다(기다리지 않는다).
     * 이 메서드는 예외를 던지지 않는다 — 이상한 프로필(이름 16자 초과·속성 과다 등)이나 조회 풀 문제가 칸 쓰기를 망치면 안 된다.
     */
    public static void afterWrite(Inventory handle, int index, ItemStack written) {
        try {
            ProfileValue original = incomplete(written);
            if (original == null) return;
            CraftPlayerProfile lookup = lookupProfile(original);
            lookup.update().whenComplete((filled, error) -> {
                try {
                    if (error != null || filled == null) {
                        LOG.log(System.Logger.Level.DEBUG, "skull profile lookup failed", error);
                        return;
                    }
                    ProfileValue found = ((CraftPlayerProfile) filled).buildValue();
                    if (found.equals(original)) return;   // 못 찾음(404·429·네트워크) — 칸을 다시 쓰지 않는다
                    handle.update(index, cur -> replaceIfStillTheSame(cur, original, found)).whenComplete((changed, e) -> {
                        if (e == null) return;
                        // 칸이 사라짐·접속 끊김·범위 밖은 채울 곳이 없는 것이라 조용히, 그 밖의 예외는 버그일 수 있어 드러낸다
                        boolean expected = e instanceof IllegalStateException || e instanceof IndexOutOfBoundsException
                                || e.getCause() instanceof IllegalStateException || e.getCause() instanceof IndexOutOfBoundsException;
                        LOG.log(expected ? System.Logger.Level.DEBUG : System.Logger.Level.WARNING, "skull profile fill dropped", e);
                    });
                } catch (RuntimeException e) {
                    LOG.log(System.Logger.Level.WARNING, "skull profile fill failed", e);
                }
            });
        } catch (RuntimeException e) {   // 이상한 프로필·조회 풀이 막혔거나 닫힘
            LOG.log(System.Logger.Level.DEBUG, "skull profile lookup not started", e);
        }
    }

    private static CraftPlayerProfile lookupProfile(ProfileValue value) {
        CraftPlayerProfile profile = new CraftPlayerProfile(value.id(), value.name());
        for (var p : value.properties()) profile.setProperty(p);
        return profile;
    }

    /** 이름이 적힌 주인이 있는데 UUID 나 스킨이 없으면 그 프로필, 아니면 null(바닐라 SkullBlockEntity.updateGameprofile 의 조건 — 이름이 없으면 묻지 않는다). */
    static ProfileValue incomplete(ItemStack stack) {
        if (stack == null || stack.isEmpty() || MetaKind.of(stack.type()) != MetaKind.SKULL) return null;
        ProfileValue p = profile(stack);
        if (p == null || p.name() == null || p.name().isEmpty()) return null;
        boolean complete = p.id() != null && p.properties().stream().anyMatch(q -> q.getName().equals("textures"));
        return complete ? null : p;
    }

    /** 칸의 지금 값이 여전히 original 프로필을 든 머리일 때만 채운 프로필로 바꾼 스택, 아니면 null(그대로 둔다). */
    static ItemStack replaceIfStillTheSame(ItemStack current, ProfileValue original, ProfileValue found) {
        if (current == null || current.isEmpty() || MetaKind.of(current.type()) != MetaKind.SKULL) return null;
        if (!original.equals(profile(current))) return null;
        return current.editTag(t -> t.putCompound(SKULL_OWNER, found.toNbt()));
    }

    /** 묶음으로 적힌 주인. 이름 글자만 적힌 것은 서버가 칸 쓰기에서 채운다(바닐라 PlayerHeadItem). */
    private static ProfileValue profile(ItemStack stack) {
        if (!stack.tag().present()) return null;
        return stack.tag().nbt().get(SKULL_OWNER) instanceof NbtCompound owner ? ProfileValue.fromNbt(owner) : null;
    }
}
