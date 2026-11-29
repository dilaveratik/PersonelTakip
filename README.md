# Personel Takip – Android (Kotlin / Jetpack Compose / supabase-kt)

## 1) Supabase
`sql/01_rls_ve_view.sql` dosyasını SQL Editor'de çalıştırın (RLS kuralları, `v_personel_liste` görünümü, `kullanici_ayar` tablosu).
Giriş yapan kullanıcının görmesini istediğiniz `personel_turu` ve `istihdam` satırlarının `user_id` alanına,
Authentication > Users'taki kullanıcı UUID'sini yazın. Kayıt olan yeni kullanıcı, siz user_id atayana kadar boş liste görür.

## 2) Gradle (app/build.gradle.kts) – sürümleri güncel olanlarla değiştirin
plugins { id("org.jetbrains.kotlin.plugin.serialization") }   // Kotlin sürümünüzle aynı
android { defaultConfig { minSdk = 26 }  buildFeatures { buildConfig = true; compose = true } }
dependencies {
    implementation(platform("io.github.jan-tennert.supabase:bom:3.1.4"))
    implementation("io.github.jan-tennert.supabase:postgrest-kt")
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.ktor:ktor-client-android:3.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    implementation("androidx.navigation:navigation-compose:2.8.9")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.documentfile:documentfile:1.0.1")
}
BuildConfig.SUPABASE_URL / SUPABASE_KEY alanlarını local.properties'ten besleyin (mevcut projenizdeki gibi).

## 3) Manifest
<uses-permission android:name="android.permission.INTERNET" />

## 4) Dosyalar
kotlin/MainActivity.kt, kotlin/data/*, kotlin/ui/* dosyalarını `com.example.personeltakip` paketine kopyalayın
(paket adınız farklıysa `package` ve `import com.example.personeltakip...` satırlarını değiştirin).
