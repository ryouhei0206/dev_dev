@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.ryo.ideajudge

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** 行ごとの保存結果の表示 */
private data class Note(val text: String, val failed: Boolean = false)

/**
 * 判定済みのアイデアを見直す画面。コメント(Notionの「メモ」)を書き、判定も変えられる。
 * drafts は保存前のコメント。画面を切り替えても消えないように、呼び出し側が持つ。
 */
@Composable
fun ReviewScreen(
    token: String,
    dbId: String,
    drafts: MutableMap<String, String>,
    onOpenJudge: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val client = remember(token, dbId) { NotionClient(token, dbId) }
    val all = remember { mutableStateListOf<Idea>() }
    val saving = remember { mutableStateMapOf<String, Boolean>() }
    val notes = remember { mutableStateMapOf<String, Note>() }
    var cat by remember { mutableStateOf("") }
    var verdict by remember { mutableStateOf("") }
    var noComment by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var openId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        loading = true
        error = null
        scope.launch {
            try {
                val list = client.fetchJudged()
                all.clear(); all.addAll(list)
                notes.clear()
            } catch (e: NotionException) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(client) { load() }
    BackHandler { if (saving.isEmpty()) onOpenJudge() }

    fun save(idea: Idea, changed: Idea, done: String, write: suspend () -> Unit) {
        if (saving.containsKey(idea.id)) return
        saving[idea.id] = true
        notes[idea.id] = Note("保存中…")
        scope.launch {
            try {
                write()
                val i = all.indexOfFirst { it.id == idea.id }
                if (i >= 0) all[i] = changed
                if (changed.memo != idea.memo) drafts.remove(idea.id)
                notes[idea.id] = Note(done)
            } catch (e: NotionException) {
                notes[idea.id] = Note("保存できませんでした。${e.message}", failed = true)
            } finally {
                saving.remove(idea.id)
            }
        }
    }

    val q = query.trim()
    val visible = all.filter { i ->
        // 開いている行は、保存して条件から外れても閉じるまで残す
        i.id == openId || (
            (cat.isEmpty() || i.category == cat) &&
                (verdict.isEmpty() || i.judgement == verdict) &&
                (!noComment || i.memo.isBlank()) &&
                (q.isEmpty() || listOf(i.title, i.summary, i.memo).any { it.contains(q, ignoreCase = true) })
            )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
            Text("アイデア判定", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${all.size}", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(" 件 判定済み", fontSize = 13.sp)
        }
        ModeTabs(review = true, enabled = saving.isEmpty(), onJudge = onOpenJudge, onReview = {})

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "filters") {
                Column {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf("" to "すべて", "ゲーム" to "ゲーム", "アプリ" to "アプリ").forEach { (value, label) ->
                            FilterChip(selected = cat == value, onClick = { cat = value; openId = null }, label = { Text(label) })
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { load() }, enabled = !loading && saving.isEmpty()) { Text("再読込") }
                        TextButton(onClick = onOpenSettings, enabled = saving.isEmpty()) { Text("設定") }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("" to "全判定", "採用" to "採用", "保留" to "保留", "却下" to "却下").forEach { (value, label) ->
                            FilterChip(selected = verdict == value, onClick = { verdict = value; openId = null }, label = { Text(label) })
                        }
                        FilterChip(selected = noComment, onClick = { noComment = !noComment; openId = null }, label = { Text("コメントなし") })
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; openId = null },
                        label = { Text("タイトル・要約・コメントから探す") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            error?.let { msg ->
                item(key = "error") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(2.dp, Red),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(msg, fontSize = 15.sp)
                            TextButton(onClick = { load() }) { Text("もう一度") }
                        }
                    }
                }
            }
            if (loading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
            } else {
                if (visible.isEmpty() && error == null) {
                    item(key = "empty") {
                        Text(
                            if (all.isEmpty()) "判定済みはまだありません" else "当てはまるものはありません",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 32.dp),
                        )
                    }
                }
                items(visible, key = { it.id }) { idea ->
                    ReviewRow(
                        idea = idea,
                        open = idea.id == openId,
                        draft = drafts[idea.id] ?: idea.memo,
                        saving = saving.containsKey(idea.id),
                        note = notes[idea.id],
                        onToggle = { openId = if (openId == idea.id) null else idea.id },
                        onDraft = { drafts[idea.id] = it; notes.remove(idea.id) },
                        onSaveComment = {
                            val memo = (drafts[idea.id] ?: idea.memo).trim()
                            save(idea, idea.copy(memo = memo), if (memo.isEmpty()) "コメントを消しました" else "コメントを保存しました") {
                                client.setMemo(idea.id, memo)
                            }
                        },
                        onVerdict = { v ->
                            save(idea, idea.copy(judgement = v), "「$v」に変えました") { client.setJudgement(idea.id, v, null) }
                        },
                    )
                }
                item(key = "end") { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun ReviewRow(
    idea: Idea,
    open: Boolean,
    draft: String,
    saving: Boolean,
    note: Note?,
    onToggle: () -> Unit,
    onDraft: (String) -> Unit,
    onSaveComment: () -> Unit,
    onVerdict: (String) -> Unit,
) {
    val context = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    val dirty = draft.trim() != idea.memo
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (open) "閉じる" else "開く", onClick = onToggle)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerdictTag(idea.judgement)
                Text("${idea.category.ifBlank { "未分類" }}・${idea.total.fmt()}点", fontSize = 13.sp, color = muted)
                if (dirty) Text("コメント未保存", fontSize = 13.sp, color = muted)
            }
            Spacer(Modifier.height(6.dp))
            Text(idea.title, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
            Text(idea.summary, fontSize = 15.sp, lineHeight = 22.sp, color = muted)
            if (!open && idea.memo.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(color = MaterialTheme.colorScheme.background, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(idea.memo, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(10.dp))
                }
            }
        }
        if (open) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                InfoRow("誰の", idea.who)
                InfoRow("体験・役割", idea.experience)
                InfoRow("作る目的", idea.purpose)
                InfoRow("頭より上回る点", idea.beyondHead)
                InfoRow("最小版", idea.minimal)
                InfoRow("既存チェック", idea.existing)
                InfoRow("手法", idea.method)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraft,
                    enabled = !saving,
                    label = { Text("コメント(理由、こうなら採用 など)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onSaveComment,
                    enabled = dirty && !saving,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp),
                ) { Text("コメントを保存", fontWeight = FontWeight.SemiBold) }
                note?.let {
                    Text(
                        it.text,
                        fontSize = 14.sp,
                        color = if (it.failed) Red else muted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Text("判定を変える", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("却下", "保留", "採用").forEach { v ->
                        ChoiceButton(v, selected = idea.judgement == v, enabled = !saving, modifier = Modifier.weight(1f)) {
                            if (idea.judgement != v) onVerdict(v)
                        }
                    }
                }
                TextButton(onClick = {
                    if (idea.url.startsWith("https://")) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(idea.url)))
                    }
                }) { Text("Notionで開く") }
            }
        }
    }
}

@Composable
private fun VerdictTag(value: String) {
    val filled = value == "採用"
    val line = if (value == "却下") Red else MaterialTheme.colorScheme.primary
    Surface(
        color = if (filled) line else Color.Transparent,
        border = BorderStroke(1.5.dp, line),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            value,
            color = if (filled) MaterialTheme.colorScheme.onPrimary else line,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 1.dp),
        )
    }
}

/** 選んでいる方を塗りつぶすボタン */
@Composable
private fun ChoiceButton(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = if (selected) {
            ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            ButtonDefaults.outlinedButtonColors()
        },
        modifier = modifier.height(48.dp),
    ) { Text(label, fontWeight = FontWeight.SemiBold) }
}

/** 「判定する」と「見直す」の切り替え */
@Composable
fun ModeTabs(review: Boolean, enabled: Boolean, onJudge: () -> Unit, onReview: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        ChoiceButton("判定する", selected = !review, enabled = enabled, modifier = Modifier.weight(1f)) { if (review) onJudge() }
        ChoiceButton("見直す", selected = review, enabled = enabled, modifier = Modifier.weight(1f)) { if (!review) onReview() }
    }
}
