package com.example.personeltakip.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class PersonelTuru(val id: Long, val adi: String? = null)

@Serializable data class Istihdam(
    val id: Long,
    @SerialName("personel_turu_id") val personelTuruId: Long,
    val adi: String
)

/** v_personel_liste görünümü */
@Serializable data class PersonelListe(
    val id: Long,
    @SerialName("kurum_sicil_no") val kurumSicilNo: Int,
    @SerialName("tc_kimlik_no") val tcKimlikNo: Long? = null,
    val adi: String,
    val soyadi: String,
    @SerialName("baba_adi") val babaAdi: String? = null,
    @SerialName("anne_adi") val anneAdi: String? = null,
    @SerialName("dogum_yeri") val dogumYeri: String? = null,
    @SerialName("dogum_tarihi") val dogumTarihi: String? = null,
    @SerialName("medeni_durumu") val medeniDurumu: String? = null,
    @SerialName("cep_telefonu") val cepTelefonu: String? = null,
    @SerialName("kan_grubu") val kanGrubu: String? = null,
    val ehliyet: String? = null,
    val cinsiyet: String? = null,
    @SerialName("ogrenim_durumu") val ogrenimDurumu: String? = null,
    @SerialName("mezun_bolum_adi") val mezunBolumAdi: String? = null,
    val aciklama: String? = null,
    @SerialName("mudurluk_adi") val mudurlukAdi: String? = null,
    @SerialName("unvan_adi") val unvanAdi: String? = null,
    @SerialName("personel_turu_adi") val personelTuruAdi: String? = null,
    @SerialName("istihdam_adi") val istihdamAdi: String? = null,
    @SerialName("giris_tarihi") val girisTarihi: String? = null,
    @SerialName("cikis_tarihi") val cikisTarihi: String? = null,
    @SerialName("istihdam_id") val istihdamId: Long
)

@Serializable data class Personel(
    val id: Long,
    @SerialName("kurum_sicil_no") val kurumSicilNo: Int,
    @SerialName("tc_kimlik_no") val tcKimlikNo: Long,
    val adi: String,
    val soyadi: String,
    @SerialName("baba_adi") val babaAdi: String? = null,
    @SerialName("anne_adi") val anneAdi: String? = null,
    @SerialName("dogum_yeri") val dogumYeri: String? = null,
    @SerialName("dogum_tarihi") val dogumTarihi: String? = null,
    @SerialName("medeni_durumu") val medeniDurumu: String? = null,
    @SerialName("cep_telefonu") val cepTelefonu: String? = null,
    @SerialName("kan_grubu") val kanGrubu: String? = null,
    val ehliyet: String? = null,
    val cinsiyet: String? = null,
    @SerialName("ogrenim_durumu") val ogrenimDurumu: String? = null,
    @SerialName("mezun_bolum_adi") val mezunBolumAdi: String? = null,
    @SerialName("giris_tarihi") val girisTarihi: String,
    @SerialName("cikis_tarihi") val cikisTarihi: String? = null,
    @SerialName("sgk_cikis_nedeni_id") val sgkCikisNedeniId: Long? = null,
    val aciklama: String? = null,
    @SerialName("istihdam_id") val istihdamId: Long
)

@Serializable data class Mudurluk(val id: Long, val adi: String)
@Serializable data class Unvan(val id: Long, val adi: String, @SerialName("istihdam_id") val istihdamId: Long? = null)
@Serializable data class SgkCikisNedeni(val id: Long, val adi: String)
@Serializable data class AdiDto(val adi: String? = null)

@Serializable data class Gorev(
    val id: Long,
    @SerialName("mudurluk_id") val mudurlukId: Long,
    @SerialName("unvan_id") val unvanId: Long,
    val tarih: String? = null,
    val sayi: Long? = null,
    val aciklama: String? = null,
    val mudurluk: AdiDto? = null,
    val unvan: AdiDto? = null
)

@Serializable data class KullaniciAyar(
    @SerialName("user_id") val userId: String,
    @SerialName("pdf_klasor_uri") val pdfKlasorUri: String? = null
)
