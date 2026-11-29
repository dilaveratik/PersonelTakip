package com.example.personeltakip.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

enum class AppTema(val ad: String) { ACIK("Açık"), KOYU("Koyu"), OKYANUS("Okyanus"), ORMAN("Orman") }

/** Tema seçimi ve "beni hatırla" tercihleri (giriş öncesi de lazım olduğu için SharedPreferences) */
object Prefs {
    private const val ADI = "personel_prefs"
    var tema by mutableStateOf(AppTema.ACIK); private set
    var beniHatirla by mutableStateOf(false); private set
    var email by mutableStateOf(""); private set

    fun yukle(ctx: Context) {
        val p = ctx.getSharedPreferences(ADI, Context.MODE_PRIVATE)
        tema = runCatching { AppTema.valueOf(p.getString("tema", "ACIK")!!) }.getOrDefault(AppTema.ACIK)
        beniHatirla = p.getBoolean("hatirla", false)
        email = p.getString("email", "") ?: ""
    }

    fun temaKaydet(ctx: Context, t: AppTema) {
        tema = t
        ctx.getSharedPreferences(ADI, Context.MODE_PRIVATE).edit().putString("tema", t.name).apply()
    }

    fun hatirlaKaydet(ctx: Context, hatirla: Boolean, mail: String) {
        beniHatirla = hatirla
        email = if (hatirla) mail else ""
        ctx.getSharedPreferences(ADI, Context.MODE_PRIVATE).edit()
            .putBoolean("hatirla", hatirla).putString("email", email).apply()
    }
}

private val Acik = lightColorScheme(primary = Color(0xFF1565C0), secondary = Color(0xFF546E7A))
private val Koyu = darkColorScheme(primary = Color(0xFF90CAF9), secondary = Color(0xFFB0BEC5))
private val Okyanus = darkColorScheme(
    primary = Color(0xFF4DD0E1), onPrimary = Color(0xFF00363D),
    background = Color(0xFF06222B), surface = Color(0xFF0B3340),
    surfaceVariant = Color(0xFF12485A), onBackground = Color(0xFFE0F7FA), onSurface = Color(0xFFE0F7FA)
)
private val Orman = lightColorScheme(
    primary = Color(0xFF2E7D32), secondary = Color(0xFF6D4C41),
    background = Color(0xFFF1F8E9), surface = Color(0xFFF9FFF3), surfaceVariant = Color(0xFFDCEDC8)
)

@Composable
fun PersonelTheme(content: @Composable () -> Unit) {
    val scheme = when (Prefs.tema) {
        AppTema.ACIK -> Acik
        AppTema.KOYU -> Koyu
        AppTema.OKYANUS -> Okyanus
        AppTema.ORMAN -> Orman
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
