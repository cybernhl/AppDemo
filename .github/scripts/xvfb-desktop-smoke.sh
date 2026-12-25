#!/usr/bin/env bash
# Desktop Xvfb 啟動 smoke：在虛擬 X server 下跑 desktopApp，
# 確認視窗能開、Compose 渲染不崩、截圖供檢查，xdotool 送基本鍵盤。
# 真桌面差異（GPU/真鍵盤/IME/焦點細節）不在此驗證範圍。
set -uo pipefail
mkdir -p xvfb-artifacts

export LIBGL_ALWAYS_SOFTWARE=1
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dskiko.renderApi=SOFTWARE"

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

# 基本鍵盤自動化：Tab 移動焦點、打字、Esc。只驗不崩，不驗輸入語意。
xdotool key Tab Tab || true
sleep 1
xdotool type --delay 50 "xvfb-smoke" || true
sleep 1
xdotool key Escape || true
sleep 2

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
echo "::notice::XVFB-DESKTOP-SMOKE-OK window=$WINDOW_ID"
