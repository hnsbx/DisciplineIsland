"""自律岛 Windows 桌面版 · 入口。"""
from __future__ import annotations

import os
import sys

from PySide6.QtCore import Qt
from PySide6.QtGui import QIcon
from PySide6.QtWidgets import QApplication, QMenu, QSystemTrayIcon

from overlay import OverlayWindow
from settings_window import MainWindow
from store import Store
from usage_monitor import UsageMonitor


def _base_dir() -> str:
    if getattr(sys, "frozen", False):
        return getattr(sys, "_MEIPASS", os.path.dirname(sys.executable))
    return os.path.dirname(os.path.abspath(__file__))


def asset(name: str) -> str:
    return os.path.join(_base_dir(), "assets", name)


def main():
    QApplication.setHighDpiScaleFactorRoundingPolicy(Qt.HighDpiScaleFactorRoundingPolicy.PassThrough)
    app = QApplication(sys.argv)
    app.setApplicationName("自律岛")
    app.setOrganizationName("DisciplineIsland")
    app.setQuitOnLastWindowClosed(False)

    icon = QIcon(asset("icon.ico"))
    if icon.isNull():
        icon = QIcon(asset("icon.png"))
    app.setWindowIcon(icon)

    store = Store()
    overlay = OverlayWindow(store)
    monitor = UsageMonitor(store)
    win = MainWindow(store, overlay, monitor)

    # 托盘
    tray = QSystemTrayIcon(icon, app)
    tray.setToolTip("自律岛 · 悬浮自律助手")
    menu = QMenu()
    act_open = menu.addAction("打开自律岛")
    act_toggle = menu.addAction("显示 / 隐藏悬浮窗")
    menu.addSeparator()
    act_quit = menu.addAction("退出自律岛")
    tray.setContextMenu(menu)
    win.tray = tray

    def open_settings():
        win.showNormal()
        win.raise_()
        win.activateWindow()

    def toggle_overlay():
        want = not (bool(store.data.get("overlay_visible", True)) and overlay.isVisible())
        win.set_overlay_visible(want)

    def quit_app():
        monitor.stop()
        tray.hide()
        overlay.hide()
        app.quit()

    act_open.triggered.connect(open_settings)
    act_toggle.triggered.connect(toggle_overlay)
    act_quit.triggered.connect(quit_app)
    tray.activated.connect(lambda reason: open_settings() if reason == QSystemTrayIcon.Trigger else None)
    overlay.request_settings.connect(open_settings)
    tray.show()

    if store.data.get("overlay_visible", True):
        overlay.show()
    if "--minimized" not in sys.argv:
        win.show()

    sys.exit(app.exec())


if __name__ == "__main__":
    main()
