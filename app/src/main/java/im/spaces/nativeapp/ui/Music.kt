package im.spaces.nativeapp.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil.compose.SubcomposeAsyncImage
import im.spaces.nativeapp.player.MusicStore
import im.spaces.nativeapp.player.PlayerController
import im.spaces.nativeapp.player.SiteTracks
import im.spaces.nativeapp.player.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object Catalog {
    var addr by mutableStateOf("music/")
    var state by mutableStateOf<Load<List<Track>>?>(null)
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

@Composable
private fun Cover(url: String?, modifier: Modifier, radius: Int = 12) {
    val shape = RoundedCornerShape(radius.dp)
    val placeholder: @Composable () -> Unit = {
        Box(modifier.clip(shape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
            Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
    if (url.isNullOrBlank()) placeholder()
    else SubcomposeAsyncImage(url, null, modifier.clip(shape), contentScale = ContentScale.Crop,
        loading = { placeholder() }, error = { placeholder() })
}

@Composable
private fun NotificationPermission() {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
fun MusicScreen() {
    var tab by rememberSaveable { mutableStateOf(0) }
    NotificationPermission()
    Screen("Музыка") {
        Column {
            TabRow(selectedTabIndex = tab) {
                listOf("Каталог", "Очередь", "Избранное", "Плейлисты").forEachIndexed { i, t ->
                    Tab(tab == i, { tab = i }, text = { Text(t, maxLines = 1, style = MaterialTheme.typography.labelLarge) })
                }
            }
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> CatalogTab()
                    1 -> TrackList(PlayerController.queue, "Очередь пуста")
                    2 -> TrackList(MusicStore.favs, "Нажмите ♥ у трека, чтобы добавить его в избранное")
                    else -> PlaylistsTab()
                }
            }
        }
    }
}

@Composable
private fun CatalogTab() {
    val scope = rememberCoroutineScope()
    fun go() {
        scope.launch {
            Catalog.state = Load.Loading
            Catalog.state = try { Load.Ok(SiteTracks.load(Catalog.addr)) } catch (e: Exception) { Load.Fail(e.message ?: "Ошибка сети") }
        }
    }
    LaunchedEffect(Unit) { if (Catalog.state == null) go() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(Catalog.addr, { Catalog.addr = it }, singleLine = true, label = { Text("Страница сайта или ссылка") },
                shape = MaterialTheme.shapes.medium, modifier = Modifier.weight(1f))
            IconButton(onClick = { go() }) { Icon(Icons.Default.Search, "Найти") }
        }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { Catalog.addr = "music/"; go() }, label = { Text("Музыка") })
            AssistChip(onClick = { Catalog.addr = ""; go() }, label = { Text("Главная") })
        }
        Box(Modifier.weight(1f)) {
            when (val st = Catalog.state) {
                null -> EmptyState("Введите страницу с музыкой и нажмите поиск")
                else -> LoadBox(st, { go() }) { tracks ->
                    if (tracks.isEmpty()) EmptyState("На этой странице нет треков")
                    else Column {
                        Row(Modifier.padding(12.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { PlayerController.play(tracks, 0) }) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("Играть всё") }
                            FilledTonalButton(onClick = { PlayerController.play(tracks.shuffled(), 0) }) { Icon(Icons.Default.Shuffle, null); Spacer(Modifier.width(4.dp)); Text("Вперемешку") }
                        }
                        Box(Modifier.weight(1f)) { TrackList(tracks, "Пока пусто") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackList(tracks: List<Track>, empty: String, onRemove: ((Track) -> Unit)? = null) {
    if (tracks.isEmpty()) { EmptyState(empty); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        itemsIndexed(tracks, key = { i, t -> "${t.id}#$i" }) { i, t -> TrackRow(t, tracks, i, onRemove) }
    }
}

@Composable
private fun TrackRow(t: Track, list: List<Track>, i: Int, onRemove: ((Track) -> Unit)?) {
    val active = PlayerController.current?.id == t.id
    var menu by remember { mutableStateOf(false) }
    var addDialog by remember { mutableStateOf(false) }
    Surface(
        onClick = { PlayerController.play(list, i) },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(t.cover, Modifier.size(44.dp), 10)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                val sub = listOf(t.artist, if (t.duration > 0) fmt(t.duration * 1000L) else "").filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val fav = MusicStore.isFav(t.id)
            IconButton(onClick = { MusicStore.toggleFav(t) }) {
                Icon(if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Избранное",
                    tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Действия") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("В очередь") }, onClick = { menu = false; PlayerController.enqueue(t) })
                    DropdownMenuItem(text = { Text("В плейлист…") }, onClick = { menu = false; addDialog = true })
                    if (onRemove != null) DropdownMenuItem(text = { Text("Убрать из плейлиста") }, onClick = { menu = false; onRemove(t) })
                }
            }
        }
    }
    if (addDialog) AddToPlaylistDialog(t) { addDialog = false }
}

@Composable
private fun NameDialog(title: String, onOk: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Название") }) },
        confirmButton = { TextButton(onClick = { onOk(name) }, enabled = name.isNotBlank()) { Text("Создать") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun AddToPlaylistDialog(t: Track, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        NameDialog("Новый плейлист", { MusicStore.addToPlaylist(MusicStore.createPlaylist(it), t); onDismiss() }, onDismiss)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("В плейлист") },
        text = {
            Column {
                MusicStore.playlists.forEach { p ->
                    ListItem(headlineContent = { Text(p.name) }, supportingContent = { Text("${p.tracks.size} треков") },
                        modifier = Modifier.clickable { MusicStore.addToPlaylist(p, t); onDismiss() })
                }
                ListItem(headlineContent = { Text("Новый плейлист") }, leadingContent = { Icon(Icons.Default.Add, null) },
                    modifier = Modifier.clickable { creating = true })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )
}

@Composable
private fun PlaylistsTab() {
    var open by remember { mutableStateOf<MusicStore.Playlist?>(null) }
    var creating by remember { mutableStateOf(false) }
    val cur = open
    if (cur != null && cur in MusicStore.playlists) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                IconButton(onClick = { open = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                Text(cur.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { PlayerController.play(cur.tracks.toList(), 0) }, enabled = cur.tracks.isNotEmpty()) { Icon(Icons.Default.PlayArrow, "Играть") }
                IconButton(onClick = { MusicStore.deletePlaylist(cur); open = null }) { Icon(Icons.Default.Delete, "Удалить плейлист") }
            }
            Box(Modifier.weight(1f)) {
                TrackList(cur.tracks, "В плейлисте пока пусто. Добавьте треки через ⋮") { MusicStore.removeFromPlaylist(cur, it) }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        FilledTonalButton(onClick = { creating = true }, modifier = Modifier.padding(12.dp)) {
            Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Новый плейлист")
        }
        if (MusicStore.playlists.isEmpty()) EmptyState("Плейлистов пока нет")
        else LazyColumn(contentPadding = PaddingValues(vertical = 4.dp)) {
            itemsIndexed(MusicStore.playlists.toList(), key = { _, p -> p.id }) { _, p ->
                Surface(onClick = { open = p }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)) {
                    ListItem(headlineContent = { Text(p.name) }, supportingContent = { Text("${p.tracks.size} треков") },
                        leadingContent = { Icon(Icons.Default.QueueMusic, null) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer))
                }
            }
        }
    }
    if (creating) NameDialog("Новый плейлист", { MusicStore.createPlaylist(it); creating = false }, { creating = false })
}

/** Мини-плеер над нижней панелью: виден на всех экранах, пока есть что играть. */
@Composable
fun MiniPlayer(onOpen: () -> Unit) {
    val t = PlayerController.current ?: return
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(PlayerController.isPlaying, t.id) {
        while (true) { pos = PlayerController.position(); delay(500) }
    }
    val dur = PlayerController.duration.takeIf { it > 0 } ?: (t.duration * 1000L)
    Surface(onClick = onOpen, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Column {
            Row(Modifier.padding(start = 8.dp, top = 6.dp, bottom = 4.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(t.cover, Modifier.size(40.dp), 8)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (t.artist.isNotBlank()) Text(t.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { PlayerController.toggle() }) {
                    Icon(if (PlayerController.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Пауза/плей")
                }
                IconButton(onClick = { PlayerController.next() }) { Icon(Icons.Default.SkipNext, "Следующий") }
            }
            LinearProgressIndicator(progress = { if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().height(2.dp))
        }
    }
}

/** Полноэкранный плеер. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(onBack: () -> Unit) {
    val t = PlayerController.current
    var pos by remember { mutableLongStateOf(0L) }
    var drag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(PlayerController.isPlaying, t?.id) {
        while (true) { pos = PlayerController.position(); delay(300) }
    }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Сейчас играет", style = MaterialTheme.typography.titleMedium) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.KeyboardArrowDown, "Свернуть") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        if (t == null) { EmptyState("Ничего не играет"); return }
        val dur = PlayerController.duration.takeIf { it > 0 } ?: (t.duration * 1000L)
        val frac = drag ?: if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
        Column(Modifier.padding(horizontal = 24.dp).weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(8.dp))
            Cover(t.cover, Modifier.fillMaxWidth(0.82f).aspectRatio(1f), 28)
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (t.artist.isNotBlank()) Text(t.artist, style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val fav = MusicStore.isFav(t.id)
                IconButton(onClick = { MusicStore.toggleFav(t) }) {
                    Icon(if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Избранное",
                        tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            Slider(value = frac, onValueChange = { drag = it },
                onValueChangeFinished = { drag?.let { PlayerController.seekTo((it * dur).toLong()) }; drag = null },
                enabled = dur > 0)
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmt((frac * dur).toLong()), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fmt(dur), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { PlayerController.toggleShuffle() }) {
                    Icon(Icons.Default.Shuffle, "Вперемешку",
                        tint = if (PlayerController.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { PlayerController.prev() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.SkipPrevious, "Предыдущий", modifier = Modifier.size(36.dp))
                }
                FilledIconButton(onClick = { PlayerController.toggle() }, modifier = Modifier.size(72.dp)) {
                    Icon(if (PlayerController.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Пауза/плей", modifier = Modifier.size(40.dp))
                }
                IconButton(onClick = { PlayerController.next() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.SkipNext, "Следующий", modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = { PlayerController.cycleRepeat() }) {
                    val r = PlayerController.repeat
                    Icon(if (r == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat, "Повтор",
                        tint = if (r != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
