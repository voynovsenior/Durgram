package dev.durgram

import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.shape.CircleShape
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
            if (model.lockEnabled && !unlocked) MaterialTheme(colorScheme=HorizonColors) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding(),contentAlignment=androidx.compose.ui.Alignment.Center) {
                        Column(horizontalAlignment=Alignment.CenterHorizontally) { BlackHole(Modifier.size(180.dp)); Button(onClick=::unlock) { Text("Разблокировать DURgram") } }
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
    var settings by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val dark = HorizonColors
    val colors = when(m.theme) {
        1 -> darkColorScheme(primary=Color(0xFFE0DFF0),background=Color(0xFF101014),surface=Color(0xFF1C1C24))
        2 -> darkColorScheme(background=Color.Black,surface=Color.Black,primary=Color(0xFFE7E7EF))
        else -> dark
    }
    val chat = m.selected
    BackHandler(settings || chat != null) { if (settings) settings=false else m.leave() }
    MaterialTheme(colorScheme=colors) {
        Surface(modifier=Modifier.fillMaxSize(),color=colors.background) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    HorizonHeader()
                    if (m.stage=="Чаты" && chat==null) {
                        var menu by remember { mutableStateOf(false) }
                        Box {
                            TextButton(onClick={if(settings) settings=false else menu=true}) { Text(if(settings) "Назад" else "Меню") }
                            DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                                DropdownMenuItem(text={Text("Настройки")},onClick={menu=false;settings=true})
                            }
                        }
                    }
                }
                if (m.notice.isNotBlank()) Text(m.notice,color=colors.primary)
                when {
                    settings -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text("Оформление",style=MaterialTheme.typography.titleLarge)
                        listOf("Event Horizon","Obsidian","AMOLED").forEachIndexed { index,name ->
                            OutlinedButton(onClick={m.style(index,m.size)}) { Text(if(m.theme==index) "✓ $name" else name) }
                        }
                        Text("Текст сообщений · ${m.size} sp")
                        Slider(value=m.size.toFloat(),onValueChange={m.style(m.theme,it.toInt())},valueRange=14f..24f,steps=9)
                        SecurityCenter(m)
                        if (m.stage=="Чаты") {
                            TextButton(onClick={confirm=true}) { Text("Выйти из аккаунта") }
                        }
                    }
                    m.stage!="Чаты" -> Crossfade(m.stage,animationSpec=tween(220),label="Вход") { stage -> Login(m,stage) }
                    chat==null -> {
                        Row { Text("Чаты",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                            TextButton(onClick=m::refresh) { Text("Загрузить ещё") } }
                        var query by remember { mutableStateOf("") }
                        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,
                            label={Text("Поиск чатов")})
                        val rows = m.order.entries.sortedByDescending { it.value }.mapNotNull { m.chats[it.key] }
                            .filter { it.title.contains(query,ignoreCase=true) }
                        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            items(rows,key={it.id}) { item ->
                                Surface(shape=MaterialTheme.shapes.large,color=colors.surface,
                                    modifier=Modifier.animateItem().fillMaxWidth().clickable { m.open(item) }) {
                                    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                                        Surface(shape=CircleShape,color=colors.surfaceVariant) {
                                            Box(Modifier.size(46.dp),contentAlignment=Alignment.Center) {
                                                Text(item.title.take(1).uppercase(),fontSize=19.sp)
                                            }
                                        }
                                        Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                                            Text(item.title,fontSize=m.size.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                            Text(m.previews[item.id] ?: if(item.type is T.ChatTypeSecret) "Секретный чат" else "Чат",
                                                color=colors.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                                        }
                                        if ((m.unread[item.id] ?: 0)>0) Text((m.unread[item.id] ?: 0).toString())
                                    }
                                }
                            }
                        }
                    }
                    else -> key(chat.id) {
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
                        TextButton(onClick=m::leave) { Text("‹ Чаты") }
                        Text(chat.title,style=MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(if(chat.type is T.ChatTypeSecret) "Секретный чат" else "Облачный чат",Modifier.weight(1f),color=colors.onSurfaceVariant)
                            TextButton(onClick=m::markRead) { Text("Прочитано") }
                        }
                        if(chat.type is T.ChatTypePrivate) TextButton(onClick=m::secret) { Text("Начать секретный чат") }
                        LazyColumn(Modifier.weight(1f),reverseLayout=true,verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            items(m.messages.values.sortedByDescending { it.id },key={it.id}) { msg ->
                                val body = (msg.content as? T.MessageText)?.text?.text ?: "Вложение или служебное сообщение"
                                val state = when(msg.sendingState) {
                                    is T.MessageSendingStateFailed -> " · ошибка отправки"
                                    is T.MessageSendingStatePending -> " · отправляется"
                                    else -> ""
                                }
                                Box(Modifier.fillMaxWidth(),contentAlignment=if(msg.isOutgoing) Alignment.CenterEnd else Alignment.CenterStart) {
                                Surface(shape=MaterialTheme.shapes.medium,color=if(msg.isOutgoing) colors.secondaryContainer else colors.surfaceVariant,
                                    modifier=Modifier.widthIn(max=300.dp).clickable {
                                        actionMessage=msg; properties=null; editText=null; deleteAll=false
                                        m.properties(msg) { if(actionMessage?.id==msg.id) properties=it }
                                    }) {
                                    Column(Modifier.padding(10.dp)) {
                                        if(msg.isOutgoing) Text("Вы$state",style=MaterialTheme.typography.labelSmall)
                                        Text(body,fontSize=m.size.sp)
                                    }
                                }
                                }
                            }
                            item { TextButton(onClick=m::history) { Text("Предыдущие сообщения") } }
                        }
                        Row {
                            OutlinedTextField(draft,{draft=it},Modifier.weight(1f),label={Text("Сообщение")},maxLines=4)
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
                if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Выйти из DURgram?")},
                    text={Text("Секретные чаты этого сеанса будут потеряны.")},
                    confirmButton={TextButton(onClick={confirm=false;settings=false;m.logout()}) { Text("Выйти") }},
                    dismissButton={TextButton(onClick={confirm=false}) { Text("Отмена") }})
            }
        }
    }
}

@Composable
private fun Login(m: Messenger, stage: String) {
    var value by remember(stage) { mutableStateOf(if(stage=="Телефон") "+" else "") }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        BlackHole(Modifier.fillMaxWidth().height(100.dp))
        Text(if(stage=="Телефон") "Номер телефона" else stage,style=MaterialTheme.typography.headlineSmall)
        if(stage !in listOf("Телефон","Код Telegram","Пароль 2FA","Почта","Код из письма")) return@Column
        val keyboard = when(stage) {
            "Телефон" -> KeyboardType.Phone
            "Код Telegram","Код из письма" -> KeyboardType.Number
            "Почта" -> KeyboardType.Email
            else -> KeyboardType.Password
        }
        if(stage=="Телефон") Text("Введи номер Telegram с кодом страны.")
        OutlinedTextField(value,{value=it},Modifier.fillMaxWidth(),singleLine=true,
            label={Text(stage)},keyboardOptions=KeyboardOptions(keyboardType=keyboard),
            visualTransformation=if(stage=="Пароль 2FA") PasswordVisualTransformation() else VisualTransformation.None)
        Button(enabled=stage==m.stage && value.trim().isNotEmpty() && value!="+",
            onClick={m.authorize(value)},modifier=Modifier.fillMaxWidth()) { Text("Продолжить") }
    }
}
