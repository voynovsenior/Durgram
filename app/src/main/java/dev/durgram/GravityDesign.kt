package dev.durgram

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

private val Silver = Color(0xFFD8D8E5)
private val GlassShape = RoundedCornerShape(24.dp)
val LocalMotion = compositionLocalOf { 2 }
val LocalGlass = compositionLocalOf { true }

fun gravityColors(theme: Int, accent: Int): ColorScheme {
    val chosen = Color(accent)
    // Keep controls and their labels legible, including when a very dark hue is chosen.
    val visible = if (chosen.luminance() < .20f) lerp(chosen, Color.White, .62f) else chosen
    val panel = when (theme) {
        1 -> Color(0xFF151517)
        2 -> Color.Black
        else -> Color(0xFF0D0E11)
    }
    return darkColorScheme(
        primary = visible, onPrimary = Color.Black,
        background = Color.Black, onBackground = Color(0xFFF5F5F7),
        surface = panel, onSurface = Color(0xFFF5F5F7),
        surfaceVariant = Color(0xFF17191E), onSurfaceVariant = Color(0xFFB2B4BE),
        secondaryContainer = lerp(Color(0xFF17191E), visible, .14f),
        onSecondaryContainer = Color(0xFFF5F5F7),
        outline = Color(0xFF747782), outlineVariant = Color(0xFF292C34),
        inverseSurface = Color(0xFFE5E6EA), inverseOnSurface = Color.Black
    )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = GlassShape,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val top = if (highlighted) colors.secondaryContainer else colors.surface
    val bottom = if (glass) lerp(top, Color.Black, .35f) else top
    val rim = if (highlighted) colors.primary.copy(alpha = .46f) else Color.White.copy(alpha = .14f)
    Column(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(top, Color.White, if (glass) .045f else 0f), bottom)))
            .border(1.dp, Brush.linearGradient(listOf(rim, colors.outlineVariant, rim.copy(alpha = .45f))), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
fun BlackHole(modifier: Modifier = Modifier, animated: Boolean = false) {
    val motion = LocalMotion.current
    val phase = if (animated && motion == 2) {
        val transition = rememberInfiniteTransition(label = "Accretion disk")
        transition.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "Orbit"
        )
    } else null
    Canvas(modifier) {
        val r = size.minDimension * .245f
        if (r <= 0f) return@Canvas
        val c = center
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF7C808E).copy(alpha=.31f), Color(0xFF252832).copy(alpha=.42f), Color.Transparent),
                center = c, radius = r * 2.03f),
            radius = r * 2.03f
        )
        rotate(-21f, c) {
            for (i in 0..10) {
                val w = r * (3.0f + i * .12f)
                val h = r * (.58f + i * .065f)
                val bounds = Offset(c.x-w/2, c.y-h/2)
                drawOval(Silver.copy(alpha = .075f + (10-i)*.024f), bounds, Size(w,h), style = Stroke(r*.038f))
            }
            // Light bent above the shadow creates the characteristic lensed arc.
            drawArc(Silver.copy(alpha=.65f), 202f, 138f, false,
                Offset(c.x-r*1.14f,c.y-r*1.28f), Size(r*2.28f,r*2.35f), style=Stroke(r*.055f))
        }
        drawCircle(Color.Black, radius = r)
        drawCircle(Silver.copy(alpha=.78f), radius = r, style = Stroke(r*.028f))
        rotate(-21f,c) {
            val oval = Offset(c.x-r*1.83f,c.y-r*.45f)
            val bounds = Size(r*3.66f,r*.9f)
            drawArc(Silver.copy(alpha=.72f), 0f,180f,false,oval,bounds,style=Stroke(r*.08f))
            drawArc(Color.White, 22f,130f,false,oval,bounds,style=Stroke(r*.026f))
            if (animated && motion == 2) {
                for (i in 0..8) {
                    val angle = ((phase?.value ?: 0f) + i*40f) * Math.PI / 180
                    val x = c.x + cos(angle).toFloat()*r*(1.55f + i*.027f)
                    val y = c.y + sin(angle).toFloat()*r*.43f
                    if (y >= c.y || kotlin.math.abs(x-c.x) > r)
                        drawCircle(Color.White.copy(alpha=.35f+i*.05f),r*.025f,Offset(x,y))
                }
            }
        }
    }
}

@Composable
fun HorizonHeader(modifier: Modifier = Modifier, subtitle: String? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BlackHole(Modifier.size(46.dp))
        Column {
            Text("DURgram", style = MaterialTheme.typography.headlineSmall)
            subtitle?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
fun GravityAvatar(name: String, modifier: Modifier = Modifier, ring: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.size(50.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(colors.surfaceVariant, Color.Black)))
            .border(if (ring) 2.dp else 1.dp, if (ring) colors.primary else colors.outlineVariant, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(name.trim().take(1).uppercase().ifEmpty { "·" }, color = colors.onSurface, fontSize = 21.sp)
    }
}

@Composable
fun ConversationRow(title: String, preview: String, unread: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    GlassPanel(modifier.fillMaxWidth().clip(GlassShape).clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GravityAvatar(title, ring = unread > 0)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(preview, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (unread > 0) Surface(shape = CircleShape, color = colors.primary, contentColor = colors.onPrimary) {
                Text(if (unread > 999) "999+" else unread.toString(), Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

enum class Destination(val title: String) {
    Chats("Чаты"), Contacts("Контакты"), Profile("Профиль")
}

@Composable
fun GravityNavigation(selected: Destination, onSelect: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Destination.entries.forEach { item ->
                val active = item == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                        .background(if (active) colors.secondaryContainer else Color.Transparent)
                        .selectable(selected=active,role=Role.Tab,onClick = { onSelect(item) }).padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NavGlyph(item, if (active) colors.primary else colors.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(item.title, color = if (active) colors.primary else colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun NavGlyph(item: Destination, tint: Color) {
    Canvas(Modifier.size(23.dp)) {
        val s = size.minDimension / 24f
        val stroke = Stroke(1.7f * s)
        when (item) {
            Destination.Chats -> {
                val path = Path().apply {
                    moveTo(5*s, 4*s); lineTo(19*s,4*s); quadraticTo(21*s,4*s,21*s,7*s)
                    lineTo(21*s,15*s); quadraticTo(21*s,18*s,18*s,18*s)
                    lineTo(10*s,18*s); lineTo(4*s,22*s); lineTo(5*s,18*s)
                    quadraticTo(3*s,17*s,3*s,14*s); lineTo(3*s,7*s); quadraticTo(3*s,4*s,5*s,4*s)
                    close()
                }
                drawPath(path,tint,style=stroke)
                for (x in listOf(8f,12f,16f)) drawCircle(tint,1*s,Offset(x*s,11*s))
            }
            Destination.Contacts, Destination.Profile -> {
                if (item == Destination.Profile) drawCircle(tint, 10*s, center, style=stroke)
                drawCircle(tint,3.3f*s,Offset(12*s,8*s),style=stroke)
                drawArc(tint,180f,180f,false,Offset(5*s,13*s),Size(14*s,12*s),style=stroke)
                if (item == Destination.Contacts) drawLine(tint,Offset(19*s,4*s),Offset(23*s,4*s),strokeWidth=s)
            }
        }
    }
}

@Composable
fun AppearancePanel(m: Messenger) {
    Text("Оформление", style = MaterialTheme.typography.headlineSmall)
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("Поверхности", style = MaterialTheme.typography.titleMedium)
        listOf("Чёрное жидкое стекло", "Матовый обсидиан", "AMOLED").forEachIndexed { index, name ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { m.style(index, m.size) },
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = m.theme == index, onClick = null, modifier = Modifier.padding(12.dp))
                Text(name)
            }
        }
    }
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("Акцент", style = MaterialTheme.typography.titleMedium)
        val presets = listOf(0xFFD8D8E5.toInt(),0xFFFFFFFF.toInt(),0xFFA8A1FF.toInt(),0xFF83CDE5.toInt(),0xFFFF8FA3.toInt(),0xFF94E1B7.toInt())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            presets.forEach { preset ->
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(preset))
                    .border(if(m.accent == preset) 3.dp else 1.dp, Color.White.copy(alpha=.75f),CircleShape)
                    .semantics { contentDescription = "Акцент #" + String.format(java.util.Locale.ROOT,"%06X",preset and 0xFFFFFF) }
                    .selectable(selected=m.accent==preset,role=Role.RadioButton,onClick={ m.changeAccent(preset) }))
            }
        }
        var hex by remember(m.accent) { mutableStateOf(String.format(java.util.Locale.ROOT,"%06X",m.accent and 0xFFFFFF)) }
        val valid = hex.matches(Regex("[0-9A-Fa-f]{6}"))
        OutlinedTextField(hex,{hex=it.removePrefix("#").take(6)},Modifier.fillMaxWidth(),
            label={Text("HEX · RRGGBB")},singleLine=true,isError=hex.isNotEmpty() && !valid)
        Button(enabled=valid,onClick={ m.changeAccent((0xFF000000L or hex.toLong(16)).toInt()) }) { Text("Применить цвет") }
        Text("Цвет акцента адаптируется для читаемости на чёрном фоне.",style=MaterialTheme.typography.bodySmall,
            color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("Анимации",style=MaterialTheme.typography.titleMedium)
        listOf("Выключены", "Плавные", "Космические").forEachIndexed { index, name ->
            Row(Modifier.fillMaxWidth().clickable { m.changeMotion(index) },verticalAlignment=Alignment.CenterVertically) {
                RadioButton(selected=m.motion==index,onClick=null,modifier=Modifier.padding(12.dp))
                Text(name)
            }
        }
        BlackHole(Modifier.fillMaxWidth().height(104.dp),animated=true)
        Text("Размер текста · ${m.size} sp")
        Slider(value=m.size.toFloat(),onValueChange={ m.style(m.theme,it.toInt()) },valueRange=14f..24f,steps=9)
    }
}
