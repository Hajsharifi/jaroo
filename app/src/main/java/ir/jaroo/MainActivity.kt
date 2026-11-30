package ir.jaroo

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ir.jaroo.ui.nav.JarooNavHost
import ir.jaroo.ui.theme.JarooTheme
import ir.jaroo.util.hasAllFilesAccess

class MainActivity : ComponentActivity() {

    private val requestAllFilesAccess = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // Result handled by hasAllFilesAccess check in UI
    }

    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* scan still works without notifications permission */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarooTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.background
                ) {
                    val hasAccess = remember { mutableStateOf(false) }
                    val shouldRequest = remember { mutableStateOf(false) }

                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                android.Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            requestNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                        val access = this@MainActivity.hasAllFilesAccess()
                        hasAccess.value = access
                        shouldRequest.value = !access && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    }

                    if (shouldRequest.value && !hasAccess.value) {
                        RequestAllFilesAccessScreen(onRequest = {
                            val intent = android.content.Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                            intent.data = android.net.Uri.parse("package:$packageName")
                            requestAllFilesAccess.launch(intent)
                        })
                    } else {
                        JarooNavHost()
                    }
                }
            }
        }
    }
}

@Composable
fun RequestAllFilesAccessScreen(onRequest: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "جارو نیاز به دسترسی کامل به فایل‌هاست",
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp)
        )
        Text(
            text = "برای اسکن و مدیریت حافظه، لطفاً مجوز «همهٔ فایل‌ها» را فعال کنید.",
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp)
        )
        Spacer(modifier = Modifier.size(24.dp))
        Button(onClick = onRequest, modifier = Modifier.padding(16.dp)) {
            Text(text = "باز کردن تنظیمات مجوز", fontSize = 16.sp)
        }
    }
}