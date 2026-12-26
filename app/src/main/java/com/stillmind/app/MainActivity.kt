package com.stillmind.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.stillmind.app.ui.StillMindRoot
import com.stillmind.app.ui.theme.StillMindTheme
import com.stillmind.app.util.AppLocale
import com.stillmind.app.worker.NotificationChannels

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationChannels.ensure(AppLocale.wrap(this))
        val container = (application as StillMindApp).container
        setContent {
            StillMindTheme {
                StillMindRoot(container = container)
            }
        }
    }
}
