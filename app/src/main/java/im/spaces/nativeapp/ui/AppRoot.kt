package im.spaces.nativeapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import im.spaces.nativeapp.data.Feeds
import im.spaces.nativeapp.data.SessionRepo
import kotlinx.coroutines.launch

private enum class NavTab(val route: String, val label: String, val icon: ImageVector) {
    Lenta("lenta", "Лента", Icons.Default.DynamicFeed),
    Journal("journal", "Журнал", Icons.Default.Notifications),
    Mail("mail", "Почта", Icons.Default.Mail),
    Music("music", "Музыка", Icons.Default.MusicNote),
    More("more", "Ещё", Icons.Default.Menu),
}

@Composable
fun AppRoot() {
    SpacesTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            var auth by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(Unit) { auth = SessionRepo.check() }
            when (auth) {
                null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                false -> LoginScreen { auth = true }
                true -> MainShell(onLogout = { auth = false })
            }
        }
    }
}

@Composable
fun LoginScreen(onDone: () -> Unit) {
    var login by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var captchaUrl by remember { mutableStateOf<String?>(null) }
    var captcha by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(
            androidx.compose.ui.graphics.Brush.linearGradient(listOf(Palette.Brand, Palette.BrandDeep))), Alignment.Center) {
            Text("S", color = Color.White, style = MaterialTheme.typography.headlineMedium)
        }
        Spacer(Modifier.height(20.dp))
        Text("Добро пожаловать", style = MaterialTheme.typography.headlineLarge)
        Text("Войдите в свой аккаунт Spaces", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(login, { login = it }, label = { Text("Логин") }, singleLine = true, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(pass, { pass = it }, label = { Text("Пароль") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth())
        captchaUrl?.let { url ->
            Spacer(Modifier.height(8.dp))
            coil.compose.AsyncImage(url, "captcha", Modifier.fillMaxWidth().height(80.dp))
            OutlinedTextField(captcha, { captcha = it }, label = { Text("Код с картинки") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(16.dp))
        Button(enabled = !busy && login.isNotBlank() && pass.isNotBlank(), shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().height(52.dp), onClick = {
            busy = true; error = null
            scope.launch {
                try {
                    val r = SessionRepo.login(login.trim(), pass, captcha.takeIf { captchaUrl != null && it.isNotBlank() })
                    if (r.ok) onDone()
                    else if (r.code == im.spaces.nativeapp.core.ApiCode.NEED_CAPTCHA || r.code == im.spaces.nativeapp.core.ApiCode.WRONG_CAPTCHA) {
                        val u = r.json.optString("captcha_url")
                        captchaUrl = if (u.startsWith("http")) u else "${im.spaces.nativeapp.core.SpacesApi.baseUrl.trimEnd('/')}/${u.trimStart('/')}"
                        captcha = ""; error = "Введите код с картинки"
                    } else error = r.errorText
                } catch (e: Exception) { error = e.message ?: "Ошибка сети" }
                busy = false
            }
        }) { Text(if (busy) "Вход…" else "Войти") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShell(onLogout: () -> Unit) {
    val nav = rememberNavController()
    val backEntry by nav.currentBackStackEntryAsState()
    val current = backEntry?.destination?.route
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                if (current != "player") MiniPlayer { nav.navigate("player") { launchSingleTop = true } }
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                    NavTab.entries.forEach { t ->
                        NavigationBarItem(selected = current == t.route, icon = { Icon(t.icon, t.label) }, label = { Text(t.label) },
                            onClick = { nav.navigate(t.route) { popUpTo(NavTab.Lenta.route); launchSingleTop = true } })
                    }
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = NavTab.Lenta.route, modifier = Modifier.padding(pad)) {
            composable(NavTab.Lenta.route) { Screen("Лента") { PagedFeedScreen("lenta") { Feeds.lenta(it) } } }
            composable(NavTab.Journal.route) { Screen("Журнал") { PagedFeedScreen("journal") { Feeds.journal(it) } } }
            composable(NavTab.Mail.route) { ContactsScreen { id, name -> nav.navigate("chat/$id/${android.net.Uri.encode(name)}") } }
            composable(NavTab.Music.route) { MusicScreen() }
            composable("player") { NowPlayingScreen { nav.popBackStack() } }
            composable("friends") { FriendsScreen() }
            composable(NavTab.More.route) { MoreScreen(nav, onLogout) }
            composable("diary") { Screen("Дневники") { PagedFeedScreen("diary") { Feeds.diary(it) } } }
            composable("search") { SearchScreen() }
            composable("settings") { SettingsScreen { nav.popBackStack() } }
            composable("chat/{id}/{name}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("name") { type = NavType.StringType })) { e ->
                ChatScreen(e.arguments!!.getLong("id"), e.arguments!!.getString("name").orEmpty()) { nav.popBackStack() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(title, style = MaterialTheme.typography.titleLarge) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
fun FriendsScreen() {
    var tab by remember { mutableIntStateOf(0) }
    Screen("Друзья") {
        Column {
            TabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Друзья") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Заявки") })
            }
            Box(Modifier.weight(1f)) {
                if (tab == 0) PagedFeedScreen("friends", 30) { Feeds.friends(it) } else PagedFeedScreen("pendings", 30) { Feeds.friendRequests(it) }
            }
        }
    }
}

@Composable
fun SearchScreen() {
    var q by remember { mutableStateOf("") }
    Screen("Поиск") {
        Column {
            OutlinedTextField(q, { q = it }, singleLine = true, label = { Text("Что искать") },
                modifier = Modifier.fillMaxWidth().padding(12.dp))
            Box(Modifier.weight(1f)) {
                if (q.length >= 2) FeedScreen(q) { Feeds.search(q) } else Box(Modifier.fillMaxSize(), Alignment.Center) { Text("Введите запрос") }
            }
        }
    }
}

@Composable
fun MoreScreen(nav: androidx.navigation.NavController, onLogout: () -> Unit) {
    val scope = rememberCoroutineScope()
    Screen("Ещё") {
        Column(Modifier.padding(8.dp)) {
            val me = SessionRepo.me
            if (me != null) { ListItem(headlineContent = { Text(me.name, style = MaterialTheme.typography.titleMedium) }, supportingContent = { Text("ID ${me.nid}") }, leadingContent = { Avatar(me.avatar, 52, me.name) }, colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)); HorizontalDivider() }
            ListItem(headlineContent = { Text("Друзья") }, leadingContent = { Icon(Icons.Default.People, null) }, modifier = Modifier.clickable { nav.navigate("friends") })
            ListItem(headlineContent = { Text("Дневники") }, leadingContent = { Icon(Icons.Default.Book, null) }, modifier = Modifier.clickable { nav.navigate("diary") })
            ListItem(headlineContent = { Text("Поиск") }, leadingContent = { Icon(Icons.Default.Search, null) }, modifier = Modifier.clickable { nav.navigate("search") })
            ListItem(headlineContent = { Text("Настройки") }, leadingContent = { Icon(Icons.Default.Settings, null) }, modifier = Modifier.clickable { nav.navigate("settings") })
            ListItem(headlineContent = { Text("Выйти") }, leadingContent = { Icon(Icons.Default.Logout, null) },
                modifier = Modifier.clickable { scope.launch { SessionRepo.logout(); im.spaces.nativeapp.player.PlayerController.stop(); onLogout() } })
        }
    }
}
