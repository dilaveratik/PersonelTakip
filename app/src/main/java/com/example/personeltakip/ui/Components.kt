package com.example.personeltakip.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

fun tr(d: String?): String =
    d?.take(10)?.takeIf { it.isNotBlank() }?.let {
        runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrDefault(it)
    } ?: "—"

/** Menüdeki tek satır: seçili olan vurgulu ve sağında onay işareti var */
@Composable
private fun MenuOge(yazi: String, secili: Boolean, onClick: () -> Unit) {
    val renk = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = {
            Text(
                yazi, fontSize = 14.sp,
                fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal,
                color = if (secili) renk.primary else renk.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        },
        trailingIcon = if (secili) {
            { Icon(Icons.Filled.Check, null, tint = renk.primary, modifier = Modifier.size(18.dp)) }
        } else null,
        onClick = onClick,
        modifier = Modifier
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (secili) renk.primary.copy(alpha = 0.12f) else Color.Transparent)
    )
}

/**
 * Ortak açılır seçim: anchor içinde kutuyu çizersiniz, ac() menüyü açar.
 * Menü kutuyla aynı genişlikte, yuvarlak köşeli, gölgeli ve uzunsa kaydırmalıdır.
 * hepsiYazisi verilirse ilk satır olur ve seçilince onSec(null) çağrılır.
 */
@Composable
fun <T> AcilirSecim(
    items: List<T>,
    secili: T?,
    text: (T) -> String,
    onSec: (T?) -> Unit,
    modifier: Modifier = Modifier,
    hepsiYazisi: String? = null,
    anchor: @Composable (ac: () -> Unit) -> Unit
) {
    var acik by remember { mutableStateOf(false) }
    var genislik by remember { mutableStateOf(0.dp) }
    val yogunluk = LocalDensity.current
    val renk = MaterialTheme.colorScheme
    Box(modifier.onSizeChanged { genislik = with(yogunluk) { it.width.toDp() } }) {
        anchor { acik = true }
        DropdownMenu(
            expanded = acik,
            onDismissRequest = { acik = false },
            modifier = Modifier.width(maxOf(genislik, 180.dp)).heightIn(max = 320.dp),
            shape = RoundedCornerShape(16.dp),
            containerColor = renk.surface,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, renk.outlineVariant)
        ) {
            if (hepsiYazisi != null) {
                MenuOge(hepsiYazisi, secili == null) { onSec(null); acik = false }
            }
            items.forEach {
                MenuOge(text(it), secili != null && it == secili) { onSec(it); acik = false }
            }
        }
    }
}

/** Etiketli açılır kutu. hepsi=true ise ilk satır "Hepsi" olur (onSelect(null)). */
@Composable
fun <T> Combo(
    label: String,
    items: List<T>,
    selected: T?,
    text: (T) -> String,
    onSelect: (T?) -> Unit,
    modifier: Modifier = Modifier,
    hepsi: Boolean = true
) {
    AcilirSecim(items, selected, text, onSelect, modifier, if (hepsi) "Hepsi" else null) { ac ->
        Box {
            OutlinedTextField(
                value = selected?.let(text) ?: if (hepsi) "Hepsi" else "",
                onValueChange = {}, readOnly = true, singleLine = true,
                label = { Text(label) },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Box(Modifier.matchParentSize().clickable { ac() })
        }
    }
}

/** Tarih alanı: değer "yyyy-MM-dd" ya da boş */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var goster by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = if (value.isBlank()) "" else tr(value),
            onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.DateRange, null) },
            modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clickable { goster = true })
    }
    if (goster) {
        val ilk = runCatching {
            LocalDate.parse(value.take(10)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        }.getOrNull()
        val state = rememberDatePickerState(initialSelectedDateMillis = ilk)
        DatePickerDialog(
            onDismissRequest = { goster = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    goster = false
                }) { Text("Tamam") }
            },
            dismissButton = {
                TextButton(onClick = { onChange(""); goster = false }) { Text("Temizle") }
            }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun AltItem(
    icon: ImageVector, etiket: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, etiket, tint = tint)
        Text(etiket, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/**
 * Sabit alt bar: [Ana Sayfa] [Yeni Görev] [ (+) yeşil ] [Bilgi Formu] [Çıkış]
 */
@Composable
fun AltBar(
    onAnaSayfa: () -> Unit,
    onYeniGorev: () -> Unit,
    onPersonel: () -> Unit,
    onBilgiFormu: () -> Unit,
    onCikis: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .shadow(8.dp)
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .height(72.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AltItem(Icons.Filled.Home, "Ana Sayfa", onAnaSayfa, Modifier.weight(1f))
        AltItem(Icons.AutoMirrored.Filled.Assignment, "Yeni Görev", onYeniGorev, Modifier.weight(1f))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(56.dp).background(Color(0xFF2E9E4F), CircleShape).clickable(onClick = onPersonel),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.PersonAdd, "Personel", tint = Color.White, modifier = Modifier.size(28.dp)) }
        }
        AltItem(Icons.Filled.Description, "Bilgi Formu", onBilgiFormu, Modifier.weight(1f))
        AltItem(
            Icons.Filled.PowerSettingsNew, "Çıkış", onCikis, Modifier.weight(1f),
            tint = MaterialTheme.colorScheme.error
        )
    }
}