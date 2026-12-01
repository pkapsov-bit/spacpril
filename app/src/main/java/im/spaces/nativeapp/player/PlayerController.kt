package im.spaces.nativeapp.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/** Связь интерфейса с PlaybackService. Всё состояние — Compose-state, экраны перерисовываются сами. */
object PlayerController {
    private var controller: MediaController? = null
    private var connecting = false
    private val pending = mutableListOf<(MediaController) -> Unit>()
    private lateinit var app: Context

    var queue by mutableStateOf<List<Track>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    var isPlaying by mutableStateOf(false); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var duration by mutableLongStateOf(0L); private set

    val current: Track? get() = queue.getOrNull(index)

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
    }

    private fun sync(p: Player) {
        isPlaying = p.isPlaying || (p.playWhenReady && p.playbackState == Player.STATE_BUFFERING)
        index = p.currentMediaItemIndex
        shuffle = p.shuffleModeEnabled
        repeat = p.repeatMode
        duration = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
    }

    fun init(ctx: Context) {
        app = ctx.applicationContext
        connect()
    }

    private fun connect() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            connecting = false
            val c = try { future.get() } catch (e: Exception) { return@addListener }
            controller = c
            c.addListener(listener)
            sync(c)
            pending.forEach { it(c) }
            pending.clear()
        }, ContextCompat.getMainExecutor(app))
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else { pending.add(block); connect() }
    }

    private fun item(t: Track): MediaItem = MediaItem.Builder()
        .setMediaId(t.id)
        .setUri(t.src)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist.ifBlank { null })
                .setArtworkUri(t.cover.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
                .build(),
        ).build()

    fun play(tracks: List<Track>, start: Int) {
        if (tracks.isEmpty()) return
        val st = start.coerceIn(0, tracks.size - 1)
        queue = tracks
        index = st
        withController { c ->
            c.setMediaItems(tracks.map { item(it) }, st, 0L)
            c.prepare()
            c.play()
        }
    }

    fun enqueue(t: Track) {
        if (queue.isEmpty()) { play(listOf(t), 0); return }
        queue = queue + t
        withController { it.addMediaItem(item(t)) }
    }

    fun toggle() = withController { c -> if (c.isPlaying) c.pause() else c.play() }
    fun next() = withController { it.seekToNextMediaItem() }
    fun prev() = withController { c -> if (c.currentPosition > 3000) c.seekTo(0) else c.seekToPreviousMediaItem() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun position(): Long = controller?.currentPosition ?: 0L

    fun stop() {
        queue = emptyList()
        withController { it.stop(); it.clearMediaItems() }
    }
}
