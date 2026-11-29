package com.example.personeltakip.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.personeltakip.data.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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

@Composable
fun PersonelFormScreen(vm: MainVm, personelId: Long, onBitti: () -> Unit) {
    val scope = rememberCoroutineScope()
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

    @Composable
    fun Alan(etiket: String, deger: String, sayi: Boolean = false, degis: (String) -> Unit) =
        OutlinedTextField(
            deger, degis, label = { Text(etiket) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (sayi) KeyboardType.Number else KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(if (id > 0) "Personel Düzenle" else "Yeni Personel", style = MaterialTheme.typography.titleLarge)

        Combo("Personel türü", turler.filter { t -> istihdamlar.any { it.personelTuruId == t.id } },
            turler.firstOrNull { it.id == turId }, { it.adi ?: "-" }, hepsi = false,
            onSelect = { turId = it?.id; f = f.copy(istihdamId = null) }, modifier = Modifier.fillMaxWidth())
        Combo("İstihdam", istihdamlar.filter { turId == null || it.personelTuruId == turId },
            istihdamlar.firstOrNull { it.id == f.istihdamId }, { it.adi }, hepsi = false,
            onSelect = { f = f.copy(istihdamId = it?.id) }, modifier = Modifier.fillMaxWidth())

        Alan("Kurum sicil no", f.sicil, true) { f = f.copy(sicil = it.filter(Char::isDigit)) }
        Alan("TC kimlik no", f.tc, true) { f = f.copy(tc = it.filter(Char::isDigit).take(11)) }
        Alan("Adı", f.adi) { f = f.copy(adi = it) }
        Alan("Soyadı", f.soyadi) { f = f.copy(soyadi = it) }
        Alan("Baba adı", f.baba) { f = f.copy(baba = it) }
        Alan("Anne adı", f.anne) { f = f.copy(anne = it) }
        Alan("Doğum yeri", f.dogumYeri) { f = f.copy(dogumYeri = it) }
        DateField("Doğum tarihi", f.dogumTarihi, { f = f.copy(dogumTarihi = it) }, Modifier.fillMaxWidth())
        Combo("Medeni durumu", listOf("Evli", "Bekar"), f.medeni.ifBlank { null }, { it }, hepsi = false,
            onSelect = { f = f.copy(medeni = it ?: "") }, modifier = Modifier.fillMaxWidth())
        Combo("Cinsiyet", listOf("Erkek", "Kadın"), f.cinsiyet.ifBlank { null }, { it }, hepsi = false,
            onSelect = { f = f.copy(cinsiyet = it ?: "") }, modifier = Modifier.fillMaxWidth())
        Combo("Kan grubu", listOf("A Rh+", "A Rh-", "B Rh+", "B Rh-", "AB Rh+", "AB Rh-", "0 Rh+", "0 Rh-"),
            f.kan.ifBlank { null }, { it }, hepsi = false,
            onSelect = { f = f.copy(kan = it ?: "") }, modifier = Modifier.fillMaxWidth())
        Alan("Cep telefonu", f.cep, true) { f = f.copy(cep = it) }
        Alan("Ehliyet", f.ehliyet) { f = f.copy(ehliyet = it) }
        Alan("Öğrenim durumu", f.ogrenim) { f = f.copy(ogrenim = it) }
        Alan("Mezun bölüm", f.mezun) { f = f.copy(mezun = it) }
        DateField("İşe giriş tarihi", f.giris, { f = f.copy(giris = it) }, Modifier.fillMaxWidth())
        DateField("İşten çıkış tarihi", f.cikis, { f = f.copy(cikis = it) }, Modifier.fillMaxWidth())
        Combo("SGK çıkış nedeni", nedenler, nedenler.firstOrNull { it.id == f.nedenId }, { it.adi },
            hepsi = false, onSelect = { f = f.copy(nedenId = it?.id) }, modifier = Modifier.fillMaxWidth())
        Alan("Açıklama", f.aciklama) { f = f.copy(aciklama = it) }

        hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (mesgul) LinearProgressIndicator(Modifier.fillMaxWidth())

        Button(enabled = !mesgul, modifier = Modifier.fillMaxWidth(), onClick = {
            f.hata()?.let { hata = it; return@Button }
            scope.launch {
                mesgul = true; hata = null
                try {
                    if (id > 0) Repo.personelGuncelle(id, f.json()) else Repo.personelEkle(f.json())
                    vm.yenile(); onBitti()
                } catch (e: Exception) { hata = e.message }
                mesgul = false
            }
        }) { Text("Kaydet") }

        if (id > 0) {
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { silOnay = true }) {
                Text("Sil", color = MaterialTheme.colorScheme.error)
            }
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = { id = 0; f = PF(); turId = null }) {
                Text("Yeni personel girişine geç")
            }
        }
        Spacer(Modifier.height(16.dp))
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
