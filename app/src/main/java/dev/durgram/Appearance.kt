package dev.durgram

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject

data class GravityPalette(val name: String, val accent: Int, val panel: Int, val incoming: Int,
                          val outgoing: Int, val glass: Int = 25, val glow: Int = 35) {
    fun json() = JSONObject().put("name", name).put("accent", accent).put("panel", panel)
        .put("incoming", incoming).put("outgoing", outgoing).put("glass", glass).put("glow", glow)

    companion object {
        fun parse(json: JSONObject): GravityPalette {
            fun color(key: String) = json.getInt(key) or 0xFF000000.toInt()
            val name = json.getString("name").trim()
            require(name.isNotEmpty() && name.length <= 40)
            return GravityPalette(name, color("accent"), color("panel"), color("incoming"), color("outgoing"),
                json.getInt("glass").coerceIn(0,100), json.getInt("glow").coerceIn(0,100))
        }
    }
}

private fun palette(name: String, accent: Long, panel: Long, outgoing: Long) =
    GravityPalette(name, accent.toInt(), panel.toInt(), 0xFF202024.toInt(), outgoing.toInt())

val GravityPalettes = listOf(
    palette("Obsidian",0xFFFFFFFF,0xFF141414,0xFF333333),
    palette("Event Horizon",0xFFB8B8C5,0xFF101014,0xFF35353E),
    palette("Nebula",0xFFBB9EFF,0xFF1B1229,0xFF38264D),
    palette("Singularity",0xFFE95B69,0xFF23090D,0xFF49232A),
    palette("Deep Space",0xFF71A8FF,0xFF0A1426,0xFF213757),
    palette("Dark Emerald",0xFF69D6A9,0xFF0B2019,0xFF234236)
)

class Appearance(private val context: Context) {
    private val prefs = context.getSharedPreferences("gravity-design", Context.MODE_PRIVATE)
    private fun readCustom(): List<GravityPalette> = runCatching {
        val array = JSONArray(prefs.getString("custom", "[]"))
        List(array.length().coerceAtMost(24)) { GravityPalette.parse(array.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    var custom by mutableStateOf(readCustom())
        private set
    var active by mutableStateOf(prefs.getString("active","Event Horizon") ?: "Event Horizon")
        private set
    val current get() = (GravityPalettes + custom).firstOrNull { it.name == active } ?: GravityPalettes[1]
    var bubble by mutableIntStateOf(prefs.getInt("bubble",1).coerceIn(0,2))
        private set
    var profile by mutableIntStateOf(prefs.getInt("profile",1).coerceIn(0,2))
        private set
    var icon by mutableIntStateOf(prefs.getInt("icon",1).coerceIn(0,3))
        private set
    var refreshRate by mutableIntStateOf(prefs.getInt("refresh",0))
        private set

    fun select(name: String) {
        if ((GravityPalettes + custom).none { it.name == name }) return
        prefs.edit().putString("active",name).apply()
        active = name
    }
    fun save(theme: GravityPalette): Boolean {
        if(theme.name.isBlank() || theme.name.length>40 || GravityPalettes.any { it.name.equals(theme.name,true) }) return false
        if(custom.size>=24 && custom.none { it.name==theme.name }) return false
        val updated = custom.filterNot { it.name==theme.name } + theme
        prefs.edit().putString("custom",JSONArray(updated.map { it.json() }).toString()).putString("active",theme.name).apply()
        custom=updated
        active=theme.name
        return true
    }
    fun changeBubble(value: Int) { bubble=value.coerceIn(0,2); prefs.edit().putInt("bubble",bubble).apply() }
    fun changeProfile(value: Int) { profile=value.coerceIn(0,2); prefs.edit().putInt("profile",profile).apply() }
    fun changeRefresh(value: Int) { refreshRate=value; prefs.edit().putInt("refresh",value).apply() }
    fun changeIcon(value: Int): Boolean {
        if(value !in 0..3) return false
        val manager=context.packageManager
        val names=listOf("ClassicLauncher","GravityLauncher","HorizonLauncher","GlassLauncher")
        return runCatching {
            manager.setComponentEnabledSetting(ComponentName(context.packageName,context.packageName+"."+names[value]),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP)
            names.forEachIndexed { index,name -> if(index!=value)
                manager.setComponentEnabledSetting(ComponentName(context.packageName,context.packageName+"."+name),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP) }
            icon=value
            prefs.edit().putInt("icon",value).apply()
        }.isSuccess
    }
    fun reset() {
        select("Event Horizon")
        changeBubble(1); changeProfile(1); changeRefresh(0); changeIcon(1)
    }
}
