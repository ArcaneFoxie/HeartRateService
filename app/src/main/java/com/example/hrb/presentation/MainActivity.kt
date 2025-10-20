/* While this template provides a good starting point for using Wear Compose, you can always
 * take a look at https://github.com/android/wear-os-samples/tree/main/ComposeStarter to find the
 * most up to date changes to the libraries and their usages.
 */

package com.example.hrb.presentation

import android.Manifest
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.OutlinedButton
import androidx.wear.compose.material.ScalingLazyColumn
import androidx.wear.compose.material.items
import androidx.wear.tooling.preview.devices.WearDevices
import com.example.hrb.R
import com.example.hrb.presentation.theme.HRBTheme
import com.example.hrb.sensor.HeartRateService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()

        super.onCreate(savedInstanceState)

        setTheme(android.R.style.Theme_DeviceDefault)

        setContent { WearApp() }
    }
}

@Composable
fun WearApp() {
    HRBTheme {
        val context = LocalContext.current
        var hasSensorsPermission by remember { mutableStateOf(false) }
        var serverUrl by remember { mutableStateOf("") }

        val requestPermission = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted -> hasSensorsPermission = granted }

        LaunchedEffect(Unit) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BODY_SENSORS
            ) == PackageManager.PERMISSION_GRANTED
            hasSensorsPermission = granted
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colors.background),
            contentAlignment = Alignment.Center
        ) {
            TimeText()
            Controls(
                hasSensorsPermission = hasSensorsPermission,
                onRequestPermission = {
                    requestPermission.launch(Manifest.permission.BODY_SENSORS)
                },
                onStart = { url ->
                    context.getSharedPreferences("hrb_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putString("server_url", url)
                        .apply()
                    val intent = Intent(context, HeartRateService::class.java)
                    if (Build.VERSION.SDK_INT >= 26) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                },
                onStop = {
                    val intent = Intent(context, HeartRateService::class.java)
                    context.stopService(intent)
                }
            )
        }
    }
}

@Composable
fun Controls(
    hasSensorsPermission: Boolean,
    onRequestPermission: () -> Unit,
    onStart: (String) -> Unit,
    onStop: () -> Unit
) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("hrb_prefs", ComponentActivity.MODE_PRIVATE)
    var url by remember { mutableStateOf(prefs.getString("server_url", HeartRateService.DEFAULT_SERVER_URL) ?: HeartRateService.DEFAULT_SERVER_URL) }

    ScalingLazyColumn(modifier = Modifier.fillMaxSize()) {
        item { Text(modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colors.primary, text = "Heart Rate Uploader") }
        item {
            Text(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colors.onBackground,
                text = if (hasSensorsPermission) "Sensors permission granted" else "Sensors permission needed"
            )
        }
        item {
            if (!hasSensorsPermission) {
                Button(onClick = onRequestPermission) { Text("Grant permission") }
            }
        }
        item { OutlinedButton(onClick = { onStart(url) }, enabled = hasSensorsPermission) { Text("Start") } }
        item {
            OutlinedButton(onClick = onStop) { Text("Stop") }
        }
    }
}

@Preview(device = WearDevices.SMALL_ROUND, showSystemUi = true)
@Composable
fun DefaultPreview() { WearApp() }