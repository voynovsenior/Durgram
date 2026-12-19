package dev.durgram

import android.test.InstrumentationTestCase
import java.io.File
import javax.crypto.AEADBadTagException

@Suppress("DEPRECATION")
class VaultDeviceTest : InstrumentationTestCase() {
    fun testReopenAndRejectModifiedCiphertext() {
        val ctx = instrumentation.targetContext
        val path = File(ctx.noBackupFilesDir, "instrumentation-vault")
        val key = ByteArray(32) { it.toByte() }
        try {
            Vault(ctx).write(path.name, key)
            val first = path.readBytes()
            assertFalse(first.contentEquals(key))
            assertTrue(Vault(ctx).read(path.name)!!.contentEquals(key))
            Vault(ctx).write(path.name, key)
            val second = path.readBytes()
            assertFalse(first.contentEquals(second))
            second[second.lastIndex] = (second.last().toInt() xor 1).toByte()
            path.writeBytes(second)
            try {
                Vault(ctx).read(path.name)
                fail("Modified envelope was accepted")
            } catch (_: AEADBadTagException) {
                // Authenticated decryption failed as expected.
            }
        } finally { path.delete() }
    }

    fun testPackagedNativeLibrary() {
        System.loadLibrary("durpolicy")
        assertFalse(OutboundPolicy.permits(true, false))
        assertTrue(OutboundPolicy.permits(true, true))
        System.loadLibrary("cryptox")
        System.loadLibrary("sslx")
        System.loadLibrary("tdjni")
        val result = org.drinkless.tdlib.Client.execute(org.drinkless.tdlib.TdApi.SetLogVerbosityLevel(0))
        assertNotNull(result)
    }
}
