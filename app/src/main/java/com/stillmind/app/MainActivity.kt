package com.stillmind.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.stillmind.app.ui.StillMindRoot
import com.stillmind.app.ui.theme.StillMindTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as StillMindApp).container
        setContent {
            StillMindTheme {
                StillMindRoot(container = container)
            }
        }
    }
}
