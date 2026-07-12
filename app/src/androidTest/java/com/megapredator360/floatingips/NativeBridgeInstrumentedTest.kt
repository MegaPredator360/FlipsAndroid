package com.megapredator360.floatingips

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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

    @Test
    fun applyBpsPatch_toItsOwnOutput_throwsDescriptiveError() {
        // patch.bps turns source.bin into target.bin; feeding it target.bin again
        // (the patch's own output) must fail with a message that explains *why*,
        // not a bare "bps_apply failed".
        val target = asset("target.bin")
        val patch = asset("patch.bps")

        try {
            NativeBridge.applyBpsPatch(patch, target)
            fail("Se esperaba que bps_apply fallara al aplicar sobre la salida del parche")
        } catch (e: RuntimeException) {
            assertTrue(
                "El mensaje debería explicar el desajuste, fue: ${e.message}",
                e.message?.contains("ya fue aplicado") == true
            )
        }
    }

    @Test
    fun applyBpsPatch_stripsAndReattachesSmcHeader() {
        // Real SNES ROM dumps often carry a 512-byte copier header that isn't part
        // of what the patch was built against. headered_source.bin is source.bin
        // with 512 random bytes prepended (len % 0x8000 == 512, like a real .smc).
        // The bridge must detect it, apply against the headerless bytes, and
        // reattach the same header bytes to the output.
        val headeredSource = asset("headered_source.bin")
        val target = asset("target.bin")
        val patch = asset("patch.bps")

        val result = NativeBridge.applyBpsPatch(patch, headeredSource)

        val expectedHeader = headeredSource.copyOfRange(0, 512)
        assertArrayEquals(expectedHeader, result.copyOfRange(0, 512))
        assertArrayEquals(target, result.copyOfRange(512, result.size))
    }

    @Test
    fun applyBpsPatch_withUnrelatedRom_throwsDescriptiveError() {
        // patch.bps expects source.bin specifically; an unrelated ROM must fail
        // with a message that explains it's the wrong input, not a bare error code.
        val unrelatedRom = asset("target.bin").copyOf().also { it[0] = it[0].inc() }
        val patch = asset("patch.bps")

        try {
            NativeBridge.applyBpsPatch(patch, unrelatedRom)
            fail("Se esperaba que bps_apply fallara con un ROM no relacionado")
        } catch (e: RuntimeException) {
            assertTrue(
                "El mensaje debería explicar el desajuste, fue: ${e.message}",
                e.message?.contains("no coincide") == true
            )
        }
    }
}
