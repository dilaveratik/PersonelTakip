package com.example.personeltakip.data

import com.example.personeltakip.BuildConfig
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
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
        supabase.from("pt_personel_turu").select {
            order("adi", Order.ASCENDING)
        }.decodeList()

    suspend fun istihdamlar(turId: Long?): List<Istihdam> =
        supabase.from("pt_istihdam").select {
            filter {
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
            val kisim = supabase.from("pt_personel_liste").select {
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

    suspend fun gorevler(personelId: Long): List<Gorev> =
        supabase.from("pt_gorevlendirme").select {
            filter { eq("personel_id", personelId) }
            order("id", Order.DESCENDING)
        }.decodeList<Gorev>().sortedWith(compareByDescending<Gorev> { it.tarih }
            .thenByDescending { it.sayi }.thenByDescending { it.id })

    suspend fun donemler(personelId: Long): List<Donem> =
        supabase.from("pt_giris_cikis").select {
            filter { eq("personel_id", personelId) }
            order("giris_tarihi", Order.DESCENDING)
            order("id", Order.DESCENDING)
        }.decodeList()

    // ---- PDF klasör yolu ----
    suspend fun pdfKlasoru(): String? =
        supabase.from("kullanici_ayar").select { filter { eq("user_id", uid()) } }
            .decodeSingleOrNull<KullaniciAyar>()?.pdfKlasorUri

    suspend fun personelListeDetay(id: Long): PersonelListe =
        supabase.from("pt_personel_liste").select { filter { eq("id", id) } }.decodeSingle()

    suspend fun pdfKlasoruKaydet(uri: String) {
        supabase.from("kullanici_ayar").upsert(buildJsonObject {
            put("user_id", uid())
            put("pdf_klasor_uri", uri)
        })
    }
}
