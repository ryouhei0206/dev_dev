@file:OptIn(ExperimentalMaterial3Api::class)

package com.ryo.ideajudge

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private const val DEFAULT_DB = "43770ef686bd81eb89e8d3371361efc9"
internal val Red = Color(0xFFE8251A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        setContent {
            val dark = isSystemInDarkTheme()
            val scheme = if (dark) {
                darkColorScheme(
                    primary = Color(0xFFF2F4F5), onPrimary = Color(0xFF16191C),
                    background = Color(0xFF16191C), surface = Color(0xFF22272B),
                    error = Red,
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0B0D0E), onPrimary = Color.White,
                    background = Color(0xFFD5DBE0), surface = Color.White,
                    error = Red,
                )
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    App(prefs)
                }
            }
        }
    }
}

@Composable
fun App(prefs: SharedPreferences) {
    var token by remember { mutableStateOf(prefs.getString("token", "").orEmpty()) }
    var dbId by remember { mutableStateOf(prefs.getString("db", DEFAULT_DB).orEmpty().ifBlank { DEFAULT_DB }) }
    var showSettings by remember { mutableStateOf(token.isBlank()) }
    var review by remember { mutableStateOf(false) }
    val drafts = remember { mutableStateMapOf<String, String>() }

    if (showSettings) {
        SettingsScreen(
            token = token,
            dbId = dbId,
            canCancel = token.isNotBlank(),
            onSave = { t, d ->
                token = t.trim()
                dbId = d.trim().ifBlank { DEFAULT_DB }
                prefs.edit().putString("token", token).putString("db", dbId).apply()
                showSettings = false
            },
            onCancel = { showSettings = false },
        )
    } else if (review) {
        ReviewScreen(
            token = token,
            dbId = dbId,
            drafts = drafts,
            onOpenJudge = { review = false },
            onOpenSettings = { showSettings = true },
        )
    } else {
        JudgeScreen(
            token = token,
            dbId = dbId,
            onOpenReview = { review = true },
            onOpenSettings = { showSettings = true },
        )
    }
}

@Composable
fun SettingsScreen(
    token: String,
    dbId: String,
    canCancel: Boolean,
    onSave: (String, String) -> Unit,
    onCancel: () -> Unit,
) {
    var t by remember { mutableStateOf(token) }
    var d by remember { mutableStateOf(dbId) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Notionとの接続", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "おすすめ:パーソナルアクセストークン\n" +
                "1. notion.so/developers/tokens を開き「New token」\n" +
                "2. 名前を付け、Notion APIにチェックして作成\n" +
                "3. 表示されたトークンをコピーし、下に貼り付けて保存\n\n" +
                "(接続用トークンを使う場合は、「アイデア量産」ページの「…」→「接続」にも追加が必要)",
            fontSize = 15.sp,
        )
        OutlinedTextField(
            value = t,
            onValueChange = { t = it },
            label = { Text("Notionのトークン") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = d,
            onValueChange = { d = it },
            label = { Text("データベースID(通常は変更不要)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("トークンはこのスマホの中だけに保存されます。", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { onSave(t, d) }, enabled = t.isNotBlank(), modifier = Modifier.height(52.dp)) {
                Text("保存", fontSize = 17.sp)
            }
            if (canCancel) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.height(52.dp)) { Text("戻る", fontSize = 17.sp) }
            }
        }
    }
}

internal fun Double?.fmt(): String =
    this?.let { if (it % 1.0 == 0.0) it.toInt().toString() else String.format("%.2f", it) } ?: "–"

@Composable
fun JudgeScreen(token: String, dbId: String, onOpenReview: () -> Unit, onOpenSettings: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val client = remember(token, dbId) { NotionClient(token, dbId) }
    val all = remember { mutableStateListOf<Idea>() }
    val history = remember { mutableStateListOf<Idea>() }
    var cat by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun load() {
        loading = true
        error = null
        scope.launch {
            try {
                val list = client.fetchUndecided()
                all.clear(); all.addAll(list)
                history.clear()
            } catch (e: NotionException) {
                error = e.message; retry = { load() }
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(client) { load() }

    val visible = all.filter { cat.isEmpty() || it.category == cat }
    val current = visible.firstOrNull()
    var memo by remember(current?.id) { mutableStateOf(current?.memo.orEmpty()) }
    var offsetX by remember(current?.id) { mutableFloatStateOf(0f) }

    fun judge(value: String) {
        val idea = current ?: return
        if (busy) return
        val trimmed = memo.trim()
        val newMemo = if (trimmed == idea.memo) null else trimmed
        busy = true
        error = null
        all.remove(idea)
        scope.launch {
            try {
                client.setJudgement(idea.id, value, newMemo)
                history.add(idea.copy(memo = newMemo ?: idea.memo))
            } catch (e: NotionException) {
                all.add(0, idea)
                error = e.message; retry = { judge(value) }
            } finally {
                busy = false
            }
        }
    }

    fun undo() {
        if (busy || history.isEmpty()) return
        val idea = history.removeAt(history.lastIndex)
        busy = true
        error = null
        scope.launch {
            try {
                client.setJudgement(idea.id, "未判定", null)
                all.add(0, idea)
            } catch (e: NotionException) {
                history.add(idea)
                error = e.message; retry = { undo() }
            } finally {
                busy = false
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { judge("却下") },
                        enabled = current != null && !busy,
                        border = BorderStroke(2.dp, Red),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) { Text("却下", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    OutlinedButton(
                        onClick = { judge("保留") },
                        enabled = current != null && !busy,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) { Text("保留", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    Button(
                        onClick = { judge("採用") },
                        enabled = current != null && !busy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) { Text("採用", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                }
                TextButton(
                    onClick = { undo() },
                    enabled = history.isNotEmpty() && !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("1つ戻す") }
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                Text("アイデア判定", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${all.size}", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(" 件 未判定", fontSize = 13.sp)
            }
            ModeTabs(review = false, enabled = !busy, onJudge = {}, onReview = onOpenReview)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                listOf("" to "すべて", "ゲーム" to "ゲーム", "アプリ" to "アプリ").forEach { (value, label) ->
                    FilterChip(selected = cat == value, onClick = { cat = value }, label = { Text(label) })
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { load() }, enabled = !busy && !loading) { Text("再読込") }
                TextButton(onClick = onOpenSettings) { Text("設定") }
            }

            error?.let { msg ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(2.dp, Red),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(msg, fontSize = 15.sp)
                        retry?.let { r ->
                            TextButton(onClick = { error = null; r() }) { Text("もう一度") }
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Notionのアイデア在庫を読み込み中")
                    }
                    current == null -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            if (all.isEmpty()) "未判定はありません" else "このカテゴリは判定済み",
                            fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        )
                        Text("次の補充を待つか、再読込してください")
                    }
                    else -> Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 4.dp)
                            .graphicsLayer {
                                translationX = offsetX
                                rotationZ = offsetX / 60f
                            }
                            .pointerInput(current.id) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        when {
                                            offsetX > 280f -> judge("採用")
                                            offsetX < -280f -> judge("却下")
                                            else -> offsetX = 0f
                                        }
                                    },
                                    onDragCancel = { offsetX = 0f },
                                ) { change, amount ->
                                    change.consume()
                                    offsetX += amount
                                }
                            },
                    ) {
                        IdeaCard(
                            idea = current,
                            memo = memo,
                            onMemo = { memo = it },
                            onOpen = {
                                if (current.url.startsWith("https://")) {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(current.url)))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IdeaCard(idea: Idea, memo: String, onMemo: (String) -> Unit, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    idea.category.ifBlank { "未分類" },
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(PaddingValues(horizontal = 10.dp, vertical = 2.dp)),
                )
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(idea.total.fmt(), fontSize = 38.sp, fontWeight = FontWeight.Bold)
                Text(
                    "期待 ${idea.expectation.fmt()}・裏切り ${idea.betrayal.fmt()}・論理 ${idea.logic.fmt()}",
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(idea.title, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
        Spacer(Modifier.height(6.dp))
        Text(idea.summary, fontSize = 17.sp, lineHeight = 25.sp)
        Spacer(Modifier.height(12.dp))
        InfoRow("誰の", idea.who)
        InfoRow("体験・役割", idea.experience)
        InfoRow("作る目的", idea.purpose)
        InfoRow("頭より上回る点", idea.beyondHead)
        InfoRow("最小版", idea.minimal)
        InfoRow("既存チェック", idea.existing)
        InfoRow("手法", idea.method)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = memo,
            onValueChange = onMemo,
            label = { Text("メモ(任意)。判定と一緒に保存") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
        TextButton(onClick = onOpen) { Text("Notionで開く") }
        Text("右にスワイプで採用、左にスワイプで却下", fontSize = 12.sp)
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            label,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            modifier = Modifier.width(104.dp),
        )
        Text(value, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
    }
}
