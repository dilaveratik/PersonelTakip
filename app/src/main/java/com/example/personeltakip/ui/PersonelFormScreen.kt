package com.example.personeltakip.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.personeltakip.data.*

// ------------------------------------------------------------------
// Ortak parçalar (Personel Detayı tasarımı)
// ------------------------------------------------------------------

@Composable
private fun Grup(baslik: String, no: String, icerik: @Composable ColumnScope.() -> Unit) {
    val renk = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(baslik, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(no, style = MaterialTheme.typography.labelSmall, color = renk.onSurfaceVariant)
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = renk.surface),
        border = BorderStroke(1.dp, renk.outlineVariant),
        elevation = CardDefaults.cardElevation(0.dp)
    ) { Column(content = icerik) }
}

@Composable
private fun Ayrac() =
    HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun SatirKabuk(
    ikon: ImageVector,
    etiket: String,
    onIkon: (() -> Unit)? = null,
    icerik: @Composable () -> Unit
) {
    val renk = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp)
                .background(renk.primary.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                .then(if (onIkon != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onIkon) else Modifier),
            contentAlignment = Alignment.Center
        ) { Icon(ikon, null, tint = renk.primary, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(etiket, style = MaterialTheme.typography.labelSmall, color = renk.onSurfaceVariant)
            icerik()
        }
    }
}

@Composable
private fun BilgiSatir(
    ikon: ImageVector,
    etiket: String,
    deger: String?,
    bosMetin: String = "-",
    onIkon: (() -> Unit)? = null
) {
    val renk = MaterialTheme.colorScheme
    val temiz = deger?.trim().orEmpty()
    SatirKabuk(ikon, etiket, onIkon = onIkon) {
        if (temiz.isBlank()) {
            Text(bosMetin, fontSize = 15.sp, color = renk.onSurfaceVariant.copy(alpha = 0.55f))
        } else {
            Text(temiz, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = renk.onSurface)
        }
    }
}

@Composable
private fun Etiket(metin: String, renk: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(50), color = renk.copy(alpha = 0.14f), modifier = modifier) {
        Text(
            metin, color = renk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

// ------------------------------------------------------------------
// Salt Okunur Personel Detay Ekranı (v_personel_liste)
// ------------------------------------------------------------------

@Composable
fun PersonelFormScreen(vm: MainVm, personelId: Long, onBitti: () -> Unit) {
    val renk = MaterialTheme.colorScheme
    val context = LocalContext.current

    var donemler by remember(personelId) { mutableStateOf<List<Donem>?>(null) }
    var donemHata by remember(personelId) { mutableStateOf(false) }
    LaunchedEffect(personelId) {
        try { donemler=Repo.donemler(personelId) }
        catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(e:Exception){donemHata=true}
    }
    var kisi by remember(personelId) {
        mutableStateOf(vm.seciliPersonel?.takeIf { it.id == personelId })
    }
    var yukleniyor by remember(personelId) { mutableStateOf(kisi == null && personelId > 0) }
    var hata by remember(personelId) { mutableStateOf<String?>(null) }

    LaunchedEffect(personelId) {
        if (personelId > 0) {
            try {
                // View'dan güncel kaydı çek (seciliPersonel zaten varsa ekran anında dolar, ardından tazelenir)
                kisi = Repo.personelListeDetay(personelId)
            } catch (e: Exception) {
                if (kisi == null) hata = e.message
            } finally {
                yukleniyor = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)
    ) {
        // ---- Özet kartı: kurum sicil no + ad + etiketler ----
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = renk.surface),
            border = BorderStroke(1.dp, renk.outlineVariant),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "KURUM SİCİL NO", fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp, color = renk.onSurfaceVariant
                        )
                        Text(
                            kisi?.kurumSicilNo?.toString() ?: "-",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = renk.onSurface
                        )
                    }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        onClick = onBitti
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Geri", fontSize = 13.sp)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = renk.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp).background(renk.primary, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Person, null, tint = renk.onPrimary, modifier = Modifier.size(38.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        val adSoyad = listOfNotNull(kisi?.adi, kisi?.soyadi).joinToString(" ").trim()
                        Text(
                            adSoyad.ifEmpty { "Personel kaydı" },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text("Personel bilgileri", fontSize = 13.sp, color = renk.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            kisi?.personelTuruAdi?.let { Etiket(it, renk.primary, Modifier.weight(1f, fill = false)) }
                            kisi?.istihdamAdi?.let { Etiket(it, Color(0xFF2E7D32), Modifier.weight(1f, fill = false)) }
                        }
                    }
                }
            }
        }

        if (yukleniyor) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
        }
        hata?.let {
            Text(it, color = renk.error, modifier = Modifier.padding(top = 12.dp))
        }

        // ---- 01 Özlük bilgileri ----
        Grup("Özlük Bilgileri", "01") {
            BilgiSatir(Icons.Filled.Badge, "TC Kimlik No", kisi?.tcKimlikNo?.toString())
            Ayrac()
            BilgiSatir(Icons.Filled.Person, "Adı", kisi?.adi)
            Ayrac()
            BilgiSatir(Icons.Filled.Person, "Soyadı", kisi?.soyadi)
            Ayrac()
            BilgiSatir(Icons.Filled.Person, "Baba Adı", kisi?.babaAdi)
            Ayrac()
            BilgiSatir(Icons.Filled.Person, "Anne Adı", kisi?.anneAdi)
            Ayrac()
            BilgiSatir(Icons.Filled.Place, "Doğum Yeri", kisi?.dogumYeri)
            Ayrac()
            BilgiSatir(Icons.Filled.DateRange, "Doğum Tarihi", kisi?.dogumTarihi?.take(10)?.let { tr(it) })
            Ayrac()
            BilgiSatir(Icons.Filled.People, "Medeni Durumu", kisi?.medeniDurumu)
            Ayrac()
            BilgiSatir(Icons.Filled.Wc, "Cinsiyet", kisi?.cinsiyet)
            Ayrac()
            BilgiSatir(Icons.Filled.Favorite, "Kan Grubu", kisi?.kanGrubu)
            Ayrac()
            BilgiSatir(Icons.Filled.DirectionsCar, "Ehliyet", kisi?.ehliyet)
            Ayrac()
            BilgiSatir(Icons.Filled.School, "Öğrenim Durumu", kisi?.ogrenimDurumu)
            Ayrac()
            BilgiSatir(Icons.Filled.Book, "Mezun Bölüm", kisi?.mezunBolumAdi)
        }

        // ---- 02 İletişim bilgileri ----
        Grup("İletişim Bilgileri", "02") {
            BilgiSatir(
                Icons.Filled.Phone,
                "Cep Telefonu",
                kisi?.cepTelefonu,
                onIkon = {
                    val numara = kisi?.cepTelefonu.orEmpty().filter { c -> c.isDigit() || c == '+' }
                    if (numara.isBlank()) {
                        Toast.makeText(context, "Telefon numarası boş", Toast.LENGTH_SHORT).show()
                    } else {
                        try {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$numara")))
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(context, "Arama uygulaması bulunamadı", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }

        // ---- 03 Görev bilgileri ----
        Grup("Görev Bilgileri", "03") {
            BilgiSatir(Icons.Filled.AccountBalance, "Personel Türü", kisi?.personelTuruAdi)
            Ayrac()
            BilgiSatir(Icons.Filled.Category, "İstihdam", kisi?.istihdamAdi)
            Ayrac()
            BilgiSatir(Icons.Filled.Place, "Görev Yeri", kisi?.mudurlukAdi)
            Ayrac()
            BilgiSatir(Icons.Filled.Work, "Unvan", kisi?.unvanAdi)
            Ayrac()
            BilgiSatir(Icons.Filled.Work,"SGK İşyeri",kisi?.isyeri)
            BilgiSatir(Icons.Filled.Description,"Görev Tarihi / Sayı", "${tr(kisi?.tarih)} / ${kisi?.sayi ?: "—"}")
            BilgiSatir(Icons.Filled.Description,"Görevlendirme Açıklaması",kisi?.gorevAciklama)
            BilgiSatir(Icons.Filled.EventAvailable,"İlk İşe Giriş",tr(kisi?.ilkGirisTarihi))
            BilgiSatir(Icons.Filled.EventAvailable, "Son İşe Giriş", kisi?.girisTarihi?.take(10)?.let { tr(it) })
            Ayrac()
            BilgiSatir(Icons.Filled.EventBusy, "İşten Çıkış Tarihi", kisi?.cikisTarihi?.take(10)?.let { tr(it) })
            Ayrac()
            BilgiSatir(Icons.Filled.Description, "Açıklama", kisi?.aciklama)
        }

        Grup("Giriş ve Çıkış Geçmişi", "04") {
            when {
                donemHata -> Text("Çalışma dönemleri alınamadı.")
                donemler==null -> LinearProgressIndicator()
                donemler.isNullOrEmpty() -> Text("Giriş kaydı yok.")
                else -> donemler.orEmpty().forEachIndexed { i,d ->
                    if(i>0) Ayrac()
                    BilgiSatir(Icons.Filled.DateRange,"Dönem ${donemler.orEmpty().size-i}",
                        tr(d.giris)+" → "+(d.cikis?.let{tr(it)} ?: "Açık dönem"))
                    if(d.kod!=null || d.neden!=null) BilgiSatir(Icons.Filled.EventBusy,"SGK çıkış nedeni",listOfNotNull(d.kod,d.neden).joinToString(" · "))
                    if(!d.aciklama.isNullOrBlank()) BilgiSatir(Icons.Filled.Description,"Açıklama",d.aciklama)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
