package app.antiscroll.core

import org.json.JSONObject

/** Dernière version publiée sur GitHub, avec l'APK à télécharger. */
data class ReleaseInfo(val version: String, val apkUrl: String, val apkSize: Long)

object Versions {
    /** « v0.1.12 » ou « 0.1.0-dev » → [0, 1, 12] / [0, 1, 0] ; null si illisible. */
    fun parse(raw: String): List<Int>? {
        val core = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        if (core.isEmpty()) return null
        return core.split('.').map { it.toIntOrNull() ?: return null }
    }

    /** Vrai seulement si [remote] est strictement plus récente que [installed]. */
    fun isNewer(remote: String, installed: String): Boolean {
        val r = parse(remote) ?: return false
        val i = parse(installed) ?: return false
        for (k in 0 until maxOf(r.size, i.size)) {
            val a = r.getOrElse(k) { 0 }
            val b = i.getOrElse(k) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}

/**
 * Lit la réponse de l'API GitHub `releases/latest`.
 * Prend l'APK signé (sans « -debug ») s'il existe, sinon le premier APK.
 */
fun parseLatestRelease(json: String): ReleaseInfo? = runCatching {
    val o = JSONObject(json)
    if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null
    val tag = o.optString("tag_name").takeIf { Versions.parse(it) != null } ?: return null
    val assets = o.optJSONArray("assets") ?: return null
    val apks = (0 until assets.length()).map { assets.getJSONObject(it) }
        .filter { it.optString("name").endsWith(".apk", ignoreCase = true) && it.optString("browser_download_url").startsWith("https://") }
    val apk = apks.firstOrNull { !it.optString("name").contains("-debug") } ?: apks.firstOrNull() ?: return null
    ReleaseInfo(tag.removePrefix("v"), apk.getString("browser_download_url"), apk.optLong("size", 0))
}.getOrNull()
