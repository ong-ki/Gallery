package com.example.gallery.ui.viewer

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------- OCR

class OcrBlock(val text: String, val box: Rect, val lineBoxes: List<Rect>)

class OcrResult(val bitmap: Bitmap, val blocks: List<OcrBlock>) {
    val fullText: String get() = blocks.joinToString("\n\n") { it.text }
}

private const val MAX_SIDE = 4096

/** Decodes [uri] upright (EXIF applied), software-backed, longest side ≤ [MAX_SIDE]. */
private fun decodeUpright(context: Context, uri: Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            val w = info.size.width; val h = info.size.height
            val s = min(1f, MAX_SIDE.toFloat() / max(w, h))
            if (s < 1f) decoder.setTargetSize((w * s).toInt(), (h * s).toInt())
        }
    }
    val cr = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
    val raw = cr.openInputStream(uri)!!.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample; inMutable = true })
    } ?: error("Cannot decode image")
    val rotation = cr.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
    if (rotation == 0) return raw
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
}

/** On-device Latin text recognition (bundled model, fully offline). */
suspend fun recognizeText(context: Context, uri: Uri): OcrResult {
    val bitmap = withContext(Dispatchers.IO) { decodeUpright(context, uri) }
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        val text = suspendCancellableCoroutine { cont ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        val blocks = text.textBlocks.mapNotNull { b ->
            val box = b.boundingBox ?: return@mapNotNull null
            OcrBlock(b.text, box, b.lines.mapNotNull { it.boundingBox })
        }
        return OcrResult(bitmap, blocks)
    } finally {
        recognizer.close()
    }
}

// ---------------------------------------------------------------- Replace in image

private fun dist(a: Int, b: Int): Int {
    val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
    val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
    val db = (a and 0xFF) - (b and 0xFF)
    return dr * dr + dg * dg + db * db
}

/** Per-channel median of [px]. */
private fun median(px: IntArray, n: Int): Int {
    if (n == 0) return android.graphics.Color.WHITE
    fun ch(shift: Int): Int {
        val v = IntArray(n) { (px[it] shr shift) and 0xFF }
        v.sort(); return v[n / 2]
    }
    return android.graphics.Color.rgb(ch(16), ch(8), ch(0))
}

/**
 * Covers [block] on [bitmap] with its sampled surrounding colour and draws [newText] in its
 * place with matching line height and ink colour. Returns a new bitmap.
 */
fun replaceBlock(bitmap: Bitmap, block: OcrBlock, newText: String): Bitmap {
    val out = bitmap.copy(Bitmap.Config.ARGB_8888, true)
    val w = out.width; val h = out.height
    val pad = max(2, block.box.height() / 12)
    val r = Rect(block.box).apply { inset(-pad, -pad); intersect(0, 0, w, h) }

    // Background: median of a thin ring just outside the padded box.
    val ring = 3
    val outer = Rect(r).apply { inset(-ring, -ring); intersect(0, 0, w, h) }
    val ringPx = IntArray(outer.width() * outer.height())
    var n = 0
    for (y in outer.top until outer.bottom) for (x in outer.left until outer.right) {
        if (!r.contains(x, y)) ringPx[n++] = out.getPixel(x, y)
    }
    val bg = median(ringPx, n)

    // Ink: mean of the 12% of inside pixels furthest from the background.
    val inside = IntArray(block.box.width().coerceAtLeast(1) * block.box.height().coerceAtLeast(1))
    var m = 0
    val ib = Rect(block.box).apply { intersect(0, 0, w, h) }
    for (y in ib.top until ib.bottom) for (x in ib.left until ib.right) inside[m++] = out.getPixel(x, y)
    val ink = if (m == 0) {
        if (dist(bg, android.graphics.Color.BLACK) > dist(bg, android.graphics.Color.WHITE)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    } else {
        val sorted = inside.copyOf(m).sortedByDescending { dist(it, bg) }
        val k = max(1, m * 12 / 100)
        var rs = 0L; var gs = 0L; var bs = 0L
        for (i in 0 until k) { val c = sorted[i]; rs += (c shr 16) and 0xFF; gs += (c shr 8) and 0xFF; bs += c and 0xFF }
        android.graphics.Color.rgb((rs / k).toInt(), (gs / k).toInt(), (bs / k).toInt())
    }

    val canvas = Canvas(out)
    canvas.drawRect(r, Paint().apply { color = bg; style = Paint.Style.FILL })

    val lines = newText.split('\n')
    if (lines.all { it.isBlank() }) return out
    val lineBoxes = block.lineBoxes.ifEmpty { listOf(block.box) }
    val lineH = lineBoxes.map { it.height() }.average().toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textSize = 100f
    }
    // A line's box spans roughly ascent..descent of its glyphs.
    val fm = paint.fontMetrics
    paint.textSize = 100f * lineH / (fm.descent - fm.ascent) * 1.05f
    // Don't run off the right edge of the picture.
    val widest = lines.maxOf { paint.measureText(it) }
    val room = (w - block.box.left).toFloat() - 4f
    if (widest > room) paint.textSize *= room / widest
    val m2 = paint.fontMetrics
    val step = if (lineBoxes.size > 1) {
        (lineBoxes.last().top - lineBoxes.first().top).toFloat() / (lineBoxes.size - 1)
    } else (m2.descent - m2.ascent) * 1.15f
    lines.forEachIndexed { i, line ->
        val lb = lineBoxes.getOrNull(i)
        val left = (lb?.left ?: block.box.left).toFloat()
        val top = lb?.top?.toFloat() ?: (lineBoxes.first().top + step * i)
        val baseline = top + (lineH - (m2.descent - m2.ascent)) / 2f - m2.ascent
        canvas.drawText(line, left, baseline, paint)
    }
    return out
}

private val stamp get() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

/** Saves [bitmap] as a new JPEG in Pictures/Gallery Edits. Returns its uri. */
suspend fun saveEditedCopy(context: Context, bitmap: Bitmap, baseName: String): Uri = withContext(Dispatchers.IO) {
    val name = "${baseName.substringBeforeLast('.')}_edit_$stamp.jpg"
    val cr = context.contentResolver
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Gallery Edits")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = cr.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: error("Cannot create image")
        cr.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        cr.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        uri
    } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Gallery Edits").apply { mkdirs() }
        val file = File(dir, name)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf("image/jpeg"), null)
        Uri.fromFile(file)
    }
}

/** Saves [text] as a .txt in Download/Gallery Text. Returns a readable location. */
suspend fun saveTextFile(context: Context, text: String, baseName: String): String = withContext(Dispatchers.IO) {
    val name = "${baseName.substringBeforeLast('.')}_text_$stamp.txt"
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Gallery Text")
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("Cannot create file")
        context.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }
    } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Gallery Text").apply { mkdirs() }
        File(dir, name).writeText(text)
    }
    "Download/Gallery Text/$name"
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(intent, null))
}

// ---------------------------------------------------------------- UI

private val SheetColor = Color(0xFF1E1A24)
private val Accent = Color(0xFFD6B4F5)
private val PurpleBtn = Color(0xFF7A4FA0)

/** Glass pill shown while recognition runs. */
@Composable
fun TextScanLoading(modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(SheetColor)
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(color = Accent, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text("Reading text…", color = Color.White, fontSize = 14.sp)
    }
}

/**
 * Full-screen text mode: the analysed picture with tappable boxes over each text block,
 * the all-text sheet, per-block edit sheet and "replace in image".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextOverlayScreen(result: OcrResult, fileName: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember(result) { mutableStateOf(result.bitmap) }
    val history = remember(result) { mutableStateListOf<Bitmap>() }
    val edited = remember(result) { mutableStateListOf<Int>() }
    var showAll by remember(result) { mutableStateOf(true) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    BackHandler(onBack = onClose)

    val bw = working.width.toFloat(); val bh = working.height.toFloat()
    val scale = if (box.width == 0) 1f else min(box.width / bw, box.height / bh)
    val ox = (box.width - bw * scale) / 2f
    val oy = (box.height - bh * scale) / 2f

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 64.dp, bottom = 96.dp)
                .navigationBarsPadding()
                .onSizeChanged { box = it }
                .pointerInput(result, scale) {
                    detectTapGestures { p ->
                        val x = (p.x - ox) / scale; val y = (p.y - oy) / scale
                        val hit = result.blocks.indexOfFirst {
                            Rect(it.box).apply { inset(-12, -12) }.contains(x.toInt(), y.toInt())
                        }
                        if (hit >= 0) selected = hit
                    }
                },
        ) {
            Image(working.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                result.blocks.forEachIndexed { i, b ->
                    val tl = Offset(ox + b.box.left * scale - 3f, oy + b.box.top * scale - 3f)
                    val sz = Size(b.box.width() * scale + 6f, b.box.height() * scale + 6f)
                    val c = if (i in edited) Color(0xFF7CE0A3) else Accent
                    drawRoundRect(c.copy(alpha = 0.18f), tl, sz, CornerRadius(8f))
                    drawRoundRect(c, tl, sz, CornerRadius(8f), style = Stroke(2.dp.toPx()))
                }
            }
        }

        // Top bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Close, "Close", tint = Color.White, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Text in image", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text("${result.blocks.size} block${if (result.blocks.size == 1) "" else "s"} · tap a box to edit", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            }
            if (history.isNotEmpty()) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable {
                        working = history.removeAt(history.lastIndex)
                        if (edited.isNotEmpty()) edited.removeAt(edited.lastIndex)
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Undo, "Undo", tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
        }

        // Bottom actions
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(50))
                .background(SheetColor)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarAction(Icons.Outlined.Notes, "All text") { showAll = true }
            if (history.isNotEmpty()) {
                BarAction(Icons.Outlined.SaveAlt, if (saving) "Saving…" else "Save copy") {
                    if (saving) return@BarAction
                    saving = true
                    scope.launch {
                        runCatching { saveEditedCopy(context, working, fileName) }
                            .onSuccess { Toast.makeText(context, "Saved to Pictures/Gallery Edits", Toast.LENGTH_SHORT).show() }
                            .onFailure { Toast.makeText(context, "Couldn't save: ${it.message}", Toast.LENGTH_SHORT).show() }
                        saving = false
                    }
                }
            }
        }
    }

    if (showAll) {
        TextSheet(
            title = "Text in image",
            initial = result.fullText,
            onDismiss = { showAll = false },
            extra = { text ->
                SheetButton(Icons.Outlined.Description, "Save .txt", Modifier.weight(1f)) {
                    scope.launch {
                        runCatching { saveTextFile(context, text, fileName) }
                            .onSuccess { Toast.makeText(context, "Saved to $it", Toast.LENGTH_SHORT).show() }
                            .onFailure { Toast.makeText(context, "Couldn't save: ${it.message}", Toast.LENGTH_SHORT).show() }
                    }
                }
            },
        )
    }

    selected?.let { idx ->
        val block = result.blocks[idx]
        TextSheet(
            title = "Text block",
            initial = block.text,
            note = "Replace draws your text over the original. Works best on plain backgrounds; the original photo is never changed.",
            onDismiss = { selected = null },
            extra = { text ->
                SheetButton(Icons.Outlined.FindReplace, "Replace", Modifier.weight(1f), primary = true) {
                    history.add(working)
                    working = replaceBlock(working, block, text)
                    edited.add(idx)
                    selected = null
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextSheet(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    note: String? = null,
    extra: @Composable androidx.compose.foundation.layout.RowScope.(String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var value by remember(initial) { mutableStateOf(TextFieldValue(initial)) }
    val focus = remember { FocusRequester() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColor,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        scrimColor = Color.Black.copy(alpha = 0.35f),
    ) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 300.dp).focusRequester(focus),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    cursorColor = Accent,
                    focusedContainerColor = Color.White.copy(alpha = 0.06f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                ),
            )
            if (note != null) {
                Spacer(Modifier.height(8.dp))
                Text(note, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetButton(Icons.Outlined.ContentCopy, "Copy", Modifier.weight(1f)) {
                    val sel = value.selection
                    val t = if (sel.collapsed) value.text else value.text.substring(sel.min, sel.max)
                    clipboard.setText(AnnotatedString(t))
                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                }
                SheetButton(Icons.Outlined.IosShare, "Share", Modifier.weight(1f)) { shareText(context, value.text) }
                SheetButton(Icons.Outlined.SelectAll, "Select all", Modifier.weight(1f)) {
                    value = value.copy(selection = TextRange(0, value.text.length))
                    runCatching { focus.requestFocus() }
                }
                extra(value.text)
            }
        }
    }
}

@Composable
private fun SheetButton(icon: ImageVector, label: String, modifier: Modifier, primary: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (primary) PurpleBtn else Color.White.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = if (primary) Color.White else Accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun BarAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = Accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontSize = 13.sp)
    }
}
