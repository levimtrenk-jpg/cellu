package app.cellu.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import app.cellu.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class Release(val version: String, val apkUrl: String, val shaUrl: String?, val notes: String)

sealed class Check {
    data class Newer(val release: Release) : Check()
    object UpToDate : Check()
    object Unreachable : Check()
}

object Updater {
    private const val API = "https://api.github.com/repos/levimtrenk-jpg/cellu/releases/latest"

    private fun get(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 15000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "Cellu/${BuildConfig.VERSION_NAME}")
        try {
            if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }

    /** Pure parsing, unit-testable. */
    fun parseRelease(json: String): Release? {
        val o = JSONObject(json)
        val tag = o.optString("tag_name").ifBlank { return null }
        val assets = o.optJSONArray("assets") ?: return null
        var apk: String? = null; var sha: String? = null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i); val n = a.optString("name"); val u = a.optString("browser_download_url")
            if (n.endsWith(".apk")) apk = u else if (n.endsWith(".apk.sha256")) sha = u
        }
        return apk?.let { Release(tag, it, sha, o.optString("body")) }
    }

    fun check(): Check = try {
        val r = parseRelease(String(get(API))) ?: return Check.Unreachable
        if (Semver.isNewer(r.version, BuildConfig.VERSION_NAME)) Check.Newer(r) else Check.UpToDate
    } catch (e: Exception) { Check.Unreachable }

    /** Downloads the APK and verifies its sha256 against the published checksum. Returns the file, or null if anything does not match. */
    fun download(ctx: Context, r: Release): File? = try {
        val sha = r.shaUrl ?: return null
        val expected = String(get(sha)).trim().substringBefore(' ').lowercase()
        val bytes = get(r.apkUrl)
        val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        if (expected.length != 64 || expected != actual) null
        else File(ctx.cacheDir, "updates").apply { mkdirs() }.resolve("cellu.apk").also { it.writeBytes(bytes) }
    } catch (e: Exception) { null }

    fun canInstall(ctx: Context) = ctx.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(ctx: Context) = ctx.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun install(ctx: Context, apk: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", apk)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
