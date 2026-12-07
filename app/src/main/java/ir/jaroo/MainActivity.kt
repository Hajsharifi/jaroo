package ir.jaroo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.ui.lock.PinGate
import ir.jaroo.ui.nav.JarooNavHost
import ir.jaroo.ui.onboarding.OnboardingScreen
import ir.jaroo.ui.theme.JarooTheme
import ir.jaroo.util.hasAllFilesAccess
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val accessGranted = mutableStateOf(false)
    private val initialRoute = mutableStateOf<String?>(null)

    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* the scan still works without notifications */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        accessGranted.value = hasAllFilesAccess()
        initialRoute.value = intent?.getStringExtra(EXTRA_ROUTE)
        askForNotificationPermission()

        setContent {
            val settings = remember { SettingsRepository(applicationContext) }
            var themeMode by remember { mutableIntStateOf(0) }
            val systemDark = isSystemInDarkTheme()

            LaunchedEffect(Unit) {
                runCatching { settings.themeMode.collect { themeMode = it } }
            }

            JarooTheme(
                darkTheme = when (themeMode) {
                    1 -> false
                    2 -> true
                    else -> systemDark
                }
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                  PinGate {
                    val hasAccess by accessGranted
                    var firstRunDone by remember { mutableStateOf<Boolean?>(null) }
                    val scope = rememberCoroutineScope()
                    val openSettings = rememberLauncherForActivityResult(
                        ActivityResultContracts.StartActivityForResult()
                    ) {
                        // onResume refreshes the real state right after returning.
                        accessGranted.value = hasAllFilesAccess()
                    }

                    LaunchedEffect(Unit) {
                        firstRunDone = runCatching { settings.firstRunComplete.first() }
                            .getOrDefault(true)
                    }

                    when {
                        firstRunDone == null -> Unit
                        firstRunDone == false -> OnboardingScreen(
                            onDone = {
                                scope.launch {
                                    runCatching { settings.setFirstRunComplete(true) }
                                    firstRunDone = true
                                }
                            }
                        )
                        !hasAccess -> RequestAllFilesAccessScreen(
                            onRequest = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION
                                    )
                                    intent.data = Uri.parse("package:$packageName")
                                    runCatching { openSettings.launch(intent) }
                                        .onFailure {
                                            openSettings.launch(
                                                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                                            )
                                        }
                                }
                            },
                            onRecheck = { accessGranted.value = hasAllFilesAccess() }
                        )
                        else -> JarooNavHost(
                            initialRoute = initialRoute.value,
                            onInitialRouteConsumed = { initialRoute.value = null }
                        )
                    }
                  }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        initialRoute.value = intent.getStringExtra(EXTRA_ROUTE)
    }

    override fun onResume() {
        super.onResume()
        accessGranted.value = hasAllFilesAccess()
    }

    companion object {
        const val EXTRA_ROUTE = "ir.jaroo.extra.ROUTE"
    }

    private fun askForNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private val permissionReasons = listOf(
    "📂" to "اسکن کامل حافظه — پیدا کردن فایل‌های تکراری، بزرگ و قدیمی",
    "🧹" to "مدیریت فایل‌ها — انتقال به سبد و بازگردانی",
    "🔒" to "هیچ فایلی خوانده‌شده جایی فرستاده نمی‌شود؛ همه‌چیز روی همین گوشی می‌ماند"
)

@Composable
fun RequestAllFilesAccessScreen(onRequest: () -> Unit, onRecheck: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text("📂", fontSize = 44.sp)
        }

        Spacer(Modifier.height(24.dp))

        Text(
            "برای اسکن به دسترسی فایل‌ها نیاز است",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "اندروید برای دیدن همهٔ فایل‌ها مجوز جداگانه می‌خواهد. جارو نام، حجم و تاریخ " +
                "فایل‌ها را می‌خواند و برای تشخیص تکراری، بندانگشتی و جست‌وجو بخشی از " +
                "محتوا را روی همین گوشی پردازش می‌کند؛ هیچ‌چیز آپلود نمی‌شود.",
            fontSize = 14.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                permissionReasons.forEach { (emoji, text) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(emoji, fontSize = 18.sp)
                        Spacer(Modifier.size(10.dp))
                        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
            Text("باز کردن تنظیمات مجوز", fontSize = 15.sp)
        }
        TextButton(onClick = onRecheck) {
            Text("مجوز را دادم — بررسی دوباره", fontSize = 13.sp)
        }
    }
}
