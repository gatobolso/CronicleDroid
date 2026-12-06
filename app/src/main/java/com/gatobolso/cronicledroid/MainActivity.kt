package com.gatobolso.cronicledroid

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.gatobolso.cronicledroid.data.CronicleRepository
import com.gatobolso.cronicledroid.data.SessionPreferences
import com.gatobolso.cronicledroid.ui.CronicleApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            val repository = remember {
                CronicleRepository(SessionPreferences(applicationContext))
            }
            CronicleApp(repository = repository)
        }
    }
}
