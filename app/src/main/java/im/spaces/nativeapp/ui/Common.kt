package im.spaces.nativeapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import im.spaces.nativeapp.data.ListItem

/** Состояние загрузки одного списка. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ok<T>(val data: T) : Load<T>
    data class Fail(val message: String) : Load<Nothing>
}

@Composable
fun <T> LoadBox(state: Load<T>, onRetry: () -> Unit, content: @Composable (T) -> Unit) {
    when (state) {
        is Load.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(strokeWidth = 3.dp) }
        is Load.Fail -> Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Не удалось загрузить", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick = onRetry) { Text("Повторить") }
        }
        is Load.Ok -> content(state.data)
    }
}

/** Аватар: картинка, а пока грузится или её нет — круг с первой буквой имени. */
@Composable
fun Avatar(url: String?, size: Int = 44, name: String = "") {
    val placeholder: @Composable () -> Unit = {
        Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
            Text(name.trim().take(1).uppercase(), color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold, fontSize = (size * 0.4f).sp)
        }
    }
    if (url == null) placeholder()
    else SubcomposeAsyncImage(url, null, Modifier.size(size.dp).clip(CircleShape), contentScale = ContentScale.Crop,
        loading = { placeholder() }, error = { placeholder() })
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Строка списка в виде карточки. */
@Composable
fun ItemRow(row: ListItem, onClick: (ListItem) -> Unit) {
    Surface(
        onClick = { onClick(row) },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Avatar(row.avatar, 44, row.title)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(row.title.ifBlank { "—" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (row.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(row.subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (row.meta.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(row.meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }
            if (row.unread > 0) Badge(containerColor = MaterialTheme.colorScheme.primary) { Text(row.unread.toString()) }
        }
    }
}

@Composable
fun ItemList(items: List<ListItem>, onClick: (ListItem) -> Unit = {}) {
    if (items.isEmpty()) { EmptyState("Пока пусто"); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        items(items, key = { it.id + it.title.hashCode() }) { ItemRow(it, onClick) }
    }
}

/** Экран-список: грузит [loader], показывает прогресс/ошибку/список. */
@Composable
fun FeedScreen(key: Any, onClick: (ListItem) -> Unit = {}, loader: suspend () -> List<ListItem>) {
    var state by remember(key) { mutableStateOf<Load<List<ListItem>>>(Load.Loading) }
    var attempt by remember(key) { mutableIntStateOf(0) }
    LaunchedEffect(key, attempt) {
        state = Load.Loading
        state = try { Load.Ok(loader()) } catch (e: Exception) { Load.Fail(e.message ?: "Ошибка сети") }
    }
    LoadBox(state, { attempt++ }) { ItemList(it, onClick) }
}

/** Список с подгрузкой страниц: при прокрутке к концу запрашивает следующую порцию. */
@Composable
fun PagedFeedScreen(key: Any, pageSize: Int = 20, onClick: (ListItem) -> Unit = {}, loader: suspend (offset: Int) -> List<ListItem>) {
    val rows = remember(key) { mutableStateListOf<ListItem>() }
    var first by remember(key) { mutableStateOf<Load<Unit>>(Load.Loading) }
    var loadingMore by remember(key) { mutableStateOf(false) }
    var finished by remember(key) { mutableStateOf(false) }
    var attempt by remember(key) { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(key, attempt) {
        first = Load.Loading; rows.clear(); finished = false
        first = try {
            val page = loader(0); rows.addAll(page); finished = page.size < pageSize; Load.Ok(Unit)
        } catch (e: Exception) { Load.Fail(e.message ?: "Ошибка сети") }
    }
    val nearEnd by remember { derivedStateOf {
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        rows.isNotEmpty() && last >= rows.size - 3
    } }
    LaunchedEffect(nearEnd, rows.size) {
        if (nearEnd && !loadingMore && !finished && first is Load.Ok) {
            loadingMore = true
            try {
                val page = loader(rows.size)
                val known = rows.map { it.id }.toSet()
                val fresh = page.filter { it.id !in known }
                rows.addAll(fresh); if (page.size < pageSize || fresh.isEmpty()) finished = true
            } catch (_: Exception) { finished = true }
            loadingMore = false
        }
    }
    LoadBox(first, { attempt++ }) {
        if (rows.isEmpty()) EmptyState("Пока пусто")
        else LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(vertical = 8.dp)) {
            items(rows.toList(), key = { it.id + "#" + it.title.hashCode() }) { ItemRow(it, onClick) }
            if (loadingMore) item { Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { CircularProgressIndicator(strokeWidth = 3.dp) } }
        }
    }
}
