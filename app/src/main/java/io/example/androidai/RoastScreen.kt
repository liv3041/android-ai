package io.example.androidai

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CardBackground = Color(0xFF15161C)
private val CodeBackground = Color(0xFF242630)
private val CardText = Color(0xFFF4F4F6)
private val CardMutedText = Color(0xFFA9ACB8)

private val Style.label: String
    get() = when (this) {
        Style.PLAIN -> "Plain"
        Style.PERSONA -> "Persona"
        Style.EXAMPLES -> "Persona + examples"
    }

private val Memory.label: String
    get() = when (this) {
        Memory.LAST_3 -> "Last 3 roasts"
        Memory.FULL -> "Full memory"
    }

private fun scoreColor(score: Int): Color = when {
    score <= 4 -> Color(0xFFFF5252)
    score <= 7 -> Color(0xFFFFC107)
    else -> Color(0xFF4CAF50)
}

@Composable
fun RoastScreen(
    modifier: Modifier = Modifier,
    viewModel: RoastViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = state.code,
            onValueChange = viewModel::onCodeChange,
            label = { Text("Kotlin code") },
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
            minLines = 5,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth(),
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Style.entries.forEach { style ->
                FilterChip(
                    selected = state.style == style,
                    onClick = { viewModel.onStyleChange(style) },
                    label = { Text(style.label) },
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Memory.entries.forEach { memory ->
                FilterChip(
                    selected = state.memory == memory,
                    onClick = { viewModel.onMemoryChange(memory) },
                    label = { Text(memory.label) },
                    enabled = state.style != Style.PLAIN,
                )
            }
        }

        Button(
            onClick = {
                focusManager.clearFocus()
                viewModel.roast()
            },
            enabled = state.code.isNotBlank() && !state.isStreaming,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
        ) {
            Text(
                if (state.isStreaming) "Roasting..." else "Roast me",
                style = MaterialTheme.typography.titleLarge,
            )
        }

        state.lastUsage?.let { TokenMeter(it, state.roastsSent, state.totalUsage) }
        (state.request as? RequestState.Error)?.let { ErrorCard(it.message, onRetry = viewModel::retry) }

        if (state.reply.isNotBlank()) {
            if (state.isStreaming || (state.request is RequestState.Error && state.roast == null)) {
                Text(state.reply)
            } else {
                ShareableRoast(state.roastedCode, state.reply, state.roast)
            }
        }

        state.memoryError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.history.isNotEmpty()) RoastHistory(state.history, state.averageScore)
    }
}

@Composable
private fun TokenMeter(last: Usage, roastsSent: Int, total: Usage) {
    Column {
        Text(
            "This roast: %,d in + %,d out · $%.4f · past roasts sent: %d"
                .format(last.input, last.output, last.usd, roastsSent),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            "Since opening the app: %,d tokens · $%.4f".format(total.input + total.output, total.usd),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun RoastHistory(history: List<SavedRoast>, averageScore: Double?) {
    Text("Past roasts", style = MaterialTheme.typography.titleLarge)
    averageScore?.let { Text("Average score: %.1f/10".format(it)) }
    history.forEach { item ->
        HorizontalDivider()
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${item.score}/10",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.widthIn(min = 48.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(item.roast)
                Text(
                    text = item.code,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = DateFormat.getDateInstance().format(Date(item.createdAt)),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun ShareableRoast(code: String, reply: String, roast: Roast?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var shareError by remember { mutableStateOf<String?>(null) }
    val animatedScore = remember(roast) { Animatable(0f) }
    val shownScore = animatedScore.value.roundToInt()

    LaunchedEffect(roast) {
        if (roast != null) animatedScore.animateTo(roast.score.toFloat(), tween(1200))
    }

    RoastCard(
        code = code,
        reply = reply,
        roast = roast,
        shownScore = shownScore,
        modifier = Modifier.drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        },
    )

    OutlinedButton(
        onClick = {
            scope.launch {
                shareError = null
                try {
                    shareImage(context, layer.toImageBitmap().asAndroidBitmap())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    shareError = "Could not share: ${e.message ?: "Unknown error"}"
                }
            }
        },
        // Wait for the count-up, so the image always has the final score.
        enabled = roast == null || shownScore == roast.score,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Share")
    }
    shareError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun RoastCard(
    code: String,
    reply: String,
    roast: Roast?,
    shownScore: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBackground)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = code,
            color = CardMutedText,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
        )
        if (roast == null) {
            Text(text = reply, color = CardText)
        } else {
            Text(
                text = roast.roast,
                color = CardText,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = roast.fix,
                color = CardText,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CodeBackground)
                    .padding(12.dp),
            )
            Text(
                text = "$shownScore/10",
                color = scoreColor(roast.score),
                fontSize = 88.sp,
                lineHeight = 92.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Text(
            text = "Roasted by my own AI app · #31DaysOfAndroidAI",
            color = CardMutedText,
            fontSize = 12.sp,
        )
    }
}

private suspend fun shareImage(context: Context, bitmap: Bitmap) {
    val file = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        File(folder, "roast.png").also { file ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share roast"))
}

@Preview
@Composable
private fun RoastCardPreview() {
    RoastCard(
        code = "val name = user!!.profile!!.name!!",
        reply = "",
        roast = Roast(
            roast = "Three !! in one line. That's not null safety, that's a trust exercise.",
            fix = "val name = user?.profile?.name ?: \"Guest\"",
            score = 2,
        ),
        shownScore = 2,
    )
}
