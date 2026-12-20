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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import android.os.PowerManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.text.TextStyle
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
            val rate=model.appearance.refreshRate
            LaunchedEffect(rate) {
                val modes=window.decorView.display?.supportedModes.orEmpty()
                val current=window.decorView.display?.mode
                val matching=modes.filter { current!=null && it.physicalWidth==current.physicalWidth && it.physicalHeight==current.physicalHeight }
                    .minByOrNull { kotlin.math.abs(it.refreshRate-rate) }
                window.attributes=window.attributes.apply {
                    preferredDisplayModeId=if(rate>0 && matching!=null && kotlin.math.abs(matching.refreshRate-rate)<2f) matching.modeId else 0
                }
            }
            if (model.lockEnabled && !unlocked) MaterialTheme(colorScheme=gravityColors(model.appearance.current)) {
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
    val context=LocalContext.current
    val power=context.getSystemService(PowerManager::class.java)
    var savingPower by remember { mutableStateOf(power.isPowerSaveMode) }
    DisposableEffect(context) {
        val receiver=object: BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { savingPower=power.isPowerSaveMode }
        }
        androidx.core.content.ContextCompat.registerReceiver(context,receiver,IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    val motion=if(savingPower && m.motion!=0) 1 else m.motion
    MaterialTheme(colorScheme=gravityColors(m.appearance.current)) {
        CompositionLocalProvider(LocalMotion provides motion, LocalPalette provides m.appearance.current) {
            Surface(Modifier.fillMaxSize(),color=Color.Black) {
                Column(Modifier.safeDrawingPadding().imePadding(),
                    verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    if (preview) {
                        PreviewScreen(m,onClose={preview=false})
                    } else {
                        if (chat==null || settings || !loggedIn) {
                            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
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
                                    animationSpec=if(motion==0) snap() else tween(260),label="Вход") { stage ->
                                    Login(m,stage,onPreview={preview=true})
                                }
                            }
                            settings -> ScreenMotion("settings",Modifier.weight(1f)) {
                                SettingsScreen(m,onLogout={confirm=true})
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
            else progress.animateTo(1f,tween(when(motion) { 2->320;3->260;else->160 }))
        }
        Box(modifier.graphicsLayer {
            alpha=progress.value
            val start=when(motion) { 2->.965f;3->.985f;else->1f }
            scaleX=start+(1-start)*progress.value
            scaleY=scaleX
            translationY=(1-progress.value)*(if(motion==2) 12.dp else 4.dp).toPx()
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
            2 -> chat.type is T.ChatTypeBasicGroup || (chat.type as? T.ChatTypeSupergroup)?.isChannel==false
            3 -> (chat.type as? T.ChatTypeSupergroup)?.isChannel==true
            else -> true
        } }
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(2.dp)) {
        CompactSearch(query,{query=it},"Поиск чатов")
        ChatFilters(filter) { filter=it }
        LazyColumn(Modifier.weight(1f)) {
            items(rows,key={it.id}) { item ->
                ConversationRow(item.title,m.previews[item.id].orEmpty().ifBlank {
                    if(item.type is T.ChatTypeSecret) "Секретный чат" else "Чат"
                },m.unread[item.id] ?: 0,if(LocalMotion.current>0) Modifier.animateItem() else Modifier,
                    timestamp=chatTime(m.chatDates[item.id] ?: 0),photo=item.photo?.small,model=m) { m.open(item) }
            }
            if(rows.isEmpty()) item {
                Text("Нет чатов в этой подборке",color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(12.dp))
            }
            item { TextButton(onClick=m::refresh) { Text("Загрузить ещё") } }
        }
    }
}

private fun chatTime(value: Int): String {
    if(value<=0) return ""
    val dt=java.time.Instant.ofEpochSecond(value.toLong()).atZone(java.time.ZoneId.systemDefault())
    val pattern=if(dt.toLocalDate()==java.time.LocalDate.now()) "HH:mm" else "dd.MM"
    return dt.format(java.time.format.DateTimeFormatter.ofPattern(pattern))
}

@Composable
private fun CompactSearch(value: String,onChange:(String)->Unit,hint:String) {
    val colors=MaterialTheme.colorScheme
    BasicTextField(value,onChange,Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp),
        singleLine=true,textStyle=TextStyle(color=colors.onSurface,fontSize=15.sp),cursorBrush=SolidColor(colors.primary),
        decorationBox={ inner ->
            Row(Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(22.dp)).background(colors.surface)
                .padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically) {
                Text("⌕",color=colors.onSurfaceVariant,fontSize=22.sp)
                Box(Modifier.weight(1f).padding(start=10.dp)) {
                    if(value.isEmpty()) Text(hint,color=colors.onSurfaceVariant,fontSize=15.sp)
                    inner()
                }
                if(value.isNotEmpty()) TextButton(onClick={onChange("")}) { Text("×") }
            }
        })
}

@Composable
private fun ChatFilters(selected: Int,onSelect: (Int) -> Unit) {
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(42.dp),horizontalArrangement=Arrangement.SpaceEvenly) {
        listOf("Все","Личные","Группы","Каналы").forEachIndexed { index,label ->
            Column(Modifier.weight(1f).clickable { onSelect(index) },horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f),contentAlignment=Alignment.Center) {
                    Text(label,fontSize=13.sp,color=if(selected==index) colors.primary else colors.onSurfaceVariant)
                }
                Box(Modifier.fillMaxWidth(.7f).height(2.dp).background(if(selected==index) colors.primary else Color.Transparent))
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
        CompactSearch(query,{query=it},"Поиск контактов")
        if(users==null) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f)) {
            items(users.orEmpty().filter { it.displayName().contains(query,true) }.sortedBy { it.displayName().lowercase() },key={it.id}) { user ->
                ConversationRow(user.displayName(),user.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" } ?: "Личный чат",0,photo=user.profilePhoto?.small,model=m) { m.openContact(user) }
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
        ProfileCard(m,user?.displayName() ?: "Загрузка профиля",user?.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" },user?.profilePhoto?.big,onSettings)
        user?.let {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text("Номер телефона",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Text(it.phoneNumber.takeIf(String::isNotBlank)?.let { number -> "+${number.trimStart('+')}" } ?: "Скрыт")
            }
        }
    }
}

@Composable
private fun ProfileCard(m: Messenger,name: String,username: String?,photo:T.File?=null,onSettings:()->Unit) {
    val style=m.appearance.profile
    GlassPanel(Modifier.fillMaxWidth().padding(horizontal=10.dp)) {
        if(style==0) Row(verticalAlignment=Alignment.CenterVertically) {
            GravityAvatar(name,Modifier.size(54.dp),photo=photo,model=m)
            Column(Modifier.padding(start=12.dp)) { Text(name,fontSize=18.sp); username?.let { Text(it,fontSize=14.sp) } }
        } else {
            Box(Modifier.fillMaxWidth().height(if(style==2) 200.dp else 112.dp),contentAlignment=Alignment.Center) {
                BlackHole(Modifier.matchParentSize(),animated=true)
                if(style==2) GravityAvatar(name,Modifier.fillMaxWidth().height(200.dp),photo=photo,model=m,shape=RoundedCornerShape(12.dp))
                else GravityAvatar(name,Modifier.size(82.dp),ring=true,photo=photo,model=m)
            }
            Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(name,fontSize=19.sp)
                username?.let { Text(it,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=14.sp) }
            }
        }
        TextButton(onClick=onSettings,modifier=Modifier.fillMaxWidth()) { Text("Настройки") }
    }
}

@Composable
private fun SettingsScreen(m:Messenger,onLogout:(()->Unit)?=null) {
    var page by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    BackHandler(page!=0) { page=0 }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=10.dp),
        verticalArrangement=Arrangement.spacedBy(6.dp)) {
        if(page==0) {
            Text("Настройки",fontSize=20.sp,modifier=Modifier.padding(8.dp))
            CompactSearch(query,{query=it},"Поиск настроек")
            GlassPanel(Modifier.fillMaxWidth()) {
                listOf("Gravity Lab · Оформление, темы, иконки и эффекты","Конфиденциальность · Безопасность, прокси и память","О приложении").forEachIndexed { i,label ->
                    if(label.contains(query,true)) Row(Modifier.fillMaxWidth().heightIn(min=50.dp).clickable { page=i+1 },verticalAlignment=Alignment.CenterVertically) {
                        Text(label,Modifier.weight(1f),fontSize=15.sp); Text("›")
                    }
                }
            }
            if(onLogout!=null) TextButton(onClick=onLogout) { Text("Выйти из аккаунта") }
        } else {
            TextButton(onClick={page=0}) { Text("‹ Настройки") }
            when(page) {
                1 -> AppearancePanel(m)
                2 -> SecurityCenter(m)
                3 -> Text("DURgram ${BuildConfig.VERSION_NAME} · Gravity Alpha")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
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
        var menu by remember { mutableStateOf(false) }
        var showProfile by remember { mutableStateOf(false) }
        var person by remember { mutableStateOf<T.User?>(null) }
        BackHandler(showProfile) { showProfile=false }
        Row(Modifier.fillMaxWidth().height(56.dp).background(colors.surface),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={if(showProfile) showProfile=false else m.leave()}) { Text("‹",fontSize=25.sp) }
            Row(Modifier.weight(1f).clickable {
                showProfile=true; m.loadChatProfile(chat) { person=it }
            },verticalAlignment=Alignment.CenterVertically) {
                GravityAvatar(chat.title,Modifier.size(40.dp),photo=chat.photo?.small,model=m)
                Column(Modifier.padding(start=10.dp)) {
                    Text(chat.title,fontSize=16.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(if(chat.type is T.ChatTypeSecret) "Секретный чат" else "Облачный чат",color=colors.onSurfaceVariant,fontSize=12.sp)
                }
            }
            Box {
                TextButton(onClick={menu=true}) { Text("⋮",fontSize=24.sp) }
                DropdownMenu(menu,{menu=false}) {
                    DropdownMenuItem(text={Text("Отметить прочитанным")},onClick={menu=false;m.markRead()})
                    if(chat.type is T.ChatTypePrivate) DropdownMenuItem(text={Text("Начать секретный чат")},onClick={menu=false;m.secret()})
                }
            }
        }
        if(showProfile) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                ProfileCard(m,chat.title,person?.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" },person?.profilePhoto?.big ?: chat.photo?.big) { showProfile=false }
                person?.phoneNumber?.takeIf { it.isNotBlank() }?.let { Text("+${it.trimStart('+')}",Modifier.padding(14.dp)) }
            }
            return@Column
        }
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
                    Box((if(LocalMotion.current>0) Modifier.animateItem() else Modifier).fillMaxWidth().padding(horizontal=8.dp),
                        contentAlignment=if(msg.isOutgoing) Alignment.CenterEnd else Alignment.CenterStart) {
                        val status=when {
                            state.isNotEmpty() -> state
                            !msg.isOutgoing -> ""
                            msg.id <= (m.readOutbox[chat.id] ?: 0L) -> " ✓✓"
                            else -> " ✓"
                        }
                        val action={ actionMessage=msg; properties=null; editText=null; deleteAll=false
                            m.properties(msg) { if(actionMessage?.id==msg.id) properties=it } }
                        MessageBubble(body,chatTime(msg.date)+status,msg.isOutgoing,m.appearance.bubble,m.size,
                            Modifier.combinedClickable(onClick=action,onLongClick=action))
                    }
                }
                item { TextButton(onClick=m::history) { Text("Предыдущие сообщения") } }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
                OutlinedTextField(draft,{draft=it},Modifier.weight(1f),placeholder={Text("Сообщение")},maxLines=4,
                    shape=RoundedCornerShape(24.dp))
                TextButton(enabled=draft.isNotBlank() && !sending,onClick={
                    val sent = draft
                    sending=true
                    m.post(sent) { ok ->
                        sending=false
                        if(ok && draft==sent) draft=""
                    }
                }) { Text("➤",fontSize=22.sp) }
        }
    }
}


@Composable
private fun Login(m: Messenger, stage: String, onPreview: () -> Unit) {
    var value by remember(stage) { mutableStateOf(if(stage=="Телефон") "+" else "") }
    val entry = stage in listOf("Телефон","Код Telegram","Пароль 2FA","Почта","Код из письма")
    Box(Modifier.fillMaxSize()) {
        BlackHole(Modifier.matchParentSize().graphicsLayer { alpha=.38f },animated=true)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=10.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
        BlackHole(Modifier.size(106.dp),animated=true)
        Text(if(stage=="Телефон") "Номер телефона" else stage,style=MaterialTheme.typography.headlineSmall)
        if(entry) GlassPanel(Modifier.fillMaxWidth()) {
            val keyboard = when(stage) {
                "Телефон" -> KeyboardType.Phone
                "Код Telegram","Код из письма" -> KeyboardType.Number
                "Почта" -> KeyboardType.Email
                else -> KeyboardType.Password
            }
            if(stage=="Телефон") {
                var countries by remember { mutableStateOf(emptyList<T.CountryInfo>()) }
                var country by remember { mutableStateOf("") }
                var choose by remember { mutableStateOf(false) }
                var search by remember { mutableStateOf("") }
                LaunchedEffect(Unit) { m.loadCountries { countries=it } }
                Text("Введите номер Telegram с международным кодом.",color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(countries.isNotEmpty()) OutlinedButton(onClick={choose=true},modifier=Modifier.fillMaxWidth()) { Text(country.ifBlank { "Выбрать страну" }) }
                if(choose) AlertDialog(onDismissRequest={choose=false},title={Text("Страна")},
                    text={Column {
                        CompactSearch(search,{search=it},"Поиск страны")
                        LazyColumn(Modifier.heightIn(max=300.dp)) {
                            items(countries.filter { it.name.contains(search,true) || it.englishName.contains(search,true) }) { item ->
                                item.callingCodes.forEach { code ->
                                    TextButton(onClick={country=item.name;value="+"+code.trimStart('+');choose=false}) {
                                        Text("${item.name} +${code.trimStart('+')}")
                                    }
                                }
                            }
                        }
                    }},confirmButton={TextButton(onClick={choose=false}) { Text("Закрыть") }})
            }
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
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically) {
        HorizonHeader(Modifier.weight(1f),"Предпросмотр · вымышленные данные")
        TextButton(onClick=onClose) { Text("Закрыть") }
    }
    val screen = if(settings) "settings" else selected?.title ?: destination.name
    ScreenMotion(screen,Modifier.weight(1f).fillMaxWidth()) {
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            when {
                settings -> {
                    TextButton(onClick={settings=false}) { Text("‹ Назад") }
                    Box(Modifier.weight(1f)) { SettingsScreen(m) }
                }
                selected!=null -> {
                    var draft by remember { mutableStateOf("") }
                    val sent=remember { mutableStateListOf<String>() }
                    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
                        TextButton(onClick={selected=null}) { Text("‹",fontSize=24.sp) }
                        GravityAvatar(selected!!.title,Modifier.size(40.dp))
                        Text(selected!!.title,Modifier.padding(start=10.dp),fontSize=16.sp)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        BlackHole(Modifier.matchParentSize().graphicsLayer { alpha=.18f },animated=true)
                        LazyColumn(Modifier.fillMaxSize().padding(horizontal=8.dp),reverseLayout=true,
                            verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            items(sent.asReversed()) { body ->
                                Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.CenterEnd) {
                                    MessageBubble(body,"Демо",true,m.appearance.bubble,m.size)
                                }
                            }
                            item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                                MessageBubble("Выглядит отлично.","12:45 ✓✓",true,m.appearance.bubble,m.size)
                            } }
                            item { MessageBubble("Привет! Проверяем новый интерфейс DURgram.","12:44",false,m.appearance.bubble,m.size) }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(6.dp),verticalAlignment=Alignment.CenterVertically) {
                        OutlinedTextField(draft,{draft=it},Modifier.weight(1f),placeholder={Text("Демо-сообщение")},shape=RoundedCornerShape(24.dp),maxLines=4)
                        TextButton(enabled=draft.isNotBlank(),onClick={sent.add(draft);draft=""}) { Text("➤",fontSize=22.sp) }
                    }
                }
                destination==Destination.Profile -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ProfileCard(m,"DURgram","@demo",onSettings={settings=true})
                }
                else -> {
                    CompactSearch(query,{query=it},"Поиск")
                    if(destination==Destination.Chats) ChatFilters(filter) { filter=it }
                    val rows=samples.filter { it.title.contains(query,true) && when {
                        destination==Destination.Contacts -> it.personal && it.title!="Избранное"
                        filter==1 -> it.personal
                        filter==2 -> it.title=="DUR Development"
                        filter==3 -> it.title=="Orbital News"
                        else -> true
                    }}
                    LazyColumn(Modifier.weight(1f)) {
                        items(rows,key={it.title}) { row -> ConversationRow(row.title,row.snippet,row.unread,timestamp="12:45") { selected=row } }
                    }
                }
            }
        }
    }
    if(!settings && selected==null) GravityNavigation(destination) { destination=it; query=""; filter=0 }
}
