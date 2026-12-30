package com.moyun.duilian

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.moyun.duilian.ui.AppRoot
import com.moyun.duilian.ui.theme.MoyunTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MoyunTheme {
                AppRoot()
            }
        }
    }
}
