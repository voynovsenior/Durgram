package dev.durgram

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

val HorizonColors = darkColorScheme(
    primary = Color(0xFFD8D8E5), onPrimary = Color(0xFF08080A),
    background = Color.Black, onBackground = Color(0xFFF5F5FF),
    surface = Color(0xFF101014), onSurface = Color(0xFFF5F5FF),
    surfaceVariant = Color(0xFF1C1C24), onSurfaceVariant = Color(0xFFB8B8C6),
    secondaryContainer = Color(0xFF272731), onSecondaryContainer = Color(0xFFF5F5FF),
    outline = Color(0xFF676773), outlineVariant = Color(0xFF27272F)
)

@Composable
fun BlackHole(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension * .28f
        val c = center
        drawCircle(Brush.radialGradient(listOf(Color(0xFF555563),Color(0xFF24242F),Color.Transparent),
            center=c,radius=r*1.75f),radius=r*1.75f)
        rotate(-20f,c) {
            for (i in 0..5) {
                val spread = i * r * .055f
                val w = r*3.1f+spread
                val h = r*.86f+spread
                drawOval(Color(0xFFD8D8E5).copy(alpha=.13f+i*.095f),
                    Offset(c.x-w/2,c.y-h/2),Size(w,h),style=Stroke(r*.055f))
            }
        }
        drawCircle(Color.Black,radius=r)
        drawCircle(Color(0xFFCCCCDB),radius=r,style=Stroke(r*.025f))
        rotate(-20f,c) {
            drawArc(Color(0xFFF5F5FF),0f,180f,false,
                Offset(c.x-r*1.55f,c.y-r*.43f),Size(r*3.1f,r*.86f),style=Stroke(r*.05f))
        }
    }
}

@Composable
fun HorizonHeader(modifier: Modifier = Modifier) {
    Row(modifier,verticalAlignment=Alignment.CenterVertically) {
        BlackHole(Modifier.size(52.dp))
        Column {
            Text("DURgram",style=MaterialTheme.typography.titleLarge)
            Text("EVENT HORIZON",style=MaterialTheme.typography.labelSmall,
                color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SecurityCenter(m: Messenger) {
    Text("Приватность",style=MaterialTheme.typography.titleLarge)
    Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Соединение · ${m.connection}")
            Text("База · Android Keystore")
            Text("Логи TDLib · политика отключения")
            Text("Медиа · ${m.storageLabel}")
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Только секретные чаты",Modifier.weight(1f))
                Switch(m.secretOnly,m::restrict)
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Блокировка при сворачивании",Modifier.weight(1f))
                Switch(m.lockEnabled,m::changeLock)
            }
            if (m.stage=="Чаты") {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("Очищать медиакеш раз в сутки",Modifier.weight(1f))
                    Switch(m.autoClean,m::setAutoClean)
                }
                OutlinedButton(onClick=m::cleanMedia) { Text("Очистить медиакеш") }
                OutlinedButton(onClick=m::storage) { Text("Обновить размер хранилища") }
            }
        }
    }
}
