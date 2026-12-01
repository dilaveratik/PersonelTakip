package com.example.personeltakip.ui
import com.example.personeltakip.ui.theme.*

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.personeltakip.data.supabase
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch

private val Lacivert = Color(0xFF14295F)
private val Yesil = Color(0xFF2EA44F)
private val Altin = Color(0xFFFFC83D)

// AppTema içindeki renk alanının adını bilmediğim için tema sırasına göre palet kullanıyorum.
// Temalarınızın gerçek renkleri farklıysa bu listeyi kendi renklerinize göre düzenleyin.
private val TemaRenkleri = listOf(Color(0xFF1E4FD8), Color(0xFF2E7D32), Color(0xFFE65100), Color(0xFF6A1B9A))
private fun AppTema.nokta(): Color = TemaRenkleri[ordinal % TemaRenkleri.size]

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(onGiris: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(Prefs.email) }
    var sifre by remember { mutableStateOf("") }
    var hatirla by remember { mutableStateOf(Prefs.beniHatirla) }
    var gizle by remember { mutableStateOf(true) }
    var mesaj by remember { mutableStateOf<String?>(null) }
    var mesajHata by remember { mutableStateOf(false) }
    var mesgul by remember { mutableStateOf(false) }

    val renk = MaterialTheme.colorScheme
    val koyu = renk.background.luminance() < 0.5f
    val baslikRengi = if (koyu) renk.onBackground else Lacivert
    val alanSekli = RoundedCornerShape(16.dp)

    fun calistir(basari: String? = null, blok: suspend () -> Unit) = scope.launch {
        mesgul = true; mesaj = null
        try { blok(); if (basari != null) { mesaj = basari; mesajHata = false } }
        catch (e: Exception) { mesaj = e.message ?: "Hata oluştu"; mesajHata = true }
        mesgul = false
    }

    Column(Modifier.fillMaxSize().background(renk.background).statusBarsPadding()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = maxHeight).verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                PersonelLogo(koyu)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Personel Takip", style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold, color = baslikRengi
                )
                Spacer(Modifier.height(28.dp))

                OutlinedTextField(
                    email, { email = it }, label = { Text("E-posta") }, singleLine = true, shape = alanSekli,
                    leadingIcon = { Icon(Icons.Filled.Email, null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(hatirla, { hatirla = it })
                    Text("Beni hatırla")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    sifre, { sifre = it }, label = { Text("Şifre") }, singleLine = true, shape = alanSekli,
                    leadingIcon = { Icon(Icons.Filled.Lock, null, tint = Altin) },
                    visualTransformation = if (gizle) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton({ gizle = !gizle }) {
                            Text(if (gizle) "Göster" else "Gizle", fontWeight = FontWeight.Bold)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                mesaj?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = if (mesajHata) renk.error else renk.primary)
                }
                if (mesgul) { Spacer(Modifier.height(8.dp)); LinearProgressIndicator(Modifier.fillMaxWidth()) }
                Spacer(Modifier.height(20.dp))

                Button(
                    enabled = !mesgul && email.isNotBlank() && sifre.isNotBlank(),
                    shape = alanSekli,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    onClick = {
                        calistir {
                            supabase.auth.signInWith(Email) { this.email = email.trim(); password = sifre }
                            Prefs.hatirlaKaydet(ctx, hatirla, email.trim())
                            onGiris()
                        }
                    }
                ) { Text("Giriş yap", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }

                Spacer(Modifier.height(12.dp))
                // Kayıt ol her zaman aktif; eksik bilgi varsa mesaj verir
                OutlinedButton(
                    enabled = !mesgul,
                    shape = alanSekli,
                    border = BorderStroke(1.5.dp, renk.primary),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    onClick = {
                        if (email.isBlank() || sifre.length < 6) {
                            mesaj = "Kayıt için e-posta ve en az 6 karakterli şifre girin"; mesajHata = true
                        } else calistir("Kayıt oluşturuldu. E-posta doğrulaması açıksa gelen bağlantıyı onaylayıp giriş yapın.") {
                            supabase.auth.signUpWith(Email) { this.email = email.trim(); password = sifre }
                        }
                    }
                ) { Text("Kayıt ol", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }

                Spacer(Modifier.height(16.dp))
                TextButton(enabled = !mesgul, onClick = {
                    if (email.isBlank()) { mesaj = "Önce e-posta adresinizi yazın"; mesajHata = true }
                    else calistir("Şifre sıfırlama bağlantısı e-posta adresinize gönderildi") {
                        supabase.auth.resetPasswordForEmail(email.trim())
                    }
                }) {
                    Text("Şifremi unuttum", fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
                }
            }
        }

        TemaSecici(ctx)
    }
}

/** En altta, ekranı eşit bölen (1/4'er) yalnızca renkli tema düğmeleri. */
@Composable
private fun TemaSecici(ctx: Context) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppTema.entries.forEach { t ->
            val secili = Prefs.tema == t
            Box(
                Modifier.weight(1f).height(44.dp)
                    .background(t.nokta(), RoundedCornerShape(14.dp))
                    .clickable { Prefs.temaKaydet(ctx, t) },
                contentAlignment = Alignment.Center
            ) {
                if (secili) Icon(Icons.Filled.Check, "Seçili tema", tint = Color.White)
            }
        }
    }
}

/** Üç kişi siluetinden oluşan "büyüyen ekip" logosu, yeşil yükselen ok ve kimlik rozeti. */
@Composable
private fun PersonelLogo(koyu: Boolean) {
    val kisiRengi = if (koyu) Color(0xFF9FB4F0) else Lacivert
    Box(Modifier.size(width = 210.dp, height = 150.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val taban = h * 0.92f
            val kisiGenislik = w * 0.19f
            val solKenarlar = listOf(0.05f, 0.27f, 0.49f)
            val yukseklikler = listOf(0.42f, 0.57f, 0.76f)

            solKenarlar.forEachIndexed { i, oran ->
                val x = w * oran
                val ust = taban - h * yukseklikler[i]
                val basYaricap = kisiGenislik * 0.30f
                drawCircle(kisiRengi, basYaricap, Offset(x + kisiGenislik / 2, ust + basYaricap))
                val govdeUst = ust + basYaricap * 2 + h * 0.025f
                clipRect(left = 0f, top = 0f, right = w, bottom = taban) {
                    drawRoundRect(
                        kisiRengi, Offset(x, govdeUst),
                        Size(kisiGenislik, taban - govdeUst + kisiGenislik),
                        CornerRadius(kisiGenislik * 0.5f, kisiGenislik * 0.5f)
                    )
                }
            }

            // Yükselen ok
            val baslangic = Offset(w * 0.02f, h * 0.60f)
            val bitis = Offset(w * 0.80f, h * 0.18f)
            val egri = Path().apply {
                moveTo(baslangic.x, baslangic.y)
                cubicTo(w * 0.25f, h * 0.50f, w * 0.50f, h * 0.36f, bitis.x, bitis.y)
            }
            drawPath(egri, Yesil, style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
            val yon = Offset(bitis.x - w * 0.50f, bitis.y - h * 0.36f)
            val dn = yon / yon.getDistance()
            val dik = Offset(-dn.y, dn.x)
            val uc = bitis + dn * 12.dp.toPx()
            val ok = Path().apply {
                moveTo(uc.x, uc.y)
                lineTo(bitis.x - dik.x * 9.dp.toPx(), bitis.y - dik.y * 9.dp.toPx())
                lineTo(bitis.x + dik.x * 9.dp.toPx(), bitis.y + dik.y * 9.dp.toPx())
                close()
            }
            drawPath(ok, Yesil)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(68.dp)
                .background(Altin.copy(alpha = 0.55f), CircleShape).padding(5.dp)
                .background(Altin, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Badge, null, tint = Lacivert, modifier = Modifier.size(38.dp)) }
    }
}
