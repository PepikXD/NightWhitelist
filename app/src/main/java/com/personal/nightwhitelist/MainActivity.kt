package com.personal.nightwhitelist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.personal.nightwhitelist.ui.NightWhitelistScreen
import com.personal.nightwhitelist.ui.theme.NightWhitelistTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NightWhitelistTheme {
                NightWhitelistScreen()
            }
        }
    }
}
