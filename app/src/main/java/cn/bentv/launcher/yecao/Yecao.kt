package cn.bentv.launcher.yecao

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
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 野草助手 (https://yecao.me/) as the fixed last tile of Home's apps.
 *
 * The site ships two TV builds: the general one (`fun.yecao.helper`, /apk/tv/download) and the
 * 小海贝版 for Xiaomi, Hisense and Dangbei TVs (`net.xmhx3.helper`, /apk/xiaomi/download). Home
 * shows one tile for it, installed or not: while neither package is installed the tile carries
 * 野草助手's own banner under a grey veil, and tapping it downloads this TV's build from the site's
 * download URL (which redirects to the current APK) and hands it to the system installer. Once
 * either package is installed the tile is the app's own tile and opens it.
 */
object Yecao {
    /** The tile's key; never a package name, as AppEntry keys for Home's own entries are. */
    const val KEY = "shortcut:yecao"
    const val GENERAL = "fun.yecao.helper"
    /** 小海贝版, labelled 野草小海贝版; it replaces the general build on these makers' TVs. */
    const val SPECIAL = "net.xmhx3.helper"
    val PACKAGES = listOf(GENERAL, SPECIAL)

    private const val URL_GENERAL = "https://api.yecao.me/apk/tv/download"
    private const val URL_SPECIAL = "https://api.yecao.me/apk/xiaomi/download"
    private const val TAG = "Yecao"
    private const val DIR = "updates"
    private const val MAX_APK_BYTES = 200L * 1024 * 1024
    /** How long a downloaded APK is reused before fetching the site's current build again. */
    private const val KEEP_MS = 24 * 60 * 60 * 1000L

    /** Told to Home on the main thread while an install runs, for the notice at the top of Home. */
    enum class Event { Downloading, Installing, Permission, DownloadFailed, InstallFailed }

    /** Called on the main thread when the system installer reports success; set by HomeViewModel. */
    @Volatile var onInstalled: (() -> Unit)? = null

    private val busy = AtomicBoolean(false)
    private val main = Handler(Looper.getMainLooper())

    /** The last tile built, with the state it was built for (installed package, its update time, art width). */
    private var cached: Pair<String, AppEntry>? = null
    private var cachedArt: Pair<Int, TileArt>? = null

    /** The installed build's package name (the one for this TV's brand first), or null when neither is installed. */
    fun installedPackage(context: Context): String? {
        val wanted = targetPackage(context)
        return (listOf(wanted) + PACKAGES.filter { it != wanted }).firstOrNull { installed(context, it) }
    }

    fun installed(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

    /** The package this TV should get: 小海贝版 on Xiaomi, Hisense and Dangbei, else the general build. */
    fun targetPackage(context: Context): String = if (wantsSpecial(context)) SPECIAL else GENERAL

    /** Whether this TV takes 小海贝版 rather than the general build. */
    fun wantsSpecial(context: Context): Boolean =
        isSpecial(Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.DEVICE, Build.PRODUCT) ||
            // A Xiaomi TV that names some other maker still carries PatchWall and Xiaomi's settings app.
            (installed(context, "com.mitv.tvhome") && installed(context, "com.xiaomi.mitv.settings"))

    /**
     * Whether the device marks name one of the makers whose firmware takes 小海贝版. Xiaomi's TVs
     * often carry MiTV in the model or product; Hisense's VIDAA firmware calls the OS its brand;
     * Dangbei's projectors report makers like Dangbei and DB models (DBF6...).
     */
    internal fun isSpecial(maker: String?, brand: String?, model: String?, device: String?, product: String?): Boolean {
        val marks = listOf(maker, brand, model, device, product).joinToString(" ").lowercase(Locale.ROOT)
        if (listOf("xiaomi", "redmi", "hisense", "vidaa", "dangbei", "当贝", "mitv").any { it in marks }) return true
        return Regex("(^|[^a-z0-9])db[a-z]?[0-9]").containsMatchIn(marks)
    }

    /**
     * The tile Home shows last: the installed app's own tile when either build is installed, else
     * 野草助手's banner with [AppEntry.installable] set so Home veils it grey and tapping installs it.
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
                label = own?.label ?: app.getString(R.string.tile_yecao),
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
                label = app.getString(R.string.tile_yecao),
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

    /** 野草助手's own TV banner (320×180, from the app) as a tile, at the current tile width. */
    private fun bannerArt(context: Context): TileArt {
        val w = TileArtFactory.W
        cachedArt?.takeIf { it.first == w }?.let { return it.second }
        val art = runCatching {
            val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.tile_yecao) ?: error("no banner")
            TileArtFactory.fromBanner(BitmapDrawable(context.resources, bitmap))
        }.getOrElse {
            Log.w(TAG, "could not read the banner; drawing a green mark instead", it)
            TileArtFactory.glyphTile(0xFF2C9B45.toInt(), 0xFF156B2C.toInt(), Glyph.Download)
        }
        cachedArt = w to art
        return art
    }

    /**
     * Downloads this TV's build if there is no recent copy, then hands it to the system installer
     * (a PackageInstaller session, as XiaoyouCast and Updates use). [onEvent] runs on the main
     * thread. One install at a time: a tap while one runs is ignored.
     */
    fun requestInstall(context: Context, onEvent: (Event) -> Unit) {
        if (!busy.compareAndSet(false, true)) return
        val app = context.applicationContext
        Thread({
            fun post(event: Event) = main.post { onEvent(event) }
            try {
                val special = wantsSpecial(app)
                val pkg = if (special) SPECIAL else GENERAL
                val url = if (special) URL_SPECIAL else URL_GENERAL
                // BenTV installs from Control Center only where the owner allowed it (tools/install.sh
                // sets the appop over ADB; some firmwares have no page for it at all, then we try anyway).
                if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
                    val page = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { app.startActivity(page) }.isSuccess) {
                        DiagLog.i("yecao: asking for install permission")
                        post(Event.Permission)
                        return@Thread
                    }
                    Log.i(TAG, "no page to allow installing; trying the installer anyway")
                }
                install(app, pkg, url, ::post)
            } catch (e: Exception) {
                Log.w(TAG, "install failed", e)
                DiagLog.i("yecao: install failed (${e.javaClass.simpleName}: ${e.message})")
                post(Event.InstallFailed)
            } finally {
                busy.set(false)
            }
        }, "yecao-install").start()
    }

    private fun install(app: Context, pkg: String, url: String, post: (Event) -> Unit) {
        val dir = File(if (Build.VERSION.SDK_INT >= 24) app.cacheDir else app.externalCacheDir ?: app.cacheDir, DIR)
        val file = File(dir, "yecao.apk")
        if (!usable(app, file, pkg)) {
            post(Event.Downloading)
            dir.mkdirs()
            file.delete()
            DiagLog.i("yecao: downloading $url")
            if (!download(app, url, file, pkg)) {
                DiagLog.i("yecao: download failed")
                post(Event.DownloadFailed)
                return
            }
            DiagLog.i("yecao: downloaded ${file.length()} bytes ($pkg)")
        }
        post(Event.Installing)
        val opened = installBySession(app, file, pkg) || openInstaller(app, file)
        DiagLog.i(if (opened) "yecao: installer opened" else "yecao: could not open the installer")
        if (!opened) post(Event.InstallFailed)
    }

    /** A recent download that is still the build [pkg] (and really an APK of that package). */
    private fun usable(app: Context, file: File, pkg: String): Boolean {
        if (!file.isFile || file.length() <= 0 || file.length() > MAX_APK_BYTES) return false
        if (System.currentTimeMillis() - file.lastModified() > KEEP_MS) return false
        return archiveOk(app, file, pkg)
    }

    private fun download(app: Context, url: String, dest: File, pkg: String): Boolean {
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
        if (!archiveOk(app, part, pkg)) {
            Log.w(TAG, "downloaded file is not $pkg")
            part.delete()
            return false
        }
        dest.delete()
        if (!part.renameTo(dest)) {
            dest.delete()
            return false
        }
        return dest.isFile
    }

    @Suppress("DEPRECATION")
    private fun archiveOk(app: Context, file: File, pkg: String): Boolean = runCatching {
        app.packageManager.getPackageArchiveInfo(file.path, 0)?.packageName == pkg
    }.getOrDefault(false)

    /**
     * A package installer session, as XiaoyouCast and Updates use: the system shows its own
     * confirmation page (STATUS_PENDING_USER_ACTION), and the answer comes to YecaoInstallResult.
     */
    private fun installBySession(app: Context, file: File, pkg: String): Boolean = runCatching {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(pkg)
            if (Build.VERSION.SDK_INT >= 33) setPackageSource(PackageInstaller.PACKAGE_SOURCE_OTHER)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("yecao.apk", 0, file.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val answer = Intent(app, YecaoInstallResult::class.java)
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
    private fun openInstaller(app: Context, file: File): Boolean {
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
                    .onSuccess { DiagLog.i("yecao: installer asks to confirm") }
                    .onFailure { Log.w(TAG, "could not open the installer page", it) }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                DiagLog.i("yecao: installed")
                cached = null
                main.post { onInstalled?.invoke() }
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> DiagLog.i("yecao: install not confirmed")
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w(TAG, "install failed ($status, $message)")
                DiagLog.i("yecao: install failed ($status, $message)")
            }
        }
    }
}

/** Receives the package installer session's answer for [Yecao]. */
class YecaoInstallResult : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Yecao.onInstallResult(context, intent)
}
