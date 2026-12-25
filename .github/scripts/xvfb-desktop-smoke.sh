#!/usr/bin/env bash
# Desktop Xvfb 啟動 smoke：在虛擬 X server 下跑 desktopApp 真終端機
# smoke 模式（CONNECTBOT_TERMINAL_SMOKE=1，shared 0.0.R）：確認視窗
# 能開、ANSI 終端機內容渲染、截圖供檢查，xdotool 打字經鍵盤路徑
# echo 回畫面並以 stdout marker 驗證輸入真的進了終端機。
# 真桌面差異（GPU/真鍵盤/IME 組字/焦點手感）不在此驗證範圍。
set -uo pipefail
mkdir -p xvfb-artifacts

export LIBGL_ALWAYS_SOFTWARE=1
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dskiko.renderApi=SOFTWARE"
export CONNECTBOT_TERMINAL_SMOKE=1

./gradlew :desktopApp:run --console=plain > xvfb-artifacts/desktop-run.log 2>&1 &
APP_PID=$!
cleanup() {
  kill "$APP_PID" 2>/dev/null || true
  pkill -f "org.connectbot.MainKt" 2>/dev/null || true
}
trap cleanup EXIT

# 等視窗出現（最多 180 秒，含 Gradle 冷啟動與依賴下載）。
WINDOW_ID=""
for i in $(seq 1 180); do
  if ! kill -0 "$APP_PID" 2>/dev/null; then
    echo "::error::desktopApp 程序提前結束（第 ${i} 秒）"
    tail -60 xvfb-artifacts/desktop-run.log || true
    exit 1
  fi
  WINDOW_ID=$(xdotool search --name "ConnectBot" 2>/dev/null | head -1 || true)
  [ -n "$WINDOW_ID" ] && break
  sleep 1
done
if [ -z "$WINDOW_ID" ]; then
  echo "::error::180 秒內未找到 ConnectBot 視窗（xdotool search 無結果）"
  xdotool search --name ".*" getwindowname %@ 2>/dev/null | head -20 || true
  tail -60 xvfb-artifacts/desktop-run.log || true
  exit 1
fi
echo "::notice::ConnectBot window id=$WINDOW_ID"
xdotool windowactivate --sync "$WINDOW_ID" || true
sleep 3

# 截圖 1：初始畫面。import（ImageMagick）優先，scrot 備援。
screenshot() {
  local out="$1"
  if command -v import >/dev/null 2>&1; then
    import -window root "$out" 2>/dev/null && return 0
  fi
  if command -v scrot >/dev/null 2>&1; then
    scrot "$out" 2>/dev/null && return 0
  fi
  return 1
}
if screenshot xvfb-artifacts/desktop-initial.png; then
  ls -l xvfb-artifacts/desktop-initial.png
else
  echo "::warning::截圖失敗（import/scrot 皆不可用），只驗視窗與程序存活"
fi

# 終端機鍵盤自動化：點視窗聚焦後打字，echo 應回畫面且 log 出現
# TERMINAL-SMOKE-BUFFER:echo-hello；再送方向鍵與 Enter 驗 escape 路徑。
xdotool mousemove 400 300 click 1 || true
sleep 1
xdotool type --delay 80 "echo-hello" || true
sleep 2
xdotool key Up Return || true
sleep 2
if ! grep -q "TERMINAL-SMOKE-BUFFER:echo-hello" xvfb-artifacts/desktop-run.log; then
  echo "::error::鍵盤輸入未進終端機（log 無 TERMINAL-SMOKE-BUFFER:echo-hello）"
  grep -a "TERMINAL-SMOKE" xvfb-artifacts/desktop-run.log | tail -5 || true
  exit 1
fi
echo "::notice::terminal keyboard echo OK"
grep -a "TERMINAL-SMOKE-BUFFER" xvfb-artifacts/desktop-run.log | tail -1

if screenshot xvfb-artifacts/desktop-after-keys.png; then
  ls -l xvfb-artifacts/desktop-after-keys.png
fi

# 截圖非空白檢查：檔案大小門檻（純色畫面 PNG 極小）。
for png in xvfb-artifacts/desktop-initial.png xvfb-artifacts/desktop-after-keys.png; do
  if [ -f "$png" ]; then
    size=$(stat -c%s "$png")
    echo "::notice::$png size=$size"
    if [ "$size" -lt 3000 ]; then
      echo "::error::$png 過小（${size} bytes），疑似空白/未渲染"
      exit 1
    fi
  fi
done
# 終端機截圖應含 ANSI 多色內容：相異顏色數門檻（純文字/空白畫面很低）。
if command -v identify >/dev/null 2>&1 && [ -f xvfb-artifacts/desktop-after-keys.png ]; then
  colors=$(identify -format "%k" xvfb-artifacts/desktop-after-keys.png 2>/dev/null || echo 0)
  echo "::notice::desktop-after-keys.png distinct colors=$colors"
  if [ "$colors" -lt 30 ]; then
    echo "::error::截圖相異顏色過少（$colors），疑似終端機 ANSI 內容未渲染"
    exit 1
  fi
fi

if ! kill -0 "$APP_PID" 2>/dev/null; then
  echo "::error::desktopApp 在鍵盤操作後結束（疑似崩潰）"
  tail -60 xvfb-artifacts/desktop-run.log || true
  exit 1
fi
if grep -qE "Exception in thread|FATAL|UnsatisfiedLinkError" xvfb-artifacts/desktop-run.log; then
  echo "::error::desktop-run.log 含崩潰跡象"
  grep -E "Exception in thread|FATAL|UnsatisfiedLinkError" -A 5 xvfb-artifacts/desktop-run.log | head -40
  exit 1
fi
# --- 真連線 smoke：Desktop UI 路徑連 CI sshd（預設 russh 引擎 +
# prompt 回應），marker CONNECT-SMOKE-OK 才算過。0.0.T 前 CI 只測
# 終端機 echo、沒測連線，使用者實測連不上卻 CI 全綠。
echo "== connect smoke: desktopApp -> sshd 127.0.0.1:2222 =="
CONNECT_LOG="xvfb-artifacts/connect-run.log"
CONNECTBOT_CONNECT_SMOKE=1 CONNECTBOT_CONNECT_SMOKE_PORT=2222 \
  CONNECTBOT_CONNECT_SMOKE_PASSWORD=smoke-pass \
  timeout 120 ./gradlew :desktopApp:run --console=plain > "$CONNECT_LOG" 2>&1 &
CONNECT_PID=$!
CONNECT_OK=0
for i in $(seq 1 55); do
  sleep 2
  if grep -q "CONNECT-SMOKE-OK" "$CONNECT_LOG" 2>/dev/null; then CONNECT_OK=1; break; fi
  if grep -q "CONNECT-SMOKE-FAILED" "$CONNECT_LOG" 2>/dev/null; then break; fi
  if ! kill -0 "$CONNECT_PID" 2>/dev/null; then break; fi
done
kill "$CONNECT_PID" 2>/dev/null || true
pkill -f "org.connectbot.MainKt" 2>/dev/null || true
grep -E "CONNECT-SMOKE-" "$CONNECT_LOG" || true
if [ "$CONNECT_OK" -ne 1 ]; then
  echo "::error::Desktop 真連線 smoke 失敗（缺 CONNECT-SMOKE-OK）"
  tail -60 "$CONNECT_LOG" || true
  exit 1
fi
echo "::notice::CONNECT-SMOKE-OK via Xvfb desktopApp"

echo "::notice::XVFB-DESKTOP-SMOKE-OK window=$WINDOW_ID"
