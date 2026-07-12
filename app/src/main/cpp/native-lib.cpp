#include <jni.h>
#include <cstdlib>
#include <string>

#include "flips-core/libbps.h"
#include "flips-core/libips.h"
#include "flips-core/libups.h"

extern "C" JNIEXPORT jstring JNICALL
Java_com_megapredator360_floatingips_MainActivity_stringFromJNI(
        JNIEnv* env,
        jobject /* this */) {
    std::string hello = "Hello from C++";
    return env->NewStringUTF(hello.c_str());
}

namespace {

struct mem toMem(JNIEnv* env, jbyteArray array) {
    struct mem m = {nullptr, 0};
    if (array == nullptr) return m;
    m.len = (size_t)env->GetArrayLength(array);
    m.ptr = (uint8_t*)malloc(m.len ? m.len : 1);
    env->GetByteArrayRegion(array, 0, (jsize)m.len, (jbyte*)m.ptr);
    return m;
}

jbyteArray toJavaArray(JNIEnv* env, struct mem m) {
    jbyteArray result = env->NewByteArray((jsize)m.len);
    env->SetByteArrayRegion(result, 0, (jsize)m.len, (const jbyte*)m.ptr);
    return result;
}

void throwPatchException(JNIEnv* env, const char* message) {
    jclass cls = env->FindClass("java/lang/RuntimeException");
    env->ThrowNew(cls, message);
}

} // namespace

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_megapredator360_floatingips_NativeBridge_applyBpsPatch(
        JNIEnv* env, jclass, jbyteArray patchArr, jbyteArray inputArr) {
    struct mem patch = toMem(env, patchArr);
    struct mem input = toMem(env, inputArr);
    struct mem out = {nullptr, 0};

    enum bpserror err = bps_apply(patch, input, &out, nullptr, false);
    free(patch.ptr);
    free(input.ptr);

    if (err != bps_ok) {
        throwPatchException(env, "bps_apply failed");
        return nullptr;
    }
    jbyteArray result = toJavaArray(env, out);
    bps_free(out);
    return result;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_megapredator360_floatingips_NativeBridge_createBpsPatch(
        JNIEnv* env, jclass, jbyteArray sourceArr, jbyteArray targetArr) {
    struct mem source = toMem(env, sourceArr);
    struct mem target = toMem(env, targetArr);
    struct mem metadata = {nullptr, 0};
    struct mem patch = {nullptr, 0};

    enum bpserror err = bps_create_linear(source, target, metadata, &patch);
    free(source.ptr);
    free(target.ptr);

    if (err != bps_ok) {
        throwPatchException(env, "bps_create_linear failed");
        return nullptr;
    }
    jbyteArray result = toJavaArray(env, patch);
    bps_free(patch);
    return result;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_megapredator360_floatingips_NativeBridge_applyIpsPatch(
        JNIEnv* env, jclass, jbyteArray patchArr, jbyteArray inputArr) {
    struct mem patch = toMem(env, patchArr);
    struct mem input = toMem(env, inputArr);
    struct mem out = {nullptr, 0};

    enum ipserror err = ips_apply(patch, input, &out);
    free(patch.ptr);
    free(input.ptr);

    if (err != ips_ok) {
        throwPatchException(env, "ips_apply failed");
        return nullptr;
    }
    jbyteArray result = toJavaArray(env, out);
    ips_free(out);
    return result;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_megapredator360_floatingips_NativeBridge_createIpsPatch(
        JNIEnv* env, jclass, jbyteArray sourceArr, jbyteArray targetArr) {
    struct mem source = toMem(env, sourceArr);
    struct mem target = toMem(env, targetArr);
    struct mem patch = {nullptr, 0};

    enum ipserror err = ips_create(source, target, &patch);
    free(source.ptr);
    free(target.ptr);

    if (err != ips_ok) {
        throwPatchException(env, "ips_create failed");
        return nullptr;
    }
    jbyteArray result = toJavaArray(env, patch);
    ips_free(patch);
    return result;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_megapredator360_floatingips_NativeBridge_applyUpsPatch(
        JNIEnv* env, jclass, jbyteArray patchArr, jbyteArray inputArr) {
    struct mem patch = toMem(env, patchArr);
    struct mem input = toMem(env, inputArr);
    struct mem out = {nullptr, 0};

    enum upserror err = ups_apply(patch, input, &out);
    free(patch.ptr);
    free(input.ptr);

    if (err != ups_ok) {
        throwPatchException(env, "ups_apply failed");
        return nullptr;
    }
    jbyteArray result = toJavaArray(env, out);
    ups_free(out);
    return result;
}
