package net.minecraft.world;

/**
 * 바닐라 이름 붙은 난수 순서 저장소(Mojang 이름, T-203). Furnace 는 /random 의 순서를 서버 안에 두고 이 객체로 비추지 않는다 —
 * 레벨이 이것을 들고 다니는 모양(플러그인이 만든 레벨에 넘기기)만 있다. Paper 와 같은 상위({@code SavedData})와 같은 비공개 필드 넷을 가져,
 * 나머지 멤버(get·reset·save …)는 생성기가 Paper 몸통으로 합친다(그 몸통은 이 필드들을 읽는다).
 */
public class RandomSequences extends net.minecraft.world.level.saveddata.SavedData {

    private final long worldSeed;
    private int salt;
    private boolean includeWorldSeed = true;
    private boolean includeSequenceId = true;
    // Paper 는 Object2ObjectOpenHashMap — 값 형식(RandomSequence)은 껍데기라 지운 형식으로 둔다(서술자는 Map 그대로)
    private final java.util.Map<net.minecraft.resources.ResourceLocation, Object> sequences = new it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap<>();

    public RandomSequences(long worldSeed) { this.worldSeed = worldSeed; }

    /** 만들 때 받은 월드 시드. */
    public long worldSeed() { return worldSeed; }
}
