package im.spaces.nativeapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import im.spaces.nativeapp.data.Contact
import im.spaces.nativeapp.data.MailRepo
import im.spaces.nativeapp.data.Message
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen(onOpen: (id: Long, name: String) -> Unit) {
    var state by remember { mutableStateOf<Load<List<Contact>>>(Load.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        state = Load.Loading
        state = try { Load.Ok(MailRepo.contacts()) } catch (e: Exception) { Load.Fail(e.message ?: "Ошибка сети") }
    }
    Screen("Почта") {
        LoadBox(state, { attempt++ }) { list ->
            if (list.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Диалогов нет") }
            else LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.id }) { c ->
                    Row(Modifier.fillMaxWidth().clickable { onOpen(c.id, c.name) }.padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(c.avatar, 48, c.name)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(c.lastText, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (c.newCount > 0) Badge { Text(c.newCount.toString()) }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(contactId: Long, name: String, onBack: () -> Unit) {
    var state by remember { mutableStateOf<Load<List<Message>>>(Load.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(contactId, attempt) {
        state = try { Load.Ok(MailRepo.messages(contactId)).also { MailRepo.markRead(contactId) } }
        catch (e: Exception) { Load.Fail(e.message ?: "Ошибка сети") }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(title = { Text(name) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background), navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
        })
        Box(Modifier.weight(1f)) {
            LoadBox(state, { attempt++ }) { msgs ->
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), state = listState, reverseLayout = true) {
                    items(msgs, key = { it.id }) { m ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = if (m.incoming) Arrangement.Start else Arrangement.End) {
                            Surface(
                                shape = RoundedCornerShape(18.dp, 18.dp, if (m.incoming) 18.dp else 4.dp, if (m.incoming) 4.dp else 18.dp),
                                color = if (m.incoming) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.widthIn(max = 300.dp)
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(m.text)
                                    Text(m.date, style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.65f))
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("Сообщение") }, maxLines = 4, shape = RoundedCornerShape(24.dp))
            FilledIconButton(enabled = !sending && text.isNotBlank(), onClick = {
                val t = text; sending = true
                scope.launch {
                    try { MailRepo.send(contactId, t); text = ""; attempt++ } catch (_: Exception) {}
                    sending = false
                }
            }) { Icon(Icons.AutoMirrored.Filled.Send, "Отправить") }
        }
    }
}
