/*
 * This file is licensed under the MIT License (MIT).
 *
 * Copyright (c) 2014 Daniel Ennis <http://aikar.co>
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package co.aikar.timings;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Paper API {@code Timing} 그대로: 플러그인이 자기 코드의 시간을 잴 때 쓰는 칸. 시간 측정이 꺼져 있으면 모두 아무 일도 하지 않는다. */
public interface Timing extends AutoCloseable {
    /** 주 스레드에서만 재기 시작한다. 다른 스레드에서는 아무 일도 하지 않는다. */
    @NotNull
    Timing startTiming();

    /** 재기를 멈추고 걸린 시간을 더한다. */
    void stopTiming();

    /** {@link #startTiming()} 과 같다(주 스레드가 아니면 무시). */
    @NotNull
    Timing startTimingIfSync();

    /** {@link #stopTiming()} 과 같다(주 스레드가 아니면 무시). */
    void stopTimingIfSync();

    /** @deprecated 아무 일도 하지 않는다. */
    @Deprecated
    void abort();

    /** 안에서 쓰는 실제 칸. 재지 않는 칸이면 null. */
    @Nullable
    TimingHandler getTimingHandler();

    @Override
    void close();
}
