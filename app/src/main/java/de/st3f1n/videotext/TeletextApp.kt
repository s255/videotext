package de.st3f1n.videotext

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val Black = Color(0xFF000000)
private val Red = Color(0xFFFF0000)
private val Green = Color(0xFF00FF00)
private val Yellow = Color(0xFFFFFF00)
private val Blue = Color(0xFF0000FF)
private val Magenta = Color(0xFFFF00FF)
private val Cyan = Color(0xFF00FFFF)
private val White = Color(0xFFFFFFFF)
private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

@Composable
fun VideotextApp(request: State<OpenRequest>) {
    val context = LocalContext.current
    val font = FontFamily(Font(R.font.bedstead))
    val style = TextStyle(fontFamily = font, fontSize = 18.sp, letterSpacing = 0.5.sp)
    var screen by rememberSaveable { mutableStateOf("list") }
    var grokId by rememberSaveable { mutableStateOf<String?>(null) }
    var todos by remember { mutableStateOf(TodoStore.load(context)) }
    val focus = remember { FocusRequester() }
    var focusTick by remember { mutableIntStateOf(0) }

    fun reload() {
        todos = TodoStore.load(context)
        TodoWidget.updateWidgets(context)
    }

    LaunchedEffect(request.value.nonce) {
        val open = request.value
        if (open.nonce == 0L) return@LaunchedEffect
        when {
            open.grokId != null -> {
                screen = "grok"
                grokId = open.grokId
            }
            open.focusNew -> {
                screen = "list"
                focusTick++
            }
        }
    }

    BackHandler(enabled = screen != "list") { screen = "list" }

    Column(
        Modifier
            .fillMaxSize()
            .background(Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Header(style)
        when (screen) {
            "key" -> KeyPage(style) { screen = "list" }
            "grok" -> GrokPage(
                style = style,
                todo = todos.firstOrNull { it.id == grokId },
                onBack = { screen = "list" },
                onNeedKey = { screen = "key" },
                onChanged = { reload() },
            )
            else -> ListPage(
                style = style,
                todos = todos,
                focus = focus,
                focusTick = focusTick,
                onOpenKey = { screen = "key" },
                onChanged = { reload() },
                onGrok = { id ->
                    if (Keys.get(context).isBlank()) screen = "key" else {
                        grokId = id
                        screen = "grok"
                    }
                },
            )
        }
    }
}

@Composable
private fun Header(style: TextStyle) {
    var time by remember { mutableStateOf(LocalTime.now().format(clock)) }
    LaunchedEffect(Unit) {
        while (true) {
            time = LocalTime.now().format(clock)
            delay(1000)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Blue)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Vt("100", Yellow, style)
        Spacer(Modifier.width(10.dp))
        Vt("VIDEOTEXT", White, style, Modifier.weight(1f))
        Vt(time, Cyan, style)
    }
}

@Composable
private fun ColumnScope.ListPage(
    style: TextStyle,
    todos: List<Todo>,
    focus: FocusRequester,
    focusTick: Int,
    onOpenKey: () -> Unit,
    onChanged: () -> Unit,
    onGrok: (String) -> Unit,
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var draft by rememberSaveable { mutableStateOf("") }

    fun submit() {
        if (TodoStore.add(context, draft) != null) {
            draft = ""
            keyboard?.hide()
            onChanged()
        }
    }

    LaunchedEffect(focusTick) {
        if (focusTick > 0) focus.requestFocus()
    }

    Column(Modifier.weight(1f).fillMaxWidth()) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Vt("AUFGABEN", Yellow, style.copy(fontSize = 26.sp), Modifier.weight(1f))
        Vt("101", Magenta, style, Modifier.clickable(onClick = onOpenKey))
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        if (todos.isEmpty()) {
            item { Vt("KEINE EINTRÄGE", White, style, Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
        }
        items(todos, key = { it.id }) { todo ->
            SwipeRow(
                text = todo.text.uppercase(Locale.GERMAN),
                style = style,
                onDelete = {
                    TodoStore.delete(context, todo.id)
                    onChanged()
                },
                onGrok = { onGrok(todo.id) },
            )
        }
    }
    Vt(
        "LINKS LÖSCHT    RECHTS GROK",
        Magenta,
        style.copy(fontSize = 14.sp),
        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Vt(">", Green, style)
        BasicTextField(
            value = draft,
            onValueChange = { draft = it },
            textStyle = style.copy(color = Green),
            cursorBrush = SolidColor(Cyan),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus)
                .padding(horizontal = 8.dp),
            decorationBox = { inner ->
                Box {
                    if (draft.isEmpty()) Vt("NEUE AUFGABE", Green.copy(alpha = 0.45f), style)
                    inner()
                }
            },
        )
        Vt(
            "OK",
            Black,
            style,
            Modifier
                .background(if (draft.isBlank()) Green.copy(alpha = 0.35f) else Yellow)
                .clickable(onClick = ::submit)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
    }
}

@Composable
private fun SwipeRow(text: String, style: TextStyle, onDelete: () -> Unit, onGrok: () -> Unit) {
    var offset by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxWidth().clipToBounds()) {
        Row(
            Modifier.matchParentSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Vt("GROK", Cyan, style)
            Spacer(Modifier.weight(1f))
            Vt("LÖSCHEN", Red, style)
        }
        Vt(
            text,
            White,
            style,
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(offset.roundToInt(), 0) }
                .background(Black)
                .pointerInput(text) {
                    val threshold = 96.dp.toPx()
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, drag ->
                            offset = (offset + drag).coerceIn(-size.width.toFloat(), size.width.toFloat())
                        },
                        onDragEnd = {
                            when {
                                offset <= -threshold -> onDelete()
                                offset >= threshold -> {
                                    offset = 0f
                                    onGrok()
                                }
                                else -> offset = 0f
                            }
                        },
                    )
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            maxLines = 2,
        )
    }
}

@Composable
private fun ColumnScope.GrokPage(
    style: TextStyle,
    todo: Todo?,
    onBack: () -> Unit,
    onNeedKey: () -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    var raw by rememberSaveable(todo?.id) { mutableStateOf<String?>(null) }
    var error by rememberSaveable(todo?.id) { mutableStateOf<String?>(null) }
    var busy by remember(todo?.id) { mutableStateOf(false) }

    LaunchedEffect(todo?.id) {
        val item = todo ?: return@LaunchedEffect
        if (raw != null || error != null || busy) return@LaunchedEffect
        val key = Keys.get(context)
        if (key.isBlank()) {
            onNeedKey()
            return@LaunchedEffect
        }
        busy = true
        val result = withContext(Dispatchers.IO) { runCatching { Grok.ask(key, item.text) } }
        busy = false
        result.fold(
            onSuccess = { raw = it.raw },
            onFailure = { error = it.message?.ifBlank { null } ?: "KEINE ANTWORT" },
        )
    }

    val reply = raw?.let(::parseReply)
    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
        Vt("200  GROK", Yellow, style.copy(fontSize = 26.sp))
        Spacer(Modifier.padding(top = 8.dp))
        if (todo == null) {
            Vt("EINTRAG WEG", Red, style)
        } else {
            Vt(todo.text.uppercase(Locale.GERMAN), White, style, maxLines = 4)
            Spacer(Modifier.padding(top = 10.dp))
            when {
                busy -> Vt("GROK DENKT", Cyan, style)
                error != null -> Vt(error!!.uppercase(Locale.GERMAN), Red, style, maxLines = 6)
                reply != null && reply.klar.isBlank() && reply.steps.isEmpty() ->
                    Vt(reply.raw, Cyan, style, maxLines = 12)
                reply != null -> {
                    if (reply.klar.isNotBlank()) {
                        Vt("KLAR", Yellow, style)
                        Vt(reply.klar, White, style, maxLines = 4)
                    }
                    if (reply.steps.isNotEmpty()) {
                        Spacer(Modifier.padding(top = 8.dp))
                        Vt("SCHRITTE", Yellow, style)
                        reply.steps.forEachIndexed { index, step ->
                            Vt("${index + 1}  $step", Cyan, style, maxLines = 3)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (reply != null && todo != null && reply.klar.isNotBlank()) {
            KeyButton("ÜBERNEHMEN", Green, style) {
                TodoStore.replace(context, todo.id, reply.klar)
                onChanged()
                onBack()
            }
        }
        if (reply != null && reply.steps.isNotEmpty()) {
            KeyButton("SCHRITTE DAZU", Cyan, style) {
                TodoStore.addSteps(context, reply.steps)
                onChanged()
                onBack()
            }
        }
        KeyButton("ZURÜCK", Blue, style, White, onBack)
    }
}

@Composable
private fun ColumnScope.KeyPage(style: TextStyle, onDone: () -> Unit) {
    val context = LocalContext.current
    var value by rememberSaveable { mutableStateOf(Keys.get(context)) }
    var shown by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
        Vt("101  SCHLÜSSEL", Yellow, style.copy(fontSize = 26.sp))
        Spacer(Modifier.padding(top = 8.dp))
        Vt("XAI API SCHLÜSSEL", White, style)
        Vt("AUS DER XAI-KONSOLE", Cyan, style.copy(fontSize = 14.sp))
        Spacer(Modifier.padding(top = 10.dp))
        BasicTextField(
            value = value,
            onValueChange = { value = it.filterNot(Char::isWhitespace) },
            textStyle = style.copy(color = Green),
            cursorBrush = SolidColor(Cyan),
            singleLine = true,
            visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().background(Color(0xFF001800)).padding(8.dp),
        )
        Spacer(Modifier.padding(top = 8.dp))
        KeyButton(if (shown) "VERBERGEN" else "ZEIGEN", Magenta, style) { shown = !shown }
        Spacer(Modifier.weight(1f))
        KeyButton("SPEICHERN", Yellow, style) {
            Keys.set(context, value)
            onDone()
        }
        KeyButton("ZURÜCK", Blue, style, White, onDone)
    }
}

@Composable
private fun KeyButton(
    label: String,
    color: Color,
    style: TextStyle,
    ink: Color = Black,
    onClick: () -> Unit,
) {
    Vt(
        label,
        ink,
        style,
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(color)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun Vt(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    androidx.compose.foundation.text.BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
