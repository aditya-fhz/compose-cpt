package id.compose.cepat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    App()
                }
            }
        }
    }
}

private val emptyTemplate = """
@Preview
@Composable
fun Main() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Mulai di sini ✨", fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
}
""".trimIndent()

private val snippets = listOf(
    "{ }", "( )", "\"\"", "16.dp", "Modifier.",
    "Text(\"\")",
    "Column { }",
    "Row { }",
    "Box { }",
    "Button(onClick = { }) { }",
    "Spacer(Modifier.height(16.dp))",
    ".fillMaxWidth()",
    ".padding(16.dp)",
    "var x by remember { mutableStateOf(0) }"
)

@Composable
private fun App() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("compose_cepat", Context.MODE_PRIVATE)
    }
    var code by remember {
        mutableStateOf(prefs.getString("code", examples[0].code) ?: examples[0].code)
    }
    var field by remember { mutableStateOf(TextFieldValue(code)) }
    var darkPreview by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var resetKey by remember { mutableIntStateOf(0) }

    val parseResult = remember(code) { runCatching { parseSource(code) } }
    val program = parseResult.getOrNull()
    val error = parseResult.exceptionOrNull()?.message
    val signature = program?.let { programSignature(it) } ?: ""
    val runtime = remember(signature, resetKey) { Runtime() }
    val highlighted = remember(code) { highlightKotlin(code) }
    val lineCount = remember(code) { code.count { it == '\n' } + 1 }

    LaunchedEffect(code) {
        prefs.edit().putString("code", code).apply()
    }

    fun setCode(newCode: String) {
        code = newCode
        field = TextFieldValue(newCode, TextRange(newCode.length))
        resetKey++
    }

    fun insertSnippet(snippet: String) {
        val start = field.selection.start.coerceIn(0, code.length)
        val end = field.selection.end.coerceIn(start, code.length)
        val newCode = code.replaceRange(start, end, snippet)
        code = newCode
        field = TextFieldValue(newCode, TextRange(start + snippet.length))
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "⚡ Compose Cepat",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Tulis Compose, lihat hasilnya langsung",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
            OutlinedButton(
                onClick = { showHelp = true },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 12.dp, vertical = 6.dp
                )
            ) { Text("Bantuan") }
            Spacer(Modifier.width(4.dp))
            TextButton(onClick = { darkPreview = !darkPreview }) {
                Text(if (darkPreview) "☀️" else "🌙", fontSize = 18.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            examples.forEach { example ->
                Chip(
                    label = example.name,
                    selected = code == example.code
                ) { setCode(example.code) }
            }
            Chip(label = "Kosong", selected = code == emptyTemplate) {
                setCode(emptyTemplate)
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth()
                .weight(1.15f)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (darkPreview) Color(0xFF141218) else Color.White)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(20.dp)
                )
        ) {
            MaterialTheme(
                colorScheme = if (darkPreview) darkColorScheme() else lightColorScheme()
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (program != null) {
                        RenderProgram(program, runtime)
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("⚠️", fontSize = 36.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                error ?: "Kode belum bisa dirender",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            Surface(
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clickable { resetKey++ },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    "↻ Reset",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    fontSize = 12.sp
                )
            }
        }

        if (error != null && program == null) {
            Surface(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "⚠ $error",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Kode Kotlin",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                val clipboard = context.getSystemService(
                    Context.CLIPBOARD_SERVICE
                ) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Compose", code))
                Toast.makeText(context, "Kode disalin", Toast.LENGTH_SHORT).show()
            }) { Text("Salin") }
            TextButton(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, code)
                }
                context.startActivity(Intent.createChooser(intent, "Bagikan kode"))
            }) { Text("Bagikan") }
            TextButton(onClick = { setCode("") }) { Text("Bersihkan") }
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            snippets.forEach { snippet ->
                Surface(
                    modifier = Modifier.clickable { insertSnippet(snippet) },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        snippet,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1E1E2E))
        ) {
            Row(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier.width(44.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF181825))
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        (1..lineCount).joinToString("\n"),
                        color = Color(0xFF6C7086),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                BasicTextField(
                    value = TextFieldValue(
                        annotatedString = highlighted,
                        selection = field.selection,
                        composition = field.composition
                    ),
                    onValueChange = { newField ->
                        field = newField
                        code = newField.text
                    },
                    modifier = Modifier.weight(1f)
                        .fillMaxHeight()
                        .padding(12.dp),
                    textStyle = TextStyle(
                        color = Color(0xFFCDD6F4),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    cursorBrush = SolidColor(Color.White),
                    decorationBox = { innerTextField ->
                        Box {
                            if (code.isEmpty()) {
                                Text(
                                    "Tulis kode @Preview di sini…",
                                    color = Color(0xFF6C7086),
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }
        }

        Text(
            "Column • Row • Box • Text • Button • Card • TextField • Switch • " +
                "Slider • LazyColumn • state • if/when/for",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            fontSize = 11.sp,
            color = Color.Gray
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("Cara pakai") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Tulis fungsi @Preview seperti di Android Studio. " +
                            "Import dan package boleh ada, akan diabaikan.\n\n" +
                            "Yang didukung:\n" +
                            "• Layout: Column, Row, Box, Spacer, Scaffold, LazyColumn, LazyRow\n" +
                            "• Komponen: Text, Button, Card, Surface, TextField, " +
                            "Switch, Checkbox, RadioButton, Slider, Icon, Image, " +
                            "TopAppBar, NavigationBar, Tab, Chip, Dialog, Snackbar\n" +
                            "• Modifier: padding, fillMaxWidth/Height/Size, size, " +
                            "background, clip, border, clickable, weight, align, " +
                            "verticalScroll, alpha, rotate, scale, shadow\n" +
                            "• Kotlin: val/var, remember + mutableStateOf, " +
                            "if/else, when, for, listOf, string template, " +
                            "fungsi buatan sendiri\n\n" +
                            "Catatan: ini interpreter ringan, bukan compiler Kotlin. " +
                            "Icon ditampilkan sebagai emoji dan Image sebagai placeholder. " +
                            "Kode yang sama tetap bisa ditempel ke Android Studio."
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(50),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

private fun highlightKotlin(code: String): AnnotatedString {
    return buildAnnotatedString {
        append(code)
        fun paint(regex: Regex, color: Color, italic: Boolean = false) {
            regex.findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(
                        color = color,
                        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal
                    ),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }
        paint(Regex("""\b[A-Z][A-Za-z0-9_]*\b"""), Color(0xFF89DCEB))
        paint(Regex("""\b[a-z][A-Za-z0-9_]*(?=\s*\()"""), Color(0xFF89B4FA))
        paint(
            Regex(
                """\b(val|var|fun|if|else|when|for|while|return|by|in|is|as|""" +
                    """null|true|false|import|package|class|object|data|sealed|""" +
                    """override|private|public|internal|lateinit|const)\b"""
            ),
            Color(0xFFCBA6F7)
        )
        paint(Regex("""\b0x[0-9A-Fa-f_]+\b|\b\d+(?:\.\d+)?[fL]?\b"""), Color(0xFFFAB387))
        paint(Regex("""@[A-Za-z_][A-Za-z0-9_]*"""), Color(0xFFF9E2AF))
        paint(
            Regex(""""(?:\\.|[^"\\])*"|'[^']'"""),
            Color(0xFFA6E3A1)
        )
        paint(Regex("""//.*|/\*[\s\S]*?\*/"""), Color(0xFF6C7086), italic = true)
    }
}
