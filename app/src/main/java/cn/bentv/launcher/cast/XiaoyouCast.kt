package cn.bentv.launcher.cast

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import cn.bentv.launcher.system.DiagLog
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps 小柚投屏 (Xiaoyou Cast, https://xytp.tv/) running in the background so phones on the
 * LAN can cast to the TV at any time.
 *
 * Every time Home comes to the front: where the app is installed, its foreground cast service
 * (XiaoYouService) is started without showing its UI; where it is not installed yet, the TV
 * build is fetched from the official site (the same API and APK the download button on
 * xytp.tv uses) and handed to the system installer. An app cannot install another app without
 * the owner's confirmation, so the installer page is shown once and the owner confirms it;
 * cancelled attempts wait [RETRY_AFTER_MS] before Home asks again.
 */
object XiaoyouCast {
    const val PACKAGE = "tv.huan.xiaoyoucast"
    private const val SERVICE = "com.extscreen.runtime.service.XiaoYouService"
    private const val API_URL = "https://xytp.tv/extscreenapi/api/plugin/v1/appVer/latest?packageName=$PACKAGE"
    // The TV build linked on xytp.tv's home page (2.17.1803, 2026-12-29), used when the API is down.
    private const val FALLBACK_URL = "https://extcdn.hsrc.tv/data_center/files/appver/261214144450/xiaoyou_TV_general_2.17.1803.apk"
    private const val TAG = "XiaoyouCast"
    private const val PREFS = "xiaoyou_cast"
    private const val KEY_ATTEMPT = "last_attempt_ms"
    private const val RETRY_AFTER_MS = 30 * 60 * 1000L
    private const val START_GAP_MS = 5_000L
    private const val MAX_APK_BYTES = 150L * 1024 * 1024
    private val MD5 = Regex("[0-9a-f]{32}")

    private val busy = AtomicBoolean(false)
    @Volatile private var lastStartElapsed = 0L

    /** Called whenever Home comes to the front (after the user is unlocked). */
    fun onHomeShown(context: Context) {
        val app = context.applicationContext
        if (installed(app)) {
            startCastService(app)
        } else {
            installIfDue(app)
        }
    }

    private fun installed(app: Context): Boolean = runCatching {
        app.packageManager.getPackageInfo(PACKAGE, 0)
    }.isSuccess

    /**
     * Starts XiaoYouService (its intent filter is exported on this targetSdk 29 build) without
     * bringing its activity up. The service calls startForeground itself, so no UI flashes;
     * calling it again while it runs just delivers another onStartCommand.
     */
    private fun startCastService(app: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastStartElapsed < START_GAP_MS) return
        lastStartElapsed = now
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

    private fun due(prefs: SharedPreferences, nowMs: Long): Boolean {
        val last = prefs.getLong(KEY_ATTEMPT, 0L)
        return last == 0L || nowMs < last || nowMs - last >= RETRY_AFTER_MS
    }

    private fun installIfDue(app: Context) {
        if (busy.get()) return
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!due(prefs, now)) return
        // BenTV installs from Control Center only where the owner allowed it (tools/install.sh sets
        // the appop over ADB; some firmwares have no page for it at all, then the installer decides).
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            prefs.edit().putLong(KEY_ATTEMPT, now).apply()
            val page = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { app.startActivity(page) }.isSuccess) {
                DiagLog.i("xiaoyou: asking for install permission")
                return
            }
            Log.i(TAG, "no page to allow installing; trying the installer anyway")
        }
        if (!busy.compareAndSet(false, true)) return
        prefs.edit().putLong(KEY_ATTEMPT, now).apply()
        Thread({
            try {
                install(app)
            } catch (e: Exception) {
                Log.w(TAG, "install failed", e)
                DiagLog.i("xiaoyou: install failed (${e.javaClass.simpleName}: ${e.message})")
            } finally {
                busy.set(false)
            }
        }, "xiaoyou-install").start()
    }

    private fun install(app: Context) {
        val dir = File(if (Build.VERSION.SDK_INT >= 24) app.cacheDir else app.externalCacheDir ?: app.cacheDir, "updates")
        val file = File(dir, "xiaoyou.apk")
        val remote = fetchRemote()
        if (remote != null) Log.i(TAG, "latest ${remote.version} ${remote.url} md5=${remote.md5 ?: "-"}")
        if (!usable(app, file, remote?.md5)) {
            dir.mkdirs()
            file.delete()
            val url = remote?.url ?: FALLBACK_URL
            DiagLog.i("xiaoyou: downloading $url")
            if (!download(app, url, file, remote?.md5)) {
                DiagLog.i("xiaoyou: download failed")
                return
            }
            DiagLog.i("xiaoyou: downloaded ${file.length()} bytes")
        }
        val opened = installBySession(app, file) || openInstaller(app, file)
        DiagLog.i(if (opened) "xiaoyou: installer opened" else "xiaoyou: could not open the installer")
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
                lastStartElapsed = 0L
                startCastService(app)
                // The service may race the package becoming visible; try once more in a moment.
                Handler(Looper.getMainLooper()).postDelayed({
                    lastStartElapsed = 0L
                    startCastService(app)
                }, 2_000)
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
