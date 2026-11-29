package com.example.personeltakip.ui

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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

fun tr(d: String?): String =
    d?.take(10)?.takeIf { it.isNotBlank() }?.let {
        runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrDefault(it)
    } ?: "—"

/** Açılır kutu. hepsi=true ise ilk satır "Hepsi" olur (onSelect(null)). */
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
    var acik by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = selected?.let(text) ?: if (hepsi) "Hepsi" else "",
            onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
            modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clickable { acik = true })
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            if (hepsi) DropdownMenuItem(text = { Text("Hepsi") }, onClick = { onSelect(null); acik = false })
            items.forEach {
                DropdownMenuItem(text = { Text(text(it)) }, onClick = { onSelect(it); acik = false })
            }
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
private fun AltItem(icon: ImageVector, etiket: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, etiket, tint = MaterialTheme.colorScheme.primary)
        Text(etiket, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/**
 * Sabit alt bar: [Ana Sayfa] [Yeni Görev] [ (+) yeşil ] [Bilgi Formu] [boş]
 */
@Composable
fun AltBar(
    onAnaSayfa: () -> Unit,
    onYeniGorev: () -> Unit,
    onPersonel: () -> Unit,
    onBilgiFormu: () -> Unit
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
        Spacer(Modifier.weight(1f)) // şimdilik boş
    }
}
