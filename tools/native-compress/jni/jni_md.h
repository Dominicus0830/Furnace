/* JDK 의 jni.h 가 부르는 플랫폼 정의. 어느 운영체제용이든 한 기계에서 빌드하려고 여섯 대상에 맞는 값만 적는다. */
#ifndef FURNACE_JNI_MD_H
#define FURNACE_JNI_MD_H
#ifdef _WIN32
#define JNIEXPORT __declspec(dllexport)
#define JNIIMPORT __declspec(dllimport)
#define JNICALL __stdcall
#else
#define JNIEXPORT __attribute__((visibility("default")))
#define JNIIMPORT __attribute__((visibility("default")))
#define JNICALL
#endif
typedef int jint;
typedef long long jlong;
typedef signed char jbyte;
#endif
