package cn.bentv.launcher.yecao

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import cn.bentv.launcher.apps.AppCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 野草助手's fixed tile (Yecao): which TV brands take 小海贝版, its own packages stay out of the
 * ordinary app list so Home shows one tile only, and the tile is the installable one until then.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class YecaoTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val packages = shadowOf(context.packageManager)

    @Test fun xiaomiHisenseAndDangbeiTakeTheSpecialBuild() {
        assertTrue(Yecao.isSpecial("Xiaomi", "xiaomi", "MiTV-MFTR0", "machuca", "machuca"))
        assertTrue("Redmi TVs are Xiaomi's", Yecao.isSpecial("Xiaomi", "Redmi", "MiTV_ASTR0", "blueplanet", "blueplanet"))
        assertTrue(Yecao.isSpecial("Hisense", "Hisense", "VIDAA_TV", "MT9653", "MT9653"))
        assertTrue("Dangbei projectors", Yecao.isSpecial("Dangbei", "Dangbei", "DBF6", "Huanglong", "DBF6"))
        assertTrue("a DB model is Dangbei's even when the maker names another", Yecao.isSpecial("Unknown", "Unknown", "DBX5", "x", "x"))
    }

    @Test fun otherMakersTakeTheGeneralBuild() {
        assertFalse(Yecao.isSpecial("TCL", "TCL", "XBX-X2", "GK6320V100", "GK6320V100"))
        assertFalse(Yecao.isSpecial("Sony", "Sony", "BRAVIA XR-75X91L", "XR-75X91L", "XR-75X91L"))
        assertFalse(Yecao.isSpecial("Skyworth", "Skyworth", "75A7D", "skyT963", "skyT963"))
        assertFalse(Yecao.isSpecial("Konka", "Konka", "LED60R1", "konka", "konka"))
        assertFalse(Yecao.isSpecial("XGIMI", "XGIMI", "RS20 Pro Max", "xm", "xm"))
        assertFalse(Yecao.isSpecial("", "", "", "", ""))
    }

    @Test fun installedYecaoIsLeftOutOfTheAppList() {
        addLauncher(Yecao.GENERAL, "com.extscreen.runtime.LauncherAlias")
        val names = runBlocking { AppCatalog.load(context) }.map { it.packageName }
        assertFalse("野草助手 has its own fixed tile; it must not be listed twice", Yecao.GENERAL in names)
    }

    @Test fun tileInvitesInstallUntilTheAppIsThere() {
        val before = Yecao.entry(context)
        assertEquals(Yecao.KEY, before.key)
        assertEquals("野草助手", before.label)
        assertTrue("not installed yet: veiled grey and tapping fetches it", before.installable)
        assertTrue("its own banner is the picture under the veil", before.art.back.width > 0)
    }

    private fun addLauncher(pkg: String, activity: String) {
        val component = ComponentName(pkg, activity)
        val info = packages.addActivityIfNotPresent(component)
        info.exported = true
        info.packageName = pkg
        info.name = activity
        packages.addOrUpdateActivity(info)
        packages.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) },
        )
        packages.installPackage(PackageInfo().apply { packageName = pkg })
    }
}
