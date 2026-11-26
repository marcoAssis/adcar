package br.app.king.plateoff.robustness

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Promessa do produto: núcleo offline, nada sai do aparelho sem o usuário compartilhar. Se uma dependência nova
 * injetar rede ou serviço em segundo plano (já aconteceu: LiteRT → Play Asset Delivery → WorkManager), este teste quebra.
 */
@RunWith(AndroidJUnit4::class)
class OfflineGuardTest {
    @Test
    fun appRequestsOnlyCameraAndLegacyStorage() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions.orEmpty().filterNot { it.endsWith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION") }.toSet()
        val forbidden = setOf(
            "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE", "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_DATA_SYNC", "android.permission.RECEIVE_BOOT_COMPLETED", "android.permission.WAKE_LOCK",
        )
        assertTrue("permissões proibidas: ${requested intersect forbidden}", (requested intersect forbidden).isEmpty())
        // WRITE_EXTERNAL_STORAGE tem maxSdkVersion=28: só aparece em Android 8–9.
        assertTrue("android.permission.CAMERA" in requested)
        assertTrue("extras: $requested", requested.all { it in setOf("android.permission.CAMERA", "android.permission.WRITE_EXTERNAL_STORAGE") })
    }
}
