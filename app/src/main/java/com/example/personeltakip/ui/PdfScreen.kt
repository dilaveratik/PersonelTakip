package com.example.personeltakip.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.example.personeltakip.data.Repo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// Sayfalar ekran genişliğinin bu katı çözünürlükte çizilir; yakınlaştırınca bulanıklaşmasın
private const val RENDER_CARPANI = 2f
private const val EN_COK_ZOOM = 3f

// Klasör adresi bellekte tutulur; her açılışta Repo'dan tekrar okunmaz
private var klasorOnbellek: String? = null

// Hızlı yol çalışmazsa klasör listelenir ve sonuç saklanır (klasör adresi -> dosya adı/uri)
private var dizinOnbellek: Pair<String, Map<String, Uri>>? = null

private sealed interface Sonuc {
    object Araniyor : Sonuc
    object Erisilemiyor : Sonuc
    object Yok : Sonuc
    class Var(val uri: Uri) : Sonuc
}

/**
 * Klasördeki dosyayı bulur. Önce klasörü listelemeden belge adresini doğrudan kurar (hızlı yol),
 * olmazsa klasörü bir kez listeleyip önbelleğe alır. Arka plan thread'inde çağrılmalıdır.
 */
private fun dosyaBul(ctx: Context, klasorUri: String, ad: String): Sonuc {
    val agac = Uri.parse(klasorUri)

    // 1) Hızlı yol (ExternalStorage gibi yol tabanlı sağlayıcılar)
    runCatching {
        val kokId = DocumentsContract.getTreeDocumentId(agac)
        val cocukId = if (kokId.endsWith(":") || kokId.endsWith("/")) kokId + ad else "$kokId/$ad"
        val hedef = DocumentsContract.buildDocumentUriUsingTree(agac, cocukId)
        val bulundu = ctx.contentResolver.query(
            hedef, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null
        )?.use { it.moveToFirst() } == true
        if (bulundu) return Sonuc.Var(hedef)
    }

    // 2) Yedek yol: önbellekte varsa onu kullan, yoksa klasörü listele
    dizinOnbellek?.takeIf { it.first == klasorUri }?.second?.get(ad)?.let { return Sonuc.Var(it) }

    val kok = runCatching { DocumentFile.fromTreeUri(ctx, agac) }.getOrNull()
    if (kok == null || !kok.canRead()) return Sonuc.Erisilemiyor

    val taze = kok.listFiles().mapNotNull { f -> f.name?.let { it to f.uri } }.toMap()
    dizinOnbellek = klasorUri to taze
    return taze[ad]?.let { Sonuc.Var(it) } ?: Sonuc.Yok
}

private suspend fun sayfaCiz(r: PdfRenderer, mutex: Mutex, sayfa: Int, genislikPx: Int): Bitmap? =
    withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                r.openPage(sayfa).use { p ->
                    val h = (genislikPx.toFloat() * p.height / p.width).toInt()
                    Bitmap.createBitmap(genislikPx, h, Bitmap.Config.ARGB_8888).also {
                        it.eraseColor(AColor.WHITE)
                        p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }.getOrNull()
        }
    }

/**
 * Üstte eşit (1/3) üç ikon: Geri | Klasör seç (yalnız PDF bulunamazsa) | Başka uygulamada aç.
 * Pdf iki parmakla büyütülüp küçültülür, çift dokunuşla 2,5x <-> 1x geçer.
 */
@Composable
fun PdfScreen(sicil: Int, onGeri: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val geriDagitici = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val geri: () -> Unit = onGeri ?: { geriDagitici?.onBackPressed() }

    var klasor by remember { mutableStateOf(klasorOnbellek) }
    var yuklendi by remember { mutableStateOf(klasorOnbellek != null) }
    var hata by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (klasorOnbellek == null) {
            try { klasorOnbellek = Repo.pdfKlasoru(); klasor = klasorOnbellek } catch (e: Exception) { hata = e.message }
            yuklendi = true
        }
    }

    val klasorSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            scope.launch {
                try {
                    Repo.pdfKlasoruKaydet(uri.toString())
                    klasorOnbellek = uri.toString()
                    dizinOnbellek = null
                    klasor = klasorOnbellek
                    hata = null
                } catch (e: Exception) { hata = e.message }
            }
        }
    }

    // "<sicil>.pdf" aranması arka planda yapılır; ana thread bloklanmaz
    val sonuc by produceState<Sonuc>(Sonuc.Araniyor, klasor, sicil) {
        value = Sonuc.Araniyor
        val k = klasor
        if (k != null) value = withContext(Dispatchers.IO) { dosyaBul(ctx, k, "$sicil.pdf") }
    }
    val dosyaUri = (sonuc as? Sonuc.Var)?.uri
    val bulunamadi = yuklendi && (klasor == null || sonuc is Sonuc.Yok || sonuc is Sonuc.Erisilemiyor)

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UstIkon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", Modifier.weight(1f), true, geri)
            if (bulunamadi) {
                UstIkon(Icons.Filled.FolderOpen, "Klasörü seç / değiştir", Modifier.weight(1f), true) { klasorSec.launch(null) }
            } else {
                Spacer(Modifier.weight(1f)) // boyutlar sabit kalsın diye yer ayrılır
            }
            UstIkon(Icons.Filled.PictureAsPdf, "Başka uygulamada aç", Modifier.weight(1f), dosyaUri != null) {
                dosyaUri?.let {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(it, "application/pdf"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                }
            }
        }
        hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(8.dp))

        when {
            !yuklendi -> LinearProgressIndicator(Modifier.fillMaxWidth())
            klasor == null -> Text("Bilgi formu PDF'lerinin bulunduğu klasörü bir kez seçin (üstteki klasör simgesi); sonraki açılışlarda otomatik bulunur.")
            sonuc is Sonuc.Araniyor -> LinearProgressIndicator(Modifier.fillMaxWidth())
            sonuc is Sonuc.Erisilemiyor -> Text("Kayıtlı klasöre bu cihazdan erişilemiyor. Üstteki klasör simgesiyle yeniden seçin.")
            sonuc is Sonuc.Yok -> Text("$sicil.pdf bu klasörde bulunamadı. Başka bir klasör için üstteki klasör simgesine dokunun.")
            dosyaUri != null -> PdfGoruntule(dosyaUri)
        }
    }
}

@Composable
private fun UstIkon(ikon: ImageVector, aciklama: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick, enabled = enabled,
        modifier = modifier.height(46.dp), shape = RoundedCornerShape(14.dp)
    ) { Icon(ikon, aciklama) }
}

@Composable
private fun PdfGoruntule(uri: Uri) {
    val ctx = LocalContext.current
    val yogunluk = LocalDensity.current
    val mutex = remember { Mutex() }
    var acik by remember(uri) { mutableStateOf<Pair<PdfRenderer, ParcelFileDescriptor>?>(null) }
    var hata by remember(uri) { mutableStateOf<String?>(null) }

    // Yakınlaştırma durumu
    var olcek by remember(uri) { mutableFloatStateOf(1f) }
    var hedefX by remember(uri) { mutableFloatStateOf(0f) }
    val yatayKaydirma = rememberScrollState()

    // Yakınlaşınca içerik genişler; yatay konumu parmakların bulunduğu noktada tut
    LaunchedEffect(yatayKaydirma) {
        snapshotFlow { yatayKaydirma.maxValue }.collect { enCok ->
            yatayKaydirma.scrollTo(if (olcek > 1f) hedefX.roundToInt().coerceIn(0, enCok) else 0)
        }
    }

    fun zoomUygula(yeni: Float, merkezX: Float) {
        val oran = yeni / olcek
        hedefX = ((yatayKaydirma.value + merkezX) * oran - merkezX).coerceAtLeast(0f)
        olcek = yeni
    }

    // PdfRenderer arka planda açılır (ana thread'i bloklamaz)
    LaunchedEffect(uri) {
        val sonuc = withContext(Dispatchers.IO) {
            runCatching {
                val pfd = ctx.contentResolver.openFileDescriptor(uri, "r")!!
                try { PdfRenderer(pfd) to pfd } catch (e: Exception) { runCatching { pfd.close() }; throw e }
            }
        }
        sonuc.onSuccess { acik = it }.onFailure { hata = it.message }
    }

    DisposableEffect(uri) {
        onDispose {
            val a = acik
            if (a != null) {
                // Sürmekte olan çizim bitince kapat
                CoroutineScope(Dispatchers.IO).launch {
                    mutex.withLock { runCatching { a.first.close() }; runCatching { a.second.close() } }
                }
            }
        }
    }

    hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    val r = acik?.first
    if (r == null) {
        if (hata == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        // maxWidth, iç Box'ta doğrudan çağrılamaz; burada değişkene alıyoruz
        val gorunumGenislik = maxWidth
        val genislikPx = (with(yogunluk) { gorunumGenislik.toPx() } * RENDER_CARPANI).toInt()

        Box(
            Modifier.fillMaxSize()
                // İki parmakla büyüt/küçült (tek parmak kaydırmayı bozmaz)
                .pointerInput(uri) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        do {
                            val olay = awaitPointerEvent(PointerEventPass.Initial)
                            if (olay.changes.count { it.pressed } >= 2) {
                                val z = olay.calculateZoom()
                                val merkez = olay.calculateCentroid(useCurrent = true)
                                if (z != 1f && merkez.isSpecified) {
                                    zoomUygula((olcek * z).coerceIn(1f, EN_COK_ZOOM), merkez.x)
                                }
                                olay.changes.forEach { it.consume() }
                            }
                        } while (olay.changes.any { it.pressed })
                    }
                }
                // Çift dokunuş: 1x <-> 2,5x
                .pointerInput(uri) {
                    detectTapGestures(onDoubleTap = { p ->
                        if (olcek > 1f) zoomUygula(1f, p.x) else zoomUygula(2.5f, p.x)
                    })
                }
                .horizontalScroll(yatayKaydirma)
        ) {
            LazyColumn(
                Modifier.width(gorunumGenislik * olcek).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items((0 until r.pageCount).toList()) { sayfa ->
                    // Önce düşük çözünürlük (hızlı), sonra tam çözünürlük
                    val bmp by produceState<Bitmap?>(null, r, sayfa, genislikPx) {
                        value = sayfaCiz(r, mutex, sayfa, genislikPx / 2)
                        value = sayfaCiz(r, mutex, sayfa, genislikPx) ?: value
                    }
                    bmp?.let {
                        Image(it.asImageBitmap(), "Sayfa ${sayfa + 1}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                    } ?: Box(Modifier.fillMaxWidth().aspectRatio(1f / 1.414f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}