"""屏幕使用监控（Windows 前台窗口计时）+ 使用提醒检查。

每 2 秒看一次当前前台窗口属于哪个程序，累计每个应用的前台秒数；
累计先放在内存里，每 20 秒并进 store.usage_days 并落盘一次。
同时每秒检查「使用提醒」：今日额度（累计达标）或倒计时到点 → store 置 usage_alert_active，
悬浮窗随即变深红显示「时间到」。
"""
from __future__ import annotations

import ctypes
import os
import sys
import time
from ctypes import wintypes

from PySide6.QtCore import QObject, QTimer

from store import today_str

user32 = ctypes.windll.user32
kernel32 = ctypes.windll.kernel32
PROCESS_QUERY_LIMITED_INFORMATION = 0x1000

# 常见程序的中文/友好名称；不在表里的就用去掉 .exe 的程序名
APP_NAMES = {
    "chrome.exe": "Chrome",
    "msedge.exe": "Edge",
    "firefox.exe": "Firefox",
    "brave.exe": "Brave",
    "code.exe": "VS Code",
    "cursor.exe": "Cursor",
    "devenv.exe": "Visual Studio",
    "idea64.exe": "IntelliJ IDEA",
    "pycharm64.exe": "PyCharm",
    "wechat.exe": "微信",
    "weixin.exe": "微信",
    "qq.exe": "QQ",
    "dingtalk.exe": "钉钉",
    "feishu.exe": "飞书",
    "lark.exe": "飞书",
    "wemeetapp.exe": "腾讯会议",
    "winword.exe": "Word",
    "excel.exe": "Excel",
    "powerpnt.exe": "PowerPoint",
    "wps.exe": "WPS 文字",
    "wpp.exe": "WPS 演示",
    "et.exe": "WPS 表格",
    "notepad.exe": "记事本",
    "windowsterminal.exe": "终端",
    "powershell.exe": "PowerShell",
    "cmd.exe": "命令提示符",
    "telegram.exe": "Telegram",
    "discord.exe": "Discord",
    "spotify.exe": "Spotify",
    "obsidian.exe": "Obsidian",
    "notion.exe": "Notion",
    "steam.exe": "Steam",
    "douyin.exe": "抖音",
    "bilibili.exe": "哔哩哔哩",
    "potplayermini64.exe": "PotPlayer",
    "vlc.exe": "VLC",
    "everything.exe": "Everything",
    "snippingtool.exe": "截图工具",
    "calculatorapp.exe": "计算器",
    "music.ui.exe": "音乐",
    "video.ui.exe": "视频",
}

# 这些前台窗口不算「使用手机/电脑」：桌面外壳、搜索、锁屏等
SKIP_EXES = {
    "explorer.exe", "searchhost.exe", "searchapp.exe", "lockapp.exe",
    "shellexperiencehost.exe", "startmenuexperiencehost.exe",
    "applicationframehost.exe", "textinputhost.exe",
}


def _own_exe() -> str:
    try:
        return os.path.basename(sys.executable).lower()
    except Exception:
        return ""


class UsageMonitor(QObject):
    def __init__(self, store, parent=None):
        super().__init__(parent)
        self.store = store
        self._pending: dict[str, dict[str, float]] = {}
        self._own = _own_exe()
        self._last = time.time()
        self._last_flush = self._last
        self._timer = QTimer(self)
        self._timer.setInterval(1000)
        self._timer.timeout.connect(self._tick)
        self._timer.start()

    # ------------------------------------------------------------------ foreground
    def foreground_exe(self) -> str:
        try:
            hwnd = user32.GetForegroundWindow()
            if not hwnd:
                return ""
            pid = wintypes.DWORD(0)
            user32.GetWindowThreadProcessId(hwnd, ctypes.byref(pid))
            if not pid.value:
                return ""
            h = kernel32.OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, False, pid.value)
            if not h:
                return ""
            try:
                buf = ctypes.create_unicode_buffer(1024)
                size = wintypes.DWORD(1024)
                if kernel32.QueryFullProcessImageNameW(h, 0, buf, ctypes.byref(size)):
                    return os.path.basename(buf.value)
                return ""
            finally:
                kernel32.CloseHandle(h)
        except Exception:
            return ""

    def _friendly(self, exe: str) -> str:
        low = exe.lower()
        if low == self._own or low in SKIP_EXES:
            return ""
        # 开发时以 python 运行脚本：真正打包后自己的进程名是 DisciplineIsland.exe，已被跳过
        if low in ("python.exe", "pythonw.exe"):
            return ""
        if low in APP_NAMES:
            return APP_NAMES[low]
        stem = os.path.splitext(exe)[0]
        return stem[:1].upper() + stem[1:] if stem else ""

    # ------------------------------------------------------------------ timer
    def _tick(self):
        now = time.time()
        delta = max(0.0, min(now - self._last, 10.0))
        self._last = now
        exe = self.foreground_exe()
        name = self._friendly(exe) if exe else ""
        if name and delta > 0:
            day = today_str()
            slot = self._pending.setdefault(day, {})
            slot[name] = slot.get(name, 0.0) + delta
        # 使用提醒检查（每秒一次，开销很小）
        try:
            self.store.check_reminder(self.store.usage_today_seconds(self._pending))
        except Exception:
            pass
        if now - self._last_flush >= 20.0:
            self.flush()

    def flush(self):
        self._last_flush = time.time()
        if not self._pending:
            return
        out: dict[str, dict[str, int]] = {}
        for day, apps in self._pending.items():
            for app, val in list(apps.items()):
                whole = int(val)
                if whole > 0:
                    out.setdefault(day, {})[app] = whole
                    apps[app] = val - whole
        self._pending = {d: {a: v for a, v in apps.items() if v > 0.05} for d, apps in self._pending.items()}
        self._pending = {d: a for d, a in self._pending.items() if a}
        if out:
            try:
                self.store.usage_add_bulk(out)
            except Exception:
                pass

    # ------------------------------------------------------------------ read helpers (UI 用)
    def pending(self) -> dict:
        return self._pending

    def stop(self):
        try:
            self._timer.stop()
        except Exception:
            pass
        self.flush()
