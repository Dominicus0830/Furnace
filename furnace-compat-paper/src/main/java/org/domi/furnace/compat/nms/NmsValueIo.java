package org.domi.furnace.compat.nms;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * 1.21.6 의 저장 값 형식({@code ValueInput}·{@code ValueOutput}) 과 NBT 묶음 사이의 다리. 서버는 NBT 를 통째로 읽고 쓰므로 저장 메서드마다 이 다리로 한 번 바꾼다.
 */
public final class NmsValueIo {

    private NmsValueIo() {}

    /** 묶음 전체를 그대로 읽고 쓰는 코덱: 칸 이름을 미리 정하지 않고 있는 칸을 모두 옮긴다. */
    private static final MapCodec<CompoundTag> WHOLE = new MapCodec<>() {
        @Override
        public <T> Stream<T> keys(DynamicOps<T> ops) { return Stream.empty(); }

        @Override
        public <T> DataResult<CompoundTag> decode(DynamicOps<T> ops, MapLike<T> input) {
            CompoundTag out = new CompoundTag();
            input.entries().forEach(e -> ops.getStringValue(e.getFirst()).result().ifPresent(k -> out.put(k, ops.convertTo(NbtOps.INSTANCE, e.getSecond()))));
            return DataResult.success(out);
        }

        @Override
        public <T> RecordBuilder<T> encode(CompoundTag input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
            for (String k : input.getAllKeys()) prefix.add(k, NbtOps.INSTANCE.convertTo(ops, input.get(k)));
            return prefix;
        }
    };

    /** 이 읽개가 보는 묶음의 내용. */
    public static CompoundTag tag(ValueInput input) { return input.read(WHOLE).orElseGet(CompoundTag::new); }

    /** 묶음의 칸을 모두 쓰개에 넣는다. */
    public static void write(ValueOutput output, CompoundTag tag) {
        if (!tag.isEmpty()) output.store(WHOLE, tag);
    }

    public static ValueInput input(HolderLookup.Provider registries, CompoundTag tag) { return TagValueInput.create(new ProblemReporter.Collector(), registries, tag); }

    /** to 가 쓰는 값을 묶음으로 받는다. */
    public static CompoundTag collect(HolderLookup.Provider registries, java.util.function.Consumer<ValueOutput> to) {
        TagValueOutput out = TagValueOutput.createWithContext(new ProblemReporter.Collector(), registries);
        to.accept(out);
        return out.buildResult();
    }
}
