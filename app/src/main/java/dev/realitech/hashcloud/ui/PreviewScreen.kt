package dev.realitech.hashcloud.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.pdf.PdfRenderer
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ExifInterface
import android.media.MediaPlayer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.text.format.DateUtils
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ScrollView
import android.widget.TextView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.MAX_PREVIEW_TEXT
import dev.realitech.hashcloud.data.PreviewType
import dev.realitech.hashcloud.data.TextPreview
import dev.realitech.hashcloud.data.pageBitmapSize
import dev.realitech.hashcloud.data.readTextPreview
import dev.realitech.hashcloud.data.sampleSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

/** Shows a file inside the app. [download] returns the local copy, or null when it can't be fetched. */
@Composable
fun PreviewScreen(
    file: CloudFile,
    type: PreviewType,
    download: suspend (onProgress: (Long) -> Unit) -> File?,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onOpenExternally: () -> Unit,
) {
    // Bumped to download again.
    var attempt by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        TopBar(file.name, onBack, actionsWidth = 112.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIconButton(Icons.Filled.Share, stringResource(R.string.share), onShare)
                RoundIconButton(
                    Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.open_in_another_app), onOpenExternally,
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(file.id, attempt) {
                var received by remember { mutableLongStateOf(0) }
                val blob by produceState<Loaded<File>>(Loaded.Pending) {
                    value = Loaded.of(download { received = it })
                }
                Content(
                    blob,
                    failure = { Message(stringResource(R.string.preview_download_failed), stringResource(R.string.retry)) { attempt++ } },
                    progress = { if (file.size > 0) received.toFloat() / file.size else 0f },
                ) { local ->
                    val unreadable = @Composable {
                        Message(
                            stringResource(R.string.preview_unreadable),
                            stringResource(R.string.open_in_another_app),
                            onOpenExternally,
                        )
                    }
                    when (type) {
                        PreviewType.IMAGE -> ImagePreview(local, file.name, unreadable)
                        PreviewType.PDF -> PdfPreview(local, unreadable)
                        PreviewType.VIDEO -> MediaPreview(local, true, unreadable)
                        PreviewType.AUDIO -> MediaPreview(local, false, unreadable)
                        PreviewType.TEXT -> TextFilePreview(local, unreadable)
                    }
                }
            }
        }
    }
}

private sealed interface Loaded<out T> {
    data object Pending : Loaded<Nothing>
    data object Failed : Loaded<Nothing>
    class Ready<T>(val value: T) : Loaded<T>

    companion object {
        fun <T : Any> of(value: T?): Loaded<T> = if (value == null) Failed else Ready(value)
    }
}

/**
 * Runs [block] off the main thread. Files come from strangers, so any failure, even running out
 * of memory, only means that this one can't be shown.
 */
private suspend fun <T : Any> decode(block: () -> T?): Loaded<T> =
    withContext(Dispatchers.IO) { Loaded.of(runCatching(block).getOrNull()) }

@Composable
private fun <T> Content(
    loaded: Loaded<T>,
    failure: @Composable () -> Unit,
    progress: () -> Float = { 0f },
    ready: @Composable (T) -> Unit,
) = when (loaded) {
    Loaded.Pending -> Loading(progress)
    Loaded.Failed -> failure()
    is Loaded.Ready -> ready(loaded.value)
}

/** A spinner until [progress] is known, then a ring that fills up. */
@Composable
private fun Loading(progress: () -> Float = { 0f }) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (progress() <= 0f) CircularProgressIndicator(Modifier.size(56.dp), color = Cobalt)
        else CircularProgressIndicator({ progress().coerceAtMost(1f) }, Modifier.size(56.dp), color = Cobalt, trackColor = Wash)
    }
}

@Composable
private fun Message(text: String, button: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        CloudLogo(Modifier.size(110.dp))
        Text(text, color = Muted, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        PillButton(button, onClick)
    }
}

// ---------------------------------------------------------------- image

private const val MAX_ZOOM = 6f
private const val DOUBLE_TAP_ZOOM = 2.5f

@Composable
private fun ImagePreview(blob: File, name: String, unreadable: @Composable () -> Unit) {
    val image by produceState<Loaded<ImageBitmap>>(Loaded.Pending, blob) {
        value = decode { decodeImage(blob)?.asImageBitmap() }
    }
    Content(image, unreadable) { ZoomableImage(it, name) }
}

/** Decodes at a safe size and the right way up. */
private fun decodeImage(file: File): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // Applies the EXIF orientation by itself.
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height))
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
    val bitmap = BitmapFactory.decodeFile(file.path, options) ?: return null
    val orientation = runCatching {
        ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

@Composable
private fun ZoomableImage(image: ImageBitmap, name: String) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    /** Zooms while keeping the point under [focus] in place, and never lets the picture leave the box. */
    fun zoom(target: Float, focus: Offset, pan: Offset = Offset.Zero) {
        val next = target.coerceIn(1f, MAX_ZOOM)
        val fit = min(box.width / image.width.toFloat(), box.height / image.height.toFloat())
        val fromCenter = focus - Offset(box.width / 2f, box.height / 2f)
        val moved = fromCenter - (fromCenter - offset) * (next / scale) + pan
        val maxX = ((image.width * fit * next - box.width) / 2).coerceAtLeast(0f)
        val maxY = ((image.height * fit * next - box.height) / 2).coerceAtLeast(0f)
        scale = next
        offset = Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY))
    }
    Image(
        image,
        name,
        Modifier.fillMaxSize().background(Ink).clipToBounds()
            .onSizeChanged { box = it; zoom(scale, Offset(it.width / 2f, it.height / 2f)) }
            .pointerInput(image) { detectTransformGestures { focus, pan, change, _ -> zoom(scale * change, focus, pan) } }
            .pointerInput(image) {
                detectTapGestures(onDoubleTap = { zoom(if (scale > 1f) 1f else DOUBLE_TAP_ZOOM, it) })
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
    )
}

// ---------------------------------------------------------------- PDF

/** Owns the renderer. A view model, so that rotating the screen keeps the document open. */
private class PdfModel(blob: File) : ViewModel() {
    // PdfRenderer allows one open page at a time and is not thread-safe.
    private val mutex = Mutex()
    private var renderer: PdfRenderer? = null
    private var closed = false

    /** Null while opening, 0 when the file can't be read. */
    var pages by mutableStateOf<Int?>(null)
        private set
    private val ratios = mutableStateMapOf<Int, Float>()

    init {
        viewModelScope.launch {
            pages = withContext(Dispatchers.IO) { mutex.withLock { runCatching { open(blob) }.getOrDefault(0) } }
        }
    }

    private fun open(blob: File): Int {
        if (closed) return 0
        val descriptor = ParcelFileDescriptor.open(blob, ParcelFileDescriptor.MODE_READ_ONLY)
        // Throws for damaged and for password-protected documents.
        val opened = try {
            PdfRenderer(descriptor)
        } catch (e: Throwable) {
            runCatching { descriptor.close() }
            throw e
        }
        renderer = opened
        return opened.pageCount
    }

    /** Width over height. Pages not seen yet are assumed to look like the first. */
    fun ratio(index: Int): Float = ratios[index] ?: ratios[0] ?: A4_RATIO

    suspend fun render(index: Int, width: Int): Loaded<ImageBitmap> = mutex.withLock {
        decode {
            renderer?.openPage(index)?.use { page ->
                val (w, h) = pageBitmapSize(page.width, page.height, width)
                ratios[index] = safeRatio(page.width, page.height)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                // Pages have no background of their own.
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap.asImageBitmap()
            }
        }
    }

    override fun onCleared() {
        // Waits for a page still being drawn; viewModelScope is already cancelled here.
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                closed = true
                runCatching { renderer?.close() }
                renderer = null
            }
        }
    }
}

private const val A4_RATIO = 0.707f

/** Width over height, kept to values a layout can handle. */
private fun safeRatio(width: Int, height: Int): Float =
    if (width <= 0 || height <= 0) 1f else (width.toFloat() / height).coerceIn(0.1f, 10f)

@Composable
private fun PdfPreview(blob: File, unreadable: @Composable () -> Unit) {
    val model = viewModel(key = blob.path) { PdfModel(blob) }
    val pages = model.pages
    when (pages) {
        null -> Loading()
        0 -> unreadable()
        else -> BoxWithConstraints(Modifier.fillMaxSize().background(Wash)) {
            val width = constraints.maxWidth
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(pages) { index -> PdfPage(model, index, pages, width) }
            }
        }
    }
}

@Composable
private fun PdfPage(model: PdfModel, index: Int, pages: Int, width: Int) {
    val page by produceState<Loaded<ImageBitmap>>(Loaded.Pending, width) { value = model.render(index, width) }
    val label = stringResource(R.string.pdf_page, index + 1, pages)
    Box(
        Modifier.fillMaxWidth().aspectRatio(model.ratio(index)).background(Color.White).border(2.dp, Ink)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Content(page, failure = { Text(stringResource(R.string.pdf_page_failed), color = Muted) }) {
            Image(it, null, Modifier.fillMaxSize())
        }
    }
}

// ---------------------------------------------------------------- video and audio

/** Owns the player. A view model, so that rotating the screen neither restarts nor loses the position. */
private class MediaModel(private val context: Context, blob: File, private val video: Boolean) : ViewModel() {
    private val player = MediaPlayer()
    private var texture: SurfaceTexture? = null
    private var surface: Surface? = null
    private var autoPlay = true
    private var ended = false

    var ready by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    /** What the user asked for; a video may briefly wait for its surface. */
    var playing by mutableStateOf(false)
        private set
    var position by mutableIntStateOf(0)
        private set
    var duration by mutableIntStateOf(0)
        private set
    var videoSize by mutableStateOf(IntSize.Zero)
        private set

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(if (video) AudioAttributes.CONTENT_TYPE_MOVIE else AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener {
            // The system lowers the volume by itself when another app only needs a moment.
            if (it == AudioManager.AUDIOFOCUS_LOSS || it == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
        }
        .build()

    /** Headphones were unplugged: don't go on over the speaker. */
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = pause()
    }

    init {
        context.registerReceiver(noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        player.setOnPreparedListener {
            ready = true
            guard {
                duration = player.duration.coerceAtLeast(0)
                player.setSurface(surface)
            }
            if (autoPlay) play()
        }
        player.setOnVideoSizeChangedListener { _, width, height -> videoSize = IntSize(width, height) }
        player.setOnCompletionListener {
            pause()
            ended = true
            position = duration
        }
        player.setOnErrorListener { _, _, _ -> fail(); true }
        try {
            player.setAudioAttributes(attributes)
            // Not the path: MediaPlayer takes one with a colon in the file name for a URL.
            blob.inputStream().use { player.setDataSource(it.fd) }
            player.prepareAsync()
        } catch (e: Exception) {
            fail()
        }
    }

    /** The player can break at any time, which makes every call throw until its error callback arrives. */
    private inline fun guard(block: () -> Unit) {
        if (!ready) return
        try {
            block()
        } catch (e: IllegalStateException) {
            fail()
        }
    }

    private fun fail() {
        ready = false
        playing = false
        failed = true
        audio.abandonAudioFocusRequest(focus)
    }

    /** Starts or pauses the player to match [playing]; a video also needs somewhere to draw. */
    private fun sync() = guard {
        if (playing && (!video || surface != null)) player.start()
        else if (player.isPlaying) player.pause()
    }

    fun play() {
        // Refused during a phone call, for example.
        if (!ready || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        if (ended) seek(0)
        playing = true
        sync()
    }

    fun pause() {
        autoPlay = false
        playing = false
        sync()
        audio.abandonAudioFocusRequest(focus)
    }

    fun seek(to: Int) = guard {
        ended = false
        position = to
        player.seekTo(to.toLong(), MediaPlayer.SEEK_CLOSEST)
    }

    fun updatePosition() = guard { position = player.currentPosition }

    fun attach(to: SurfaceTexture) {
        texture = to
        surface = Surface(to)
        guard {
            player.setSurface(surface)
            // A paused player draws nothing on a new surface until it seeks.
            if (!playing) player.seekTo(position.toLong(), MediaPlayer.SEEK_CLOSEST)
        }
        sync()
    }

    fun detach(from: SurfaceTexture) {
        if (from !== texture) return
        val old = surface
        texture = null
        surface = null
        sync()
        guard { player.setSurface(null) }
        old?.release()
    }

    override fun onCleared() {
        ready = false
        context.unregisterReceiver(noisy)
        audio.abandonAudioFocusRequest(focus)
        player.release()
    }
}

@Composable
private fun MediaPreview(blob: File, video: Boolean, unreadable: @Composable () -> Unit) {
    val context = LocalContext.current
    val model = viewModel(key = blob.path) { MediaModel(context.applicationContext, blob, video) }
    if (model.failed) return unreadable()

    // Leaving the app or the screen pauses; a rotation carries on.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if ((context as? Activity)?.isChangingConfigurations != true) model.pause()
    }
    LaunchedEffect(model.playing) {
        while (model.playing) {
            model.updatePosition()
            delay(250)
        }
    }
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.weight(1f).fillMaxWidth().background(if (video) Ink else Wash),
            contentAlignment = Alignment.Center,
        ) {
            if (video) {
                VideoSurface(model)
            } else {
                Box(Modifier.size(140.dp).sticker(CircleShape, fill = Mango), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.MusicNote, null, Modifier.size(64.dp), tint = Ink)
                }
            }
            if (!model.ready) CircularProgressIndicator(color = if (video) Color.White else Cobalt)
        }
        MediaControls(model)
    }
}

@Composable
private fun VideoSurface(model: MediaModel) {
    val size = model.videoSize
    AndroidView(
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) = model.attach(texture)
                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        model.detach(texture)
                        return true
                    }
                }
            }
        },
        modifier = Modifier.aspectRatio(if (size == IntSize.Zero) 16f / 9 else safeRatio(size.width, size.height)),
        update = { it.keepScreenOn = model.playing },
    )
}

@Composable
private fun MediaControls(model: MediaModel) {
    // While a finger is on the slider it shows that position; seeking happens on release.
    var dragged by remember { mutableStateOf<Float?>(null) }
    val shown = dragged?.toInt() ?: model.position
    val label = stringResource(R.string.playback_position)
    Row(
        Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (model.playing) RoundIconButton(Icons.Filled.Pause, stringResource(R.string.pause), model::pause)
        else RoundIconButton(Icons.Filled.PlayArrow, stringResource(R.string.play), model::play)
        Slider(
            value = shown.toFloat(),
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let { model.seek(it.toInt()) }
                dragged = null
            },
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            enabled = model.ready && model.duration > 0,
            valueRange = 0f..model.duration.coerceAtLeast(1).toFloat(),
            colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Mint, inactiveTrackColor = Hairline),
        )
        Text(
            "${DateUtils.formatElapsedTime(shown / 1000L)} / ${DateUtils.formatElapsedTime(model.duration / 1000L)}",
            color = Ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

// ---------------------------------------------------------------- text

@Composable
private fun TextFilePreview(blob: File, unreadable: @Composable () -> Unit) {
    val preview by produceState<Loaded<TextPreview>>(Loaded.Pending, blob) {
        // A zero character means the file is really something binary.
        value = decode { readTextPreview(blob).takeUnless { '\u0000' in it.text } }
    }
    Content(preview, unreadable) { loaded ->
        Column(Modifier.fillMaxSize()) {
            if (loaded.cut) {
                Text(
                    stringResource(R.string.preview_text_cut, MAX_PREVIEW_TEXT / 1024),
                    Modifier.fillMaxWidth().background(Mango).padding(horizontal = 16.dp, vertical = 8.dp),
                    color = Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            // Platform views: a Compose Text this tall can exceed the largest size a layout may have.
            AndroidView(
                factory = { context ->
                    val edge = (16 * context.resources.displayMetrics.density).toInt()
                    ScrollView(context).apply {
                        // A fixed id lets the scroll position survive rotation. The text view must
                        // have none, or its text could end up in the saved state and overflow it.
                        id = android.R.id.list
                        addView(
                            TextView(context).apply {
                                typeface = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_regular)
                                textSize = 15f
                                setTextColor(Ink.toArgb())
                                highlightColor = Mango.toArgb()
                                setPadding(edge, edge, edge, edge)
                                setTextIsSelectable(true)
                                text = loaded.text
                            },
                            MATCH_PARENT,
                            WRAP_CONTENT,
                        )
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}
