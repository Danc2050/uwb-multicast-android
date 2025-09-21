package com.equinox.uwb

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.RANGING
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.equinox.uwb.ui.theme.UwbTheme

class MainActivity : ComponentActivity() {
    var uwbService: UwbForegroundService? = null
    private var serviceBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as UwbForegroundService.UwbServiceBinder
            uwbService = binder.getService()
            serviceBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            uwbService = null
            serviceBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        val permissions = arrayOf(RANGING, POST_NOTIFICATIONS)

        if (permissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            launchApp()
        } else {
            registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
                if (permissions.all { result[it] == true }) {
                    launchApp()
                } else {
                    Toast.makeText(this, "Permission denied", Toast.LENGTH_LONG).show()
                    finish()
                }
            }.launch(permissions)
        }
    }

    override fun onStart() {
        super.onStart()
        if (serviceBound) {
            val intent = Intent(this, UwbForegroundService::class.java)
            bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        }
    }

    override fun onStop() {
        super.onStop()
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
    }

    private fun launchApp() {
        setContent {
            UwbTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                        UwbApp()
                    }
                }
            }
        }
    }

    fun startForegroundService() {
        val intent = Intent(this, UwbForegroundService::class.java).apply {
            action = UwbForegroundService.ACTION_START_RANGING
        }
        startForegroundService(intent)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        serviceBound = true
    }

    fun stopForegroundService() {
        val intent = Intent(this, UwbForegroundService::class.java).apply {
            action = UwbForegroundService.ACTION_STOP_RANGING
        }
        startService(intent)
    }
}

@Composable
fun UwbApp() {
    val context = LocalContext.current
    val activity = context as MainActivity
    val uwbService by remember { mutableStateOf(activity.uwbService) }
    val isServiceRunning = remember { mutableStateOf(false) }

    // Observe service state
    LaunchedEffect(Unit) {
        // This will be updated when the service is bound
    }

    if (uwbService != null) {
        EstimateUwbLocationWithService(uwbService!!)
    } else {
        ServiceControlPanel(
            onStartService = {
                activity.startForegroundService()
                isServiceRunning.value = true
            },
            onStopService = {
                activity.stopForegroundService()
                isServiceRunning.value = false
            },
            isRunning = isServiceRunning.value
        )
    }
}

