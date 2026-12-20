package dev.durgram

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi as T
import java.io.File

class DurgramApp : Application() {
    val messenger by lazy { Messenger(this) }
}

object OutboundPolicy {
    external fun permits(secretOnly: Boolean, isSecretChat: Boolean): Boolean
}

class Messenger(val app: Application) : AndroidViewModel(app) {
    private val ui = Handler(Looper.getMainLooper())
    private val vault by lazy { Vault(app) }
    private lateinit var client: Client
    private var params: ByteArray? = null
    var stage by mutableStateOf("Запуск")
        private set
    var notice by mutableStateOf("")
    var selected by mutableStateOf<T.Chat?>(null)
        private set
    val chats = mutableStateMapOf<Long,T.Chat>()
    val appearance = Appearance(app)
    val chatDates = mutableStateMapOf<Long,Int>()
    val readOutbox = mutableStateMapOf<Long,Long>()
    val previews = mutableStateMapOf<Long,String>()
    val unread = mutableStateMapOf<Long,Int>()
    var connection by mutableStateOf("Ожидание")
        private set
    var activeProxy by mutableStateOf("Прямое соединение")
        private set
    var storageLabel by mutableStateOf("не измерено")
        private set
    val order = mutableStateMapOf<Long,Long>()
    val messages = mutableStateMapOf<Long,T.Message>()
    private var generation = 0
    private val prefs = app.getSharedPreferences("appearance", 0)
    var theme by mutableIntStateOf(prefs.getInt("theme",0).coerceIn(0,2))
        private set
    var accent by mutableIntStateOf(prefs.getInt("accent", 0xFFD8D8E5.toInt()))
        private set
    var motion by mutableIntStateOf(prefs.getInt("motion", 2).coerceIn(0, 3))
        private set
    fun changeAccent(value: Int) {
        accent = value or 0xFF000000.toInt()
        prefs.edit().putInt("accent", accent).apply()
    }
    fun changeMotion(value: Int) {
        motion = value.coerceIn(0, 3)
        prefs.edit().putInt("motion", motion).apply()
    }
    var size by mutableIntStateOf(prefs.getInt("size",16).coerceIn(14,24))
        private set
    var secretOnly by mutableStateOf(prefs.getBoolean("secretOnly",false))
        private set
    var autoClean by mutableStateOf(prefs.getBoolean("autoClean",false))
        private set
    fun changeAutoClean(value: Boolean) {
        prefs.edit().putBoolean("autoClean",value).apply()
        autoClean = value
        if(value && stage=="Чаты") maybeClean()
    }
    private fun maybeClean() {
        val now = System.currentTimeMillis()
        if(autoClean && now-prefs.getLong("lastCleanup",0L)>=86_400_000L) cleanMedia()
    }
    var lockEnabled by mutableStateOf(prefs.getBoolean("lockEnabled",false))
        private set
    fun changeLock(value: Boolean) {
        if (value && !app.getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure) {
            notice = "Сначала настрой PIN-код или пароль устройства"
            return
        }
        prefs.edit().putBoolean("lockEnabled",value).apply()
        lockEnabled = value
    }
    fun restrict(value: Boolean) {
        prefs.edit().putBoolean("secretOnly",value).apply()
        secretOnly = value
    }
    fun style(t: Int, s: Int) {
        theme = t; size = s
        prefs.edit().putInt("theme",t).putInt("size",s).apply()
    }

    init {
        try {
            cleanLogs()
            System.loadLibrary("durpolicy")
            System.loadLibrary("cryptox")
            System.loadLibrary("sslx")
            System.loadLibrary("tdjni")
            Client.execute(T.SetLogStream(T.LogStreamEmpty()))
            Client.execute(T.SetLogVerbosityLevel(0))
            params = vault.read("api.config")
            connect()
        } catch (_: Exception) { stage = "Не удалось открыть защищённое хранилище или TDLib" }
          catch (_: LinkageError) { stage = "Не удалось загрузить TDLib для этого устройства" }
    }
    fun cleanLogs() {
        File(app.cacheDir,"diagnostics").deleteRecursively()
    }
    private fun connect() {
        client = Client.create({ event -> ui.post { update(event) } }, null, null)
    }
    private fun send(query: T.Function<*>, done: (T.Object)->Unit = {}) {
        client.send(query) { result -> ui.post {
            if (result is T.Error) notice = "Telegram отклонил запрос (код ${result.code})"
            else done(result)
        } }
    }
    fun onForeground() {
        if (stage=="Чаты") maybeClean()
    }
    private fun configure() {
        val credentials = params ?: if (BuildConfig.API_ID > 0 && BuildConfig.API_HASH.isNotEmpty())
            "${BuildConfig.API_ID}|${BuildConfig.API_HASH}".toByteArray()
        else { stage = "Сборка без реквизитов DURgram"; return }
        val fields = credentials.decodeToString().split('|',limit=2)
        val root = File(app.noBackupFilesDir,"telegram")
        val key = vault.databaseKey()
        try {
            send(T.SetTdlibParameters(false, root.path, File(root,"media").path, key,
                true,true,true,true,fields[0].toInt(),fields[1],"ru","Android",
                android.os.Build.VERSION.RELEASE,BuildConfig.VERSION_NAME))
        } finally { key.fill(0) }
        stage = "Подключение"
    }
    fun authorize(value: String) {
        val request: T.Function<*> = when(stage) {
            "Телефон" -> T.SetAuthenticationPhoneNumber(value.trim(),null)
            "Код Telegram" -> T.CheckAuthenticationCode(value.trim())
            "Пароль 2FA" -> T.CheckAuthenticationPassword(value)
            "Почта" -> T.SetAuthenticationEmailAddress(value.trim())
            "Код из письма" -> T.CheckAuthenticationEmailCode(T.EmailAddressAuthenticationCode(value.trim()))
            else -> return
        }
        send(request)
    }
    private fun position(id: Long, positions: Array<T.ChatPosition>) {
        val main = positions.firstOrNull { it.list is T.ChatListMain }?.order ?: 0L
        if (main == 0L) order.remove(id) else order[id] = main
    }
    private fun update(event: T.Object) {
        when(event) {
            is T.UpdateAuthorizationState -> {
                notice = ""
                stage = when(event.authorizationState) {
                    is T.AuthorizationStateWaitTdlibParameters -> {
                        try { configure() } catch (_: Exception) { stage = "Ошибка хранилища ключей" }
                        return
                    }
                    is T.AuthorizationStateWaitPhoneNumber -> "Телефон"
                    is T.AuthorizationStateWaitCode -> "Код Telegram"
                    is T.AuthorizationStateWaitPassword -> "Пароль 2FA"
                    is T.AuthorizationStateWaitEmailAddress -> "Почта"
                    is T.AuthorizationStateWaitEmailCode -> "Код из письма"
                    is T.AuthorizationStateReady -> { refresh(); storage(); refreshProxy(); maybeClean(); "Чаты" }
                    is T.AuthorizationStateClosed -> { selected=null; generation++; messages.clear(); chats.clear(); order.clear(); previews.clear(); unread.clear(); chatDates.clear(); readOutbox.clear(); connect(); "Запуск" }
                    is T.AuthorizationStateLoggingOut, is T.AuthorizationStateClosing -> "Завершение сеанса"
                    else -> "Способ входа пока не поддерживается"
                }
            }
            is T.UpdateNewChat -> {
                chats[event.chat.id] = event.chat
                position(event.chat.id,event.chat.positions)
                preview(event.chat.id,event.chat.lastMessage)
                unread[event.chat.id] = event.chat.unreadCount
                readOutbox[event.chat.id] = event.chat.lastReadOutboxMessageId
            }
            is T.UpdateChatPosition -> if (event.position.list is T.ChatListMain) {
                position(event.chatId,arrayOf(event.position))
            }
            is T.UpdateChatLastMessage -> {
                position(event.chatId,event.positions)
                preview(event.chatId,event.lastMessage)
            }
            is T.UpdateChatReadOutbox -> readOutbox[event.chatId] = event.lastReadOutboxMessageId
            is T.UpdateChatReadInbox -> unread[event.chatId] = event.unreadCount
            is T.UpdateConnectionState -> connection = when(event.state) {
                is T.ConnectionStateReady -> "подключено"
                is T.ConnectionStateConnectingToProxy -> "подключение к прокси"
                is T.ConnectionStateConnecting -> "подключение"
                is T.ConnectionStateUpdating -> "синхронизация"
                else -> "нет сети"
            }
            is T.UpdateChatDraftMessage -> position(event.chatId,event.positions)
            is T.UpdateChatTitle -> chats[event.chatId]?.let { chat ->
                chat.title = event.title
                send(T.GetChat(chat.id)) { chats[chat.id] = it as T.Chat }
            }
            is T.UpdateNewMessage -> accept(event.message)
            is T.UpdateMessageSendSucceeded -> replace(event.oldMessageId,event.message)
            is T.UpdateMessageSendFailed -> replace(event.oldMessageId,event.message)
            is T.UpdateDeleteMessages -> if (selected?.id == event.chatId) {
                generation++
                event.messageIds.forEach(messages::remove)
            }
            is T.UpdateMessageContent -> if (selected?.id == event.chatId) {
                generation++
                val id = event.chatId
                send(T.GetMessage(id,event.messageId)) { if (messages.containsKey(event.messageId)) accept(it as T.Message) }
            }
        }
    }
    private fun preview(id: Long, msg: T.Message?) {
        chatDates[id] = msg?.date ?: 0
        previews[id] = (msg?.content as? T.MessageText)?.text?.text ?: if(msg==null) "" else "Вложение"
    }
    fun loadSessions(done: (List<T.Session>)->Unit) {
        send(T.GetActiveSessions()) { done((it as T.Sessions).sessions.toList()) }
    }
    fun terminateSession(session: T.Session, done: ()->Unit) {
        if (stage=="Чаты" && !session.isCurrent) send(T.TerminateSession(session.id)) { done() }
    }
    fun refreshProxy() {
        send(T.GetProxies()) { result ->
            val proxy = (result as T.AddedProxies).proxies.firstOrNull { it.isEnabled }
            activeProxy = proxy?.let { "${it.proxy.server}:${it.proxy.port}" } ?: "Прямое соединение"
        }
    }
    fun setProxy(host: String, port: String, user: String, password: String, mtproto: Boolean) {
        val number = port.toIntOrNull()
        if(host.isBlank() || host.any { it.isWhitespace() } || number == null || number !in 1..65535) {
            notice = "Проверь адрес и порт прокси"
            return
        }
        if(mtproto && password.isBlank()) {
            notice = "Введи secret MTProxy"
            return
        }
        val type = if(mtproto) T.ProxyTypeMtproto(password) else T.ProxyTypeSocks5(user,password)
        send(T.AddProxy(T.Proxy(host,number,type),true,"DURgram")) { refreshProxy(); notice="Прокси выбран" }
    }
    fun directConnection() {
        send(T.DisableProxy()) { refreshProxy() }
    }
    fun storage() {
        send(T.GetStorageStatisticsFast()) { result ->
            val info = result as T.StorageStatisticsFast
            storageLabel = "${info.filesSize / 1048576} МБ · база ${info.databaseSize / 1048576} МБ"
        }
    }
    fun loadContacts(done: (List<T.User>) -> Unit) {
        if (stage != "Чаты") return
        send(T.GetContacts()) { result ->
            val ids = (result as T.Users).userIds
            if (ids.isEmpty()) { done(emptyList()); return@send }
            val users = mutableListOf<T.User>()
            var remaining = ids.size
            ids.forEach { id ->
                client.send(T.GetUser(id)) { response -> ui.post {
                    if (response is T.User) users.add(response)
                    remaining--
                    if (remaining == 0 && stage == "Чаты") done(users.toList())
                } }
            }
        }
    }

    fun loadCountries(done: (List<T.CountryInfo>)->Unit) {
        if(stage=="Телефон") send(T.GetCountries()) { done((it as T.Countries).countries.filterNot { c -> c.isHidden }) }
    }
    fun loadAvatar(file: T.File, done: (String?) -> Unit) {
        if (stage != "Чаты") return
        if(file.local.isDownloadingCompleted) { done(file.local.path); return }
        if(!file.local.canBeDownloaded) return
        client.send(T.DownloadFile(file.id, 4, 0, 0, true)) { result ->
            ui.post { if(stage=="Чаты" && result is T.File && result.local.isDownloadingCompleted) done(result.local.path) }
        }
    }
    fun loadChatProfile(chat: T.Chat, done: (T.User) -> Unit) {
        val userId = (chat.type as? T.ChatTypePrivate)?.userId ?: return
        if(stage=="Чаты") send(T.GetUser(userId)) { done(it as T.User) }
    }
    fun loadProfile(done: (T.User) -> Unit) {
        if (stage == "Чаты") send(T.GetMe()) { if (stage == "Чаты") done(it as T.User) }
    }

    fun openContact(user: T.User) {
        if (stage == "Чаты") send(T.CreatePrivateChat(user.id, false)) {
            if (stage == "Чаты") open(it as T.Chat)
        }
    }

    fun refresh() {
        client.send(T.LoadChats(T.ChatListMain(),100)) { result ->
            if (result is T.Error && result.code != 404) ui.post { notice = "Не удалось обновить чаты" }
        }
    }
    fun open(chat: T.Chat) {
        leave(); selected = chat
        send(T.OpenChat(chat.id))
        history()
    }
    fun history() {
        val id = selected?.id ?: return
        val version = generation
        val oldest = messages.keys.minOrNull() ?: 0L
        send(T.GetChatHistory(id,oldest,0,50,false)) { result ->
            if (generation == version && selected?.id == id)
                (result as T.Messages).messages.forEach { if (!messages.containsKey(it.id)) accept(it) }
        }
    }
    fun leave() {
        selected?.let { send(T.CloseChat(it.id)) }
        generation++; selected = null; messages.clear()
    }
    private fun replace(old: Long, msg: T.Message) {
        if (selected?.id == msg.chatId) { messages.remove(old); accept(msg) }
    }
    private fun accept(msg: T.Message) {
        if (selected?.id == msg.chatId) messages[msg.id] = msg
    }
    fun post(text: String, accepted: (Boolean)->Unit) {
        val id = selected?.id ?: return
        if (!OutboundPolicy.permits(secretOnly, selected?.type is T.ChatTypeSecret)) {
            notice = "Отправка разрешена только в секретных чатах"
            accepted(false)
            return
        }
        if (text.isBlank()) { accepted(false); return }
        val body = T.InputMessageText(T.FormattedText(text, emptyArray()), null, true)
        client.send(T.SendMessage(id,null,null,null,null,body)) { result -> ui.post {
            if (result is T.Message) accept(result) else notice = "Не удалось отправить сообщение"
            accepted(result is T.Message)
        } }
    }
    fun secret() {
        val person = selected?.type as? T.ChatTypePrivate ?: return
        send(T.CreateNewSecretChat(person.userId)) { open(it as T.Chat) }
    }
    fun edit(msg: T.Message, text: String) {
        if (selected?.id != msg.chatId || text.isBlank()) return
        if (!OutboundPolicy.permits(secretOnly, selected?.type is T.ChatTypeSecret)) {
            notice = "Редактирование разрешено только в секретных чатах"
            return
        }
        send(T.EditMessageText(msg.chatId,msg.id,null,
            T.InputMessageText(T.FormattedText(text,emptyArray()),null,false))) { accept(it as T.Message) }
    }
    fun properties(msg: T.Message, done: (T.MessageProperties)->Unit) {
        send(T.GetMessageProperties(msg.chatId,msg.id)) { done(it as T.MessageProperties) }
    }
    fun delete(msg: T.Message, revoke: Boolean) {
        if (selected?.id == msg.chatId) send(T.DeleteMessages(msg.chatId,longArrayOf(msg.id),revoke))
    }
    fun markRead() {
        val id = selected?.id ?: return
        val ids = messages.values.filterNot { it.isOutgoing }.map { it.id }.toLongArray()
        if(ids.isNotEmpty()) send(T.ViewMessages(id,ids,null,true))
    }
    fun logout() { send(T.LogOut()) }
    fun cleanMedia() {
        send(T.OptimizeStorage(0,0,0,0,null,null,null,false,0)) {
            prefs.edit().putLong("lastCleanup",System.currentTimeMillis()).apply()
            notice = "Очистка медиакеша завершена"
            storage()
        }
    }
}
