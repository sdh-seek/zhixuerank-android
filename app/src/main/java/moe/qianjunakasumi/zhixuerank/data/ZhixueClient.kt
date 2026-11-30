package moe.qianjunakasumi.zhixuerank.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest

/**
 * 智学网接口的极简客户端（不依赖 WebView）。
 *
 * 接口路径参考 anwenhu/zhixuewang-python:
 *   POST /weakPwdLogin             账号密码登录 → 拿 token
 *   GET  /zhixuebao/report/exam/getSubjectDiagnosis  科目百分位 myRank
 *   GET  /zhixuebao/report/exam/getLevelTrend        参考人数 statTotalNum
 *
 * ⚠️ 智学网接口随时改版，sign 规则如需更新，改 buildSign() 即可。
 */
class ZhixueClient(private val ctx: Context) {

    companion object {
        private const val HOST = "https://www.zhixue.com"
        private const val UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        private const val PREFS = "zhixue"
        private const val KEY_TOKEN = "token"
    }

    private val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        private set(v) = prefs.edit().putString(KEY_TOKEN, v).apply()

    fun logout() = prefs.edit().clear().apply()

    /** 账号密码登录，返回 token；失败抛异常 */
    suspend fun login(userName: String, password: String): String = withContext(Dispatchers.IO) {
        val body = buildString {
            append("loginUserName=").append(enc(userName))
            append("&loginPassword=").append(enc(password))
            append("&t=").append(System.currentTimeMillis())
            append("&client=0")
        }
        val json = post("/weakPwdLogin/", body)
        val t = json.optJSONObject("result")?.optString("token")
            ?: throw IllegalStateException(json.optString("message", "登录失败"))
        token = t
        t
    }

    data class SubjectRank(val subject: String, val percentage: Double, val rank: Int, val total: Int)

    /** 拉某场考试各科排名 */
    suspend fun fetchRanks(examId: String): List<SubjectRank> = withContext(Dispatchers.IO) {
        val tk = token ?: throw IllegalStateException("未登录")

        // 1. 各科百分位
        val diag = get("/zhixuebao/report/exam/getSubjectDiagnosis/?examId=$examId", tk)
        val list = diag.optJSONObject("result")?.optJSONArray("list")
            ?: return@withContext emptyList()
        val percents = (0 until list.length()).mapNotNull { i ->
            val o = list.getJSONObject(i)
            o.optString("subjectName") to o.optDouble("myRank", Double.NaN)
        }.filter { !it.second.isNaN() }

        // 2. 参考人数
        val trend = get("/zhixuebao/report/exam/getLevelTrend/?examId=$examId", tk)
        val total = trend.optJSONObject("result")?.optJSONArray("list")
            ?.takeIf { it.length() > 0 }
            ?.getJSONObject(0)?.optInt("statTotalNum", 0) ?: 0

        if (total <= 0) return@withContext emptyList()

        percents.map { (name, pct) ->
            SubjectRank(name, pct, RankCalculator.fromPercentage(pct, total), total)
        }
    }

    // ---- 网络 ----

    private fun conn(path: String): HttpURLConnection = (URL(HOST + path).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 15000
        setRequestProperty("User-Agent", UA)
        setRequestProperty("Referer", "$HOST/")
        setRequestProperty("Accept", "application/json, text/plain, */*")
    }

    private fun get(path: String, tk: String): JSONObject {
        val c = conn(path)
        c.setRequestProperty("token", tk)
        return readJson(c)
    }

    private fun post(path: String, body: String): JSONObject {
        val c = conn(path)
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
        c.outputStream.use { it.write(body.toByteArray()) }
        return readJson(c)
    }

    private fun readJson(c: HttpURLConnection): JSONObject {
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = BufferedInputStream(stream).bufferedReader().readText()
        c.disconnect()
        return JSONObject(text)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** 参考签名：智学网前端用 MD5(param + salt)，salt 变了就改这里 */
    @Suppress("unused")
    private fun buildSign(param: String, salt: String = "dylan"): String {
        val md = MessageDigest.getInstance("MD5")
        return md.digest("$param$salt".toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
