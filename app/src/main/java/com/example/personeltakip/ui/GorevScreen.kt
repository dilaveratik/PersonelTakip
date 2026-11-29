package com.example.personeltakip.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.personeltakip.data.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * yeni=true  -> doğrudan yeni görev formu (alt bardaki "Yeni Görev")
 * yeni=false -> personelin eski görevleri listelenir; satıra çift tıklayınca düzelt/sil
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GorevScreen(vm: MainVm, personelId: Long, yeni: Boolean, onGeri: () -> Unit) {
    val scope = rememberCoroutineScope()
    val personel = vm.seciliPersonel
    var gorevler by remember { mutableStateOf<List<Gorev>>(emptyList()) }
    var mudurlukler by remember { mutableStateOf<List<Mudurluk>>(emptyList()) }
    var unvanlar by remember { mutableStateOf<List<Unvan>>(emptyList()) }
    var formAcik by remember { mutableStateOf(yeni) }
    var duzenlenen by remember { mutableStateOf<Gorev?>(null) }
    var mudurlukId by remember { mutableStateOf<Long?>(null) }
    var unvanId by remember { mutableStateOf<Long?>(null) }
    var tarih by remember { mutableStateOf("") }
    var sayi by remember { mutableStateOf("") }
    var aciklama by remember { mutableStateOf("") }
    var hata by remember { mutableStateOf<String?>(null) }
    var silOnay by remember { mutableStateOf(false) }

    suspend fun yenile() { gorevler = Repo.gorevler(personelId) }

    LaunchedEffect(personelId) {
        try {
            mudurlukler = Repo.mudurlukler()
            unvanlar = Repo.unvanlar(personel?.istihdamId)
            yenile()
        } catch (e: Exception) { hata = e.message }
    }

    fun formuAc(g: Gorev?) {
        duzenlenen = g
        mudurlukId = g?.mudurlukId; unvanId = g?.unvanId
        tarih = g?.tarih?.take(10) ?: ""; sayi = g?.sayi?.toString() ?: ""; aciklama = g?.aciklama ?: ""
        hata = null; formAcik = true
    }
    // "Yeni Görev" ile gelindiyse form boş açılır
    LaunchedEffect(yeni) { if (yeni) formuAc(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
        Text(
            personel?.let { "${it.kurumSicilNo} ${it.adi} ${it.soyadi}" } ?: "Görevlendirme",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(8.dp))

        if (formAcik) {
            Text(if (duzenlenen == null) "Yeni görev" else "Görevi düzelt", style = MaterialTheme.typography.titleMedium)
            Combo("Müdürlük", mudurlukler, mudurlukler.firstOrNull { it.id == mudurlukId }, { it.adi },
                hepsi = false, onSelect = { mudurlukId = it?.id }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Combo("Unvan", unvanlar, unvanlar.firstOrNull { it.id == unvanId }, { it.adi },
                hepsi = false, onSelect = { unvanId = it?.id }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            DateField("Görev tarihi", tarih, { tarih = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                sayi, { sayi = it.filter(Char::isDigit) }, label = { Text("Görev sayısı") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(aciklama, { aciklama = it }, label = { Text("Açıklama") },
                modifier = Modifier.fillMaxWidth())
            hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    if (mudurlukId == null || unvanId == null) { hata = "Müdürlük ve unvan seçin"; return@Button }
                    val j = buildJsonObject {
                        put("personel_id", personelId); put("mudurluk_id", mudurlukId); put("unvan_id", unvanId)
                        put("tarih", tarih.ifBlank { null }); put("sayi", sayi.toLongOrNull())
                        put("aciklama", aciklama.ifBlank { null })
                    }
                    scope.launch {
                        try {
                            val d = duzenlenen
                            if (d == null) Repo.gorevEkle(j) else Repo.gorevGuncelle(d.id, j)
                            vm.yenile()
                            if (yeni) onGeri() else { yenile(); formAcik = false }
                        } catch (e: Exception) { hata = e.message }
                    }
                }) { Text("Kaydet") }
                if (duzenlenen != null) {
                    OutlinedButton({ silOnay = true }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
                }
                TextButton({ if (yeni) onGeri() else formAcik = false }) { Text("Vazgeç") }
            }
        } else {
            hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (gorevler.isEmpty()) Text("Görev kaydı yok.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(gorevler, key = { it.id }) { g ->
                    Card(
                        Modifier.fillMaxWidth().combinedClickable(onClick = {}, onDoubleClick = { formuAc(g) }),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(g.mudurluk?.adi ?: "—", fontWeight = FontWeight.Bold)
                            Text(g.unvan?.adi ?: "—")
                            Text("${tr(g.tarih)}   ${g.sayi ?: ""}")
                        }
                    }
                }
            }
        }
    }

    if (silOnay) AlertDialog(
        onDismissRequest = { silOnay = false },
        title = { Text("Görev silinsin mi?") },
        confirmButton = {
            TextButton(onClick = {
                silOnay = false
                scope.launch {
                    try {
                        duzenlenen?.let { Repo.gorevSil(it.id) }
                        vm.yenile(); yenile(); formAcik = false
                    } catch (e: Exception) { hata = e.message }
                }
            }) { Text("Sil") }
        },
        dismissButton = { TextButton({ silOnay = false }) { Text("Vazgeç") } }
    )
}
