package dev.durgram

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import android.os.Bundle
import android.app.KeyguardManager
import android.app.Activity
import androidx.activity.result.contract.ActivityResultContracts
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.drinkless.tdlib.TdApi as T

class MainActivity : ComponentActivity() {
    private lateinit var model: Messenger
    private var unlocked by mutableStateOf(false)
    private var authenticating = false
    private val auth = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        authenticating = false
        unlocked = result.resultCode == Activity.RESULT_OK
    }

    private fun unlock() {
        if (authenticating) return
        val guard = getSystemService(KeyguardManager::class.java)
        @Suppress("DEPRECATION")
        val intent = guard.createConfirmDeviceCredentialIntent("DURgram", "Разблокируй приложение")
        if (intent != null) {
            authenticating = true
            auth.launch(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE)
        model = (application as DurgramApp).messenger
        setContent {
            if (model.lockEnabled && !unlocked) MaterialTheme(colorScheme=gravityColors(model.theme,model.accent)) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding(),contentAlignment=androidx.compose.ui.Alignment.Center) {
                        CompositionLocalProvider(LocalMotion provides model.motion) {
                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                BlackHole(Modifier.size(220.dp),animated=true)
                                Button(onClick=::unlock) { Text("Разблокировать DURgram") }
                            }
                        }
                    }
                }
            } else App(model)
        }
    }
    override fun onStart() {
        super.onStart()
        if (::model.isInitialized) model.onForeground()
    }
    override fun onStop() {
        unlocked = false
        model.cleanLogs()
        super.onStop()
    }
}

@Composable
private fun App(m: Messenger) {
    var destination by rememberSaveable { mutableStateOf(Destination.Chats) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var preview by rememberSaveable { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val loggedIn = m.stage == "Чаты"
    val chat = m.selected
    LaunchedEffect(loggedIn) {
        if (!loggedIn) {
            destination = Destination.Chats
            settings = false
        } else preview = false
    }
    BackHandler(preview || settings || chat != null || destination != Destination.Chats) {
        when {
            settings -> settings = false
            preview -> preview = false
            chat != null -> m.leave()
            else -> destination = Destination.Chats
        }
    }
    MaterialTheme(colorScheme=gravityColors(m.theme,m.accent)) {
        CompositionLocalProvider(LocalMotion provides m.motion, LocalGlass provides (m.theme==0)) {
            Surface(Modifier.fillMaxSize(),color=Color.Black) {
                Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=14.dp,vertical=8.dp),
                    verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    if (preview) {
                        PreviewScreen(m,onClose={preview=false})
                    } else {
                        if (chat==null || settings || !loggedIn) {
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                HorizonHeader(Modifier.weight(1f),if(loggedIn) m.connection else null)
                                if (loggedIn) {
                                    var menu by remember { mutableStateOf(false) }
                                    Box {
                                        TextButton(onClick={if(settings) settings=false else menu=true}) {
                                            Text(if(settings) "Готово" else "⋮",fontSize=if(settings) 14.sp else 28.sp)
                                        }
                                        DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                                            DropdownMenuItem(text={Text("Настройки")},onClick={menu=false;settings=true})
                                            DropdownMenuItem(text={Text("Обновить чаты")},onClick={menu=false;m.refresh()})
                                        }
                                    }
                                }
                            }
                        }
                        if (m.notice.isNotBlank()) GlassPanel(Modifier.fillMaxWidth()) {
                            Text(m.notice,color=MaterialTheme.colorScheme.primary)
                        }
                        when {
                            !loggedIn -> {
                                Crossfade(m.stage,modifier=Modifier.weight(1f),
                                    animationSpec=if(m.motion==0) snap() else tween(260),label="Вход") { stage ->
                                    Login(m,stage,onPreview={preview=true})
                                }
                            }
                            settings -> ScreenMotion("settings",Modifier.weight(1f)) {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                    AppearancePanel(m)
                                    SecurityCenter(m)
                                    OutlinedButton(onClick={confirm=true}) { Text("Выйти из аккаунта") }
                                }
                            }
                            chat != null -> ScreenMotion(chat.id,Modifier.weight(1f)) { Conversation(m,chat) }
                            else -> {
                                ScreenMotion(destination,Modifier.weight(1f)) {
                                    when(destination) {
                                        Destination.Chats -> ChatList(m)
                                        Destination.Contacts -> ContactsScreen(m)
                                        Destination.Profile -> AccountScreen(m,onSettings={settings=true})
                                    }
                                }
                                GravityNavigation(destination) { destination=it }
                            }
                        }
                        if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Выйти из DURgram?")},
                            text={Text("Секретные чаты этого сеанса будут потеряны.")},
                            confirmButton={TextButton(onClick={confirm=false;settings=false;m.logout()}) { Text("Выйти") }},
                            dismissButton={TextButton(onClick={confirm=false}) { Text("Отмена") }})
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenMotion(screen: Any, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val motion = LocalMotion.current
    key(screen) {
        val progress = remember { Animatable(if(motion==0) 1f else 0f) }
        LaunchedEffect(motion) {
            if(motion==0) progress.snapTo(1f)
            else progress.animateTo(1f,tween(if(motion==2) 350 else 200))
        }
        Box(modifier.graphicsLayer {
            alpha=progress.value
            val start=if(motion==2) .955f else .99f
            scaleX=start+(1-start)*progress.value
            scaleY=scaleX
            translationY=(1-progress.value)*18.dp.toPx()
        }) { content() }
    }
}

@Composable
private fun ChatList(m: Messenger) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val rows = m.order.entries.sortedByDescending { it.value }.mapNotNull { m.chats[it.key] }
        .filter { it.title.contains(query,ignoreCase=true) }
        .filter { chat -> when(filter) {
            1 -> chat.type is T.ChatTypePrivate || chat.type is T.ChatTypeSecret
            2 -> (chat.type as? T.ChatTypeSupergroup)?.isChannel==true
            else -> true
        } }
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Чаты",style=MaterialTheme.typography.headlineMedium)
        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,
            placeholder={Text("Поиск чатов")},shape=RoundedCornerShape(24.dp))
        ChatFilters(filter) { filter=it }
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(rows,key={it.id}) { item ->
                ConversationRow(item.title,m.previews[item.id].orEmpty().ifBlank {
                    if(item.type is T.ChatTypeSecret) "Секретный чат" else "Чат"
                },m.unread[item.id] ?: 0,if(m.motion>0) Modifier.animateItem() else Modifier) { m.open(item) }
            }
            if(rows.isEmpty()) item {
                Text("Нет чатов в этой подборке",color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(12.dp))
            }
            item { TextButton(onClick=m::refresh) { Text("Загрузить ещё") } }
        }
    }
}

@Composable
private fun ChatFilters(selected: Int,onSelect: (Int) -> Unit) {
    GlassPanel(Modifier.fillMaxWidth(),shape=RoundedCornerShape(28.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("Все","Личное","Каналы").forEachIndexed { index, label ->
                val colors=MaterialTheme.colorScheme
                Box(Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                    .background(if(selected==index) colors.secondaryContainer else Color.Transparent)
                    .clickable { onSelect(index) }.padding(vertical=9.dp),contentAlignment=Alignment.Center) {
                    Text(label,color=if(selected==index) colors.primary else colors.onSurfaceVariant,style=MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun T.User.displayName() = listOf(firstName,lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Пользователь" }

@Composable
private fun ContactsScreen(m: Messenger) {
    var users by remember { mutableStateOf<List<T.User>?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { m.loadContacts { users=it } }
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Контакты",style=MaterialTheme.typography.headlineMedium)
        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Поиск контактов")},
            shape=RoundedCornerShape(24.dp))
        if(users==null) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(users.orEmpty().filter { it.displayName().contains(query,true) }.sortedBy { it.displayName().lowercase() },key={it.id}) { user ->
                ConversationRow(user.displayName(),user.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" } ?: "Личный чат",0) { m.openContact(user) }
            }
            if(users?.isEmpty()==true) item { Text("Нет контактов Telegram") }
            item { TextButton(onClick={m.loadContacts { users=it }}) { Text("Обновить") } }
        }
    }
}

@Composable
private fun AccountScreen(m: Messenger,onSettings: () -> Unit) {
    var user by remember { mutableStateOf<T.User?>(null) }
    LaunchedEffect(Unit) { m.loadProfile { user=it } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Профиль",style=MaterialTheme.typography.headlineMedium)
        ProfileCard(user?.displayName() ?: "Загрузка профиля",user?.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" },onSettings)
        user?.let {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text("Номер телефона",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Text(it.phoneNumber.takeIf(String::isNotBlank)?.let { number -> "+${number.trimStart('+')}" } ?: "Скрыт")
            }
        }
    }
}

@Composable
private fun ProfileCard(name: String, username: String?, onSettings: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(170.dp),contentAlignment=Alignment.Center) {
            BlackHole(Modifier.fillMaxSize(),animated=true)
            GravityAvatar(name,Modifier.size(78.dp),ring=true)
        }
        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
            Text(name,style=MaterialTheme.typography.headlineSmall)
            username?.let { Text(it,color=MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Button(onClick=onSettings,modifier=Modifier.fillMaxWidth()) { Text("Настройки") }
    }
}

@Composable
private fun Conversation(m: Messenger,chat: T.Chat) {
    val colors=MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        var draft by remember { mutableStateOf("") }
        var sending by remember { mutableStateOf(false) }
        var actionMessage by remember { mutableStateOf<T.Message?>(null) }
        var properties by remember { mutableStateOf<T.MessageProperties?>(null) }
        var editText by remember { mutableStateOf<String?>(null) }
        var deleteAll by remember { mutableStateOf(false) }
        val activeMessage = actionMessage
        if(activeMessage != null) {
            AlertDialog(onDismissRequest={actionMessage=null;properties=null;editText=null},
                title={Text("Действия с сообщением")},
                text={ Column {
                    if(editText!=null) OutlinedTextField(editText.orEmpty(),{editText=it},label={Text("Новый текст")})
                    else if(properties==null) Text("Загрузка…")
                    else {
                        if(properties?.canBeEdited==true && activeMessage.content is T.MessageText)
                            TextButton(onClick={editText=(activeMessage.content as T.MessageText).text.text}) { Text("Изменить") }
                        if(properties?.canBeDeletedForAllUsers==true)
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Checkbox(deleteAll,{deleteAll=it})
                                Text("Удалить у всех")
                            }
                    }
                }},
                confirmButton={
                    if(editText!=null) TextButton(onClick={m.edit(activeMessage,editText.orEmpty());actionMessage=null;editText=null}) { Text("Сохранить") }
                    else if(properties?.canBeDeletedOnlyForSelf==true || (deleteAll && properties?.canBeDeletedForAllUsers==true))
                        TextButton(onClick={m.delete(activeMessage,deleteAll);actionMessage=null;properties=null}) { Text("Удалить") }
                },
                dismissButton={TextButton(onClick={actionMessage=null;properties=null;editText=null}) { Text("Отмена") }})
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                TextButton(onClick=m::leave) { Text("‹") }
                GravityAvatar(chat.title)
                Column(Modifier.weight(1f).padding(start=12.dp)) {
                    Text(chat.title,style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(if(chat.type is T.ChatTypeSecret) "Секретный чат" else "Облачный чат",
                        color=colors.onSurfaceVariant,style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            TextButton(onClick=m::markRead) { Text("Прочитано") }
        }
        if(chat.type is T.ChatTypePrivate) TextButton(onClick=m::secret) { Text("Начать секретный чат") }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            BlackHole(Modifier.align(Alignment.Center).size(250.dp).graphicsLayer { alpha=.20f },animated=true)
            LazyColumn(Modifier.fillMaxSize(),reverseLayout=true,verticalArrangement=Arrangement.spacedBy(6.dp)) {
                items(m.messages.values.sortedByDescending { it.id },key={it.id}) { msg ->
                    val body = (msg.content as? T.MessageText)?.text?.text ?: "Вложение или служебное сообщение"
                    val state = when(msg.sendingState) {
                        is T.MessageSendingStateFailed -> " · ошибка отправки"
                        is T.MessageSendingStatePending -> " · отправляется"
                        else -> ""
                    }
                    Box((if(m.motion>0) Modifier.animateItem() else Modifier).fillMaxWidth(),contentAlignment=if(msg.isOutgoing) Alignment.CenterEnd else Alignment.CenterStart) {
                    GlassPanel(highlighted=msg.isOutgoing, shape=RoundedCornerShape(20.dp),
                        modifier=Modifier.widthIn(max=300.dp).clickable {
                            actionMessage=msg; properties=null; editText=null; deleteAll=false
                            m.properties(msg) { if(actionMessage?.id==msg.id) properties=it }
                        }) {
                            if(msg.isOutgoing) Text("Вы$state",style=MaterialTheme.typography.labelSmall)
                            Text(body,fontSize=m.size.sp)
                        }
                    }
                }
                item { TextButton(onClick=m::history) { Text("Предыдущие сообщения") } }
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                OutlinedTextField(draft,{draft=it},Modifier.weight(1f),label={Text("Сообщение")},maxLines=4,
                    shape=RoundedCornerShape(18.dp))
                TextButton(enabled=draft.isNotBlank() && !sending,onClick={
                    val sent = draft
                    sending=true
                    m.post(sent) { ok ->
                        sending=false
                        if(ok && draft==sent) draft=""
                    }
                }) { Text("Отправить") }
            }
        }
    }
}


@Composable
private fun Login(m: Messenger, stage: String, onPreview: () -> Unit) {
    var value by remember(stage) { mutableStateOf(if(stage=="Телефон") "+" else "") }
    val entry = stage in listOf("Телефон","Код Telegram","Пароль 2FA","Почта","Код из письма")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
        BlackHole(Modifier.fillMaxWidth().height(208.dp),animated=true)
        Text(if(stage=="Телефон") "Номер телефона" else stage,style=MaterialTheme.typography.headlineSmall)
        if(entry) GlassPanel(Modifier.fillMaxWidth()) {
            val keyboard = when(stage) {
                "Телефон" -> KeyboardType.Phone
                "Код Telegram","Код из письма" -> KeyboardType.Number
                "Почта" -> KeyboardType.Email
                else -> KeyboardType.Password
            }
            if(stage=="Телефон") Text("Введите номер Telegram с международным кодом.",color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(stage=="Код Telegram") Text("Введите код подтверждения, полученный в Telegram или другим указанным Telegram способом.")
            OutlinedTextField(value,{value=it},Modifier.fillMaxWidth(),singleLine=true,
                label={Text(stage)},keyboardOptions=KeyboardOptions(keyboardType=keyboard),
                visualTransformation=if(stage=="Пароль 2FA") PasswordVisualTransformation() else VisualTransformation.None,
                shape=RoundedCornerShape(16.dp))
            Button(enabled=stage==m.stage && value.trim().isNotEmpty() && value!="+",
                onClick={m.authorize(value)},modifier=Modifier.fillMaxWidth()) { Text("Продолжить") }
        }
        if(stage=="Сборка без реквизитов DURgram") Text("Вход станет доступен после настройки API приложения.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick=onPreview,modifier=Modifier.fillMaxWidth()) { Text("Посмотреть дизайн") }
    }
}

private data class SampleChat(val title: String,val snippet: String,val unread: Int,val personal: Boolean)
private val samples = listOf(
    SampleChat("Избранное","Мои заметки",0,true),
    SampleChat("DUR Development","Новая версия интерфейса",4,false),
    SampleChat("Александр","Увидимся вечером",2,true),
    SampleChat("Orbital News","Фотография далёкой галактики",12,false),
    SampleChat("Михаил","Хорошо, договорились",0,true)
)

@Composable
private fun ColumnScope.PreviewScreen(m: Messenger,onClose: () -> Unit) {
    var destination by remember { mutableStateOf(Destination.Chats) }
    var selected by remember { mutableStateOf<SampleChat?>(null) }
    var settings by remember { mutableStateOf(false) }
    var filter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    BackHandler(settings || selected!=null) {
        if(settings) settings=false else selected=null
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        HorizonHeader(Modifier.weight(1f),"Предпросмотр · вымышленные данные")
        TextButton(onClick=onClose) { Text("Закрыть") }
    }
    val screen = if(settings) "settings" else selected?.title ?: destination.name
    ScreenMotion(screen,Modifier.weight(1f).fillMaxWidth()) {
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            when {
                settings -> {
                    TextButton(onClick={settings=false}) { Text("‹ Назад") }
                    Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),
                        verticalArrangement=Arrangement.spacedBy(12.dp)) { AppearancePanel(m) }
                }
                selected!=null -> {
                    TextButton(onClick={selected=null}) { Text("‹ Чаты") }
                    Text(selected!!.title,style=MaterialTheme.typography.headlineSmall)
                    Box(Modifier.fillMaxWidth().weight(1f,fill=false),contentAlignment=Alignment.Center) {
                        BlackHole(Modifier.fillMaxWidth().height(220.dp),animated=true)
                    }
                    GlassPanel { Text("Привет! Проверяем новый интерфейс DURgram.") }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                        GlassPanel(highlighted=true) { Text("Выглядит отлично.") }
                    }
                    Text("В режиме предпросмотра сообщения не отправляются.",color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                destination==Destination.Profile -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ProfileCard("DURgram","@demo",{settings=true})
                }
                else -> {
                    Text(destination.title,style=MaterialTheme.typography.headlineMedium)
                    OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Поиск")},
                        shape=RoundedCornerShape(24.dp))
                    if(destination==Destination.Chats) ChatFilters(filter) { filter=it }
                    val rows=samples.filter { it.title.contains(query,true) && when {
                        destination==Destination.Contacts -> it.personal && it.title!="Избранное"
                        filter==1 -> it.personal
                        filter==2 -> !it.personal
                        else -> true
                    }}
                    LazyColumn(Modifier.weight(1f,fill=false),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        items(rows,key={it.title}) { row -> ConversationRow(row.title,row.snippet,row.unread) { selected=row } }
                    }
                }
            }
        }
    }
    if(!settings && selected==null) GravityNavigation(destination) { destination=it; query=""; filter=0 }
}
