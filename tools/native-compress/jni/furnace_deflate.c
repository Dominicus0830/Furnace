// SPDX-License-Identifier: GPL-3.0-only
// org.domi.furnace.server.compress.NativeDeflate 의 네이티브 쪽. libdeflate 를 직접 버퍼 주소로 부르기만 한다.
// 자바 배열을 붙잡지 않으므로(GetPrimitiveArrayCritical 없음) 압축하는 동안 GC 를 막지 않는다. 범위 검사는 자바 쪽에서 한다.
#include <jni.h>
#include <stdint.h>
#include "libdeflate.h"

#define FN(name) Java_org_domi_furnace_server_compress_NativeDeflate_##name

JNIEXPORT jlong JNICALL FN(newCompressor)(JNIEnv *env, jclass cls, jint level) {
    (void)env; (void)cls;
    return (jlong)(intptr_t)libdeflate_alloc_compressor(level);
}

JNIEXPORT jlong JNICALL FN(newDecompressor)(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    return (jlong)(intptr_t)libdeflate_alloc_decompressor();
}

JNIEXPORT void JNICALL FN(free0)(JNIEnv *env, jclass cls, jlong c, jlong d) {
    (void)env; (void)cls;
    libdeflate_free_compressor((struct libdeflate_compressor *)(intptr_t)c);
    libdeflate_free_decompressor((struct libdeflate_decompressor *)(intptr_t)d);
}

/* 쓴 바이트 수. 나갈 자리가 모자라거나 주소를 못 얻으면 0. */
JNIEXPORT jint JNICALL FN(compress0)(JNIEnv *env, jclass cls, jlong handle, jobject in, jint inOff, jint inLen, jobject out, jint outCap) {
    (void)cls;
    const char *src = (*env)->GetDirectBufferAddress(env, in);
    char *dst = (*env)->GetDirectBufferAddress(env, out);
    if (!src || !dst) return 0;
    return (jint)libdeflate_zlib_compress((struct libdeflate_compressor *)(intptr_t)handle, src + inOff, (size_t)inLen, dst, (size_t)outCap);
}

/* 푼 바이트 수(첫 zlib 스트림만, 뒤에 남은 바이트는 무시). 실패는 음수: -LIBDEFLATE_INSUFFICIENT_SPACE = 나갈 자리 모자람, 그 밖은 깨짐. */
JNIEXPORT jint JNICALL FN(decompress0)(JNIEnv *env, jclass cls, jlong handle, jobject in, jint inLen, jobject out, jint outCap) {
    (void)cls;
    const char *src = (*env)->GetDirectBufferAddress(env, in);
    char *dst = (*env)->GetDirectBufferAddress(env, out);
    if (!src || !dst) return -1;
    size_t used = 0, made = 0;
    enum libdeflate_result r = libdeflate_zlib_decompress_ex((struct libdeflate_decompressor *)(intptr_t)handle,
            src, (size_t)inLen, dst, (size_t)outCap, &used, &made);
    return r == LIBDEFLATE_SUCCESS ? (jint)made : -(jint)r;
}
