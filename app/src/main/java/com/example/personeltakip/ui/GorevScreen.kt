package com.example.personeltakip.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.personeltakip.data.*

@Composable
fun GorevScreen(vm: MainVm, personelId: Long, onGeri: () -> Unit) {
    val p=vm.seciliPersonel?.takeIf { it.id==personelId }
    var liste by remember(personelId) { mutableStateOf<List<Gorev>?>(null) }
    var hata by remember(personelId) { mutableStateOf(false) }
    var deneme by remember { mutableIntStateOf(0) }
    LaunchedEffect(personelId,deneme) {
        hata=false
        try { liste=Repo.gorevler(personelId) }
        catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(e:Exception){hata=true}
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal=12.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onGeri){Icon(Icons.AutoMirrored.Filled.ArrowBack,"Geri")}
            Column {
                Text("Görevlendirmeler",style=MaterialTheme.typography.titleLarge)
                p?.let { Text("${it.kurumSicilNo} · ${it.adi} ${it.soyadi}") }
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            hata -> TextButton({deneme++}) { Text("Görevler alınamadı. Tekrar dene") }
            liste==null -> CircularProgressIndicator()
            liste.isNullOrEmpty() -> Text("Görevlendirme bulunamadı.")
            else -> LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=20.dp)) {
                items(liste.orEmpty(),key={it.id}) { g ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Text("${tr(g.tarih)}  ·  Sayı ${g.sayi ?: "—"}",color=MaterialTheme.colorScheme.primary)
                            Text(g.mudurluk ?: "—",style=MaterialTheme.typography.titleMedium)
                            Text(g.unvan ?: "—")
                            listOfNotNull(g.istihdam,g.isyeri,g.aciklama).filter { it.isNotBlank() }.forEach { Text(it,style=MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}
