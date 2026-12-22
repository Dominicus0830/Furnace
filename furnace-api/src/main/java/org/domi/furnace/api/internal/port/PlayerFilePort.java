// 플러그인이 NMS 로 접속하지 않은 플레이어의 저장 파일을 다루는 손 다리(docs/compat/offline-players-2026-12-22.md). 호환 계층이 PortBridges 로 얻는다.
package org.domi.furnace.api.internal.port;

import java.util.UUID;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 플레이어 저장 파일 다리(Paper {@code PlayerDataStorage}). Paper 는 접속·퇴장·플러그인이 한 스레드라 "접속하지 않은 것을 보고 → 읽고 → 고치고 → 쓴다"
 * 사이에 그 플레이어가 들어오지 못한다. Furnace 는 접속 처리가 다른 스레드이므로 그 사이를 <b>자리</b>({@link Hold})로 지킨다: 자리가 잡힌 동안
 * 그 플레이어의 접속은 (스레드를 세우지 않고) 기다렸다가 파일을 다시 읽는다. 자리는 플러그인 코드 구간(호환 계층의 주 스레드 표시)이 끝날 때 놓는다.
 */
public interface PlayerFilePort {

    /** 잡은 자리. 여러 번 놓아도 된다. 아무 스레드. */
    interface Hold {
        void release();
    }

    /** 저장 파일이 있는 폴더(world/playerdata). */
    java.io.File playerDir();

    /**
     * "그 플레이어는 접속하지 않았다"를 플러그인에게 보여 주기 전에 부른다. 접속하지 않았으면 보는 자리(여럿이 함께 잡는다 — 접속만 막는다)를,
     * 접속해 들어오는 중이면 끝나기를 잠깐 기다린 뒤 null(부른 쪽이 접속자 목록을 다시 본다)을 돌려준다.
     */
    Hold watch(UUID id);

    /** {@link #watch(UUID)} 의 이름 판(대소문자 무시). */
    Hold watchName(String name);

    /**
     * 파일을 고칠 자리: 한 번에 한 구간만 잡는다(다른 구간이 쥐었으면 기다린다). 같은 owner 가 다시 부르면 같은 자리를 돌려준다.
     * @throws IllegalStateException 제때 못 잡았다(다른 플러그인 스레드가 오래 쥐었거나 그 플레이어가 들어오는 중) — 옛 내용으로 덮지 않게 파일을 건드리지 않는다
     */
    Hold edit(UUID id, Object owner);

    /**
     * 플러그인이 만든 창들의 자리: 쥔 동안 다른 스레드의 플러그인 창 클릭·닫기와 접속 이벤트가 돌지 않는다(Paper 에서는 모두 한 스레드의 다른 구간이다).
     * 잡은 스레드가 놓아야 한다. 한도 안에 못 잡으면 null — 자리 없이 그대로 진행한다.
     */
    Hold windows();

    /**
     * 파일의 NBT 전체(없거나 읽지 못하면 null — 읽지 못한 까닭은 서버가 경고로 남긴다). 막 나간 플레이어의 퇴장 저장이 남아 있으면 그것이 쓰인 뒤에 읽는다.
     * @throws IllegalStateException 퇴장 저장이 제때 끝나지 않았거나, 이 서버보다 새/옛 판으로 저장된 파일이다
     */
    NbtCompound read(UUID id);

    /** 지금 파일(없으면 null)을 edit 에 주고, 돌려받은 것을 쓴다(null 이면 쓰지 않는다). 저장 순서 번호를 받아 앞선 저장이 덮지 못한다. */
    void write(UUID id, java.util.function.UnaryOperator<NbtCompound> edit);

    /** 바닐라 {@code Entity.load} 의 엔티티 부분을 월드 밖 플레이어에 입힌다: 자리·방향·차원·불·태그·영속 데이터. */
    void loadEntity(Player detached, NbtCompound root);

    /**
     * 바닐라 {@code Player#readAdditionalSaveData} 의 칸 아닌 부분을 입힌다(속성·체력·효과·허기·경험치·레시피 책·어깨 등).
     * 게임 모드는 {@link #loadGameTypes} 가 따로 읽는다(Paper 와 같다).
     */
    void loadAdditional(Player detached, NbtCompound root);

    /** CraftPlayer {@code readExtraData}: 처음·마지막 접속 시각과 죽음 경험치(bukkit 묶음)를 입힌다. */
    void loadExtraData(Player player, NbtCompound root);

    /** 바닐라 {@code ServerPlayer#loadGameTypes}: 저장된 게임 모드(force-gamemode 면 서버 기본값). */
    void loadGameTypes(Player detached, NbtCompound root);

    /** 바닐라 {@code setLevel}: 월드 밖 플레이어가 속한 차원만 바꾼다. */
    void setDimension(Player detached, String dimension);

    /** 저장 꼴의 칸들(접속 때 읽는 것과 같은 해석). inventory 는 바닐라 인벤토리 번호 41칸, enderChest 는 27칸. */
    record Items(ItemStack[] inventory, ItemStack[] enderChest, int selected) {}

    Items readItems(NbtCompound root);

    /** 월드 밖 플레이어의 저장 꼴 전부(bukkit·Paper 묶음은 빼고) — 칸은 items 의 것. 접속한 플레이어의 저장과 같은 모양이다. */
    NbtCompound save(Player detached, Items items);

    /**
     * CraftPlayer {@code setExtraData} 의 두 묶음(bukkit·Paper)을 만들어 준다: 처음·마지막 접속 시각, 마지막 이름, 죽음 경험치.
     * 접속한 적 없는 객체는 {@code Paper.LastLogin} 을 넣지 않는다(파일의 값이 남는다).
     */
    NbtCompound extraData(Player player);
}
