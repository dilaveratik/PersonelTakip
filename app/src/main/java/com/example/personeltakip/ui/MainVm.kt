package com.example.personeltakip.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.personeltakip.data.*
import kotlinx.coroutines.launch

/** Ana sayfa filtreleri, liste ve seçili personel; tüm ekranlar arasında paylaşılır. */
class MainVm : ViewModel() {
    var turler by mutableStateOf<List<PersonelTuru>>(emptyList()); private set
    var istihdamlar by mutableStateOf<List<Istihdam>>(emptyList()); private set
    var seciliTur by mutableStateOf<PersonelTuru?>(null); private set
    var seciliIstihdam by mutableStateOf<Istihdam?>(null); private set
    var liste by mutableStateOf<List<PersonelListe>>(emptyList()); private set
    var seciliPersonel by mutableStateOf<PersonelListe?>(null)
    var yukleniyor by mutableStateOf(false); private set
    var hata by mutableStateOf<String?>(null)
    private var listelendi = false

    private fun isle(blok: suspend () -> Unit) = viewModelScope.launch {
        yukleniyor = true; hata = null
        try { blok() } catch (e: Exception) { hata = e.message ?: e.toString() }
        yukleniyor = false
    }

    private suspend fun listeyiGetir() {
        listelendi = true
        liste = Repo.personeller(seciliTur?.id, seciliIstihdam?.id)
        seciliPersonel = liste.firstOrNull { it.id == seciliPersonel?.id }
    }

    /** İlk açılış: filtre kutularını doldurur ve Hepsi/Hepsi listesini getirir */
    fun yukle() = isle {
        turler = Repo.turler()
        istihdamlar = Repo.istihdamlar(null)
        listeyiGetir()
    }

    fun turSec(t: PersonelTuru?) {
        seciliTur = t; seciliIstihdam = null
        isle {
            istihdamlar = Repo.istihdamlar(t?.id)
            listeyiGetir()
        }
    }

    fun istihdamSec(i: Istihdam?) {
        seciliIstihdam = i
        isle { listeyiGetir() }
    }

    fun listele() = isle { listeyiGetir() }

    /** Kayıt/silme sonrası liste daha önce getirilmişse tazele */
    fun yenile() { if (listelendi) listele() }

    fun sifirla() {
        turler = emptyList(); istihdamlar = emptyList(); seciliTur = null; seciliIstihdam = null
        liste = emptyList(); seciliPersonel = null; hata = null; listelendi = false
    }
}