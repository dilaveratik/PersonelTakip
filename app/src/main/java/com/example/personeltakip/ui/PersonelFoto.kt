package com.example.personeltakip.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.DocumentsContract
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TERCIH_DOSYASI = "personel_foto"
private const val TERCIH_KLASOR = "klasor_uri"
private val RESIM_UZANTILARI = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "dlv")

/** Fotoğraf klasörü + "kurum sicil no -> dosya" dizini. */
class FotoDizini(
    val dizin: Map<String, Uri>,
    val klasorVar: Boolean,
    val tani: String,            // klasör okuma durumu (sorun gidermek için ekranda gösterilir)
    val klasorSec: () -> Unit
)

/** Bellek içi önbellek: küçük resimler ve son okunan klasör dizini (ekrana dönüşte yeniden beklemesin). */
private object FotoOnbellek {
    private val resimler = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    var sonKlasor: String? = null
    var sonDizin: Map<String, Uri> = emptyMap()

    fun anlik(uri: Uri, px: Int): Bitmap? = resimler.get("$uri#$px")

    suspend fun getir(ctx: Context, uri: Uri, px: Int): Bitmap? {
        anlik(uri, px)?.let { return it }
        val b = withContext(Dispatchers.IO) { oku(ctx, uri, px) } ?: return null
        resimler.put("$uri#$px", b)
        return b
    }

    fun temizle() { resimler.evictAll(); sonKlasor = null; sonDizin = emptyMap() }

    private fun oku(ctx: Context, uri: Uri, px: Int): Bitmap? = runCatching {
        val sinir = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, sinir) }
        var ornek = 1
        while (sinir.outWidth / (ornek * 2) >= px && sinir.outHeight / (ornek * 2) >= px) ornek *= 2
        val ac = BitmapFactory.Options().apply { inSampleSize = ornek }
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, ac) }
            ?: return@runCatching null
        // Telefon fotoğraflarındaki dönüklüğü düzelt
        val yon = ctx.contentResolver.openInputStream(uri)?.use {
            runCatching {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }.getOrNull()
        }
        val derece = when (yon) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (derece == 0f) bmp
        else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(derece) }, true)
    }.getOrNull()
}

private fun erisilebilirKlasor(ctx: Context, kayit: String?): Uri? {
    if (kayit.isNullOrBlank()) return null
    val uri = runCatching { Uri.parse(kayit) }.getOrNull() ?: return null
    val okunur = runCatching { DocumentFile.fromTreeUri(ctx, uri)?.canRead() == true }.getOrDefault(false)
    return if (okunur) uri else null
}

private class DizinOkuma(
    val harita: Map<String, Uri>, val dosyaSayisi: Int, val ornekAd: String?, val hata: String?
)

/** Klasördeki dosyaları tek sorguda okur; "40654.jpg" -> anahtar "40654". */
private suspend fun dizinOlustur(ctx: Context, klasor: Uri): DizinOkuma = withContext(Dispatchers.IO) {
    val sonuc = HashMap<String, Uri>()
    var dosyaSayisi = 0
    var ilkDosya: String? = null
    var ilkResim: String? = null
    var hata: String? = null
    try {
        val cocuklar = DocumentsContract.buildChildDocumentsUriUsingTree(klasor, DocumentsContract.getTreeDocumentId(klasor))
        val imlec = ctx.contentResolver.query(
            cocuklar,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ), null, null, null
        )
        if (imlec == null) hata = "klasör sorgulanamadı"
        imlec?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val ad = c.getString(1) ?: continue
                val mime = c.getString(2) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                dosyaSayisi++
                if (ilkDosya == null) ilkDosya = ad
                val nokta = ad.lastIndexOf('.')
                val uzanti = if (nokta >= 0) ad.substring(nokta + 1).lowercase() else ""
                if (!mime.startsWith("image/") && uzanti !in RESIM_UZANTILARI) continue
                if (ilkResim == null) ilkResim = ad
                val govde = (if (nokta > 0) ad.substring(0, nokta) else ad).trim()
                val anahtar = govde.toIntOrNull()?.toString() ?: govde   // "040654" -> "40654"
                sonuc.putIfAbsent(anahtar, DocumentsContract.buildDocumentUriUsingTree(klasor, id))
            }
        }
    } catch (e: Exception) {
        hata = e.message ?: e.javaClass.simpleName
    }
    DizinOkuma(sonuc, dosyaSayisi, ilkResim ?: ilkDosya, hata)
}

/**
 * Fotoğraf klasörünü telefonda bir kez sordurur ve saklar; sonraki açılışlarda aynı klasörü kullanır.
 * Klasör seçilmemişse (ya da erişim izni kaybolmuşsa) ilk açılışta seçim ekranını açar.
 */
@Composable
fun rememberFotoDizini(): FotoDizini {
    val ctx = LocalContext.current
    val tercih = remember { ctx.getSharedPreferences(TERCIH_DOSYASI, Context.MODE_PRIVATE) }
    var klasor by remember { mutableStateOf(erisilebilirKlasor(ctx, tercih.getString(TERCIH_KLASOR, null))) }
    var dizin by remember {
        mutableStateOf(if (FotoOnbellek.sonKlasor == klasor?.toString()) FotoOnbellek.sonDizin else emptyMap())
    }
    var okumaTanisi by remember { mutableStateOf("Klasör okunuyor…") }

    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            tercih.edit().putString(TERCIH_KLASOR, uri.toString()).apply()
            FotoOnbellek.temizle()
            dizin = emptyMap()
            klasor = uri
        }
    }

    // Klasör henüz tanımlı değilse ilk açılışta bir kez sor
    var sordu by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (klasor == null && !sordu) { sordu = true; secici.launch(null) }
    }

    // Klasördeki dosya listesini (yeniden) oku; sonradan eklenen resimler de görünür
    LaunchedEffect(klasor) {
        val k = klasor
        if (k == null) { dizin = emptyMap(); return@LaunchedEffect }
        val o = dizinOlustur(ctx, k)
        FotoOnbellek.sonKlasor = k.toString()
        FotoOnbellek.sonDizin = o.harita
        dizin = o.harita
        okumaTanisi = when {
            o.hata != null -> "Klasör okunamadı: ${o.hata}"
            o.dosyaSayisi == 0 -> "Seçilen klasörde dosya görünmüyor"
            o.harita.isEmpty() -> "Klasörde ${o.dosyaSayisi} dosya var ama resim yok (örnek: ${o.ornekAd})"
            else -> "Klasörde ${o.harita.size} resim var (örnek ad: ${o.ornekAd})"
        }
    }

    val tani = if (klasor == null) "Resim klasörü seçilmedi" else okumaTanisi
    return remember(dizin, klasor, tani) { FotoDizini(dizin, klasor != null, tani) { secici.launch(klasor) } }
}

/** Yuvarlak resim alanı: resim varsa alanın ortasına göre kırpılıp sığdırılır, yoksa boş kalır. */
@Composable
fun PersonelFoto(uri: Uri?, ana: Color, onClick: () -> Unit, boyut: Dp = 38.dp) {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(
        initialValue = uri?.let { FotoOnbellek.anlik(it, 160) }, key1 = uri
    ) {
        value = if (uri == null) null else FotoOnbellek.getir(ctx, uri, 160)
    }
    Box(
        Modifier.size(boyut).clip(CircleShape)
            .background(ana.copy(alpha = 0.15f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        bmp?.let {
            Image(
                it.asImageBitmap(), "Bilgi formu", Modifier.size(boyut),
                contentScale = ContentScale.Crop, alignment = Alignment.Center
            )
        }
    }
}
