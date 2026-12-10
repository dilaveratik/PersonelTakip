package com.example.personeltakip.data

import android.net.http.HttpResponseCache.install
import com.example.personeltakip.BuildConfig
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// local.properties -> build.gradle.kts içinde BuildConfig'e aktarılan değerler (README'ye bakın)
val supabase = createSupabaseClient(
    supabaseUrl = BuildConfig.SUPABASE_URL,
    supabaseKey = BuildConfig.SUPABASE_KEY
) {
    install(Auth)
    install(Postgrest)
}

object Repo {
    fun uid(): String = supabase.auth.currentUserOrNull()?.id ?: error("Oturum bulunamadı")

    // ---- Filtre kutuları ----
    suspend fun turler(): List<PersonelTuru> =
        supabase.from("personel_turu").select {
            filter { eq("user_id", uid()) }
            order("adi", Order.ASCENDING)
        }.decodeList()

    suspend fun istihdamlar(turId: Long?): List<Istihdam> =
        supabase.from("istihdam").select {
            filter {
                eq("user_id", uid())
                if (turId != null) eq("personel_turu_id", turId)
            }
            order("adi", Order.ASCENDING)
        }.decodeList()

    // Hepsi/Hepsi -> RLS zaten yalnızca yetkili istihdamları döndürür
    suspend fun personeller(turId: Long?, istihdamId: Long?): List<PersonelListe> {
        val sonuc = mutableListOf<PersonelListe>()
        val parca = 1000L
        var bas = 0L
        while (true) {
            val kisim = supabase.from("v_personel_liste").select {
                filter {
                    if (istihdamId != null) eq("istihdam_id", istihdamId)
                    else if (turId != null) eq("personel_turu_id", turId)
                }
                order("kurum_sicil_no", Order.ASCENDING)
                order("id", Order.ASCENDING)
                range(bas..(bas + parca - 1))
            }.decodeList<PersonelListe>()
            sonuc += kisim
            if (kisim.size < parca) break
            bas += parca
        }
        return sonuc.distinctBy { it.id }
    }

    // ---- Personel ----
    suspend fun personel(id: Long): Personel =
        supabase.from("personel").select { filter { eq("id", id) } }.decodeSingle()

    suspend fun personelEkle(j: JsonObject) { supabase.from("personel").insert(j) }

    suspend fun personelGuncelle(id: Long, j: JsonObject) {
        supabase.from("personel").update(j) { filter { eq("id", id) } }
    }

    suspend fun personelSil(id: Long) {
        supabase.from("gorevlendirme").delete { filter { eq("personel_id", id) } }
        supabase.from("personel").delete { filter { eq("id", id) } }
    }

    // ---- Yardımcı listeler ----
    suspend fun sgkNedenler(): List<SgkCikisNedeni> =
        supabase.from("sgk_cikis_nedeni").select { order("adi", Order.ASCENDING) }.decodeList()

    suspend fun mudurlukler(): List<Mudurluk> =
        supabase.from("mudurluk").select { order("adi", Order.ASCENDING) }.decodeList()

    suspend fun unvanlar(istihdamId: Long?): List<Unvan> =
        supabase.from("unvan").select {
            filter { if (istihdamId != null) eq("istihdam_id", istihdamId) }
            order("adi", Order.ASCENDING)
        }.decodeList()

    // ---- Görevlendirme ----
    suspend fun gorevler(personelId: Long): List<Gorev> =
        supabase.from("gorevlendirme").select(
            Columns.raw("id,mudurluk_id,unvan_id,tarih,sayi,aciklama,mudurluk(adi),unvan(adi)")
        ) {
            filter { eq("personel_id", personelId) }
            order("tarih", Order.DESCENDING)
            order("sayi", Order.DESCENDING)
        }.decodeList()

    suspend fun gorevEkle(j: JsonObject) { supabase.from("gorevlendirme").insert(j) }

    suspend fun gorevGuncelle(id: Long, j: JsonObject) {
        supabase.from("gorevlendirme").update(j) { filter { eq("id", id) } }
    }

    suspend fun gorevSil(id: Long) {
        supabase.from("gorevlendirme").delete { filter { eq("id", id) } }
    }

    // ---- PDF klasör yolu ----
    suspend fun pdfKlasoru(): String? =
        supabase.from("kullanici_ayar").select { filter { eq("user_id", uid()) } }
            .decodeSingleOrNull<KullaniciAyar>()?.pdfKlasorUri

    suspend fun personelListeDetay(id: Long): PersonelListe =
        supabase.from("v_personel_liste").select { filter { eq("id", id) } }.decodeSingle()

    suspend fun pdfKlasoruKaydet(uri: String) {
        supabase.from("kullanici_ayar").upsert(buildJsonObject {
            put("user_id", uid())
            put("pdf_klasor_uri", uri)
        })
    }
}
