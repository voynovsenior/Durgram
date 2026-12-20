package dev.durgram

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
private fun ChoiceRows(labels: List<String>, selected: Int, change: (Int) -> Unit) {
    labels.forEachIndexed { index, label ->
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable { change(index) },
            verticalAlignment=Alignment.CenterVertically) {
            RadioButton(selected==index,null,Modifier.padding(horizontal=10.dp))
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun AppearancePanel(m: Messenger) {
    val a=m.appearance
    var edit by remember { mutableStateOf<GravityPalette?>(null) }
    var transfer by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Text("Gravity Lab",style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(10.dp))
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("Темы",style=MaterialTheme.typography.titleMedium)
        (GravityPalettes+a.custom).forEach { theme ->
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable { a.select(theme.name) },verticalAlignment=Alignment.CenterVertically) {
                RadioButton(a.active==theme.name,null,Modifier.padding(horizontal=4.dp))
                Box(Modifier.size(22.dp).background(Color(theme.accent),CircleShape))
                Text(theme.name,Modifier.weight(1f).padding(start=10.dp))
                if(theme in a.custom) TextButton(onClick={edit=theme;error=""}) { Text("Изменить") }
            }
        }
        TextButton(onClick={edit=a.current.copy(name="Моя тема");error=""}) { Text("Создать тему") }
        TextButton(onClick={transfer=true;error=""}) { Text("Импорт / экспорт") }
    }
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("Сообщения",style=MaterialTheme.typography.titleMedium)
        ChoiceRows(listOf("Classic","Liquid Glass","Gravity"),a.bubble,a::changeBubble)
        MessageBubble("Пример сообщения","12:45 ✓✓",true,a.bubble,m.size)
        Text("Размер текста · ${m.size} sp")
        Slider(m.size.toFloat(),{m.style(m.theme,it.toInt())},valueRange=14f..24f,steps=9)
    }
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("Профили",style=MaterialTheme.typography.titleMedium)
        ChoiceRows(listOf("Classic","Gravity Glass","Фото в шапке"),a.profile,a::changeProfile)
    }
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("Иконка приложения",style=MaterialTheme.typography.titleMedium)
        ChoiceRows(listOf("Classic Black","Gravity","Event Horizon","Liquid Glass"),a.icon) {
            if(!a.changeIcon(it)) error="Лаунчер не принял изменение иконки"
        }
    }
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("Анимации",style=MaterialTheme.typography.titleMedium)
        val modes=listOf(1,3,2,0)
        ChoiceRows(listOf("Classic","Liquid Motion","Gravity Motion","Выключены"),modes.indexOf(m.motion)) { m.changeMotion(modes[it]) }
        BlackHole(Modifier.fillMaxWidth().height(80.dp),animated=true)
        Text("Частота обновления (если поддерживается)")
        val rates=listOf(0,60,90,120)
        ChoiceRows(listOf("Системная","60 Гц","90 Гц","120 Гц"),rates.indexOf(a.refreshRate)) { a.changeRefresh(rates[it]) }
    }
    if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
    TextButton(onClick={a.reset();m.changeMotion(2);m.style(0,16)}) { Text("Сбросить оформление") }
    edit?.let { initial ->
        ThemeEditor(initial,onDismiss={edit=null},onSave={ theme ->
            if(a.save(theme)) { edit=null;error="" } else error="Выберите уникальное имя (до 40 символов)"
        },error=error)
    }
    if(transfer) {
        val clipboard=LocalClipboardManager.current
        var json by remember { mutableStateOf(a.current.json().toString()) }
        AlertDialog(onDismissRequest={transfer=false},title={Text("Импорт / экспорт темы")},
            text={Column {
                OutlinedTextField(json,{json=it.take(8192)},Modifier.fillMaxWidth(),label={Text("JSON темы")},maxLines=8)
                if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
                TextButton(onClick={clipboard.setText(AnnotatedString(json))}) { Text("Копировать") }
            }},
            confirmButton={TextButton(onClick={
                val imported=runCatching { GravityPalette.parse(JSONObject(json)) }.getOrNull()
                if(imported!=null && a.save(imported)) { transfer=false;error="" } else error="Некорректная тема или зарезервированное имя"
            }) { Text("Импортировать") }},dismissButton={TextButton(onClick={transfer=false}) { Text("Закрыть") }})
    }
}

@Composable
private fun ThemeEditor(initial: GravityPalette,onDismiss: () -> Unit,onSave: (GravityPalette)->Unit,error: String) {
    var name by remember { mutableStateOf(initial.name) }
    val values=remember { mutableStateListOf(initial.accent,initial.panel,initial.incoming,initial.outgoing).map { "%06X".format(it and 0xFFFFFF) }.toMutableStateList() }
    var glass by remember { mutableIntStateOf(initial.glass) }
    var glow by remember { mutableIntStateOf(initial.glow) }
    AlertDialog(onDismissRequest=onDismiss,title={Text("Своя тема")},text={
        Column(Modifier.heightIn(max=450.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
            OutlinedTextField(name,{name=it.take(40)},label={Text("Название")},singleLine=true)
            listOf("Акцент HEX","Панели HEX","Входящие HEX","Исходящие HEX").forEachIndexed { index,label ->
                OutlinedTextField(values[index],{values[index]=it.removePrefix("#").take(6)},label={Text(label)},singleLine=true)
            }
            Text("Насыщенность стекла · $glass%")
            Slider(glass.toFloat(),{glass=it.toInt()},valueRange=0f..100f)
            Text("Подсветка · $glow%")
            Slider(glow.toFloat(),{glow=it.toInt()},valueRange=0f..100f)
            if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton(enabled=name.isNotBlank() && values.all { it.matches(Regex("[0-9A-Fa-f]{6}")) },onClick={
        val c=values.map { (0xFF000000L or it.toLong(16)).toInt() }
        onSave(GravityPalette(name.trim(),c[0],c[1],c[2],c[3],glass,glow))
    }) { Text("Сохранить") }},dismissButton={TextButton(onClick=onDismiss) { Text("Отмена") }})
}
