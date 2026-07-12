#include <jni.h>
#include <cstdlib>
#include <cstring>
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

const char* describe(enum bpserror err) {
    switch (err) {
        case bps_to_output: return "Este parche ya fue aplicado a este mismo ROM (es la salida, no la entrada)";
        case bps_not_this:  return "El ROM seleccionado no coincide con el que espera este parche";
        case bps_broken:    return "El archivo de parche no es un BPS válido o está corrupto";
        case bps_io:        return "No se pudo leer el parche";
        case bps_identical: return "El ROM de origen y el de destino son idénticos";
        case bps_too_big:   return "El archivo es demasiado grande";
        case bps_out_of_mem:return "Memoria insuficiente para procesar el parche";
        case bps_canceled:  return "Operación cancelada";
        default:            return "Error desconocido al aplicar el parche BPS";
    }
}

const char* describe(enum ipserror err) {
    switch (err) {
        case ips_notthis:   return "El ROM seleccionado no coincide con el que espera este parche";
        case ips_thisout:   return "Este parche ya fue aplicado a este mismo ROM (es la salida, no la entrada)";
        case ips_scrambled: return "El parche IPS parece corrupto o desordenado";
        case ips_invalid:   return "El archivo de parche no es un IPS válido";
        case ips_16MB:      return "El ROM supera el límite de 16MB del formato IPS";
        case ips_identical: return "El ROM de origen y el de destino son idénticos";
        default:            return "Error desconocido al aplicar el parche IPS";
    }
}

// SNES ROMs are usually a power of two in size, but many dumps carry a 512-byte
// copier header prepended (.smc). BPS patches are normally made against the
// headerless ROM, so we must strip it before checksums will match — mirrors
// shouldRemoveHeader()/ApplyPatchMem2() in upstream Flips' flips.cpp, which this
// port does not vendor.
bool hasSmcHeader(const struct mem& rom) {
    return rom.len > 512 && (rom.len & 0x7FFF) == 512;
}

// Tries applying with the 512-byte header stripped first (if present), and falls
// back to the untouched ROM if that specific attempt says "wrong ROM". Re-attaches
// the header to the output on success so the saved file matches what was picked.
enum bpserror applyBpsWithHeaderHandling(struct mem patch, struct mem input, struct mem* out) {
    if (hasSmcHeader(input)) {
        struct mem stripped = {input.ptr + 512, input.len - 512};
        enum bpserror err = bps_apply(patch, stripped, out, nullptr, false);
        if (err == bps_ok) {
            struct mem withHeader = {(uint8_t*)malloc(512 + out->len), 512 + out->len};
            memcpy(withHeader.ptr, input.ptr, 512);
            memcpy(withHeader.ptr + 512, out->ptr, out->len);
            bps_free(*out);
            *out = withHeader;
            return bps_ok;
        }
        if (err != bps_not_this && err != bps_to_output) {
            return err;
        }
        // fall through and retry against the untouched ROM below
    }
    return bps_apply(patch, input, out, nullptr, false);
}

const char* describe(enum upserror err) {
    switch (err) {
        case ups_not_this:  return "El ROM seleccionado no coincide con el que espera este parche";
        case ups_broken:    return "El archivo de parche no es un UPS válido o está corrupto";
        case ups_identical: return "El ROM de origen y el de destino son idénticos";
        case ups_too_big:   return "El archivo es demasiado grande";
        default:            return "Error desconocido al aplicar el parche UPS";
    }
}

} // namespace

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_megapredator360_floatingips_NativeBridge_applyBpsPatch(
        JNIEnv* env, jclass, jbyteArray patchArr, jbyteArray inputArr) {
    struct mem patch = toMem(env, patchArr);
    struct mem input = toMem(env, inputArr);
    struct mem out = {nullptr, 0};

    enum bpserror err = applyBpsWithHeaderHandling(patch, input, &out);
    free(patch.ptr);
    free(input.ptr);

    if (err != bps_ok) {
        throwPatchException(env, describe(err));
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
        throwPatchException(env, describe(err));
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
        throwPatchException(env, describe(err));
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
        throwPatchException(env, describe(err));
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
        throwPatchException(env, describe(err));
        return nullptr;
    }
    jbyteArray result = toJavaArray(env, out);
    ups_free(out);
    return result;
}
