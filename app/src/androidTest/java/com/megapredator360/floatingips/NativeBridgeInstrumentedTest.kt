package com.megapredator360.floatingips

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exercises the JNI bridge to the vendored Flips core on a real device,
 * using patches produced by the original upstream `flips` CLI as fixtures.
 */
@RunWith(AndroidJUnit4::class)
class NativeBridgeInstrumentedTest {

    private fun asset(name: String): ByteArray {
        val context = InstrumentationRegistry.getInstrumentation().context
        return context.assets.open(name).use { it.readBytes() }
    }

    @Test
    fun applyBpsPatch_matchesUpstreamGeneratedPatch() {
        val source = asset("source.bin")
        val target = asset("target.bin")
        val patch = asset("patch.bps")

        val result = NativeBridge.applyBpsPatch(patch, source)

        assertArrayEquals(target, result)
    }

    @Test
    fun applyIpsPatch_matchesUpstreamGeneratedPatch() {
        val source = asset("source.bin")
        val target = asset("target.bin")
        val patch = asset("patch.ips")

        val result = NativeBridge.applyIpsPatch(patch, source)

        assertArrayEquals(target, result)
    }

    @Test
    fun createBpsPatch_thenApply_roundTrips() {
        val source = asset("source.bin")
        val target = asset("target.bin")

        val createdPatch = NativeBridge.createBpsPatch(source, target)
        val result = NativeBridge.applyBpsPatch(createdPatch, source)

        assertArrayEquals(target, result)
    }
}
