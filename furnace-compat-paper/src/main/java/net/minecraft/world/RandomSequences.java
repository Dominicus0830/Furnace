package net.minecraft.world;

/**
 * 바닐라 이름 붙은 난수 순서 저장소(Mojang 이름, T-203). Furnace 는 /random 의 순서를 서버 안에 두고 이 객체로 비추지 않는다 —
 * 레벨이 이것을 들고 다니는 모양(플러그인이 만든 레벨에 넘기기)만 있다. Paper 와 같은 상위({@code SavedData})와 같은 비공개 필드 둘을 가져,
 * 나머지 멤버(get·load)는 생성기가 Paper 몸통으로 합친다(그 몸통은 이 필드들을 읽는다).
 */
public class RandomSequences extends net.minecraft.world.level.saveddata.SavedData {

    private final long seed;
    private final java.util.Map<net.minecraft.resources.ResourceLocation, RandomSequence> sequences = new it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap<>();

    public RandomSequences(long seed) { this.seed = seed; }

    @Override
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag nbt) {
        sequences.forEach((id, sequence) -> nbt.put(id.toString(), RandomSequence.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, sequence).result().orElseThrow()));
        return nbt;
    }
}
