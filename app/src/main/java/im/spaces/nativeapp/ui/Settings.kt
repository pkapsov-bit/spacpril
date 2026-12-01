package im.spaces.nativeapp.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import im.spaces.nativeapp.core.SpacesApi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    var host by remember { mutableStateOf(SpacesApi.host) }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Настройки") }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background), navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
        })
        Text("Адрес сайта (зеркало)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(16.dp, 12.dp))
        SpacesApi.HOSTS.forEach { h ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(selected = host == h, onClick = { host = h; SpacesApi.changeHost(h) })
                Text(h)
            }
        }
        Text("Если сайт не открывается, выберите другое зеркало. Сессия привязана к адресу — возможно, потребуется войти заново.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
    }
}
