package com.example.personeltakip.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// Sayfalar ekran genişliğinin bu katı çözünürlükte çizilir; yakınlaştırınca bulanıklaşmasın
private const val RENDER_CARPANI = 2f
private const val EN_COK_ZOOM = 3f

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

    var klasor by remember { mutableStateOf<String?>(null) }
    var yuklendi by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try { klasor = Repo.pdfKlasoru() } catch (e: Exception) { hata = e.message }
        yuklendi = true
    }

    val klasorSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            scope.launch {
                try { Repo.pdfKlasoruKaydet(uri.toString()); klasor = uri.toString(); hata = null }
                catch (e: Exception) { hata = e.message }
            }
        }
    }

    // Klasördeki "<sicil>.pdf" dosyasını bul
    val dosya: DocumentFile? = remember(klasor, sicil) {
        klasor?.let { runCatching { DocumentFile.fromTreeUri(ctx, Uri.parse(it)) }.getOrNull() }
            ?.takeIf { it.canRead() }?.findFile("$sicil.pdf")
    }
    val klasorErisilebilir = remember(klasor) {
        klasor?.let { runCatching { DocumentFile.fromTreeUri(ctx, Uri.parse(it))?.canRead() == true }.getOrDefault(false) } == true
    }
    val bulunamadi = yuklendi && dosya == null

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UstIkon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", Modifier.weight(1f), true, geri)
            if (bulunamadi) {
                UstIkon(Icons.Filled.FolderOpen, "Klasörü seç / değiştir", Modifier.weight(1f), true) { klasorSec.launch(null) }
            } else {
                Spacer(Modifier.weight(1f)) // boyutlar sabit kalsın diye yer ayrılır
            }
            UstIkon(Icons.Filled.PictureAsPdf, "Başka uygulamada aç", Modifier.weight(1f), dosya != null) {
                dosya?.let {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(it.uri, "application/pdf"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                }
            }
        }
        hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(8.dp))

        when {
            !yuklendi -> LinearProgressIndicator(Modifier.fillMaxWidth())
            klasor == null -> Text("Bilgi formu PDF'lerinin bulunduğu klasörü bir kez seçin (üstteki klasör simgesi); sonraki açılışlarda otomatik bulunur.")
            !klasorErisilebilir -> Text("Kayıtlı klasöre bu cihazdan erişilemiyor. Üstteki klasör simgesiyle yeniden seçin.")
            dosya == null -> Text("$sicil.pdf bu klasörde bulunamadı. Başka bir klasör için üstteki klasör simgesine dokunun.")
            else -> PdfGoruntule(dosya.uri)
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
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var hata by remember { mutableStateOf<String?>(null) }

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

    DisposableEffect(uri) {
        var pfd: ParcelFileDescriptor? = null
        try {
            pfd = ctx.contentResolver.openFileDescriptor(uri, "r")
            renderer = PdfRenderer(pfd!!)
        } catch (e: Exception) { hata = e.message }
        onDispose { runCatching { renderer?.close() }; runCatching { pfd?.close() }; renderer = null }
    }

    hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    val r = renderer ?: return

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
                    val bmp by produceState<Bitmap?>(null, sayfa, genislikPx) {
                        value = withContext(Dispatchers.IO) {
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
                    }
                    bmp?.let {
                        Image(it.asImageBitmap(), "Sayfa ${sayfa + 1}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                    } ?: Box(Modifier.fillMaxWidth().height(200.dp)) { CircularProgressIndicator() }
                }
            }
        }
    }
}
