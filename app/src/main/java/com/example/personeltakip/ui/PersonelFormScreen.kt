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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.personeltakip.data.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private data class PF(
    val sicil: String = "", val tc: String = "", val adi: String = "", val soyadi: String = "",
    val baba: String = "", val anne: String = "", val dogumYeri: String = "", val dogumTarihi: String = "",
    val medeni: String = "", val cep: String = "", val kan: String = "", val ehliyet: String = "",
    val cinsiyet: String = "", val ogrenim: String = "", val mezun: String = "",
    val giris: String = "", val cikis: String = "", val nedenId: Long? = null,
    val aciklama: String = "", val istihdamId: Long? = null
)

private fun PF.hata(): String? = when {
    sicil.toIntOrNull() == null -> "Kurum sicil no sayı olmalı"
    tc.length != 11 || tc.toLongOrNull() == null -> "TC kimlik no 11 haneli olmalı"
    adi.isBlank() || soyadi.isBlank() -> "Ad ve soyad zorunlu"
    giris.isBlank() -> "İşe giriş tarihi zorunlu"
    istihdamId == null -> "İstihdam seçin"
    else -> null
}

private fun PF.json() = buildJsonObject {
    put("kurum_sicil_no", sicil.toInt()); put("tc_kimlik_no", tc.toLong())
    put("adi", adi.trim()); put("soyadi", soyadi.trim())
    put("baba_adi", baba.ifBlank { null }); put("anne_adi", anne.ifBlank { null })
    put("dogum_yeri", dogumYeri.ifBlank { null }); put("dogum_tarihi", dogumTarihi.ifBlank { null })
    put("medeni_durumu", medeni.ifBlank { null }); put("cep_telefonu", cep.ifBlank { null })
    put("kan_grubu", kan.ifBlank { null }); put("ehliyet", ehliyet.ifBlank { null })
    put("cinsiyet", cinsiyet.ifBlank { null }); put("ogrenim_durumu", ogrenim.ifBlank { null })
    put("mezun_bolum_adi", mezun.ifBlank { null })
    put("giris_tarihi", giris); put("cikis_tarihi", cikis.ifBlank { null })
    put("sgk_cikis_nedeni_id", nedenId); put("aciklama", aciklama.ifBlank { null })
    put("istihdam_id", istihdamId)
}

private fun Personel.toPF() = PF(
    kurumSicilNo.toString(), tcKimlikNo.toString(), adi, soyadi, babaAdi ?: "", anneAdi ?: "",
    dogumYeri ?: "", dogumTarihi?.take(10) ?: "", medeniDurumu ?: "", cepTelefonu ?: "", kanGrubu ?: "",
    ehliyet ?: "", cinsiyet ?: "", ogrenimDurumu ?: "", mezunBolumAdi ?: "",
    girisTarihi.take(10), cikisTarihi?.take(10) ?: "", sgkCikisNedeniId, aciklama ?: "", istihdamId
)

// ------------------------------------------------------------------
// Ortak parçalar (Personel Detayı tasarımı)
// ------------------------------------------------------------------

@Composable
private fun Grup(baslik: String, no: String, icerik: @Composable ColumnScope.() -> Unit) {
    val renk = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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
    ikon: ImageVector, etiket: String, onClick: (() -> Unit)? = null,
    onIkon: (() -> Unit)? = null, icerik: @Composable () -> Unit
) {
    val renk = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
private fun Deger(metin: String, ipucu: String) {
    val renk = MaterialTheme.colorScheme
    if (metin.isBlank()) Text(ipucu, fontSize = 15.sp, color = renk.onSurfaceVariant.copy(alpha = 0.55f))
    else Text(metin, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = renk.onSurface)
}

@Composable
private fun MetinSatir(
    ikon: ImageVector, etiket: String, deger: String, ipucu: String,
    sayi: Boolean = false, onIkon: (() -> Unit)? = null, onChange: (String) -> Unit
) {
    val renk = MaterialTheme.colorScheme
    SatirKabuk(ikon, etiket, onIkon = onIkon) {
        Box {
            if (deger.isEmpty()) Text(ipucu, fontSize = 15.sp, color = renk.onSurfaceVariant.copy(alpha = 0.55f))
            BasicTextField(
                value = deger, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = renk.onSurface),
                cursorBrush = SolidColor(renk.primary),
                keyboardOptions = KeyboardOptions(keyboardType = if (sayi) KeyboardType.Number else KeyboardType.Text),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TarihSatir(ikon: ImageVector, etiket: String, deger: String, onChange: (String) -> Unit) {
    var goster by remember { mutableStateOf(false) }
    SatirKabuk(ikon, etiket, onClick = { goster = true }) {
        Deger(if (deger.isBlank()) "" else tr(deger), "GG.AA.YYYY")
    }
    if (goster) {
        val ilk = runCatching {
            LocalDate.parse(deger.take(10)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        }.getOrNull()
        val state = rememberDatePickerState(initialSelectedDateMillis = ilk)
        DatePickerDialog(
            onDismissRequest = { goster = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    goster = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton(onClick = { onChange(""); goster = false }) { Text("Temizle") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun <T> SecimSatir(
    ikon: ImageVector, etiket: String, items: List<T>, secili: T?, text: (T) -> String,
    ipucu: String, bosSecenek: String? = null, onSelect: (T?) -> Unit
) {
    AcilirSecim(items, secili, text, onSelect, hepsiYazisi = bosSecenek) { ac ->
        SatirKabuk(ikon, etiket, onClick = ac) { Deger(secili?.let(text) ?: "", ipucu) }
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
// Ekran
// ------------------------------------------------------------------

@Composable
fun PersonelFormScreen(vm: MainVm, personelId: Long, onBitti: () -> Unit) {
    val renk = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var id by remember { mutableLongStateOf(personelId) }
    var f by remember { mutableStateOf(PF()) }
    var turler by remember { mutableStateOf<List<PersonelTuru>>(emptyList()) }
    var istihdamlar by remember { mutableStateOf<List<Istihdam>>(emptyList()) }
    var nedenler by remember { mutableStateOf<List<SgkCikisNedeni>>(emptyList()) }
    var turId by remember { mutableStateOf<Long?>(null) }
    var hata by remember { mutableStateOf<String?>(null) }
    var mesgul by remember { mutableStateOf(false) }
    var silOnay by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            turler = Repo.turler(); istihdamlar = Repo.istihdamlar(null); nedenler = Repo.sgkNedenler()
            if (id > 0) {
                f = Repo.personel(id).toPF()
                turId = istihdamlar.firstOrNull { it.id == f.istihdamId }?.personelTuruId
            }
        } catch (e: Exception) { hata = e.message }
    }

    val secTur = turler.firstOrNull { it.id == turId }
    val secIst = istihdamlar.firstOrNull { it.id == f.istihdamId }
    // Güncel görev yeri / unvan listeden gelir (görevlendirme ekranında yönetilir)
    val gp = vm.seciliPersonel?.takeIf { id > 0 && it.id == id }

    fun kaydet() {
        val h = f.hata()
        if (h != null) { hata = h; return }
        scope.launch {
            mesgul = true; hata = null
            try {
                if (id > 0) Repo.personelGuncelle(id, f.json()) else Repo.personelEkle(f.json())
                vm.yenile(); onBitti()
            } catch (e: Exception) { hata = e.message }
            mesgul = false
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
                        BasicTextField(
                            value = f.sicil,
                            onValueChange = { f = f.copy(sicil = it.filter(Char::isDigit).take(9)) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = renk.onSurface),
                            cursorBrush = SolidColor(renk.primary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            decorationBox = { alan ->
                                Box {
                                    if (f.sicil.isEmpty()) Text(
                                        "00000", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                                        color = renk.onSurfaceVariant.copy(alpha = 0.35f)
                                    )
                                    alan()
                                }
                            }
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
                        val ad = "${f.adi} ${f.soyadi}".trim()
                        Text(
                            ad.ifEmpty { "Yeni personel" },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text("Personel bilgileri", fontSize = 13.sp, color = renk.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            secTur?.adi?.let { Etiket(it, renk.primary, Modifier.weight(1f, fill = false)) }
                            secIst?.let { Etiket(it.adi, Color(0xFF2E7D32), Modifier.weight(1f, fill = false)) }
                        }
                    }
                }
            }
        }

        // ---- 01 Özlük bilgileri ----
        Grup("Özlük Bilgileri", "01") {
            MetinSatir(Icons.Filled.Badge, "TC Kimlik No", f.tc, "11 haneli TC kimlik no", sayi = true) {
                f = f.copy(tc = it.filter(Char::isDigit).take(11))
            }
            Ayrac()
            MetinSatir(Icons.Filled.Person, "Adı", f.adi, "Adı") { f = f.copy(adi = it) }
            Ayrac()
            MetinSatir(Icons.Filled.Person, "Soyadı", f.soyadi, "Soyadı") { f = f.copy(soyadi = it) }
            Ayrac()
            MetinSatir(Icons.Filled.Person, "Baba Adı", f.baba, "Baba adı") { f = f.copy(baba = it) }
            Ayrac()
            MetinSatir(Icons.Filled.Person, "Anne Adı", f.anne, "Anne adı") { f = f.copy(anne = it) }
            Ayrac()
            MetinSatir(Icons.Filled.Place, "Doğum Yeri", f.dogumYeri, "Doğum yeri") { f = f.copy(dogumYeri = it) }
            Ayrac()
            TarihSatir(Icons.Filled.DateRange, "Doğum Tarihi", f.dogumTarihi) { f = f.copy(dogumTarihi = it) }
            Ayrac()
            SecimSatir(Icons.Filled.People, "Medeni Durumu", listOf("Evli", "Bekar"),
                f.medeni.ifBlank { null }, { it }, "Seçiniz") { f = f.copy(medeni = it ?: "") }
            Ayrac()
            SecimSatir(Icons.Filled.Wc, "Cinsiyet", listOf("Erkek", "Kadın"),
                f.cinsiyet.ifBlank { null }, { it }, "Seçiniz") { f = f.copy(cinsiyet = it ?: "") }
            Ayrac()
            SecimSatir(Icons.Filled.Favorite, "Kan Grubu",
                listOf("A Rh+", "A Rh-", "B Rh+", "B Rh-", "AB Rh+", "AB Rh-", "0 Rh+", "0 Rh-"),
                f.kan.ifBlank { null }, { it }, "Seçiniz", bosSecenek = "Seçimi kaldır") { f = f.copy(kan = it ?: "") }
            Ayrac()
            MetinSatir(Icons.Filled.DirectionsCar, "Ehliyet", f.ehliyet, "Ehliyet sınıfı") { f = f.copy(ehliyet = it) }
            Ayrac()
            MetinSatir(Icons.Filled.School, "Öğrenim Durumu", f.ogrenim, "Öğrenim durumu") { f = f.copy(ogrenim = it) }
            Ayrac()
            MetinSatir(Icons.Filled.Book, "Mezun Bölüm", f.mezun, "Mezun olunan bölüm") { f = f.copy(mezun = it) }
        }

        // ---- 02 İletişim bilgileri ----
        Grup("İletişim Bilgileri", "02") {
            MetinSatir(
                Icons.Filled.Phone, "Cep Telefonu", f.cep, "05XX XXX XX XX", sayi = true,
                onIkon = {
                    // Telefon simgesine tıklayınca arama ekranı numara yazılı olarak açılır (arama başlatmaz)
                    val numara = f.cep.filter { c -> c.isDigit() || c == '+' }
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
            ) {
                f = f.copy(cep = it)
            }
        }

        // ---- 03 Görev bilgileri ----
        Grup("Görev Bilgileri", "03") {
            SecimSatir(Icons.Filled.AccountBalance, "Personel Türü",
                turler.filter { t -> istihdamlar.any { it.personelTuruId == t.id } },
                secTur, { it.adi ?: "-" }, "Seçiniz") { turId = it?.id; f = f.copy(istihdamId = null) }
            Ayrac()
            SecimSatir(Icons.Filled.Category, "İstihdam",
                istihdamlar.filter { turId == null || it.personelTuruId == turId },
                secIst, { it.adi }, "Seçiniz") { f = f.copy(istihdamId = it?.id) }
            if (id > 0) {
                Ayrac()
                SatirKabuk(Icons.Filled.Place, "Görev Yeri") { Deger(gp?.mudurlukAdi ?: "", "Birim / müdürlük bilgisi") }
                Ayrac()
                SatirKabuk(Icons.Filled.Work, "Unvan") { Deger(gp?.unvanAdi ?: "", "Unvan bilgisi") }
            }
            Ayrac()
            TarihSatir(Icons.Filled.EventAvailable, "İşe Giriş Tarihi", f.giris) { f = f.copy(giris = it) }
            Ayrac()
            TarihSatir(Icons.Filled.EventBusy, "İşten Çıkış Tarihi", f.cikis) { f = f.copy(cikis = it) }
            Ayrac()
            SecimSatir(Icons.Filled.Info, "SGK Çıkış Nedeni", nedenler,
                nedenler.firstOrNull { it.id == f.nedenId }, { it.adi }, "Seçiniz",
                bosSecenek = "Seçimi kaldır") { f = f.copy(nedenId = it?.id) }
            Ayrac()
            MetinSatir(Icons.Filled.Description, "Açıklama", f.aciklama, "Açıklama") { f = f.copy(aciklama = it) }
        }

        hata?.let { Text(it, color = renk.error, modifier = Modifier.padding(top = 12.dp)) }
        if (mesgul) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))

        // ---- Güncelle / Sil ----
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(enabled = !mesgul, modifier = Modifier.weight(1f), onClick = { kaydet() }) {
                Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (id > 0) "Güncelle" else "Kaydet")
            }
            if (id > 0) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, renk.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = renk.error),
                    onClick = { silOnay = true }
                ) {
                    Icon(Icons.Filled.Delete, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sil")
                }
            }
        }
        if (id > 0) {
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { id = 0; f = PF(); turId = null }
            ) { Text("Yeni personel girişine geç") }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (silOnay) AlertDialog(
        onDismissRequest = { silOnay = false },
        title = { Text("Personel silinsin mi?") },
        text = { Text("${f.adi} ${f.soyadi} ve tüm görevlendirme kayıtları silinecek.") },
        confirmButton = {
            TextButton(onClick = {
                silOnay = false
                scope.launch {
                    try { Repo.personelSil(id); vm.seciliPersonel = null; vm.yenile(); onBitti() }
                    catch (e: Exception) { hata = e.message }
                }
            }) { Text("Sil") }
        },
        dismissButton = { TextButton({ silOnay = false }) { Text("Vazgeç") } }
    )
}