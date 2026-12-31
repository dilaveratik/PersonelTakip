package com.example.personeltakip

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.personeltakip.data.supabase
import com.example.personeltakip.ui.*
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Prefs.yukle(applicationContext)
        setContent { PersonelTheme { Surface(Modifier.fillMaxSize()) { App() } } }
    }
}

@Composable
fun App(vm: MainVm = viewModel()) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var baslangic by remember { mutableStateOf<String?>(null) }
    var cikisOnay by remember { mutableStateOf(false) }

    // Açılışta oturum kontrolü: "beni hatırla" kapalıysa oturum kapatılır
    LaunchedEffect(Unit) {
        supabase.auth.awaitInitialization()
        val oturumVar = supabase.auth.currentSessionOrNull() != null
        if (oturumVar && !Prefs.beniHatirla) supabase.auth.signOut()
        baslangic = if (oturumVar && Prefs.beniHatirla) "home" else "login"
    }
    val start = baslangic
    if (start == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val rota = nav.currentBackStackEntryAsState().value?.destination?.route
    fun uyar(m: String) = scope.launch { snackbar.showSnackbar(m) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (rota != null && rota != "login") AltBar(
                onAnaSayfa = {
                    nav.navigate("home") { popUpTo("home") { inclusive = false }; launchSingleTop = true }
                },
                onGorevler = {
                    val p = vm.seciliPersonel
                    if (p == null) uyar("Önce listeden bir personel seçin") else nav.navigate("gorev/${p.id}")
                },
                onPersonel = { vm.seciliPersonel?.let { nav.navigate("personel/${it.id}") } ?: uyar("Önce listeden bir personel seçin") },
                onBilgiFormu = {
                    val p = vm.seciliPersonel
                    if (p == null) uyar("Önce listeden bir personel seçin") else nav.navigate("pdf/${p.kurumSicilNo}")
                },
                onCikis = { cikisOnay = true }
            )
        }
    ) { pad ->
        NavHost(nav, startDestination = start, modifier = Modifier.padding(bottom = pad.calculateBottomPadding())) {
            composable("login") {
                LoginScreen(onGiris = {
                    nav.navigate("home") { popUpTo("login") { inclusive = true } }
                })
            }
            composable("home") {
                HomeScreen(
                    vm,
                    onGorevler = { nav.navigate("gorev/${it.id}") },
                    onBilgiFormu = { vm.seciliPersonel = it; nav.navigate("pdf/${it.kurumSicilNo}") },
                    onPersonel = { vm.seciliPersonel = it; nav.navigate("personel/${it.id}") }
                )
            }
            composable("personel/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                PersonelFormScreen(vm, it.arguments!!.getLong("id"), onBitti = { nav.popBackStack() })
            }
            composable(
                "gorev/{pid}",
                listOf(navArgument("pid") { type = NavType.LongType })
            ) {
                GorevScreen(vm, it.arguments!!.getLong("pid"),
                    onGeri = { nav.popBackStack() })
            }
            composable("pdf/{sicil}", listOf(navArgument("sicil") { type = NavType.IntType })) {
                PdfScreen(it.arguments!!.getInt("sicil"))
            }
        }
    }

    if (cikisOnay) AlertDialog(
        onDismissRequest = { cikisOnay = false },
        title = { Text("Çıkış yapılsın mı?") },
        confirmButton = {
            TextButton(onClick = {
                cikisOnay = false
                scope.launch {
                    supabase.auth.signOut(); vm.sifirla()
                    nav.navigate("login") { popUpTo(0) }
                }
            }) { Text("Çıkış") }
        },
        dismissButton = { TextButton({ cikisOnay = false }) { Text("Vazgeç") } }
    )
}
