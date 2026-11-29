package com.example.personeltakip.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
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

@Composable
fun PdfScreen(sicil: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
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

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ klasorSec.launch(null) }) { Text("Klasörü seç / değiştir") }
            if (dosya != null) OutlinedButton({
                ctx.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(dosya.uri, "application/pdf"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
            }) { Text("Başka uygulamada aç") }
        }
        hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(8.dp))

        when {
            !yuklendi -> LinearProgressIndicator(Modifier.fillMaxWidth())
            klasor == null -> Text("Bilgi formu PDF'lerinin bulunduğu klasörü bir kez seçin; sonraki açılışlarda otomatik bulunur.")
            !klasorErisilebilir -> Text("Kayıtlı klasöre bu cihazdan erişilemiyor. Lütfen klasörü yeniden seçin.")
            dosya == null -> Text("$sicil.pdf bu klasörde bulunamadı.")
            else -> PdfGoruntule(dosya.uri)
        }
    }
}

@Composable
private fun PdfGoruntule(uri: Uri) {
    val ctx = LocalContext.current
    val mutex = remember { Mutex() }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var hata by remember { mutableStateOf<String?>(null) }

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
    val genislikPx = with(LocalDensity.current) { (ctx.resources.displayMetrics.widthPixels - 24.dp.toPx()).toInt() }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items((0 until r.pageCount).toList()) { sayfa ->
            val bmp by produceState<Bitmap?>(null, sayfa) {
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
