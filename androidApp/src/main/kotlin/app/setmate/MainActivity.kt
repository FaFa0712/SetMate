package app.setmate

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.setmate.platform.AndroidPlatform
import app.setmate.platform.platform
import app.setmate.platform.platformReady

class MainActivity : ComponentActivity() {
    private val device: AndroidPlatform get() = platform as AndroidPlatform

    override fun onCreate(savedInstanceState: Bundle?) {
        if (!platformReady) platform = AndroidPlatform(applicationContext)
        device.activity = this
        if (savedInstanceState == null) device.handleIntent(intent)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { App() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        device.handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        device.activity = this
        device.resumed()
    }

    override fun onPause() {
        device.paused()
        super.onPause()
    }

    override fun onDestroy() {
        if (device.activity === this) device.activity = null
        super.onDestroy()
    }
}
