package cn.bentv.launcher.cast

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import cn.bentv.launcher.apps.AppCatalog
import cn.bentv.launcher.apps.isFixedTile
import cn.bentv.launcher.yecao.Yecao
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 小柚投屏's fixed tile (XiaoyouCast): its own package stays out of the ordinary app list so Home
 * shows one tile only, the tile invites the install until the app is there, and the installed
 * app's own tile opens it without being marked installable.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class XiaoyouCastTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val appShadow = shadowOf(context as Application)
    private val packages = shadowOf(context.packageManager)

    @Test fun tileInvitesInstallUntilTheAppIsThere() {
        val before = XiaoyouCast.entry(context)
        assertEquals(XiaoyouCast.KEY, before.key)
        assertEquals("小柚投屏", before.label)
        assertTrue("not installed yet: veiled grey and tapping fetches it", before.installable)
        assertTrue("its own banner is the picture under the veil", before.art.back.width > 0)
        assertTrue(isFixedTile(XiaoyouCast.KEY))
        assertTrue(isFixedTile(Yecao.KEY))
        assertFalse(isFixedTile("com.example.app"))
    }

    @Test fun installedAppIsLeftOutOfTheAppListAndShownAsItsOwnTile() {
        addLauncher(XiaoyouCast.PACKAGE, "com.extscreen.runtime.activity.LauncherActivity")
        val names = runBlocking { AppCatalog.load(context) }.map { it.packageName }
        assertFalse("小柚投屏 has its own fixed tile; it must not be listed twice", XiaoyouCast.PACKAGE in names)
        val after = XiaoyouCast.entry(context)
        assertEquals(XiaoyouCast.KEY, after.key)
        assertFalse("installed: the tile opens the app itself", after.installable)
        assertNotNull("the tile carries the launch intent", after.shortcut)
    }

    @Test fun bootDoesNothingWhileXiaoyouIsNotInstalled() {
        XiaoyouCast.startAtBoot(context)
        assertTrue("not installed: no broadcast sent", appShadow.broadcastIntents.isEmpty())
        assertEquals("not installed: no service started", null, appShadow.nextStartedService)
    }

    @Test fun bootStartsTheCastService() {
        addLauncher(XiaoyouCast.PACKAGE, "com.extscreen.runtime.activity.LauncherActivity")
        XiaoyouCast.startAtBoot(context)
        val service = appShadow.nextStartedService
        assertNotNull("XiaoYouService is started", service)
        assertEquals(ComponentName(XiaoyouCast.PACKAGE, "com.extscreen.runtime.service.XiaoYouService"), service.component)
        assertTrue("no protected BOOT_COMPLETED is re-sent", appShadow.broadcastIntents.isEmpty())
    }

    @Test fun installSuccessOpensXiaoyouOnceForItsPolicyAndStartsItsService() {
        addLauncher(XiaoyouCast.PACKAGE, "com.extscreen.runtime.activity.LauncherActivity")
        val result = Intent().putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_SUCCESS)
        XiaoyouCast.onInstallResult(context, result)
        val page = appShadow.nextStartedActivity
        assertNotNull("小柚投屏's own UI is opened for its 用户协议 / 隐私政策", page)
        assertEquals(
            ComponentName(XiaoyouCast.PACKAGE, "com.extscreen.runtime.activity.LauncherActivity"),
            page.component,
        )
        assertTrue("it is brought up as a new task from the receiver", page.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertNotNull("the cast service is started as well", appShadow.nextStartedService)
    }

    private fun addLauncher(pkg: String, activity: String) {
        val component = ComponentName(pkg, activity)
        val app = ApplicationInfo().apply {
            packageName = pkg
            name = "小柚投屏"
            nonLocalizedLabel = "小柚投屏"
        }
        // Install the package first: installing a PackageInfo afterwards would replace the
        // package's activity list with an empty one.
        packages.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = app })
        val info = packages.addActivityIfNotPresent(component)
        info.exported = true
        info.packageName = pkg
        info.name = activity
        info.applicationInfo = app
        packages.addOrUpdateActivity(info)
        packages.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) },
        )
    }
}
