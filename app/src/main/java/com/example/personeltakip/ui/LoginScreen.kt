package com.example.personeltakip.ui
import com.example.personeltakip.ui.theme.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.personeltakip.data.supabase
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch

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

    fun calistir(basari: String? = null, blok: suspend () -> Unit) = scope.launch {
        mesgul = true; mesaj = null
        try { blok(); if (basari != null) { mesaj = basari; mesajHata = false } }
        catch (e: Exception) { mesaj = e.message ?: "Hata oluştu"; mesajHata = true }
        mesgul = false
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Personel Takip", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))

        Text("Tema", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTema.entries.forEach { t ->
                FilterChip(
                    selected = Prefs.tema == t,
                    onClick = { Prefs.temaKaydet(ctx, t) },
                    label = { Text(t.ad) }
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            email, { email = it }, label = { Text("E-posta") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            sifre, { sifre = it }, label = { Text("Şifre") }, singleLine = true,
            visualTransformation = if (gizle) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton({ gizle = !gizle }) {
                    Icon(if (gizle) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, null)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(hatirla, { hatirla = it })
            Text("Beni hatırla")
            Spacer(Modifier.weight(1f))
            TextButton(enabled = !mesgul, onClick = {
                if (email.isBlank()) { mesaj = "Önce e-posta adresinizi yazın"; mesajHata = true }
                else calistir("Şifre sıfırlama bağlantısı e-posta adresinize gönderildi") {
                    supabase.auth.resetPasswordForEmail(email.trim())
                }
            }) { Text("Şifremi unuttum") }
        }

        mesaj?.let {
            Text(it, color = if (mesajHata) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
        }
        if (mesgul) LinearProgressIndicator(Modifier.fillMaxWidth())

        Button(
            enabled = !mesgul && email.isNotBlank() && sifre.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                calistir {
                    supabase.auth.signInWith(Email) { this.email = email.trim(); password = sifre }
                    Prefs.hatirlaKaydet(ctx, hatirla, email.trim())
                    onGiris()
                }
            }
        ) { Text("Giriş") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            enabled = !mesgul && email.isNotBlank() && sifre.length >= 6,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                calistir("Kayıt oluşturuldu. E-posta doğrulaması açıksa gelen bağlantıyı onaylayıp giriş yapın.") {
                    supabase.auth.signUpWith(Email) { this.email = email.trim(); password = sifre }
                }
            }
        ) { Text("Kayıt Ol") }
    }
}
