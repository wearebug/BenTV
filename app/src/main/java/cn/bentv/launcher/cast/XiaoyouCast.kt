package cn.bentv.launcher.cast

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import cn.bentv.launcher.R
import cn.bentv.launcher.apps.AppCatalog
import cn.bentv.launcher.apps.AppEntry
import cn.bentv.launcher.apps.TileArt
import cn.bentv.launcher.apps.TileArtFactory
import cn.bentv.launcher.system.DiagLog
import cn.bentv.launcher.ui.theme.Glyph
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 小柚投屏 (Xiaoyou Cast, https://xytp.tv/) as a fixed tile before 野草助手's on Home, and its
 * background cast service kept running so phones on the LAN can cast to the TV at any time.
 *
 * Home shows one tile for it, installed or not: while the app is not installed the tile carries
 * 小柚投屏's own banner under a grey veil, and tapping it downloads the TV build from the official
 * site (the same API and APK the download button on xytp.tv uses) and hands it to the system
 * installer. An app cannot install another app without the owner's confirmation, so the installer
 * page is shown once and the owner confirms it. Once installed the tile is the app's own tile and
 * opens it, and its foreground cast service (XiaoYouService) is started without showing its UI:
 * by BenTV's BootReceiver after a reboot, right after an install, and whenever Home comes to the
 * front. Right after an install the app's own UI is opened once, because until the owner accepts
 * its 用户协议 / 隐私政策 a fresh install does not cast on the LAN.
 */
object XiaoyouCast {
    /** The tile's key; never a package name, as AppEntry keys for Home's own entries are. */
    const val KEY = "shortcut:xiaoyou"
    const val PACKAGE = "tv.huan.xiaoyoucast"
    private const val SERVICE = "com.extscreen.runtime.service.XiaoYouService"
    private const val API_URL = "https://xytp.tv/extscreenapi/api/plugin/v1/appVer/latest?packageName=$PACKAGE"
    // The TV build linked on xytp.tv's home page (2.17.1803, 2026-12-29), used when the API is down.
    private const val FALLBACK_URL = "https://extcdn.hsrc.tv/data_center/files/appver/261214144450/xiaoyou_TV_general_2.17.1803.apk"
    private const val TAG = "XiaoyouCast"
    private const val START_GAP_MS = 5_000L
    private const val MAX_APK_BYTES = 150L * 1024 * 1024
    private val MD5 = Regex("[0-9a-f]{32}")

    /** Told to Home on the main thread while an install runs, for the notice at the top of Home. */
    enum class Event { Downloading, Installing, Permission, DownloadFailed, InstallFailed }

    /** Called on the main thread when the system installer reports success; set by HomeViewModel. */
    @Volatile var onInstalled: (() -> Unit)? = null

    private val busy = AtomicBoolean(false)
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var lastStartElapsed = 0L

    /** The last tile built, with the state it was built for (installed package, its update time, art width). */
    private var cached: Pair<String, AppEntry>? = null
    private var cachedArt: Pair<Int, TileArt>? = null

    /** Called whenever Home comes to the front (after the user is unlocked). */
    fun onHomeShown(context: Context) {
        val app = context.applicationContext
        if (installed(app)) startCastService(app)
    }

    /**
     * Starts XiaoYouService after a reboot and once right after an install, as 小柚投屏's own
     * BootReceiver does on BOOT_COMPLETED (in 2.18.1810 it only calls
     * startForegroundService(XiaoYouService) with no action, checked in its dex). BOOT_COMPLETED
     * itself cannot be re-sent: it is a protected broadcast, and a third-party app that tries
     * gets a SecurityException.
     */
    fun startAtBoot(context: Context) {
        val app = context.applicationContext
        if (!installed(app)) return
        // Not through the throttle: at boot elapsedRealtime can still be under START_GAP_MS.
        lastStartElapsed = SystemClock.elapsedRealtime()
        startCastServiceNow(app)
    }

    private fun installed(app: Context): Boolean = runCatching {
        app.packageManager.getPackageInfo(PACKAGE, 0)
    }.isSuccess

    /** The installed package name, or null while the app is not installed. */
    fun installedPackage(context: Context): String? = PACKAGE.takeIf { installed(context) }

    /**
     * The tile Home shows before 野草助手's: the app's own tile when installed, else its official
     * banner with [AppEntry.installable] set so Home veils it grey and tapping installs it.
     */
    fun entry(context: Context): AppEntry {
        val app = context.applicationContext
        val pkg = installedPackage(app)
        val stamp = (pkg ?: "") + ":" + (pkg?.let { updateTime(app, it) } ?: 0L) + ":" + TileArtFactory.W
        cached?.takeIf { it.first == stamp }?.let { return it.second }
        val own = pkg?.let { AppCatalog.entryOf(app, it) }
        val made = if (pkg != null) {
            val launch = own?.launchIntent() ?: launchIntentOf(app, pkg)
            AppEntry(
                packageName = KEY,
                label = own?.label ?: app.getString(R.string.tile_xiaoyou),
                component = own?.component ?: launch?.component ?: ComponentName(KEY, KEY),
                leanback = own?.leanback ?: false,
                removable = false,
                art = own?.art ?: bannerArt(app),
                // Carried straight to the app: KEY is not a package name, so AppEntry's own lookup cannot find it.
                shortcut = launch,
            )
        } else {
            AppEntry(
                packageName = KEY,
                label = app.getString(R.string.tile_xiaoyou),
                component = ComponentName(KEY, KEY),
                leanback = false,
                removable = false,
                art = bannerArt(app),
                installable = true,
            )
        }
        cached = stamp to made
        return made
    }

    private fun updateTime(context: Context, pkg: String): Long = runCatching {
        context.packageManager.getPackageInfo(pkg, 0).lastUpdateTime
    }.getOrDefault(0L)

    private fun launchIntentOf(context: Context, pkg: String): Intent? = runCatching {
        (context.packageManager.getLeanbackLaunchIntentForPackage(pkg)
            ?: context.packageManager.getLaunchIntentForPackage(pkg))
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    }.getOrNull()

    /** 小柚投屏's official icon over its orange gradient (from the app) as a tile, at the current tile width. */
    private fun bannerArt(context: Context): TileArt {
        val w = TileArtFactory.W
        cachedArt?.takeIf { it.first == w }?.let { return it.second }
        val art = runCatching {
            val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.tile_xiaoyou) ?: error("no banner")
            TileArtFactory.fromBanner(BitmapDrawable(context.resources, bitmap))
        }.getOrElse {
            Log.w(TAG, "could not read the banner; drawing an orange mark instead", it)
            TileArtFactory.glyphTile(0xFFFF9A1F.toInt(), 0xFFE8500F.toInt(), Glyph.Cast)
        }
        cachedArt = w to art
        return art
    }

    /**
     * Starts XiaoYouService (its intent filter is exported on this targetSdk 29 build) without
     * bringing its activity up. The service calls startForeground itself, so no UI flashes;
     * calling it again while it runs just delivers another onStartCommand.
     */
    private fun startCastService(app: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastStartElapsed < START_GAP_MS) return
        lastStartElapsed = now
        startCastServiceNow(app)
    }

    private fun startCastServiceNow(app: Context) {
        val intent = Intent().setComponent(ComponentName(PACKAGE, SERVICE))
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(intent) else app.startService(intent)
        }.onSuccess {
            Log.i(TAG, "cast service started")
        }.onFailure {
            Log.w(TAG, "cast service not started", it)
            DiagLog.i("xiaoyou: service failed (${it.javaClass.simpleName}: ${it.message})")
        }
    }

    /**
     * Brings 小柚投屏's UI up once right after the install. A fresh install has not accepted its
     * 用户协议 / 隐私政策 yet (UserPolicyActivityHost), and until the owner does its cast service
     * stays off the LAN; BenTV cannot accept for the owner, so the app's first page is shown.
     * Returns whether the page was opened.
     */
    private fun openFirstRun(app: Context): Boolean {
        val open = launchIntentOf(app, PACKAGE) ?: return false
        return runCatching { app.startActivity(open) }
            .onSuccess { DiagLog.i("xiaoyou: opened once for its privacy policy") }
            .onFailure { Log.w(TAG, "could not open 小柚投屏 after install", it) }
            .isSuccess
    }

    /**
     * Downloads the current TV build if there is no recent copy, then hands it to the system
     * installer (a PackageInstaller session, as 野草助手 and Updates use). [onEvent] runs on the
     * main thread. One install at a time: a tap while one runs is ignored.
     */
    fun requestInstall(context: Context, onEvent: (Event) -> Unit) {
        if (!busy.compareAndSet(false, true)) return
        val app = context.applicationContext
        Thread({
            fun post(event: Event) = main.post { onEvent(event) }
            try {
                // BenTV installs from Control Center only where the owner allowed it (tools/install.sh
                // sets the appop over ADB; some firmwares have no page for it at all, then we try anyway).
                if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
                    val page = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { app.startActivity(page) }.isSuccess) {
                        DiagLog.i("xiaoyou: asking for install permission")
                        post(Event.Permission)
                        return@Thread
                    }
                    Log.i(TAG, "no page to allow installing; trying the installer anyway")
                }
                install(app, ::post)
            } catch (e: Exception) {
                Log.w(TAG, "install failed", e)
                DiagLog.i("xiaoyou: install failed (${e.javaClass.simpleName}: ${e.message})")
                post(Event.InstallFailed)
            } finally {
                busy.set(false)
            }
        }, "xiaoyou-install").start()
    }

    private fun install(app: Context, post: (Event) -> Unit) {
        val dir = File(if (Build.VERSION.SDK_INT >= 24) app.cacheDir else app.externalCacheDir ?: app.cacheDir, "updates")
        val file = File(dir, "xiaoyou.apk")
        val remote = fetchRemote()
        if (remote != null) Log.i(TAG, "latest ${remote.version} ${remote.url} md5=${remote.md5 ?: "-"}")
        if (!usable(app, file, remote?.md5)) {
            post(Event.Downloading)
            dir.mkdirs()
            file.delete()
            val url = remote?.url ?: FALLBACK_URL
            DiagLog.i("xiaoyou: downloading $url")
            if (!download(app, url, file, remote?.md5)) {
                DiagLog.i("xiaoyou: download failed")
                post(Event.DownloadFailed)
                return
            }
            DiagLog.i("xiaoyou: downloaded ${file.length()} bytes")
        }
        post(Event.Installing)
        val opened = installBySession(app, file) || openInstaller(app, file)
        DiagLog.i(if (opened) "xiaoyou: installer opened" else "xiaoyou: could not open the installer")
        if (!opened) post(Event.InstallFailed)
    }

    private data class Remote(val url: String, val md5: String?, val version: String)

    /** The latest TV build as xytp.tv's download button sees it; null when the API cannot be read. */
    private fun fetchRemote(): Remote? {
        val body = runCatching { readText(API_URL) }.getOrNull().orEmpty()
        if (body.isBlank()) return null
        return runCatching {
            val result = JSONObject(body).optJSONObject("result") ?: return@runCatching null
            val url = result.optString("filePath").trim()
            if (!url.startsWith("https://")) return@runCatching null
            val md5 = result.optString("fileMd5").trim().lowercase().takeIf { MD5.matches(it) }
            Remote(url, md5, result.optString("versionName"))
        }.getOrNull()
    }

    private fun readText(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "BenTV")
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != 200) return ""
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** An APK already downloaded that still matches the latest build (and is really 小柚投屏). */
    private fun usable(app: Context, file: File, md5: String?): Boolean {
        if (!file.isFile || file.length() <= 0 || file.length() > MAX_APK_BYTES) return false
        if (md5 != null && !md5.equals(md5Of(file), ignoreCase = true)) return false
        return archiveOk(app, file)
    }

    private fun download(app: Context, url: String, dest: File, md5: String?): Boolean {
        val part = File(dest.parentFile, dest.name + ".part")
        part.delete()
        var c: HttpURLConnection? = null
        try {
            c = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "BenTV")
            }
            if (c.responseCode != 200) return false
            c.inputStream.use { input -> part.outputStream().use { out -> input.copyTo(out, 64 * 1024) } }
        } catch (e: Exception) {
            Log.w(TAG, "download failed", e)
            part.delete()
            return false
        } finally {
            c?.disconnect()
        }
        if (part.length() <= 0 || part.length() > MAX_APK_BYTES) {
            part.delete()
            return false
        }
        val got = md5Of(part)
        if (md5 != null && !md5.equals(got, ignoreCase = true)) {
            Log.w(TAG, "md5 mismatch: $got, wanted $md5")
            part.delete()
            return false
        }
        if (!archiveOk(app, part)) {
            Log.w(TAG, "downloaded file is not 小柚投屏")
            part.delete()
            return false
        }
        dest.delete()
        return part.renameTo(dest)
    }

    private fun md5Of(file: File): String {
        val md = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun archiveOk(app: Context, file: File): Boolean = runCatching {
        app.packageManager.getPackageArchiveInfo(file.path, 0)?.packageName == PACKAGE
    }.getOrDefault(false)

    /**
     * A package installer session, as Updates.kt does for BenTV itself: the system shows its own
     * confirmation page (STATUS_PENDING_USER_ACTION), and the answer comes to XiaoyouInstallResult.
     */
    private fun installBySession(app: Context, file: File): Boolean = runCatching {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(PACKAGE)
            if (Build.VERSION.SDK_INT >= 33) setPackageSource(PackageInstaller.PACKAGE_SOURCE_OTHER)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("xiaoyou.apk", 0, file.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val answer = Intent(app, XiaoyouInstallResult::class.java)
                session.commit(PendingIntent.getBroadcast(app, id, answer, flags).intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
        true
    }.getOrElse {
        Log.w(TAG, "install session failed", it)
        false
    }

    /** Where a session cannot be used: hand the APK to the system installer by ACTION_VIEW. */
    internal fun openInstaller(app: Context, file: File): Boolean {
        if (!file.isFile) return false
        val uri = if (Build.VERSION.SDK_INT >= 24) {
            FileProvider.getUriForFile(app, "${app.packageName}.files", file)
        } else {
            Uri.fromFile(file)
        }
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { app.startActivity(intent) }.isSuccess
    }

    internal fun onInstallResult(context: Context, intent: Intent) {
        val app = context.applicationContext
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirm == null) {
                    Log.w(TAG, "confirmation asked without a page")
                    return
                }
                runCatching { app.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onSuccess { DiagLog.i("xiaoyou: installer asks to confirm") }
                    .onFailure { Log.w(TAG, "could not open the installer page", it) }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                DiagLog.i("xiaoyou: installed")
                cached = null
                // The freshly installed app is still in the system's stopped state: boot its cast
                // stack now instead of waiting for the owner to open it (see startAtBoot).
                startAtBoot(app)
                // A fresh install has not accepted 小柚投屏's 用户协议 / 隐私政策 yet, and until the
                // owner taps 同意 on that dialog its cast service does not advertise on the LAN:
                // open the app's UI once so that page can be answered.
                val opened = openFirstRun(app)
                // The package may race becoming visible; try once more in a moment.
                main.postDelayed({
                    startAtBoot(app)
                    if (!opened) openFirstRun(app)
                }, 2_000)
                main.post { onInstalled?.invoke() }
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> DiagLog.i("xiaoyou: install not confirmed")
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w(TAG, "install failed ($status, $message)")
                DiagLog.i("xiaoyou: install failed ($status, $message)")
            }
        }
    }
}

/** Receives the package installer session's answer for [XiaoyouCast]. */
class XiaoyouInstallResult : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = XiaoyouCast.onInstallResult(context, intent)
}
