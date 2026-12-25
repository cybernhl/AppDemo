package org.connectbot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import idv.neo.communication.SshEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.connectbot.data.entity.Host
import org.connectbot.data.repository.HostRepository
import org.connectbot.service.BridgeConnectionState
import org.connectbot.service.PromptRequest
import org.connectbot.service.TerminalManager
import org.connectbot.terminal.ui.Terminal
import org.connectbot.terminal.ui.TerminalEmulator
import org.connectbot.terminal.ui.TerminalEmulatorFactory
import org.connectbot.transport.Transport

/**
 * Demo 宿主殼入口（Desktop）：只開視窗掛 shared 的 App()，不放業務邏輯。
 *
 * CONNECTBOT_TERMINAL_SMOKE=1 時改掛 shared 的真終端機元件做 Xvfb
 * smoke：預載 ANSI 彩色內容、鍵盤輸入 echo 回畫面並印 marker 到
 * stdout 供 CI grep（鍵盤 echo 檢查）。
 * CONNECTBOT_CONNECT_SMOKE=1 時走真連線路徑（TerminalManager →
 * 預設 russh 引擎 → adapter → prompt 回應）連 CI 內的 sshd，
 * 連上並 echo 成功印 CONNECT-SMOKE-OK marker。一般啟動不受影響。
 */
fun main() {
    // Desktop 開箱真連線：顯式指定 russh 引擎（shared 預設亦為
    // RUSSH，FAKE 只作 demo/測試明確選）。
    Transport.sshEngine = SshEngine.RUSSH
    application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "ConnectBot",
    ) {
        if (System.getenv("CONNECTBOT_CONNECT_SMOKE") == "1") {
            ConnectSmokeScreen()
        } else if (System.getenv("CONNECTBOT_TERMINAL_SMOKE") == "1") {
            TerminalSmokeScreen()
        } else {
            App()
        }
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


/** Xvfb 真連線 smoke：與使用者路徑相同（manager/adapter/prompt），
 *  只是 prompt 由程式自動回應、結果印 marker 供 CI grep。 */
@Composable
private fun ConnectSmokeScreen() {
    val port = System.getenv("CONNECTBOT_CONNECT_SMOKE_PORT")?.toIntOrNull() ?: 2222
    val password = System.getenv("CONNECTBOT_CONNECT_SMOKE_PASSWORD") ?: "smoke-pass"
    val host = remember {
        Host(
            id = 1L, nickname = "connect-smoke", protocol = "ssh",
            username = "demo", hostname = "127.0.0.1", port = port,
        )
    }
    val manager = remember {
        Transport.savedPasswordProvider = { null }
        TerminalManager(object : HostRepository {
            override fun getAllHosts(): Flow<List<Host>> = flowOf(listOf(host))
            override fun getHostsSortedByName(): Flow<List<Host>> = flowOf(listOf(host))
            override fun getHostsSortedByColor(): Flow<List<Host>> = flowOf(listOf(host))
            override suspend fun getHostById(id: Long): Host? = host
            override fun observeSshHosts(): Flow<List<Host>> = flowOf(listOf(host))
            override suspend fun insertHost(host: Host): Long = host.id
            override suspend fun updateHost(host: Host) {}
            override suspend fun deleteHost(host: Host) {}
        })
    }
    val bridges by manager.bridgesFlow.collectAsState()
    val bridge = bridges.firstOrNull()

    LaunchedEffect(Unit) {
        println("CONNECT-SMOKE-ENGINE:" + Transport.sshEngine.name)
        System.out.flush()
        manager.openConnectionForHostId(host.id)
        launch {
            while (true) {
                val b = manager.bridgesFlow.value.firstOrNull()
                when (val prompt = b?.promptManager?.promptState?.value) {
                    is PromptRequest.HostKey -> {
                        println("CONNECT-SMOKE-HOSTKEY:" + prompt.fingerprintSha256)
                        System.out.flush()
                        b.promptManager.respondHostKey(true)
                    }
                    is PromptRequest.Password -> b.promptManager.respondPassword(password)
                    is PromptRequest.KeyboardInteractive ->
                        b.promptManager.respondKeyboardInteractive(prompt.prompts.map { password })
                    null -> delay(50)
                }
            }
        }
        launch {
            var sentEcho = false
            while (true) {
                val b = manager.bridgesFlow.value.firstOrNull()
                if (b != null) {
                    when (val state = b.connectionState.value) {
                        is BridgeConnectionState.Connected -> {
                            if (!sentEcho) {
                                sentEcho = true
                                println("CONNECT-SMOKE-CONNECTED")
                                System.out.flush()
                                b.terminalEmulator.sendKeyboardInput(
                                    "echo CONNECT-SMOKE-$((40+2))\n".encodeToByteArray()
                                )
                            }
                            if (b.recentOutput.value.contains("CONNECT-SMOKE-42")) {
                                println("CONNECT-SMOKE-OK")
                                System.out.flush()
                                return@launch
                            }
                        }
                        is BridgeConnectionState.Disconnected -> {
                            if (state.error != null) {
                                println("CONNECT-SMOKE-FAILED:" + state.error)
                                System.out.flush()
                                return@launch
                            }
                        }
                        is BridgeConnectionState.Connecting -> Unit
                    }
                }
                delay(100)
            }
        }
    }

    if (bridge != null) {
        Terminal(
            terminalEmulator = bridge.terminalEmulator,
            modifier = Modifier.fillMaxSize(),
            initialFontSize = 16.sp,
            keyboardEnabled = true,
        )
    } else {
        BasicText("connecting...")
    }
}
