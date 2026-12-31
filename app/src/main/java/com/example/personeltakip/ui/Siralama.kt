package com.example.personeltakip.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.personeltakip.data.PersonelListe
import java.text.Collator
import java.util.Locale

internal const val STANDART = "TUR,IST,MUD,AD,SOY,SICIL"
private enum class Alan(val baslik:String) {
    IST("İstihdam"), MUD("Müdürlük"), SICIL("Kurum sicil no"), TARIH("Görev tarihi"),
    SAYI("Görev sayısı"), AD("Ad"), SOY("Soyad"), UNVAN("Unvan"), TUR("Personel türü"),
    ILK("İlk giriş"), SON("Son giriş"), CIKIS("Çıkış tarihi")
}
private fun alan(s:String) = Alan.entries.find { it.name == s.removePrefix("-") }
private fun kurallar(s:String) = s.split(',').filter { alan(it)!=null }.distinctBy { alan(it) }
    .ifEmpty { STANDART.split(',') }

internal fun personelSirasi(s:String):Comparator<PersonelListe> {
    val tr = Collator.getInstance(Locale.forLanguageTag("tr-TR")).apply { strength=Collator.SECONDARY }
    val keys = kurallar(s).map { alan(it)!! to it.startsWith("-") }
    fun <T:Any> cmp(a:T?,b:T?,ters:Boolean,c:Comparator<T>):Int = when {
        a==null -> if (b==null) 0 else 1
        b==null -> -1
        ters -> c.compare(b,a)
        else -> c.compare(a,b)
    }
    val metin = Comparator<String> { a,b -> tr.compare(a,b) }
    fun PersonelListe.deger(f:Alan):String? = when(f) {
        Alan.IST->istihdamAdi
        Alan.MUD->mudurlukAdi
        Alan.AD->adi
        Alan.SOY->soyadi
        Alan.UNVAN->unvanAdi
        Alan.TUR->personelTuruAdi
        Alan.TARIH->tarih
        Alan.ILK->ilkGirisTarihi
        Alan.SON->girisTarihi
        Alan.CIKIS->cikisTarihi
        else->null
    }?.trim()?.takeIf { it.isNotEmpty() }
    return Comparator { a,b ->
        for ((f,ters) in keys) {
            val n = when(f) {
                Alan.SICIL -> cmp(a.kurumSicilNo,b.kurumSicilNo,ters,naturalOrder())
                Alan.SAYI -> cmp(a.sayi,b.sayi,ters,naturalOrder())
                Alan.TARIH,Alan.ILK,Alan.SON,Alan.CIKIS -> cmp(a.deger(f),b.deger(f),ters,naturalOrder())
                else -> cmp(a.deger(f),b.deger(f),ters,metin)
            }
            if(n!=0) return@Comparator n
        }
        a.id.compareTo(b.id)
    }
}

@Composable internal fun SiralamaPenceresi(mevcut:String,kapat:()->Unit,kaydet:(String)->Unit) {
    var taslak by rememberSaveable { mutableStateOf(mevcut) }
    val liste=if(taslak.isEmpty()) emptyList() else kurallar(taslak)
    fun degistir(islem:MutableList<String>.()->Unit) {
        taslak=liste.toMutableList().apply(islem).joinToString(",")
    }
    AlertDialog(onDismissRequest=kapat,title={Text("Listeyi sırala")},text={
        LazyColumn(Modifier.fillMaxWidth().heightIn(max=480.dp)) {
            item {
                Text("Hazır sıralamalar",style=MaterialTheme.typography.labelMedium)
                TextButton({taslak="IST,MUD,SICIL"}) { Text("İstihdam → Müdürlük → Sicil ↑") }
                TextButton({taslak="-TARIH,-SAYI,SICIL"}) { Text("Görev tarihi ↓ → Sayı ↓ → Sicil ↑") }
                HorizontalDivider()
                Text("Öncelik yukarıdan aşağıya. Yönü değiştirmek için oka dokun.",fontSize=12.sp,modifier=Modifier.padding(vertical=8.dp))
            }
            items(liste.size) { i ->
                val k=liste[i]
                val ters=k.startsWith("-")
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("${i+1}. ${alan(k)!!.baslik}",Modifier.weight(1f),fontSize=14.sp)
                    TextButton(onClick={degistir{set(i,if(ters) k.drop(1) else "-$k")}},
                        contentPadding=PaddingValues(2.dp)) { Text(if(ters) "↓ Azalan" else "↑ Artan",fontSize=12.sp) }
                    IconButton({degistir{add(i-1,removeAt(i))}},Modifier.width(34.dp),enabled=i>0) {
                        Icon(Icons.Filled.KeyboardArrowUp,"Öne al")
                    }
                    IconButton({degistir{add(i+1,removeAt(i))}},Modifier.width(34.dp),enabled=i<liste.lastIndex) {
                        Icon(Icons.Filled.KeyboardArrowDown,"Geri al")
                    }
                    IconButton({degistir{removeAt(i)}},Modifier.width(32.dp)) {Icon(Icons.Filled.Close,"Kaldır")}
                }
            }
            item {
                HorizontalDivider()
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("Alan ekle",Modifier.weight(1f))
                    TextButton({taslak=STANDART}) { Text("Varsayılan") }
                }
            }
            items(Alan.entries.filter { a-> liste.none { alan(it)==a } }) { a->
                Row(Modifier.fillMaxWidth().clickable { degistir{add(a.name)} }.padding(vertical=12.dp)) {
                    Icon(Icons.Filled.Add,null,tint=MaterialTheme.colorScheme.primary)
                    Text(a.baslik,Modifier.padding(start=8.dp))
                }
            }
        }
    },confirmButton={TextButton({kaydet(taslak)},enabled=liste.isNotEmpty()){Text("Uygula")}},
      dismissButton={TextButton(kapat){Text("Vazgeç")}})
}
