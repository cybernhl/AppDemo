package org.connectbot

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

/**
 * Demo 宿主殼入口（Desktop）：只開視窗掛 shared 的 App()，不放業務邏輯。
 * TODO(階段2): Desktop 輸入焦點行為與 Android 不同，ref 裡有修法可參考，
 * 接 russh 時一併把輸入細節（特殊鍵/中文/焦點切換）測細。
 */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "ConnectBot",
    ) {
        App()
    }
}
