// SPDX-License-Identifier: GPL-3.0-only
// org.domi.furnace.server.mem.HugePages 의 네이티브 쪽. 자바 힙이 어디 있는지 알려 주고 리눅스 madvise(2) 를 부른다. 다른 운영체제에서는 못 한다고만 답한다.
#include <jni.h>
#include <stdint.h>
#ifdef __linux__
#include <errno.h>
#include <sys/mman.h>
#endif

#define FN(name) Java_org_domi_furnace_server_mem_HugePages_##name

/* 지금 그 배열이 놓인 주소. 붙잡자마자 놓으므로 배열은 뒤에 옮겨질 수 있다 — 힙 영역을 찾는 데만 쓴다. */
JNIEXPORT jlong JNICALL FN(address0)(JNIEnv *env, jclass cls, jbyteArray a) {
    (void)cls;
    void *p = (*env)->GetPrimitiveArrayCritical(env, a, 0);
    if (!p) return 0;
    (*env)->ReleasePrimitiveArrayCritical(env, a, p, JNI_ABORT);
    return (jlong)(intptr_t)p;
}

/* 성공이면 0, 아니면 errno. 리눅스가 아니면 -1. */
JNIEXPORT jint JNICALL FN(advise0)(JNIEnv *env, jclass cls, jlong addr, jlong len, jint advice) {
    (void)env; (void)cls;
#ifdef __linux__
    return madvise((void *)(intptr_t)addr, (size_t)len, advice) == 0 ? 0 : errno;
#else
    (void)addr; (void)len; (void)advice;
    return -1;
#endif
}
