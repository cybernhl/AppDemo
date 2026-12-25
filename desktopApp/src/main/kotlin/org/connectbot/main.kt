package org.connectbot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import org.connectbot.terminal.ui.Terminal
import org.connectbot.terminal.ui.TerminalEmulator
import org.connectbot.terminal.ui.TerminalEmulatorFactory

/**
 * Demo 宿主殼入口（Desktop）：只開視窗掛 shared 的 App()，不放業務邏輯。
 *
 * CONNECTBOT_TERMINAL_SMOKE=1 時改掛 shared 的真終端機元件做 Xvfb
 * smoke：預載 ANSI 彩色內容、鍵盤輸入 echo 回畫面並印 marker 到
 * stdout 供 CI grep（鍵盤 echo 檢查）。一般啟動不受影響。
 */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "ConnectBot",
    ) {
        if (System.getenv("CONNECTBOT_TERMINAL_SMOKE") == "1") {
            TerminalSmokeScreen()
        } else {
            App()
        }
    }
}

@Composable
private fun TerminalSmokeScreen() {
    val emulator: TerminalEmulator = remember {
        lateinit var emu: TerminalEmulator
        val inputBuffer = StringBuilder()
        emu = TerminalEmulatorFactory.create(
            initialRows = 24,
            initialCols = 80,
            onKeyboardInput = { data ->
                val text = data.decodeToString()
                inputBuffer.append(text)
                println(
                    "TERMINAL-SMOKE-BUFFER:" + inputBuffer.toString()
                        .replace("\u001B", "<ESC>").replace("\r", "<CR>")
                )
                System.out.flush()
                // echo 回終端機（\r 轉 \r\n 換行，退格做擦除）
                val echoed = text
                    .replace("\r", "\r\n")
                    .replace("\u007F", "\b \b")
                val bytes = echoed.encodeToByteArray()
                emu.writeInput(bytes, 0, bytes.size)
            },
        )
        val banner = buildString {
            append("\u001B[1;32mDESKTOP-TERMINAL-SMOKE\u001B[0m ")
            append("\u001B[31mred\u001B[0m \u001B[33myellow\u001B[0m ")
            append("\u001B[38;5;196m256color\u001B[0m ")
            append("\u001B[48;2;30;80;160mtruecolor-bg\u001B[0m\r\n")
            append("ANSI rendering + cursor + scrollback (shared 0.0.R)\r\n")
            append("\u001B[36m$ \u001B[0m")
        }
        val bytes = banner.encodeToByteArray()
        emu.writeInput(bytes, 0, bytes.size)
        println("TERMINAL-SMOKE-READY")
        System.out.flush()
        emu
    }
    Terminal(
        terminalEmulator = emulator,
        modifier = Modifier.fillMaxSize(),
        initialFontSize = 16.sp,
        keyboardEnabled = true,
    )
}
