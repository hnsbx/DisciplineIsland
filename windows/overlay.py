"""桌面悬浮窗：置顶透明窗口、拖动/缩放/双击折叠、右上角小把手（长按锁定）、右键菜单。"""
from __future__ import annotations

import datetime as dt

from PySide6.QtCore import QPoint, QPointF, QRect, QRectF, QTimer, Qt, Signal
from PySide6.QtGui import (QAction, QColor, QCursor, QFont, QFontMetricsF, QGuiApplication,
                           QPainter, QPainterPath, QPen, QPolygonF)
from PySide6.QtWidgets import QApplication, QLabel, QMenu, QWidget

from render import island_radius, paint_island, qc
from store import FORM_MINS, FORM_SIZES, FORMS, Store

HANDLE_R = 9.0        # 小把手半径（px）
HANDLE_HIT = 15.0     # 触摸热区
GRIP = 22.0           # 右下角缩放热区


class OverlayWindow(QWidget):
    request_settings = Signal()

    def __init__(self, store: Store):
        super().__init__(None, Qt.FramelessWindowHint | Qt.WindowStaysOnTopHint | Qt.Tool)
        self.store = store
        self.setAttribute(Qt.WA_TranslucentBackground, True)
        self.setAttribute(Qt.WA_ShowWithoutActivating, True)
        self.setMouseTracking(True)
        self.setWindowTitle("自律岛")

        self._drag = None              # ("move", offset) / ("resize", startQPoint, startRect)
        self._handle_down = False
        self._hover_handle = False
        self._toast: QLabel | None = None
        self._toast_timer = QTimer(self)
        self._toast_timer.setSingleShot(True)
        self._toast_timer.timeout.connect(self._hide_toast)

        self._long_press = QTimer(self)
        self._long_press.setSingleShot(True)
        self._long_press.setInterval(450)
        self._long_press.timeout.connect(self._toggle_lock)

        self._tick = QTimer(self)
        self._tick.setInterval(1000)
        self._tick.timeout.connect(self._on_tick)

        self.store.changed.connect(self._on_store_changed)
        self._restore_geometry()
        self._sync_ticker()

    # ------------------------------------------------------------------ geometry
    def _is_dot(self) -> bool:
        d = self.store.data
        return d.get("form") == "dot" or bool(d.get("collapsed"))

    def _target_size(self) -> tuple[int, int]:
        d = self.store.data
        form = d.get("form", "card")
        # A folded non-dot form shows as the temporary 60-ish dot; its form is resizable on its own.
        if d.get("collapsed") and form != "dot":
            return FORM_SIZES["dot"]
        try:
            w = int(d.get("w") or FORM_SIZES.get(form, (264, 136))[0])
            h = int(d.get("h") or FORM_SIZES.get(form, (264, 136))[1])
        except Exception:
            w, h = FORM_SIZES.get(form, (264, 136))
        return self.store.clamp_size(form, w, h)

    def _restore_geometry(self):
        d = self.store.data
        w, h = self._target_size()
        self.resize(w, h)
        screen = self._screen_rect()
        x, y = d.get("x"), d.get("y")
        if x is None or y is None:
            x = screen.right() - w - 40
            y = screen.top() + 80
        self._move_clamped(int(x), int(y))

    def _screen_rect(self) -> QRect:
        s = QGuiApplication.screenAt(QCursor.pos()) or QGuiApplication.primaryScreen()
        return s.availableGeometry() if s else QRect(0, 0, 1920, 1080)

    def _move_clamped(self, x: int, y: int):
        sc = self._screen_rect()
        w, h = self.width(), self.height()
        x = max(sc.left() - w + 40, min(x, sc.right() - 40))
        y = max(sc.top(), min(y, sc.bottom() - 30))
        self.move(x, y)

    def _save_position(self):
        d = self.store.data
        form = d.get("form", "card")
        if d.get("collapsed") and form != "dot":
            self.store.update(x=self.x(), y=self.y())
            return
        w, h = self.store.clamp_size(form, self.width(), self.height())
        sizes = dict(d.get("form_sizes") or {})
        sizes[form] = [w, h]
        self.store.update(x=self.x(), y=self.y(), w=w, h=h, form_sizes=sizes)

    def _on_store_changed(self):
        w, h = self._target_size()
        if not self._drag and (self.width() != w or self.height() != h):
            self.resize(w, h)
            self._move_clamped(self.x(), self.y())
        self._sync_ticker()
        self.update()

    def _sync_ticker(self):
        d = self.store.data
        need = bool(d.get("show_clock") or d.get("show_countdown"))
        if need and not self._tick.isActive():
            self._tick.start()
        elif not need and self._tick.isActive():
            self._tick.stop()

    def _on_tick(self):
        self.update()

    # ------------------------------------------------------------------ painting
    def paintEvent(self, event):
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing, True)
        p.setRenderHint(QPainter.TextAntialiasing, True)
        rect = QRectF(0, 0, self.width(), self.height())
        d = self.store.data
        if d.get("usage_alert_active"):
            self._paint_alert(p, rect)
            p.end()
            return
        paint_island(p, rect, d, self.store, collapsed=bool(d.get("collapsed")),
                     show_border=True, scale=1.0)
        self._paint_handle(p, rect)
        p.end()

    def _paint_alert(self, p: QPainter, rect: QRectF):
        """使用提醒到点：四种形态统一变成深红底 + 白字「时间到」。点一下解除。"""
        d = self.store.data
        form = d.get("form", "card")
        if form in ("dot", "capsule") or d.get("collapsed"):
            r = rect.height() / 2.0
        else:
            r = min(24.0, float(d.get("radius") or 18))
        p.setPen(Qt.NoPen)
        p.setBrush(QColor("#7A1212"))
        p.drawRoundedRect(rect, r, r)
        p.setBrush(Qt.NoBrush)
        p.setPen(QPen(QColor("#560B0B"), 1.0))
        p.drawRoundedRect(rect.adjusted(0.5, 0.5, -0.5, -0.5), r, r)
        if form == "dot" or d.get("collapsed"):
            px = max(8.0, rect.height() * 0.26)
        elif form == "capsule":
            px = max(11.0, min(22.0, rect.height() * 0.38))
        else:
            px = max(15.0, min(34.0, rect.height() * 0.34))
        px = min(px, max(8.0, rect.width() * 0.84 / 3.0))
        f = QFont("Microsoft YaHei UI")
        f.setBold(True)
        f.setPixelSize(int(px))
        p.setFont(f)
        p.setPen(QColor("#FFFFFF"))
        p.drawText(rect, Qt.AlignCenter, "时间到")

    def _handle_center(self) -> QPointF:
        return QPointF(self.width() - 19, 19)

    def _paint_handle(self, p: QPainter, rect: QRectF):
        if not self.store.data.get("show_handle", True):
            return
        c = self._handle_center()
        text = QColor(self.store.data.get("text_color", "#FFFFFF"))
        locked = bool(self.store.data.get("locked"))
        if locked:
            col = QColor(text)
            col.setAlpha(215)
            ring = QColor(text)
            ring.setAlpha(120)
        elif self._handle_down:
            col = QColor(text)
            col.setAlpha(230)
            ring = QColor(text)
            ring.setAlpha(150)
        elif self._hover_handle:
            col = QColor(text)
            col.setAlpha(150)
            ring = QColor(text)
            ring.setAlpha(90)
        else:
            col = QColor(text)
            col.setAlpha(96)
            ring = QColor(text)
            ring.setAlpha(56)
        p.setPen(Qt.NoPen)
        p.setBrush(col)
        p.drawEllipse(c, HANDLE_R * 0.62, HANDLE_R * 0.62)
        p.setBrush(Qt.NoBrush)
        p.setPen(QPen(ring, 1.2))
        p.drawEllipse(c, HANDLE_R, HANDLE_R)
        if locked:
            # 锁定时在环内画一个小锁点
            p.setPen(Qt.NoPen)
            p.setBrush(QColor(text).lighter(140) if text.lightnessF() < 0.6 else QColor(20, 20, 20, 200))
            p.drawEllipse(c, HANDLE_R * 0.28, HANDLE_R * 0.28)

    # ------------------------------------------------------------------ helpers
    def _hit_handle(self, pos: QPointF) -> bool:
        if not self.store.data.get("show_handle", True):
            return False
        c = self._handle_center()
        dx, dy = pos.x() - c.x(), pos.y() - c.y()
        return dx * dx + dy * dy <= HANDLE_HIT * HANDLE_HIT

    def _hit_grip(self, pos: QPointF) -> bool:
        grip = GRIP
        if self.store.data.get("form") == "dot":
            grip = max(16.0, min(GRIP, self.width() * 0.42))
        return pos.x() >= self.width() - grip and pos.y() >= self.height() - grip

    def _toggle_lock(self):
        if not self._handle_down:
            return
        locked = not bool(self.store.data.get("locked"))
        self.store.update(locked=locked)
        self._show_toast("已锁定位置，长按小按钮解锁" if locked else "已解锁，可以拖动和缩放")
        self.update()

    def _show_toast(self, text: str):
        if self._toast is None:
            self._toast = QLabel(None, Qt.FramelessWindowHint | Qt.Tool | Qt.WindowStaysOnTopHint)
            self._toast.setAttribute(Qt.WA_TranslucentBackground, True)
            self._toast.setAttribute(Qt.WA_TransparentForMouseEvents, True)
            self._toast.setStyleSheet(
                "QLabel{background: rgba(24,26,28,235); color:#F2F4F3; padding:8px 14px;"
                " border-radius: 12px; font-size: 12px; font-family:'Microsoft YaHei UI';}"
            )
        self._toast.setText(text)
        self._toast.adjustSize()
        g = self.frameGeometry()
        self._toast.move(g.center().x() - self._toast.width() // 2,
                         min(g.bottom() + 8, self._screen_rect().bottom() - self._toast.height() - 8))
        self._toast.show()
        self._toast_timer.start(1600)

    def _hide_toast(self):
        if self._toast is not None:
            self._toast.hide()

    # ------------------------------------------------------------------ mouse
    def mousePressEvent(self, e):
        if self.store.data.get("usage_alert_active"):
            # 「时间到」深红状态：轻点一下解除提醒
            if e.button() == Qt.LeftButton:
                self.store.update(usage_alert_active=False)
            return
        if e.button() == Qt.LeftButton:
            pos = e.position()
            if self._hit_handle(pos):
                self._handle_down = True
                self._long_press.start()
                self.update()
                return
            if self.store.data.get("locked"):
                return
            d = self.store.data
            if d.get("collapsed") and d.get("form") != "dot":
                # 折叠出来的临时圆点：只能拖动；四种形态本身（含圆点）都可以拖右下角改大小
                self._drag = ("move", e.globalPosition().toPoint() - self.frameGeometry().topLeft())
                return
            if self._hit_grip(pos):
                self._drag = ("resize", e.globalPosition().toPoint(), QRect(self.geometry()))
            else:
                self._drag = ("move", e.globalPosition().toPoint() - self.frameGeometry().topLeft())
        else:
            super().mousePressEvent(e)

    def mouseMoveEvent(self, e):
        gp = e.globalPosition().toPoint()
        if self._drag is not None:
            kind = self._drag[0]
            if kind == "move":
                self.move(gp - self._drag[1])
            else:
                _, start_pt, geom = self._drag
                form = self.store.data.get("form", "card")
                dx = gp.x() - start_pt.x()
                dy = gp.y() - start_pt.y()
                if form == "dot":
                    # 圆点等比缩放，保持正圆（直径 40–120）
                    d = max(40, min(120, geom.width() + max(dx, dy)))
                    self.setGeometry(geom.x(), geom.y(), d, d)
                else:
                    nw, nh = self.store.clamp_size(form, geom.width() + dx, geom.height() + dy)
                    self.setGeometry(geom.x(), geom.y(), nw, nh)
            return
        # hover 光标
        pos = e.position()
        if self._hit_handle(pos):
            self.setCursor(Qt.PointingHandCursor if not self._hover_handle else Qt.PointingHandCursor)
            if not self._hover_handle:
                self._hover_handle = True
                self.update()
        else:
            if self._hover_handle:
                self._hover_handle = False
                self.update()
            d = self.store.data
            folded = bool(d.get("collapsed")) and d.get("form") != "dot"
            if not d.get("locked") and not folded and self._hit_grip(pos):
                self.setCursor(Qt.SizeFDiagCursor)
            else:
                self.setCursor(Qt.ArrowCursor)

    def mouseReleaseEvent(self, e):
        if e.button() == Qt.LeftButton:
            if self._handle_down:
                self._handle_down = False
                if self._long_press.isActive():
                    self._long_press.stop()
                self.update()
                return
            if self._drag is not None:
                self._drag = None
                self._save_position()
        else:
            super().mouseReleaseEvent(e)

    def mouseDoubleClickEvent(self, e):
        if e.button() != Qt.LeftButton or self.store.data.get("usage_alert_active"):
            return
        d = self.store.data
        if d.get("locked") or d.get("form") == "dot":
            return
        if self._hit_handle(e.position()):
            return
        collapsed = not bool(d.get("collapsed"))
        self.store.update(collapsed=collapsed)
        w, h = self._target_size()
        self.resize(w, h)
        self._move_clamped(self.x(), self.y())
        self.update()

    def contextMenuEvent(self, e):
        d = self.store.data
        menu = QMenu(self)
        menu.setStyleSheet(
            "QMenu{background:#1E2224;color:#EDF2F0;border:1px solid #33393C;border-radius:10px;padding:6px;}"
            "QMenu::item{padding:7px 18px;border-radius:6px;font-family:'Microsoft YaHei UI';font-size:13px;}"
            "QMenu::item:selected{background:#2C3336;}"
            "QMenu::separator{height:1px;background:#343B3E;margin:5px 8px;}"
        )
        act_settings = menu.addAction("打开自律岛")
        act_settings.triggered.connect(self.request_settings.emit)
        menu.addSeparator()
        form_menu = menu.addMenu("悬浮窗形态")
        for key, label in FORMS:
            a = form_menu.addAction(label)
            a.setCheckable(True)
            a.setChecked(d.get("form") == key)
            a.triggered.connect(lambda checked=False, k=key: self._change_form(k))
        menu.addSeparator()
        if d.get("locked"):
            a_lock = menu.addAction("解锁位置")
        else:
            a_lock = menu.addAction("锁定位置")
        a_lock.triggered.connect(lambda: self._menu_toggle_lock())
        a_collapse = menu.addAction("展开悬浮窗" if d.get("collapsed") else "折叠成圆点")
        a_collapse.setEnabled(d.get("form") != "dot")
        a_collapse.triggered.connect(lambda: self._menu_toggle_collapse())
        menu.addSeparator()
        a_hide = menu.addAction("隐藏悬浮窗")
        a_hide.triggered.connect(self._hide_overlay)
        menu.addAction("退出自律岛").triggered.connect(QApplication.instance().quit)
        menu.exec(e.globalPos())

    def _hide_overlay(self):
        self.store.update(overlay_visible=False)
        self.hide()

    def _change_form(self, key: str):
        self.store.set_form(key)
        w, h = self._target_size()
        self.resize(w, h)
        self._move_clamped(self.x(), self.y())

    def _menu_toggle_lock(self):
        locked = not bool(self.store.data.get("locked"))
        self.store.update(locked=locked)
        self._show_toast("已锁定位置，长按小按钮解锁" if locked else "已解锁，可以拖动和缩放")

    def _menu_toggle_collapse(self):
        d = self.store.data
        if d.get("form") == "dot":
            return
        self.store.update(collapsed=not bool(d.get("collapsed")))
        w, h = self._target_size()
        self.resize(w, h)
        self._move_clamped(self.x(), self.y())
