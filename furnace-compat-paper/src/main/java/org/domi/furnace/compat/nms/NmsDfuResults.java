package org.domi.furnace.compat.nms;

import com.mojang.serialization.DataResult;
import java.util.function.Function;

/** DataFixerUpper 6.0.8 결과 풀기. DFU 타입을 직접 쓰므로 부를 때만 올라간다. */
final class NmsDfuResults {
    private NmsDfuResults() {}

    /** 성공 값. 오류면(일부 값이 있어도) 문구로 만든 예외를 던진다. */
    static <T, X extends RuntimeException> T orThrow(DataResult<T> result, Function<String, X> onError) {
        var error = result.error();
        if (error.isPresent()) throw onError.apply(error.get().message());
        return result.result().orElseThrow();
    }
}
