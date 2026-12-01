package com.example.personeltakip.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.personeltakip.data.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Alt bardaki "Görev" ve ana sayfadaki çift tık bu ekrana gelir.
 * Önce personelin görevlendirmeleri listelenir (görev tarihi yeniden eskiye).
 * Satıra dokununca form açılır: Güncelle / Sil / Yeni / Vazgeç.
 * "Yeni kayıt" düğmesi boş form açar.
 *
 * `yeni` parametresi eski çağrılar bozulmasın diye duruyor; artık kullanılmıyor.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun GorevScreen(vm: MainVm, personelId: Long, yeni: Boolean, onGeri: () -> Unit) {
    val scope = rememberCoroutineScope()
    val personel = vm.seciliPersonel
    var gorevler by remember { mutableStateOf<List<Gorev>>(emptyList()) }
    var mudurlukler by remember { mutableStateOf<List<Mudurluk>>(emptyList()) }
    var unvanlar by remember { mutableStateOf<List<Unvan>>(emptyList()) }
    var formAcik by remember { mutableStateOf(false) }
    var duzenlenen by remember { mutableStateOf<Gorev?>(null) }
    var mudurlukId by remember { mutableStateOf<Long?>(null) }
    var unvanId by remember { mutableStateOf<Long?>(null) }
    var tarih by remember { mutableStateOf("") }
    var sayi by remember { mutableStateOf("") }
    var aciklama by remember { mutableStateOf("") }
    var hata by remember { mutableStateOf<String?>(null) }
    var silOnay by remember { mutableStateOf(false) }

    // Görev tarihi yeniden eskiye; aynı tarihte büyük sayı, sonra yeni kayıt üstte
    val siraliGorevler = remember(gorevler) {
        gorevler.sortedWith(
            compareByDescending<Gorev> { it.tarih?.take(10) ?: "" }
                .thenByDescending { it.sayi?.toString()?.toLongOrNull() ?: 0L }
                .thenByDescending { it.id }
        )
    }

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

    // Form açıkken geri tuşu önce formu kapatır, listeyi gösterir
    BackHandler(enabled = formAcik) { formAcik = false }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onGeri) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            Column(Modifier.weight(1f)) {
                Text(
                    personel?.let { "${it.kurumSicilNo} ${it.adi} ${it.soyadi}" } ?: "Görevlendirme",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                )
                Text("${gorevler.size} görevlendirme", style = MaterialTheme.typography.bodySmall)
            }
            if (!formAcik) {
                FilledTonalButton(onClick = { formuAc(null) }) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Yeni kayıt")
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (formAcik) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).imePadding()) {
                Text(
                    if (duzenlenen == null) "Yeni görev" else "Görevi düzelt",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(6.dp))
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
                Spacer(Modifier.height(10.dp))

                val kucukBosluk = PaddingValues(horizontal = 4.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        modifier = Modifier.weight(1f), contentPadding = kucukBosluk,
                        onClick = {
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
                                    vm.yenile(); yenile(); formAcik = false
                                } catch (e: Exception) { hata = e.message }
                            }
                        }
                    ) { Text(if (duzenlenen == null) "Kaydet" else "Güncelle", maxLines = 1) }

                    OutlinedButton(
                        modifier = Modifier.weight(1f), contentPadding = kucukBosluk,
                        enabled = duzenlenen != null, onClick = { silOnay = true }
                    ) { Text("Sil", maxLines = 1, color = if (duzenlenen != null) MaterialTheme.colorScheme.error else Color.Unspecified) }

                    OutlinedButton(
                        modifier = Modifier.weight(1f), contentPadding = kucukBosluk,
                        onClick = { formuAc(null) }
                    ) { Text("Yeni", maxLines = 1) }

                    TextButton(
                        modifier = Modifier.weight(1f), contentPadding = kucukBosluk,
                        onClick = { formAcik = false }
                    ) { Text("Vazgeç", maxLines = 1) }
                }
            }
        } else {
            hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (siraliGorevler.isEmpty()) Text("Görev kaydı yok. “Yeni kayıt” ile ekleyebilirsiniz.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(siraliGorevler, key = { it.id }) { g ->
                    Card(
                        Modifier.fillMaxWidth().clickable { formuAc(g) },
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
