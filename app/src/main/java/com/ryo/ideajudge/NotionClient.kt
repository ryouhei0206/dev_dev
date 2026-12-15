package com.ryo.ideajudge

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Idea(
    val id: String,
    val url: String,
    val title: String,
    val category: String,
    val total: Double?,
    val expectation: Double?,
    val betrayal: Double?,
    val logic: Double?,
    val summary: String,
    val who: String,
    val experience: String,
    val purpose: String,
    val beyondHead: String,
    val minimal: String,
    val existing: String,
    val method: String,
    val memo: String,
    val judgement: String,
)

private val JUDGED = listOf("採用", "保留", "却下")

class NotionException(message: String) : Exception(message)

class NotionClient(private val token: String, databaseId: String) {

    private val dbId = databaseId.trim().replace("-", "")
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val json = "application/json; charset=utf-8".toMediaType()

    /** 判定が「未判定」のアイデアを総合点の高い順に全件取る */
    suspend fun fetchUndecided(): List<Idea> = query(
        filter = JSONObject()
            .put("property", "判定")
            .put("select", JSONObject().put("equals", "未判定")),
        sort = JSONObject().put("property", "総合点").put("direction", "descending"),
    )

    /** 判定済み(採用・保留・却下)のアイデアを、最後に変えた順に全件取る */
    suspend fun fetchJudged(): List<Idea> {
        val any = JSONArray()
        JUDGED.forEach { v ->
            any.put(JSONObject().put("property", "判定").put("select", JSONObject().put("equals", v)))
        }
        return query(
            filter = JSONObject().put("or", any),
            sort = JSONObject().put("timestamp", "last_edited_time").put("direction", "descending"),
        )
    }

    private suspend fun query(filter: JSONObject, sort: JSONObject): List<Idea> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Idea>()
        var cursor: String? = null
        do {
            val body = JSONObject()
                .put("page_size", 100)
                .put("filter", filter)
                .put("sorts", JSONArray().put(sort))
            if (cursor != null) body.put("start_cursor", cursor)
            val res = call("POST", "https://api.notion.com/v1/databases/$dbId/query", body)
            val results = res.optJSONArray("results") ?: JSONArray()
            for (i in 0 until results.length()) out += parse(results.getJSONObject(i))
            cursor = if (res.optBoolean("has_more")) res.optString("next_cursor", "").ifBlank { null } else null
        } while (cursor != null)
        out
    }

    /** 判定(とメモ)を書き込む。memo が null ならメモは変えない */
    suspend fun setJudgement(pageId: String, judgement: String, memo: String?) = withContext(Dispatchers.IO) {
        val props = JSONObject()
            .put("判定", JSONObject().put("select", JSONObject().put("name", judgement)))
        if (memo != null) props.put("メモ", richText(memo))
        patch(pageId, props)
    }

    /** メモだけを書き込む。空文字ならメモを消す */
    suspend fun setMemo(pageId: String, memo: String) = withContext(Dispatchers.IO) {
        patch(pageId, JSONObject().put("メモ", richText(memo)))
    }

    private fun patch(pageId: String, props: JSONObject) {
        call("PATCH", "https://api.notion.com/v1/pages/$pageId", JSONObject().put("properties", props))
    }

    /** Notionは1つの文字列が2000文字までなので、長いメモは分けて送る */
    private fun richText(text: String): JSONObject {
        val rich = JSONArray()
        text.chunked(2000).forEach { rich.put(JSONObject().put("text", JSONObject().put("content", it))) }
        return JSONObject().put("rich_text", rich)
    }

    private fun call(method: String, url: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Notion-Version", "2022-06-28")
            .method(method, body.toString().toRequestBody(json))
            .build()
        try {
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (resp.isSuccessful) return JSONObject(text)
                val msg = runCatching { JSONObject(text).optString("message") }.getOrDefault("")
                throw NotionException(
                    when (resp.code) {
                        401 -> "トークンが正しくありません。設定でNotionのトークンを確認してください。"
                        403, 404 -> "データベースが見つかりません。接続用トークンなら「アイデア量産」ページの「…」→「接続」に追加されているか、パーソナルアクセストークンなら「アイデア量産」があるワークスペースで作ったかを確認してください。"
                        429 -> "Notionへのアクセスが多すぎます。少し待ってからもう一度試してください。"
                        else -> "Notionでエラーになりました(${resp.code})。$msg"
                    }
                )
            }
        } catch (e: IOException) {
            throw NotionException("通信できませんでした。電波の状態を確認してください。")
        }
    }

    private fun parse(page: JSONObject): Idea {
        val p = page.optJSONObject("properties") ?: JSONObject()
        fun text(name: String): String {
            val prop = p.optJSONObject(name) ?: return ""
            val arr = prop.optJSONArray(prop.optString("type")) ?: return ""
            val sb = StringBuilder()
            for (i in 0 until arr.length()) sb.append(arr.getJSONObject(i).optString("plain_text"))
            return sb.toString()
        }
        fun select(name: String): String =
            p.optJSONObject(name)?.optJSONObject("select")?.optString("name").orEmpty()
        fun number(name: String): Double? {
            val prop = p.optJSONObject(name) ?: return null
            return if (prop.isNull("number")) null else prop.optDouble("number")
        }
        return Idea(
            id = page.getString("id"),
            url = page.optString("url"),
            title = text("タイトル").ifBlank { "(無題)" },
            category = select("カテゴリ"),
            total = number("総合点"),
            expectation = number("期待"),
            betrayal = number("裏切り"),
            logic = number("論理"),
            summary = text("一文要約"),
            who = text("誰の"),
            experience = text("体験・役割"),
            purpose = select("作る目的"),
            beyondHead = text("頭より上回る点"),
            minimal = text("最小版"),
            existing = select("既存チェック"),
            method = select("手法"),
            memo = text("メモ"),
            judgement = select("判定"),
        )
    }
}
