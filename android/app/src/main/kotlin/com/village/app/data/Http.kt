package com.village.app.data

import com.village.app.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ApiException(message: String) : Exception(message)

/** 极简 HTTP 客户端：统一解析 { code, msg, data } 结构 */
object Http {
    private val JSON = "application/json; charset=utf-8".toMediaType()

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun url(path: String) = Store.baseUrl + path

    fun get(path: String): JSONObject {
        if (BuildConfig.DEMO) Demo.handle("GET", path, null)?.let { return it }
        val b = Request.Builder().url(url(path)).get()
        Store.token?.let { b.header("Authorization", "Bearer $it") }
        return exec(b.build())
    }

    fun post(path: String, body: JSONObject? = null): JSONObject {
        if (BuildConfig.DEMO) Demo.handle("POST", path, body)?.let { return it }
        val b = Request.Builder().url(url(path))
            .post((body?.toString() ?: "{}").toRequestBody(JSON))
        Store.token?.let { b.header("Authorization", "Bearer $it") }
        return exec(b.build())
    }

    fun delete(path: String): JSONObject {
        if (BuildConfig.DEMO) Demo.handle("DELETE", path, null)?.let { return it }
        val b = Request.Builder().url(url(path)).delete()
        Store.token?.let { b.header("Authorization", "Bearer $it") }
        return exec(b.build())
    }

    private fun exec(req: Request): JSONObject {
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string() ?: ""
            if (text.isBlank()) throw ApiException("服务器无响应（HTTP ${resp.code}）")
            val o = try {
                JSONObject(text)
            } catch (e: Exception) {
                throw ApiException("服务器返回异常（HTTP ${resp.code}）")
            }
            if (o.optInt("code", -1) != 0) throw ApiException(o.optString("msg", "请求失败"))
            // data 既可能是对象也可能是数组，数组统一包成 { list: [...] } 供上层读取
            return when (val d = o.opt("data")) {
                is JSONObject -> d
                is JSONArray -> JSONObject().put("list", d)
                else -> JSONObject()
            }
        }
    }
}

// ---------- JSON 便捷读取 ----------
fun JSONObject.str(k: String): String = optString(k, "")
fun JSONObject.long(k: String): Long = optLong(k, 0L)
fun JSONObject.int(k: String): Int = optInt(k, 0)
fun JSONObject.bool(k: String): Boolean = optBoolean(k, false)
fun JSONObject.arr(k: String): JSONArray = optJSONArray(k) ?: JSONArray()
fun JSONObject.obj(k: String): JSONObject? = optJSONObject(k)
fun JSONObject.isNull(k: String): Boolean = !has(k) || isNull(k)
