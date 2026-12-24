package com.rollinkxx.lumentv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.rollinkxx.lumentv.core.DeviceMode
import com.rollinkxx.lumentv.ui.navigation.LumenNavHost
import com.rollinkxx.lumentv.ui.theme.LumenAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isTv = DeviceMode.isTelevision(this)
        setContent {
            LumenAppTheme(isTv = isTv) {
                LumenNavHost(isTv = isTv)
            }
        }
    }
}
