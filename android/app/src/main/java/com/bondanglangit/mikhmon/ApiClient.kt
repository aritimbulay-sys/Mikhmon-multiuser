package com.bondanglangit.mikhmon

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

object ApiClient {
    private const val ENDPOINT = "https://mikhmon.bondanglangit.com/api/mobile.php"
    private const val PREF_NAME = "bl_mikhmon_prefs"
    private const val KEY_COOKIE = "session_cookie"
    private const val KEY_LAST_USER = "last_user"

    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun saveLastUser(ctx: Context, user: String) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAST_USER, user).apply()
    }

    fun getLastUser(ctx: Context): String {
        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_USER, "") ?: ""
    }

    private fun getCookie(ctx: Context): String {
        return ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_COOKIE, "") ?: ""
    }

    private fun saveCookie(ctx: Context, cookie: String) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_COOKIE, cookie).apply()
    }

    fun clearSession(ctx: Context) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().remove(KEY_COOKIE).apply()
    }

    fun get(
        ctx: Context,
        action: String,
        params: Map<String, String> = emptyMap(),
        callback: (JSONObject) -> Unit
    ) {
        val qs = buildString {
            append("?action=").append(URLEncoder.encode(action, "UTF-8"))
            for ((k, v) in params) {
                append("&").append(URLEncoder.encode(k, "UTF-8"))
                    .append("=").append(URLEncoder.encode(v, "UTF-8"))
            }
        }
        request(ctx, "GET", ENDPOINT + qs, null, callback)
    }

    fun post(
        ctx: Context,
        action: String,
        params: Map<String, String> = emptyMap(),
        callback: (JSONObject) -> Unit
    ) {
        val body = params.entries.joinToString("&") { (k, v) ->
            URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
        }
        request(
            ctx,
            "POST",
            "$ENDPOINT?action=${URLEncoder.encode(action, "UTF-8")}",
            body,
            callback
        )
    }

    private fun request(
        ctx: Context,
        method: String,
        urlStr: String,
        postBody: String?,
        callback: (JSONObject) -> Unit
    ) {
        executor.execute {
            val result = try {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 15000
                    readTimeout = 45000
                    setRequestProperty("Accept", "application/json")
                    val cookie = getCookie(ctx)
                    if (cookie.isNotEmpty()) {
                        setRequestProperty("Cookie", cookie)
                    }
                    if (postBody != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    }
                }

                if (postBody != null) {
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                        it.write(postBody)
                        it.flush()
                    }
                }

                val setCookies = conn.headerFields["Set-Cookie"] ?: conn.headerFields["set-cookie"]
                if (!setCookies.isNullOrEmpty()) {
                    for (sc in setCookies) {
                        val nv = sc.split(";")[0].trim()
                        if (nv.startsWith("PHPSESSID=")) {
                            saveCookie(ctx, nv)
                        }
                    }
                }

                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                conn.disconnect()
                JSONObject(text)
            } catch (e: Exception) {
                JSONObject().apply {
                    put("ok", false)
                    put("error", "Koneksi gagal: ${e.message ?: "Periksa jaringan"}")
                }
            }
            mainHandler.post { callback(result) }
        }
    }
}
