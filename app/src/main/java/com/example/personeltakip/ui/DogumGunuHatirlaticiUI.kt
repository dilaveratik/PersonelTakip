package com.example.personeltakip.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.personeltakip.data.supabase
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.ui.unit.dp
import java.util.TimeZone
import androidx.compose.foundation.layout.padding
import io.github.jan.supabase.postgrest.postgrest
import android.app.TimePickerDialog

private const val BIRTHDAY_CHANNEL = "personel_dogum_gunleri"
private const val BIRTHDAY_PREFS = "dogum_gunu_bildirim_ayarlari"
private const val BIRTHDAY_ALARM_ID = 40654
private const val BIRTHDAY_HOUR = 9      // saat (0-23)
private const val BIRTHDAY_MINUTE = 30    // dakika (0-59)

/** HomeScreen içinde çağırınca izin isteğini, ilk açılış kontrolünü ve ayar kartını gösterir. */
@Composable
fun DogumGunuBildirimAyari(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(BIRTHDAY_PREFS, Context.MODE_PRIVATE) }
    var acik by remember { mutableStateOf(prefs.getBoolean("aktif", false)) }
    var mesaj by remember { mutableStateOf("") }
    var saat by remember { mutableStateOf(prefs.getInt("saat", BIRTHDAY_HOUR)) }
    var dakika by remember { mutableStateOf(prefs.getInt("dakika", BIRTHDAY_MINUTE)) }
    val exactAlarmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
            prefs.edit().putBoolean("aktif", true).apply()
            acik = true
            BirthdayNotifications.schedule(context)
            scope.launch { mesaj = BirthdayNotifications.checkToday(context, force = false) }
        } else {
            acik = false
            mesaj = "Günlük hatırlatıcı için Alarmlar ve hatırlatıcılar izni gerekli."
        }
    }

    fun enableAfterNotificationPermission() {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            exactAlarmLauncher.launch(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:${context.packageName}"))
            )
            return
        }
        prefs.edit().putBoolean("aktif", true).apply()
        acik = true
        BirthdayNotifications.schedule(context)
        scope.launch { mesaj = BirthdayNotifications.checkToday(context, force = false) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted || Build.VERSION.SDK_INT < 33) enableAfterNotificationPermission()
        else { acik = false; mesaj = "Bildirim izni verilmedi. Telefon ayarlarından açabilirsiniz." }
    }

    fun turnOn() {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else enableAfterNotificationPermission()
    }

    // Home ekranı ilk kez açıldığında izin akışını başlat; sonrasında günlük kontrolü yap.
    LaunchedEffect(Unit) {
        if (!prefs.getBoolean("ilk_acilis_islendi", false)) {
            prefs.edit().putBoolean("ilk_acilis_islendi", true).apply()
            if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else enableAfterNotificationPermission()
        } else if (acik) {
            BirthdayNotifications.schedule(context)
            mesaj = BirthdayNotifications.checkToday(context, force = false)
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Doğum günü bildirimleri", style = MaterialTheme.typography.titleSmall)
                    Text(if (acik) "Açık · Her gün %02d.%02d ve uygulama açılışında kontrol".format(saat, dakika) else "Kapalı")   // <- bu satır

                }
                Switch(checked = acik, onCheckedChange = { yeni ->
                    if (yeni) turnOn() else {
                        prefs.edit().putBoolean("aktif", false).apply()
                        BirthdayNotifications.cancel(context)
                        acik = false
                        mesaj = "Doğum günü bildirimleri kapatıldı."
                    }
                })
            }
            Button(onClick = {
                turnOn()
                if (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED
                ) scope.launch { mesaj = BirthdayNotifications.checkToday(context, force = true) }
            }) { Text("Bugün için şimdi kontrol et") }
            if (mesaj.isNotBlank()) Text(prefs.getString("son_alarm", "Alarm henüz çalışmadı") ?: "", style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                TimePickerDialog(context, { _, h, m ->
                    prefs.edit().putInt("saat", h).putInt("dakika", m).apply()
                    saat = h; dakika = m
                    if (acik) {
                        BirthdayNotifications.schedule(context)
                        mesaj = "Alarm %02d.%02d için kuruldu.".format(h, m)
                    } else {
                        mesaj = "Saat %02d.%02d olarak kaydedildi. Bildirimleri açınca geçerli olur.".format(h, m)
                    }
                }, saat, dakika, true).show()
            }) { Text("Saati değiştir") }
        }
    }
}

private object BirthdayNotifications {

    fun schedule(context: Context) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarms.canScheduleExactAlarms()) return
        val pending = pendingIntent(context)
        val ayar = context.getSharedPreferences(BIRTHDAY_PREFS, Context.MODE_PRIVATE)
        val saat = ayar.getInt("saat", BIRTHDAY_HOUR)
        val dakika = ayar.getInt("dakika", BIRTHDAY_MINUTE)
        val tz = TimeZone.getTimeZone("Europe/Istanbul")
        val now = System.currentTimeMillis()
        val next = Calendar.getInstance(tz).apply {
            set(Calendar.HOUR_OF_DAY, saat); set(Calendar.MINUTE, dakika)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending)
    }

    fun cancel(context: Context) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context) = PendingIntent.getBroadcast(
        context, BIRTHDAY_ALARM_ID, Intent(context, DogumGunuAlarmReceiverUI::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    suspend fun checkToday(context: Context, force: Boolean): String = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(BIRTHDAY_PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("aktif", false)) return@withContext "Bildirimler kapalı."
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (!force && prefs.getString("son_kontrol_gunu", null) == dayKey) return@withContext "Bugünün kontrolü zaten yapıldı."
        try {
            val names = supabase.postgrest.rpc("bugun_dogum_gunu")
                .decodeList<BirthdayPerson>()
                .map { "${it.adi} ${it.soyadi}".trim() }

            prefs.edit().putString("son_kontrol_gunu", dayKey).apply()
            if (names.isEmpty()) return@withContext "Bugün doğum günü olan personel bulunamadı."
            showNotification(context, names)
            "Bugün doğum günü olan personel: ${names.joinToString(", ")}"
        } catch (e: Exception) {
            "Doğum günleri kontrol edilemedi: ${e.message ?: "bağlantıyı kontrol edin"}"
        } catch (e: Exception) {
            "Doğum günleri kontrol edilemedi: ${e.message ?: "bağlantıyı kontrol edin"}"
        }
    }

    private fun showNotification(context: Context, names: List<String>) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                BIRTHDAY_CHANNEL, "Personel doğum günleri", NotificationManager.IMPORTANCE_HIGH
            )
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(context, BIRTHDAY_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Bugün doğum günü 🎂")
            .setContentText(names.joinToString(", "))
            .setStyle(NotificationCompat.BigTextStyle().bigText("Bugün doğum günü olan personel: ${names.joinToString(", ")}"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(BIRTHDAY_ALARM_ID, notification)
    }
}

@Serializable
private data class BirthdayPerson(
    val adi: String = "",
    val soyadi: String = "",
    @SerialName("dogum_tarihi") val dogumTarihi: String? = null
)

class DogumGunuAlarmReceiverUI : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val result = goAsync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
            try {
                val sonuc = try { BirthdayNotifications.checkToday(context, force = true) }
                catch (e: Exception) { "HATA: ${e.message}" }
                context.getSharedPreferences(BIRTHDAY_PREFS, Context.MODE_PRIVATE).edit()
                    .putString("son_alarm", "${SimpleDateFormat("dd.MM HH:mm:ss", Locale.US).format(Date())} → $sonuc")
                    .apply()
            } finally {
                BirthdayNotifications.schedule(context)
                result.finish()
            }
        }
    }
}

class DogumGunuCihazReceiverUI : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        BirthdayNotifications.schedule(context)
    }
}