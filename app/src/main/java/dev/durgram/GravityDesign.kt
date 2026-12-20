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
import org.drinkless.tdlib.TdApi as T
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

private val Silver = Color(0xFFD8D8E5)
private val GlassShape = RoundedCornerShape(24.dp)
val LocalMotion = compositionLocalOf { 2 }
val LocalGlass = compositionLocalOf { true }

val LocalPalette = compositionLocalOf { GravityPalettes[1] }

fun gravityColors(palette: GravityPalette): ColorScheme {
    val chosen = Color(palette.accent)
    val visible = if (chosen.luminance() < .20f) lerp(chosen, Color.White, .62f) else chosen
    val panel = Color(palette.panel).let { if(it.luminance()>.15f) lerp(it,Color.Black,.72f) else it }
    return darkColorScheme(
        primary=visible,onPrimary=Color.Black,background=Color.Black,onBackground=Color.White,
        surface=panel,onSurface=Color.White,surfaceVariant=Color(0xFF202024),onSurfaceVariant=Color(0xFFB2B4BE),
        secondaryContainer=Color(palette.outgoing),onSecondaryContainer=Color.White,
        outline=Color(0xFF747782),outlineVariant=Color(0xFF35353E)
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
    val palette = LocalPalette.current
    val top = if (highlighted) colors.secondaryContainer else colors.surface
    val bottom = if (glass) lerp(top, Color.Black, .35f) else top
    val rim = if (highlighted) colors.primary.copy(alpha = palette.glow/100f) else Color.White.copy(alpha = palette.glow/300f)
    Column(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(top, Color.White, if (glass) palette.glass/500f else 0f), bottom)))
            .border(1.dp, Brush.linearGradient(listOf(rim, colors.outlineVariant, rim.copy(alpha = .45f))), shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
        BlackHole(Modifier.size(32.dp))
        Column {
            Text("DURgram", style = MaterialTheme.typography.titleLarge)
            subtitle?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
fun GravityAvatar(name: String, modifier: Modifier = Modifier, ring: Boolean = false,
                  photo: T.File? = null, model: Messenger? = null, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    var path by remember(photo?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(photo?.id) { if(photo!=null) model?.loadAvatar(photo) { path=it } }
    var bitmap by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(path) {
        bitmap = withContext(Dispatchers.IO) { path?.let { BitmapFactory.decodeFile(it) } }
    }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.size(50.dp).clip(shape)
            .background(Brush.linearGradient(listOf(colors.surfaceVariant, Color.Black)))
            .border(if (ring) 2.dp else 1.dp, if (ring) colors.primary else colors.outlineVariant, shape),
        contentAlignment = Alignment.Center
    ) {
        val image=bitmap
        if(image!=null) Image(image.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else Text(name.trim().take(1).uppercase().ifEmpty { "·" },color=colors.onSurface,fontSize=19.sp)
    }
}

@Composable
fun ConversationRow(title: String, preview: String, unread: Int, modifier: Modifier = Modifier,
                    timestamp: String = "", photo: T.File? = null, model: Messenger? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().clickable(onClick=onClick)) {
        Row(Modifier.fillMaxWidth().heightIn(min=68.dp).padding(horizontal=12.dp, vertical=7.dp),
            verticalAlignment=Alignment.CenterVertically) {
            GravityAvatar(title, photo=photo, model=model)
            Column(Modifier.weight(1f).padding(start=12.dp,end=8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(title,Modifier.weight(1f),fontSize=16.sp,maxLines=1,overflow=TextOverflow.Ellipsis,
                        fontWeight=androidx.compose.ui.text.font.FontWeight.Medium)
                    if(timestamp.isNotEmpty()) Text(timestamp,fontSize=11.sp,color=colors.onSurfaceVariant)
                }
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(preview,Modifier.weight(1f),color=colors.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=14.sp)
                    if(unread>0) Surface(shape=CircleShape,color=colors.primary,contentColor=colors.onPrimary) {
                        Text(if(unread>999) "999+" else unread.toString(),Modifier.padding(horizontal=7.dp,vertical=2.dp),fontSize=12.sp)
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(start=74.dp),color=colors.outlineVariant.copy(alpha=.55f))
    }
}

enum class Destination(val title: String) {
    Chats("Чаты"), Contacts("Контакты"), Profile("Профиль")
}

@Composable
fun GravityNavigation(selected: Destination, onSelect: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=3.dp).height(56.dp),shape=RoundedCornerShape(28.dp),color=colors.surface, border=androidx.compose.foundation.BorderStroke(1.dp,colors.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Destination.entries.forEach { item ->
                val active = item == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                        .background(if (active) colors.secondaryContainer else Color.Transparent)
                        .selectable(selected=active,role=Role.Tab,onClick = { onSelect(item) }).padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NavGlyph(item, if (active) colors.primary else colors.onSurfaceVariant)
                    Spacer(Modifier.height(1.dp))
                    Text(item.title, color = if (active) colors.primary else colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun NavGlyph(item: Destination, tint: Color) {
    Canvas(Modifier.size(21.dp)) {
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
fun MessageBubble(body: String, meta: String, outgoing: Boolean, style: Int, textSize: Int,
                  modifier: Modifier = Modifier) {
    val p=LocalPalette.current
    val raw=Color(if(outgoing) p.outgoing else p.incoming)
    val color=if(style==0) raw else lerp(raw,Color.Black,.18f)
    val text=if(color.luminance()>.40f) Color.Black else Color.White
    val shape=if(style==0) RoundedCornerShape(15.dp,15.dp,if(outgoing) 3.dp else 15.dp,if(outgoing) 15.dp else 3.dp)
        else RoundedCornerShape(16.dp)
    val fill=if(style==0) Brush.verticalGradient(listOf(color,color))
        else Brush.verticalGradient(listOf(lerp(color,Color.White,p.glass/500f),color))
    val edge=if(style==2) MaterialTheme.colorScheme.primary.copy(alpha=p.glow/100f) else Color.White.copy(alpha=.12f)
    Column(modifier.widthIn(max=300.dp).clip(shape).background(fill)
        .then(if(style==0) Modifier else Modifier.border(1.dp,edge,shape))
        .padding(horizontal=11.dp,vertical=6.dp)) {
        Text(body,color=text,fontSize=textSize.sp)
        Text(meta,Modifier.align(Alignment.End),color=text.copy(alpha=.74f),fontSize=11.sp)
    }
}
