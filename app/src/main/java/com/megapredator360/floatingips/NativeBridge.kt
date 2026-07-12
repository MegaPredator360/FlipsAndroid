package com.megapredator360.floatingips

/**
 * JNI bridge to the vendored Flips core (libbps/libips/libups),
 * from https://github.com/Alcaro/Flips (GPLv3).
 */
object NativeBridge {

    init {
        System.loadLibrary("floatingips")
    }

    external fun applyBpsPatch(patch: ByteArray, input: ByteArray): ByteArray
    external fun createBpsPatch(source: ByteArray, target: ByteArray): ByteArray

    external fun applyIpsPatch(patch: ByteArray, input: ByteArray): ByteArray
    external fun createIpsPatch(source: ByteArray, target: ByteArray): ByteArray

    external fun applyUpsPatch(patch: ByteArray, input: ByteArray): ByteArray
}
