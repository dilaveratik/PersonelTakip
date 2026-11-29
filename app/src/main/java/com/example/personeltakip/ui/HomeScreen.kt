package com.example.personeltakip.ui

import com.example.personeltakip.ui.theme.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.personeltakip.data.PersonelListe



@Composable
fun HomeScreen(vm: MainVm, onGorevler: (PersonelListe) -> Unit, onCikis: () -> Unit) {
    LaunchedEffect(Unit) { if (vm.turler.isEmpty()) vm.yukle() }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Personel Takip", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onCikis) { Icon(Icons.AutoMirrored.Filled.Logout, "Çıkış") }
        }
        Combo(
            "Personel türü", vm.turler, vm.seciliTur, { it.adi ?: "-" },
            onSelect = { vm.turSec(it) }, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Combo(
            "İstihdam", vm.istihdamlar, vm.seciliIstihdam, { it.adi },
            onSelect = { vm.istihdamSec(it) }, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = { vm.listele() }, enabled = !vm.yukleniyor, modifier = Modifier.fillMaxWidth()) {
            Text("Listele")
        }
        if (vm.yukleniyor) LinearProgressIndicator(Modifier.fillMaxWidth())
        vm.hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (vm.liste.isNotEmpty()) {
            Text("${vm.liste.size} kayıt", style = MaterialTheme.typography.labelMedium)
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(vm.liste, key = { it.id }) { p ->
                PersonelKart(
                    p, secili = vm.seciliPersonel?.id == p.id,
                    onTik = { vm.seciliPersonel = p },
                    onCiftTik = { vm.seciliPersonel = p; onGorevler(p) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersonelKart(p: PersonelListe, secili: Boolean, onTik: () -> Unit, onCiftTik: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onTik, onDoubleClick = onCiftTik),
        border = if (secili) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (secili) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp)) {
            Text("${p.kurumSicilNo}  ${p.adi} ${p.soyadi}", fontWeight = FontWeight.Bold)
            Text(p.mudurlukAdi ?: "—")
            Text(p.unvanAdi ?: "—")
            Text(
                "İşe giriş: ${tr(p.girisTarihi)}     İşten çıkış: ${tr(p.cikisTarihi)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
