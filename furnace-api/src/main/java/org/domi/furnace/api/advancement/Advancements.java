// 발전 과제 읽기·진행 API — 바닐라 ServerAdvancementManager 의 데이터(데이터 팩) 와 플레이어별 진행(PlayerAdvancements).
package org.domi.furnace.api.advancement;

import java.time.Instant;
import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.text.Text;

/**
 * 발전 과제 목록·트리·진행. 과제는 id 문자열(minecraft:story/root)로 가리키며, 데이터 팩을 다시 읽으면 새 목록으로 바뀐다
 * (그 전에 얻은 id 는 새 목록에서 다시 찾는다). 진행을 바꾸는 메서드는 {@code /advancement grant|revoke} 와 같은 길(PlayerAdvancements.award·revoke)로 간다.
 */
public interface Advancements {

    /** 바닐라 AdvancementType — 선언 순서(task, challenge, goal)가 번호다. */
    enum Frame { TASK, CHALLENGE, GOAL }

    /**
     * 바닐라 DisplayInfo.
     *
     * @param name 바닐라 Advancement.decorateName — 「[제목]」 + 마우스를 올리면 제목·설명
     * @param background 배경 텍스처 id 또는 null
     */
    record Display(Text title, Text description, ItemStack icon, Frame frame, boolean showToast, boolean announceChat, boolean hidden,
                   float x, float y, String background, Text name) {}

    /**
     * 과제 정의.
     *
     * @param criteria 기준 이름(정의 맵 순서)
     * @param display 표시 정보, 없으면 null
     * @param name 바닐라 Advancement.name — 표시 정보가 없으면 id 글자
     * @param parent 부모 id 또는 null
     * @param requirements 달성 조건(묶음마다 하나 이상을 채워야 하는 기준 이름들)
     */
    record Info(String key, List<String> criteria, Display display, Text name, String parent, List<List<String>> requirements) {}

    /** 한 플레이어의 한 과제 진행(바닐라 AdvancementProgress + PlayerAdvancements.award·revoke). */
    interface Progress {
        boolean isDone();

        /** 기준을 달성시킨다(바닐라 PlayerAdvancements.award). 이미 달성했거나 없는 기준이면 false. */
        boolean award(String criterion);

        /** 기준 달성을 되돌린다(바닐라 PlayerAdvancements.revoke). 달성하지 않았거나 없는 기준이면 false. */
        boolean revoke(String criterion);

        /** 기준을 달성한 시각, 없는 기준이거나 달성 전이면 null. */
        Instant dateAwarded(String criterion);

        /** 남은 기준(바닐라 getRemainingCriteria 순서). */
        List<String> remainingCriteria();

        /** 달성한 기준(바닐라 getCompletedCriteria 순서). */
        List<String> awardedCriteria();

        /** 한 번에 뜬 진행 전체(NMS AdvancementProgress 보기용). */
        default Snapshot snapshot() { throw new UnsupportedOperationException("snapshot"); }
    }

    /**
     * 진행 한 장(바닐라 AdvancementProgress 의 criteria 맵 + requirements).
     *
     * @param criteria 기준 이름(진행 맵 순서)
     * @param obtained 같은 자리 기준의 달성 시각, 달성 전이면 null
     * @param requirements 요구사항 묶음(묶음마다 하나만 이루면 된다)
     */
    record Snapshot(List<String> criteria, List<Instant> obtained, List<List<String>> requirements) {}

    /** 모든 과제 id(불러온 순서). */
    List<String> keys();

    /** 과제 정의, 없으면 null. */
    Info get(String key);

    /** 자식 과제 id(트리에 없으면 빈 목록). */
    List<String> children(String key);

    /** 트리 뿌리 id, 과제가 트리에 없으면 null. */
    String root(String key);

    /**
     * 그 플레이어의 진행(바닐라 getOrStartProgress — 없으면 시작한다). 과제가 없거나 플레이어의 발전 과제가 아직 없으면(접속 전) null.
     */
    Progress progress(Player player, String key);

    /**
     * Paper UnsafeValues#loadAdvancement 의 서버 쪽: 과제 JSON 을 읽어 지금 과제 표·트리에 더하고, 월드 데이터 팩 폴더
     * "bukkit/data/&lt;이름공간&gt;/advancements/&lt;경로&gt;.json" 에 그 글을 쓴 뒤 접속한 플레이어마다 진행을 파일에서 다시 읽는다(저장하지 않고 — Paper 그대로).
     * 틀린 JSON 이면 com.google.gson.JsonSyntaxException, 과제 모양이 틀리면 com.google.gson.JsonParseException. 더했으면 true. 아무 스레드.
     */
    default boolean load(String key, String json) { throw new UnsupportedOperationException("load"); }

    /** Paper UnsafeValues#removeAdvancement: {@link #load} 가 쓴 파일만 지운다(지금 표에서는 빼지 않는다). 지웠으면 true. */
    default boolean deleteFile(String key) { throw new UnsupportedOperationException("deleteFile"); }
}
