// 구조물 템플릿 API(불만 표 43번). Furnace.server().structures() 로 얻는다.
// 바닐라 구조물 NBT(.nbt, 구조물 블록이 쓰고 읽는 그 파일)로 영역을 저장하고 다시 놓고, /locate 처럼 가까운 구조물을 찾는다.
//  템플릿 저장소는 월드 폴더 하나당 하나다. 오버월드·네더·엔드·추가 월드가 같은 저장소를 쓴다(바닐라 StructureTemplateManager 와 같다).
//    찾는 순서는 메모리 저장소, 월드 generated/&lt;네임스페이스&gt;/structures/, 켜진 데이터 팩의 data/&lt;네임스페이스&gt;/structure/, 내장(minecraft) 순이다.
//    구조물 블록이 저장한 템플릿도 같은 저장소에 들어간다.
//  놓기·저장은 영역의 청크가 모두 한 region 에 올라와 있어야 한다. 아직 안 올라온 청크는 먼저 불러오려 하지만(청크 티켓을 걸어 두면 확실하다),
//    올라오지 못하면 아무것도 바꾸지 않고 NOT_LOADED 로 끝난다.
//  놓기는 /place template 와 같은 경로라 BlockPlace 같은 플레이어 이벤트는 거치지 않는다.
package org.domi.furnace.api.structure;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

public interface Structures {

    /** 구조물 블록이 한 번에 저장하는 한 변 최대 칸. */
    int MAX_SAVE_SIZE = 48;

    // ------------------------------------------------------------------ 템플릿 저장소

    /** 이 월드에서 읽을 수 있는 템플릿 이름(월드 generated/ + 켜진 데이터 팩, 정렬·중복 없음). 아직 파일로 안 쓴 메모리 템플릿은 빠진다. 파일 입출력이 있으니 region 스레드 밖에서. */
    List<String> templates(World world);

    /** 그 이름의 템플릿을 읽을 수 있는가(메모리 포함). 처음 읽으면 파일을 읽으므로 입출력이 있다. */
    boolean hasTemplate(World world, String id);

    /** 템플릿 요약. 없으면 empty. */
    Optional<StructureTemplateInfo> templateInfo(World world, String id);

    /** 템플릿을 바닐라 구조물 NBT(DataVersion 포함, 구조물 블록이 저장하는 모양)로 낸다. 없으면 empty. */
    Optional<NbtCompound> exportTemplate(World world, String id);

    /** {@link #exportTemplate} 를 gzip 으로 묶은 .nbt 파일 내용. */
    Optional<byte[]> exportTemplateFile(World world, String id);

    /**
     * 바닐라 구조물 NBT 로 템플릿을 정의한다(같은 이름이 있으면 갈아 끼운다). 옛 DataVersion 은 서버의 구조물 데이터 픽서를 거친다
     * (픽서가 못 다루는 버전은 경고 후 그대로 읽는다). toDisk 면 generated/ 에도 쓴다.
     *
     * @throws IllegalArgumentException 이름이 올바르지 않거나 NBT 가 구조물 템플릿 모양이 아니다
     * @return toDisk 로 파일 쓰기에 성공했거나 toDisk 가 거짓이면 true, 파일 쓰기만 실패했으면 false(메모리에는 들어 있다)
     */
    boolean importTemplate(World world, String id, NbtCompound nbt, boolean toDisk);

    /** {@link #importTemplate} 의 .nbt 파일(gzip) 버전. 압축이나 NBT 를 못 읽으면 IllegalArgumentException 을 던진다. */
    boolean importTemplateFile(World world, String id, byte[] gzipNbt, boolean toDisk);

    /**
     * 월드 generated/ 의 파일과 메모리 저장소의 덮어쓴 템플릿을 지운다. 데이터 팩·내장 템플릿은 못 지운다. 같은 이름이 거기 있으면 그것이 다시 읽힌다.
     * 파일을 지웠거나, 데이터 팩·내장에 없는 메모리 전용 템플릿을 지웠으면 true(처음 읽어 메모리에 올라온 데이터 팩·내장 템플릿만 있으면 false).
     */
    boolean deleteTemplate(World world, String id);

    // ------------------------------------------------------------------ 놓기·저장

    /**
     * 템플릿을 origin(템플릿 원점 = 최소 x·y·z 모서리, 회전·대칭은 이 점 둘레)에 놓는다. 영역의 청크를 먼저 불러오고, 그 청크를 가진 region
     * 스레드에서 /place template 와 같은 배치기(프로세서·물 처리·블록 엔티티 NBT·엔티티·모양 갱신)로 놓는다.
     */
    CompletableFuture<PlaceResult> place(World world, String id, BlockPos origin, PlaceOptions options);

    default CompletableFuture<PlaceResult> place(World world, String id, BlockPos origin) { return place(world, id, origin, PlaceOptions.DEFAULT); }

    /**
     * 월드의 정육면체 영역(min 에서 min+size-1 까지)을 id 라는 템플릿으로 저장한다(구조물 블록의 저장 모드와 같은 경로로,
     * 구조물 빈 칸은 빼고 블록 엔티티 NBT 를 함께 담는다). 영역의 청크를 먼저 불러오고 그 region 스레드에서 읽는다.
     * size 는 각 축 1..{@link #MAX_SAVE_SIZE}.
     */
    CompletableFuture<SaveResult> save(World world, String id, BlockPos min, int sizeX, int sizeY, int sizeZ, SaveOptions options);

    default CompletableFuture<SaveResult> save(World world, String id, BlockPos min, int sizeX, int sizeY, int sizeZ) {
        return save(world, id, min, sizeX, sizeY, sizeZ, SaveOptions.DEFAULT);
    }

    // ------------------------------------------------------------------ 떼어 낸 템플릿(Bukkit StructureManager·Structure)

    /** 빈 템플릿(바닐라 new StructureTemplate() — 크기 0, 팔레트 없음). 저장소에 넣지 않는다. */
    default Template newTemplate() { throw new UnsupportedOperationException("newTemplate"); }

    /** 바닐라 readStructure: 구조물 NBT 를 읽는다(옛 DataVersion 은 데이터 픽서). 저장소에 넣지 않는다. 읽을 수 없으면 IllegalArgumentException. */
    default Template readTemplate(NbtCompound nbt) { throw new UnsupportedOperationException("readTemplate"); }

    /** 저장소(바닐라 structureRepository)에 올라와 있는 템플릿 전부(없음을 기억한 이름은 빠진다). */
    default java.util.Map<String, Template> registeredTemplates(World world) { throw new UnsupportedOperationException("registeredTemplates"); }

    /** 저장소에 올라와 있는 그 이름의 템플릿(파일은 읽지 않는다). */
    default Optional<Template> registeredTemplate(World world, String id) { throw new UnsupportedOperationException("registeredTemplate"); }

    /**
     * Paper CraftStructureManager#loadStructure(key, register): 저장소 → 월드 generated → 데이터 팩·내장 순으로 찾는다(저장소의 "없음" 기억은 무시하고 파일을 다시 본다).
     * register 면 찾은 결과(없음도)를 저장소에 둔다.
     */
    default Optional<Template> loadTemplate(World world, String id, boolean register) { throw new UnsupportedOperationException("loadTemplate"); }

    /** 저장소에 template 객체 그대로 둔다(뒤의 fill 이 저장소에도 보인다). 앞에 있던 템플릿. */
    default Optional<Template> registerTemplate(World world, String id, Template template) { throw new UnsupportedOperationException("registerTemplate"); }

    /** 저장소에서 뺀다(파일은 그대로). 앞에 있던 템플릿. */
    default Optional<Template> unregisterTemplate(World world, String id) { throw new UnsupportedOperationException("unregisterTemplate"); }

    /** 바닐라 StructureTemplateManager#save: 저장소의 템플릿을 generated/ 에 쓴다. 저장소에 없거나 쓰기 실패면 false. */
    default boolean saveTemplate(World world, String id) { throw new UnsupportedOperationException("saveTemplate"); }

    /** 바닐라 createAndValidatePathToGeneratedStructure(id, ".nbt"). 올바르지 않은 경로면 IllegalArgumentException. */
    default java.nio.file.Path templateFile(World world, String id) { throw new UnsupportedOperationException("templateFile"); }

    /**
     * 바닐라 fillFromWorld(구조물 빈 칸 제외)로 template 을 제자리에서 채운다 — 지금 스레드에서 곧바로. 영역(min 에서 min+size-1)의 청크가 모두 올라와 있고
     * 한 region 에 있어야 하며, 지금 스레드가 그 region 의 소유 스레드여야 한다(전역 스레드의 빌림 구간이면 빌린다).
     * 크기는 각 축 1 이상(아니면 IllegalArgumentException). 청크가 안 올라왔거나 여러 region 이면 IllegalStateException, 소유 스레드가 아니면 ThreadOwnershipException.
     */
    default void fillTemplateNow(Template template, World world, BlockPos min, int sizeX, int sizeY, int sizeZ, boolean includeEntities) {
        throw new UnsupportedOperationException("fillTemplateNow");
    }

    /**
     * Paper CraftStructure#place: template 을 origin 에 지금 스레드에서 곧바로 놓는다(flag 2, 완전성 프로세서는 늘 걸리고 random 이 팔레트·완전성·상자 전리품 시드를 모두 정한다).
     * options.seed 는 쓰지 않는다. 스레드·청크 조건은 {@link #fillTemplateNow} 와 같다(가장자리 모양 갱신이 읽는 바깥 한 칸의 청크 포함).
     * 팔레트 번호가 범위 밖이면 IllegalArgumentException. 놓았으면 true(템플릿이 비었으면 false).
     */
    default boolean placeTemplateNow(Template template, World world, BlockPos origin, PlaceOptions options, java.util.Random random) {
        return placeTemplateNow(template, world, origin, options, random, null);
    }

    /**
     * {@link #placeTemplateNow(Template, World, BlockPos, PlaceOptions, java.util.Random)} 에 변형기(null 이면 없음)를 건다. 변형기가 있으면
     * 원점 청크 둘레 ±2 청크도 올라와 있어야 한다(변형기가 받는 영역).
     */
    default boolean placeTemplateNow(Template template, World world, BlockPos origin, PlaceOptions options, java.util.Random random, TemplateTransform transform) {
        throw new UnsupportedOperationException("placeTemplateNow");
    }

    /**
     * Paper CraftStructure#place(LimitedRegion …): 생성 중인 영역(청크 생성 훅·장식이 받은 DecorationRegion)에 지금 곧바로 놓는다. 그 영역이 쓸 수 있는 칸에만 놓인다.
     * 이 서버가 만든 영역이 아니면 IllegalArgumentException, 닫힌 영역이면 IllegalStateException.
     */
    default boolean placeTemplateInto(Template template, org.domi.furnace.api.worldgen.DecorationRegion region, BlockPos origin, PlaceOptions options,
                                      java.util.Random random, TemplateTransform transform) {
        throw new UnsupportedOperationException("placeTemplateInto");
    }

    // ------------------------------------------------------------------ 찾기

    /** 이 서버가 아는 구조물 종류(minecraft:village_plains …, 정렬). */
    List<String> structureIds();

    /**
     * /locate structure 와 같은 찾기로, from 에서 가장 가까운 구조물 시작점을 찾는다.
     *
     * <p>structures 의 원소는 구조물 id(minecraft:village_plains) 또는 태그('#minecraft:village')다.
     * radius 는 청크 단위 탐색 반경이며 1..100 이다(/locate 와 같은 100 이 최대).
     * <p>틱 스레드 밖에서 계산해 결과를 알려 준다. 이 월드의 생성기가 구조물을 만들지 않거나(평지 …) 반경 안에 없으면 empty 다.
     * 모르는 구조물 id 는 IllegalArgumentException 을 던진다.
     * <p>청크를 만들거나 불러오지 않는다.
     */
    CompletableFuture<Optional<StructureLocation>> locate(World world, Collection<String> structures, BlockPos from, int radius);

    default CompletableFuture<Optional<StructureLocation>> locate(World world, String structure, BlockPos from) {
        return locate(world, List.of(structure), from, 100);
    }
}
