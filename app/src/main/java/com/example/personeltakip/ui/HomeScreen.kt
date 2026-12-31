package com.example.personeltakip.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.personeltakip.data.PersonelListe
import io.github.jan.supabase.auth.auth
import java.util.Locale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val SAYFA_BOYUTU = 1000

private enum class Durum(val ad: String, val ikon: ImageVector) {
    TUM("Tüm", Icons.Filled.Groups),
    AKTIF("Aktif", Icons.Filled.CheckCircle),
    PASIF("Pasif", Icons.Filled.Block)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: MainVm,
    onGorevler: (PersonelListe) -> Unit,
    onBilgiFormu: (PersonelListe) -> Unit,
    onPersonel: (PersonelListe) -> Unit
) {
    LaunchedEffect(Unit) {
        if (vm.turler.isEmpty()) vm.yukle()
    }

    val context = LocalContext.current

    // Aşağı çek-bırak (pull to refresh): seçili tür ve istihdam korunarak liste yeniden yüklenir
    val yenilemeKapsami = rememberCoroutineScope()
    var yenileniyor by remember { mutableStateOf(false) }
    val yenile: () -> Unit = {
        if (!yenileniyor) {
            yenilemeKapsami.launch {
                yenileniyor = true
                try {
                    // Seçili türü (null ise "Hepsi") yeniden yükler; istihdam süzmesi bellekte
                    // olduğu için seçili istihdamlar aynen kalır.
                    vm.turSec(vm.seciliTur)
                    delay(300) // yukleniyor bayrağının true olmasına zaman tanı
                    withTimeoutOrNull(30_000) { snapshotFlow { vm.yukleniyor }.first { !it } }
                } finally {
                    yenileniyor = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {

    }

    // Personel fotoğrafları: klasör telefonda bir kez seçilir, sonra hep aynı klasörden okunur
    val foto = rememberFotoDizini()

    // Başka ekrana gidip dönünce arama, durum, sayfa ve kaydırma yeri korunur (rememberSaveable)
    val siraAyar = remember { context.getSharedPreferences("liste_duzeni", 0) }
    val hesap = remember { com.example.personeltakip.data.supabase.auth.currentUserOrNull()?.id ?: "yerel" }
    var sira by remember(hesap) { mutableStateOf(siraAyar.getString(hesap, STANDART) ?: STANDART) }
    var siraAcik by rememberSaveable { mutableStateOf(false) }
    if (siraAcik) SiralamaPenceresi(sira, { siraAcik=false }) {
        sira=it
        siraAyar.edit().putString(hesap,it).apply()
        siraAcik=false
    }
    var arama by rememberSaveable { mutableStateOf("") }
    var dogumGunuAcik by remember { mutableStateOf(false) }
    var durumNo by rememberSaveable { mutableIntStateOf(Durum.AKTIF.ordinal) }
    val durum = Durum.entries[durumNo]
    val turNo = vm.seciliTur?.id
    // Çoklu istihdam seçimi (istihdam adları, "|" ile ayrılmış); tür değişince sıfırlanır
    var istihdamSecimi by rememberSaveable(turNo) { mutableStateOf("") }
    val secilenIstihdamlar = remember(istihdamSecimi) {
        istihdamSecimi.split("|").filter { it.isNotBlank() }.toSet()
    }
    // Liste tür bazında gelir (tek istihdam süzmesi kapalı); istihdam süzmesi aşağıda bellekte yapılır
    LaunchedEffect(vm.seciliIstihdam) { if (vm.seciliIstihdam != null) vm.istihdamSec(null) }
    var sayfa by rememberSaveable(arama, durumNo, turNo, istihdamSecimi, sira) { mutableIntStateOf(0) }
    val listeDurumu = rememberLazyListState()
    // Sadece kullanıcı filtre/arama/sayfa değiştirince listenin başına git; ekrana geri dönüşte gitme
    val filtreAnahtari = "$arama#$durumNo#$turNo#$istihdamSecimi#$sayfa#$sira"
    var sonAnahtar by rememberSaveable { mutableStateOf(filtreAnahtari) }
    LaunchedEffect(filtreAnahtari) {
        if (filtreAnahtari != sonAnahtar) {
            listeDurumu.scrollToItem(0)
            sonAnahtar = filtreAnahtari
        }
    }

    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val renk = MaterialTheme.colorScheme
    val koyu = renk.background.luminance() < 0.5f
    val yesil = if (koyu) Color(0xFF66BB6A) else Color(0xFF2E7D32)
    val kirmizi = if (koyu) Color(0xFFEF5350) else Color(0xFFC62828)
    val durumRenkleri = mapOf(Durum.TUM to renk.primary, Durum.AKTIF to yesil, Durum.PASIF to kirmizi)

    // Durum son çalışma döneminden gelir. Süz, ara ve sırala (tüm liste bellekte, arama hepsinde çalışır).
    val gorunen = remember(vm.liste, arama, durum, secilenIstihdamlar, sira) {
        val aktifMi = { p: PersonelListe -> p.calisiyor }
        val durumTum = when (durum) {
            Durum.AKTIF -> vm.liste.filter(aktifMi)
            Durum.PASIF -> vm.liste.filterNot(aktifMi)
            Durum.TUM -> vm.liste
        }
        val durumlu = if (secilenIstihdamlar.isEmpty()) durumTum
        else durumTum.filter { (it.istihdamAdi ?: "") in secilenIstihdamlar }
        val kelimeler = arama.trim().lowercase(trLocale).split(" ").filter { it.isNotBlank() }
        val aranan = if (kelimeler.isEmpty()) durumlu else durumlu.filter { p ->
            val metin = listOf(
                p.kurumSicilNo.toString(), p.adi, p.soyadi,
                p.mudurlukAdi ?: "", p.unvanAdi ?: "",
                p.personelTuruAdi ?: "", p.istihdamAdi ?: "",
                tr(p.girisTarihi), tr(p.cikisTarihi)
            ).joinToString(" ").lowercase(trLocale)
            kelimeler.all { it in metin }
        }

        aranan.sortedWith(personelSirasi(sira))
    }
    // Teşhis: listedeki kaç personelin resmi klasörde bulundu
    val fotoEslesen = remember(gorunen, foto.dizin) { gorunen.count { foto.dizin.containsKey(it.kurumSicilNo.toString()) } }
    val sayfaSayisi = maxOf(1, (gorunen.size + SAYFA_BOYUTU - 1) / SAYFA_BOYUTU)
    val sayfaNo = sayfa.coerceIn(0, sayfaSayisi - 1)
    val sayfaIci = remember(gorunen, sayfaNo) {
        val bas = (sayfaNo * SAYFA_BOYUTU).coerceAtMost(gorunen.size)
        gorunen.subList(bas, minOf(bas + SAYFA_BOYUTU, gorunen.size))
    }

    if (dogumGunuAcik) {
        Dialog(onDismissRequest = { dogumGunuAcik = false }) {
            DogumGunuBildirimAyari()
        }
    }

    Column(Modifier.fillMaxSize()) {
        // ---- Başlık + filtre kartları ----
        Column(
            Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(renk.primary, lerp(renk.primary, renk.secondary, 0.4f))),
                    RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                )
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Personel Listesi",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,color=renk.onPrimary)
                    Text("${gorunen.size} personel",style=MaterialTheme.typography.bodySmall,color=renk.onPrimary)
                }
                IconButton({siraAcik=true},Modifier.align(Alignment.CenterVertically)) {
                    Icon(Icons.Filled.Sort,"Listeyi sırala",tint=renk.onPrimary)
                }
                // Doğum günü bildirim ayarları
                IconButton(onClick = { dogumGunuAcik = true }, modifier = Modifier.size(32.dp).align(Alignment.CenterVertically)) {
                    Icon(Icons.Filled.Alarm, "Doğum günü bildirimleri", tint = renk.onPrimary)
                }
                // Fotoğraf klasörünü değiştir
                IconButton(onClick = foto.klasorSec, modifier = Modifier.size(32.dp).align(Alignment.CenterVertically)) {
                    Icon(Icons.Filled.FolderOpen, "Fotoğraf klasörü", tint = renk.onPrimary)
                }
            }
            // Sorun giderme satırı (resimler düzgün gelince bu Text'i silebilirsiniz)
            Text(
                "${foto.tani} • listede eşleşen: $fotoEslesen / ${gorunen.size}",
                fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2,
                color = renk.onPrimary.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FiltreKart(
                    Icons.Filled.AccountBalance, "Personel Türü", vm.seciliTur?.adi ?: "Hepsi",
                    vm.turler, vm.seciliTur, { it.adi ?: "-" }, { vm.turSec(it) }, Modifier.weight(1f)
                )
                CokluFiltreKart(
                    Icons.Filled.Work, "İstihdam", vm.istihdamlar, { it.adi },
                    secilenIstihdamlar, { istihdamSecimi = it.joinToString("|") }, Modifier.weight(1f)
                )
            }
        }

        // ---- Arama (küçük font, kompakt) ----
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(38.dp)
                .background(renk.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, null, tint = renk.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f)) {
                if (arama.isEmpty()) Text("Personel ara", fontSize = 13.sp, color = renk.onSurfaceVariant)
                BasicTextField(
                    value = arama, onValueChange = { arama = it }, singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = renk.onSurface),
                    cursorBrush = SolidColor(renk.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (arama.isNotEmpty()) {
                Icon(
                    Icons.Filled.Clear, "Temizle", tint = renk.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).clickable { arama = "" }
                )
            }
        }

        // ---- Tüm / Aktif / Pasif: ekranı üçe böler ----
        DurumSecici(durum, { durumNo = it.ordinal }, durumRenkleri, Modifier.padding(horizontal = 16.dp))

        // ---- Sayfa numaraları (1000'den fazla kayıt varsa) ----
        if (sayfaSayisi > 1) {
            Spacer(Modifier.height(8.dp))
            Text(
                "${sayfaNo * SAYFA_BOYUTU + 1}–${minOf((sayfaNo + 1) * SAYFA_BOYUTU, gorunen.size)} / ${gorunen.size}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items((0 until sayfaSayisi).toList()) { i ->
                    val secili = i == sayfaNo
                    Surface(
                        onClick = { sayfa = i },
                        shape = RoundedCornerShape(10.dp),
                        color = if (secili) renk.primary else renk.surface,
                        contentColor = if (secili) renk.onPrimary else renk.primary,
                        border = BorderStroke(1.dp, renk.primary),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("${i + 1}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (vm.yukleniyor) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
        vm.hata?.let {
            Text(it, color = renk.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        // ---- Liste (dar / kompakt) + aşağı çekerek yenileme ----
        PullToRefreshBox(
            isRefreshing = yenileniyor,
            onRefresh = yenile,
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listeDurumu,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                items(sayfaIci, key = { it.id }) { p ->
                    PersonelKart(
                        p, secili = vm.seciliPersonel?.id == p.id, yesil = yesil, kirmizi = kirmizi,
                        foto = foto.dizin[p.kurumSicilNo.toString()],
                        onTik = { vm.seciliPersonel = p },
                        onCiftTik = { vm.seciliPersonel = p; onGorevler(p) },
                        onResim = { vm.seciliPersonel = p; onBilgiFormu(p) },
                        onAd = { vm.seciliPersonel = p; onPersonel(p) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DurumSecici(durum: Durum, onSec: (Durum) -> Unit, renkler: Map<Durum, Color>, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Durum.entries.forEach { d ->
            val renk = renkler.getValue(d)
            val secili = durum == d
            val onRenk = if (renk.luminance() > 0.5f) Color.Black else Color.White
            Surface(
                onClick = { onSec(d) },
                modifier = Modifier.weight(1f).height(40.dp),
                shape = RoundedCornerShape(50),
                color = if (secili) renk else MaterialTheme.colorScheme.surface,
                contentColor = if (secili) onRenk else renk,
                border = BorderStroke(1.5.dp, renk)
            ) {
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(if (secili) Icons.Filled.Check else d.ikon, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(d.ad, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun <T> FiltreKart(
    ikon: ImageVector, etiket: String, deger: String,
    items: List<T>, secili: T?, text: (T) -> String, onSelect: (T?) -> Unit, modifier: Modifier
) {
    AcilirSecim(items, secili, text, onSelect, modifier, hepsiYazisi = "Hepsi") { ac ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            modifier = Modifier.fillMaxWidth().clickable { ac() }
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(ikon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        etiket, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                    )
                    Text(deger, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Filled.KeyboardArrowDown, null)
            }
        }
    }
}

/** Birden fazla seçenek işaretlenebilen filtre kartı. Hiçbiri seçili değilse "Hepsi". */
@Composable
private fun <T> CokluFiltreKart(
    ikon: ImageVector, etiket: String, items: List<T>, text: (T) -> String,
    secili: Set<String>, onDegis: (Set<String>) -> Unit, modifier: Modifier
) {
    var acik by remember { mutableStateOf(false) }
    val deger = when {
        secili.isEmpty() -> "Hepsi"
        secili.size <= 2 -> secili.sorted().joinToString(", ")
        else -> "${secili.size} istihdam seçili"
    }
    Box(modifier) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            modifier = Modifier.fillMaxWidth().clickable { acik = true }
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(ikon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        etiket, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                    )
                    Text(deger, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Filled.KeyboardArrowDown, null)
            }
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            DropdownMenuItem(
                text = { Text("Hepsi") },
                leadingIcon = { Checkbox(checked = secili.isEmpty(), onCheckedChange = null) },
                onClick = { onDegis(emptySet()) }
            )
            items.forEach { oge ->
                val ad = text(oge)
                val isaretli = ad in secili
                DropdownMenuItem(
                    text = { Text(ad) },
                    leadingIcon = { Checkbox(checked = isaretli, onCheckedChange = null) },
                    onClick = { onDegis(if (isaretli) secili - ad else secili + ad) }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Tamam", fontWeight = FontWeight.Bold) },
                onClick = { acik = false }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersonelKart(
    p: PersonelListe, secili: Boolean, yesil: Color, kirmizi: Color, foto: Uri?,
    onTik: () -> Unit, onCiftTik: () -> Unit, onResim: () -> Unit, onAd: () -> Unit
) {
    val aktif = p.calisiyor
    val durumRenk = if (aktif) yesil else kirmizi
    val soluk = MaterialTheme.colorScheme.onSurfaceVariant
    val ana = MaterialTheme.colorScheme.primary
    val adStili = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
    val kucuk = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp)
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onTik, onDoubleClick = onCiftTik),
        shape = RoundedCornerShape(12.dp),
        border = if (secili) BorderStroke(2.dp, ana) else null,
        elevation = CardDefaults.cardElevation(1.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (secili) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            // Resme tıkla -> bilgi formu (PDF)
            PersonelFoto(foto, ana, onResim)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                // Sicil no + ad soyada tıkla -> personel bilgileri
                Text(
                    "${p.kurumSicilNo} - ${p.adi} ${p.soyadi}",
                    style = adStili, color = durumRenk,
                    modifier = Modifier.clickable(onClick = onAd)
                )
                Text(p.mudurlukAdi ?: "—", style = kucuk, color = soluk)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Work, null, tint = soluk, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(p.unvanAdi ?: "—", style = kucuk)
                }
                if (p.tarih!=null || p.sayi!=null) Text("Görev  ${tr(p.tarih)} · ${p.sayi ?: "—"}",style=kucuk,color=soluk)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.DateRange, null, tint = soluk, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        if (p.girisSayisi==0) "Giriş kaydı yok" else if (aktif) tr(p.girisTarihi) else "${tr(p.girisTarihi)}  →  ${tr(p.cikisTarihi)}",
                        style = kucuk
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            // Sağ üst: personel türü, altında istihdam
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 96.dp)) {
                Surface(shape = RoundedCornerShape(50), color = ana.copy(alpha = 0.15f)) {
                    Text(
                        p.personelTuruAdi ?: "—", color = ana, fontSize = 10.sp, lineHeight = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    p.istihdamAdi ?: "—", fontSize = 10.sp, lineHeight = 12.sp, color = soluk,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End
                )
            }
        }
    }
}
