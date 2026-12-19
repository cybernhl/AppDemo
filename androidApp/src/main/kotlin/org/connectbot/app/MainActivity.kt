package org.connectbot.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.connectbot.App
import org.connectbot.data.setAppContext

/**
 * Demo 宿主殼入口：只做宿主初始化並掛 shared 的 App()，
 * 實際 UI（HostList → Console → FakeTransport echo）全在 connectcmpbot_rust。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // shared 的 Room database builder 需要 application context。
        setAppContext(applicationContext)

        setContent {
            App()
        }
    }
}
