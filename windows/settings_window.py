"""主界面：五 Tab（岛 / 打卡 / 待办 / 时钟 / 外观）+ 每日一句 + 热力图 + 皮肤 + 形状与图画设置 + 待办清单与待办番茄钟 + 屏幕使用与大屏时钟。"""
from __future__ import annotations

import datetime as dt
import json
import os
import time

from PySide6.QtCore import QDateTime, QPointF, QRectF, QSize, QTimer, Qt, Signal
from PySide6.QtGui import QColor, QFont, QFontMetricsF, QPainter, QPainterPath, QPen, QPixmap
from PySide6.QtWidgets import (
    QAbstractButton, QApplication, QButtonGroup, QCheckBox, QColorDialog, QComboBox,
    QDateTimeEdit, QDialog, QFileDialog, QFrame, QGridLayout, QHBoxLayout, QLabel, QLineEdit,
    QMenu, QMessageBox, QPlainTextEdit, QProgressBar, QPushButton, QScrollArea, QSizePolicy, QSlider,
    QSpinBox, QStackedWidget, QVBoxLayout, QWidget,
)

from quotes import quote_for_today
from render import island_radius, paint_island
from store import (
    APP_BG_PRESETS, APP_VERSION, BG_SWATCHES, CLOCK_BG_PRESETS, FONTS, FORM_MINS, FORM_SIZES, FORMS,
    GROWTH_NAMES, PATTERNS, PICTURES, SKINS, TEXT_SWATCHES, Store, growth_stage,
    target_datetime_text, today_str,
)


# --------------------------------------------------------------------------- theme
def _mix(c: QColor, other: QColor, t: float) -> QColor:
    return QColor(
        int(c.red() + (other.red() - c.red()) * t),
        int(c.green() + (other.green() - c.green()) * t),
        int(c.blue() + (other.blue() - c.blue()) * t),
    )


def make_palette(app_bg: str) -> dict:
    c = QColor(app_bg)
    if not c.isValid():
        c = QColor("#F4F1EA")
    dark = c.lightnessF() < 0.5
    white = QColor(255, 255, 255)
    black = QColor(0, 0, 0)
    if dark:
        card = _mix(c, white, 0.07).name()
        field = _mix(c, white, 0.13).name()
        return {
            "dark": True, "bg": c.name(), "card": card, "field": field,
            "text": "#F1F5F3", "muted": "#A7B3B0", "subtle": "#7D8A87",
            "outline": "rgba(255,255,255,0.10)", "outline_c": "#2A3234",
            "accent": "#7FE3BE", "accent_text": "#0C2A21", "accent_soft": "rgba(127,227,190,0.16)",
            "cell": "#242B2D", "scrim": "rgba(0,0,0,0.35)",
        }
    card = "#FFFFFF"
    field = _mix(c, black, 0.045).name()
    return {
        "dark": False, "bg": c.name(), "card": card, "field": field,
        "text": "#1E2422", "muted": "#5E6A66", "subtle": "#8C9794",
        "outline": "rgba(0,0,0,0.08)", "outline_c": "#E3DDD2",
        "accent": "#1F7A5C", "accent_text": "#FFFFFF", "accent_soft": "rgba(31,122,92,0.12)",
        "cell": "#EFEAE0", "scrim": "rgba(0,0,0,0.06)",
    }


def build_qss(pal: dict) -> str:
    return f"""
    QWidget#root {{ background: {pal['bg']}; }}
    QLabel {{ color: {pal['text']}; background: transparent; font-family: 'Microsoft YaHei UI'; }}
    QLabel[muted="true"] {{ color: {pal['muted']}; font-size: 12px; }}
    QLabel[subtle="true"] {{ color: {pal['subtle']}; font-size: 11px; }}
    QLabel#title {{ font-size: 19px; font-weight: 700; color: {pal['text']}; }}
    QLabel#section {{ font-size: 14px; font-weight: 700; color: {pal['text']}; }}
    QLabel#quote {{ font-size: 15px; font-weight: 600; color: {pal['text']}; }}
    QFrame#card {{ background: {pal['card']}; border: 1px solid {pal['outline']}; border-radius: 18px; }}
    QFrame#navbar {{ background: {pal['card']}; border-top: 1px solid {pal['outline']}; }}
    QPushButton {{ font-family: 'Microsoft YaHei UI'; font-size: 13px; }}
    QPushButton[kind="chip"] {{ background: {pal['field']}; color: {pal['text']}; border: 1px solid {pal['outline']};
        border-radius: 14px; padding: 7px 8px; }}
    QPushButton[kind="chip"]:hover {{ border-color: {pal['accent']}; }}
    QPushButton[kind="chip"]:checked {{ background: {pal['accent']}; color: {pal['accent_text']};
        border: 1px solid {pal['accent']}; font-weight: 700; }}
    QPushButton[kind="chip"]:disabled {{ color: {pal['subtle']}; }}
    QPushButton[kind="primary"] {{ background: {pal['accent']}; color: {pal['accent_text']}; border: none;
        border-radius: 13px; padding: 8px 14px; font-weight: 700; }}
    QPushButton[kind="ghost"] {{ background: transparent; color: {pal['muted']}; border: 1px solid {pal['outline']};
        border-radius: 12px; padding: 6px 10px; }}
    QPushButton[kind="ghost"]:hover {{ color: {pal['text']}; border-color: {pal['accent']}; }}
    QPushButton[kind="ghost"]:disabled {{ color: {pal['subtle']}; }}
    QPushButton[kind="nav"] {{ background: transparent; color: {pal['muted']}; border: none; border-radius: 12px;
        padding: 10px 0; font-size: 14px; }}
    QPushButton[kind="nav"]:checked {{ background: {pal['accent_soft']}; color: {pal['accent']}; font-weight: 700; }}
    QPushButton[kind="swatch"] {{ border-radius: 13px; border: 2px solid transparent; }}
    QPushButton[kind="swatch"][selected="true"] {{ border: 2px solid {pal['accent']}; }}
    QPushButton[kind="day"] {{ background: {pal['field']}; color: {pal['text']}; border: 1px solid {pal['outline']};
        border-radius: 9px; padding: 4px 0; font-size: 12px; }}
    QPushButton[kind="day"]:hover {{ border-color: {pal['accent']}; }}
    QPushButton[kind="day"]:checked {{ background: {pal['accent']}; color: {pal['accent_text']}; border-color: {pal['accent']}; }}
    QPushButton[kind="day"]:disabled {{ color: {pal['subtle']}; }}
    QLineEdit, QPlainTextEdit, QComboBox, QDateTimeEdit, QSpinBox {{ background: {pal['field']}; color: {pal['text']};
        border: 1px solid {pal['outline']}; border-radius: 10px; padding: 7px 9px; font-size: 13px;
        font-family: 'Microsoft YaHei UI'; selection-background-color: {pal['accent']}; }}
    QLineEdit:focus, QPlainTextEdit:focus, QComboBox:focus, QDateTimeEdit:focus, QSpinBox:focus {{ border-color: {pal['accent']}; }}
    QComboBox::drop-down {{ border: none; width: 22px; }}
    QComboBox QAbstractItemView {{ background: {pal['card']}; color: {pal['text']};
        selection-background-color: {pal['accent_soft']}; outline: none; }}
    QSlider::groove:horizontal {{ height: 4px; background: {pal['outline_c']}; border-radius: 2px; }}
    QSlider::sub-page:horizontal {{ background: {pal['accent']}; border-radius: 2px; }}
    QSlider::handle:horizontal {{ background: {pal['accent']}; width: 16px; height: 16px; margin: -6px 0; border-radius: 8px; }}
    QProgressBar {{ background: {pal['field']}; border: none; border-radius: 5px; height: 10px; }}
    QProgressBar::chunk {{ background: {pal['accent']}; border-radius: 5px; }}
    QScrollArea {{ background: transparent; border: none; }}
    QScrollArea > QWidget > QWidget {{ background: transparent; }}
    QScrollArea > QWidget {{ background: transparent; }}
    QScrollBar:vertical {{ width: 8px; background: transparent; margin: 4px 2px; }}
    QScrollBar::handle:vertical {{ background: {pal['outline_c']}; border-radius: 4px; min-height: 30px; }}
    QScrollBar::add-line, QScrollBar::sub-line {{ height: 0; }}
    QDialog {{ background: {pal['bg']}; }}
    QMenu {{ background: {pal['card']}; color: {pal['text']}; border: 1px solid {pal['outline']}; border-radius: 10px; padding: 6px; }}
    QMenu::item {{ padding: 6px 18px; border-radius: 6px; }}
    QMenu::item:selected {{ background: {pal['accent_soft']}; }}
    """


# --------------------------------------------------------------------------- small widgets
class Card(QFrame):
    def __init__(self, parent=None):
        super().__init__(parent)
        self.setObjectName("card")
        self.v = QVBoxLayout(self)
        self.v.setContentsMargins(16, 14, 16, 14)
        self.v.setSpacing(10)


def section_label(text: str) -> QLabel:
    lab = QLabel(text)
    lab.setObjectName("section")
    return lab


def muted_label(text: str) -> QLabel:
    lab = QLabel(text)
    lab.setProperty("muted", True)
    lab.setWordWrap(True)
    return lab


def chip(text: str, checkable: bool = False) -> QPushButton:
    b = QPushButton(text)
    b.setProperty("kind", "chip")
    b.setCheckable(checkable)
    b.setCursor(Qt.PointingHandCursor)
    b.setSizePolicy(QSizePolicy.Expanding, QSizePolicy.Fixed)
    return b


def ghost(text: str) -> QPushButton:
    b = QPushButton(text)
    b.setProperty("kind", "ghost")
    b.setCursor(Qt.PointingHandCursor)
    return b


def primary(text: str) -> QPushButton:
    b = QPushButton(text)
    b.setProperty("kind", "primary")
    b.setCursor(Qt.PointingHandCursor)
    return b


class ToggleSwitch(QAbstractButton):
    """自绘开关。"""
    def __init__(self, pal: dict, parent=None):
        super().__init__(parent)
        self.pal = pal
        self.setCheckable(True)
        self.setFixedSize(46, 26)
        self.setCursor(Qt.PointingHandCursor)

    def paintEvent(self, e):
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing, True)
        r = QRectF(0, 0, self.width(), self.height())
        track = QColor(self.pal["accent"]) if self.isChecked() else QColor(self.pal["cell"])
        p.setPen(QPen(QColor(self.pal["outline_c"]), 1))
        p.setBrush(track)
        p.drawRoundedRect(r.adjusted(1, 1, -1, -1), 12, 12)
        d = 20
        x = (self.width() - d - 3) if self.isChecked() else 3
        p.setPen(Qt.NoPen)
        p.setBrush(QColor("#FFFFFF"))
        p.drawEllipse(QRectF(x, 3, d, d))
        p.end()


class SliderRow(QWidget):
    def __init__(self, name: str, lo: int, hi: int, value: int, fmt, on_change, pal: dict):
        super().__init__()
        self.fmt = fmt
        self.on_change = on_change
        h = QHBoxLayout(self)
        h.setContentsMargins(0, 0, 0, 0)
        h.setSpacing(10)
        lab = QLabel(name)
        lab.setFixedWidth(60)
        lab.setStyleSheet("font-size: 13px;")
        self.slider = QSlider(Qt.Horizontal)
        self.slider.setRange(lo, hi)
        self.slider.setValue(value)
        self.slider.setCursor(Qt.PointingHandCursor)
        self.val = QLabel(fmt(value))
        self.val.setFixedWidth(46)
        self.val.setAlignment(Qt.AlignRight | Qt.AlignVCenter)
        self.val.setStyleSheet(f"color: {pal['muted']}; font-size: 12px;")
        h.addWidget(lab)
        h.addWidget(self.slider, 1)
        h.addWidget(self.val)
        self.slider.valueChanged.connect(self._changed)

    def _changed(self, v):
        self.val.setText(self.fmt(v))
        self.on_change(v)

    def set_value(self, v):
        self.slider.blockSignals(True)
        self.slider.setValue(v)
        self.val.setText(self.fmt(v))
        self.slider.blockSignals(False)


class ColorGrid(QWidget):
    def __init__(self, colors: list[str], pal: dict, on_pick, cols: int = 8):
        super().__init__()
        self.colors = colors
        self.on_pick = on_pick
        self.buttons: list[QPushButton] = []
        g = QGridLayout(self)
        g.setContentsMargins(0, 0, 0, 0)
        g.setHorizontalSpacing(8)
        g.setVerticalSpacing(8)
        for i, c in enumerate(colors):
            b = QPushButton()
            b.setProperty("kind", "swatch")
            b.setFixedSize(28, 28)
            b.setCursor(Qt.PointingHandCursor)
            b.setStyleSheet(f"background: {c}; border-radius: 13px; border: 2px solid transparent;")
            b.clicked.connect(lambda checked=False, col=c: self._clicked(col))
            g.addWidget(b, i // cols, i % cols)
            self.buttons.append(b)
        self.current = ""

    def _clicked(self, col):
        self.on_pick(col)
        self.set_current(col)

    def set_current(self, col: str):
        self.current = col
        for b, c in zip(self.buttons, self.colors):
            sel = c.lower() == (col or "").lower()
            b.setProperty("selected", "true" if sel else "false")
            b.style().unpolish(b)
            b.style().polish(b)


# --------------------------------------------------------------------------- stage preview
class StageWidget(QWidget):
    clicked = Signal()

    def __init__(self, store: Store, pal: dict, height: int = 200):
        super().__init__()
        self.store = store
        self.pal = pal
        self.setMinimumHeight(height)
        self.setCursor(Qt.PointingHandCursor)

    def mousePressEvent(self, e):
        if e.button() == Qt.LeftButton:
            self.clicked.emit()

    def paintEvent(self, e):
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing, True)
        w, h = self.width(), self.height()
        # 模拟“其它应用”的桌面舞台
        stage = QRectF(0, 0, w, h)
        p.setPen(Qt.NoPen)
        p.setBrush(QColor(self.pal["field"]))
        p.drawRoundedRect(stage, 18, 18)
        # 一点装饰：窗口小圆点与浅线
        dot_col = QColor(self.pal["outline_c"])
        for i in range(3):
            p.setBrush(dot_col)
            p.drawEllipse(QPointF(18 + i * 14, 16), 3, 3)
        p.setBrush(QColor(self.pal["cell"]))
        p.drawRoundedRect(QRectF(16, 34, w * 0.42, 10), 5, 5)
        p.drawRoundedRect(QRectF(16, 52, w * 0.30, 10), 5, 5)
        p.drawRoundedRect(QRectF(w - w * 0.32, h - 44, w * 0.26, 10), 5, 5)

        d = self.store.data
        form = d.get("form", "card")
        collapsed = form == "dot" or bool(d.get("collapsed"))
        if form == "dot" or collapsed:
            base_w, base_h = FORM_SIZES["dot"]
        else:
            base_w = max(60, int(d.get("w") or FORM_SIZES.get(form, (264, 136))[0]))
            base_h = max(40, int(d.get("h") or FORM_SIZES.get(form, (264, 136))[1]))
        max_w, max_h = w - 44, h - 56
        scale = min(max_w / base_w, max_h / base_h, 1.0)
        iw, ih = base_w * scale, base_h * scale
        cx, cy = w / 2.0, h / 2.0 + 8
        rect = QRectF(cx - iw / 2, cy - ih / 2, iw, ih)
        paint_island(p, rect, d, self.store, collapsed=collapsed, scale=scale, show_border=True)
        p.end()


# --------------------------------------------------------------------------- heatmap
class HeatmapWidget(QWidget):
    def __init__(self, store: Store, pal: dict, year: int, month0: int, task_id: str | None = None):
        super().__init__()
        self.store = store
        self.pal = pal
        self.year = year
        self.month0 = month0
        self.task_id = task_id
        self.setMinimumHeight(188)
        self.setSizePolicy(QSizePolicy.Expanding, QSizePolicy.Fixed)

    def set_month(self, year: int, month0: int):
        self.year, self.month0 = year, month0
        self.update()

    def _hit_day(self, pos) -> dt.date | None:
        if not self.task_id:
            return None
        w, h = self.width(), self.height()
        weeks = Store.month_cells(self.year, self.month0)
        rows = len(weeks)
        top = 20.0
        gap = 4.0
        avail_h = h - top - 4
        cell_w = (w - 6 * gap) / 7.0
        cell_h = (avail_h - (rows - 1) * gap) / rows
        cell = max(12.0, min(cell_w, cell_h, 30.0))
        grid_w = 7 * cell + 6 * gap
        x0 = (w - grid_w) / 2.0
        for wi, week in enumerate(weeks):
            for di, day in enumerate(week):
                if day is None or day.month - 1 != self.month0 or day.year != self.year:
                    continue
                if QRectF(x0 + di * (cell + gap), top + wi * (cell + gap), cell, cell).contains(pos):
                    return day
        return None

    def mousePressEvent(self, e):
        if e.button() == Qt.LeftButton and self.task_id:
            task = self.store.task_by_id(self.task_id)
            if task and task.get("red_mode") == "manual":
                day = self._hit_day(e.position())
                if day is not None:
                    self.store.toggle_red_date(self.task_id, day.isoformat())
                    return
        super().mousePressEvent(e)

    def paintEvent(self, e):
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing, True)
        pal = self.pal
        w, h = self.width(), self.height()
        weeks = Store.month_cells(self.year, self.month0)
        rows = len(weeks)
        top = 20.0
        gap = 4.0
        avail_h = h - top - 4
        cell_w = (w - 6 * gap) / 7.0
        cell_h = (avail_h - (rows - 1) * gap) / rows
        cell = max(12.0, min(cell_w, cell_h, 30.0))
        grid_w = 7 * cell + 6 * gap
        x0 = (w - grid_w) / 2.0

        # 星期表头
        p.setPen(QPen(QColor(pal["subtle"])))
        f = QFont("Microsoft YaHei UI")
        f.setPixelSize(10)
        p.setFont(f)
        names = ["一", "二", "三", "四", "五", "六", "日"]
        for i, nm in enumerate(names):
            r = QRectF(x0 + i * (cell + gap), 0, cell, 16)
            p.drawText(r, int(Qt.AlignCenter), nm)

        today = dt.date.today()
        task = self.store.task_by_id(self.task_id) if self.task_id else None
        dates = set(task.get("dates", [])) if task else set()
        red_days = self.store.red_days_for(task, self.year, self.month0) if task else set()
        red_col = QColor("#D64545")
        accent = QColor(pal["accent"])
        empty = QColor(pal["cell"])
        text = QColor(pal["text"])
        fnum = QFont("Microsoft YaHei UI")
        fnum.setPixelSize(max(8, int(cell * 0.38)))
        p.setFont(fnum)

        for wi, week in enumerate(weeks):
            for di, day in enumerate(week):
                if day is None or day.month - 1 != self.month0 or day.year != self.year:
                    continue
                x = x0 + di * (cell + gap)
                y = top + wi * (cell + gap)
                rect = QRectF(x, y, cell, cell)
                future = day > today
                p.setPen(Qt.NoPen)
                p.setBrush(empty)
                p.drawRoundedRect(rect, cell * 0.24, cell * 0.24)
                filled_ratio = 0.0
                if task is not None:
                    if day.isoformat() in dates:
                        filled_ratio = 1.0
                else:
                    filled_ratio = self.store.day_ratio(day.isoformat())
                is_red = (task is not None and not future and
                          day.isoformat() in red_days and day.isoformat() not in dates)
                if is_red:
                    p.setPen(Qt.NoPen)
                    p.setBrush(red_col)
                    p.drawRoundedRect(rect, cell * 0.24, cell * 0.24)
                    p.setPen(QPen(QColor("#FFFFFF")))
                elif filled_ratio > 0 and not future:
                    col = QColor(accent)
                    col.setAlphaF(0.35 + 0.65 * min(1.0, filled_ratio))
                    p.setBrush(col)
                    p.drawRoundedRect(rect, cell * 0.24, cell * 0.24)
                    p.setPen(QPen(QColor(pal["accent_text"])))
                elif future:
                    p.setPen(QPen(QColor(pal["subtle"])))
                else:
                    p.setPen(QPen(text))
                p.drawText(rect, int(Qt.AlignCenter), str(day.day))
                if day == today:
                    p.setBrush(Qt.NoBrush)
                    p.setPen(QPen(accent, 1.6))
                    p.drawRoundedRect(rect.adjusted(1, 1, -1, -1), cell * 0.22, cell * 0.22)
        p.end()


# --------------------------------------------------------------------------- skin card
class SkinCard(QAbstractButton):
    def __init__(self, skin: dict, pal: dict, active: bool = False, parent=None):
        super().__init__(parent)
        self.skin = skin
        self.pal = pal
        self.active = active
        self.setFixedHeight(66)
        self.setSizePolicy(QSizePolicy.Expanding, QSizePolicy.Fixed)
        self.setCursor(Qt.PointingHandCursor)
        self.clicked.connect(self._clicked)

    def _clicked(self):
        cb = getattr(self, "on_click", None)
        if cb:
            cb(self.skin)

    def paintEvent(self, e):
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing, True)
        r = QRectF(0, 0, self.width(), self.height())
        bg = QColor(self.skin["bg"])
        bg.setAlphaF(float(self.skin["opacity"]))
        p.setPen(Qt.NoPen)
        p.setBrush(bg)
        p.drawRoundedRect(r, 14, 14)
        if self.active:
            p.setBrush(Qt.NoBrush)
            p.setPen(QPen(QColor(self.pal["accent"]), 2.2))
            p.drawRoundedRect(r.adjusted(1, 1, -1, -1), 14, 14)
        else:
            p.setBrush(Qt.NoBrush)
            p.setPen(QPen(QColor(0, 0, 0, 30) if not bool(QColor(self.skin["bg"]).lightnessF() < 0.5) else QColor(255, 255, 255, 34), 1))
            p.drawRoundedRect(r.adjusted(0.5, 0.5, -0.5, -0.5), 14, 14)
        # 预览文字
        col = QColor(self.skin["text"])
        f = QFont(self.skin.get("font", "Microsoft YaHei UI"))
        f.setPixelSize(15)
        p.setFont(f)
        p.setPen(QPen(col))
        p.drawText(QRectF(12, 8, self.width() - 24, 26), int(Qt.AlignLeft | Qt.AlignVCenter), "Aa 自律")
        f2 = QFont("Microsoft YaHei UI")
        f2.setPixelSize(11)
        p.setFont(f2)
        col2 = QColor(col)
        col2.setAlphaF(0.78)
        p.setPen(QPen(col2))
        p.drawText(QRectF(12, 36, self.width() - 24, 20), int(Qt.AlignLeft | Qt.AlignVCenter), self.skin["name"])
        if self.active:
            p.setPen(QPen(QColor(self.pal["accent"])))
            f3 = QFont("Microsoft YaHei UI")
            f3.setPixelSize(13)
            f3.setBold(True)
            p.setFont(f3)
            p.drawText(QRectF(self.width() - 30, 8, 20, 26), int(Qt.AlignCenter), "✓")
        p.end()


# --------------------------------------------------------------------------- dialogs
class ThemedDialog(QDialog):
    def __init__(self, parent, pal: dict, title: str):
        super().__init__(parent)
        self.pal = pal
        self.setWindowTitle(title)
        self.setModal(True)
        self.setStyleSheet(build_qss(pal))
        self.setMinimumWidth(320)
        self.v = QVBoxLayout(self)
        self.v.setContentsMargins(18, 16, 18, 16)
        self.v.setSpacing(12)


class CountdownDialog(ThemedDialog):
    def __init__(self, parent, pal: dict, target: int):
        super().__init__(parent, pal, "倒计时目标")
        self.result_target = target
        self.edit = QDateTimeEdit()
        self.edit.setCalendarPopup(True)
        self.edit.setDisplayFormat("yyyy-MM-dd  HH:mm")
        if target and target > 0:
            self.edit.setDateTime(QDateTime.fromSecsSinceEpoch(int(target)))
        else:
            self.edit.setDateTime(QDateTime.currentDateTime().addDays(30))
        self.v.addWidget(QLabel("目标时间（到点后浮窗显示「目标已到达」）"))
        self.v.addWidget(self.edit)
        row = QHBoxLayout()
        if target and target > 0:
            clear_btn = ghost("清除倒计时")
            clear_btn.clicked.connect(self._clear)
            row.addWidget(clear_btn)
        row.addStretch(1)
        cancel = ghost("取消")
        cancel.clicked.connect(self.reject)
        ok = primary("确定")
        ok.clicked.connect(self._ok)
        row.addWidget(cancel)
        row.addWidget(ok)
        self.v.addLayout(row)

    def _ok(self):
        self.result_target = int(self.edit.dateTime().toSecsSinceEpoch())
        self.accept()

    def _clear(self):
        self.result_target = 0
        self.accept()


class AddTaskDialog(ThemedDialog):
    def __init__(self, parent, pal: dict):
        super().__init__(parent, pal, "添加打卡任务")
        self.result = None
        self.v.addWidget(QLabel("任务名称"))
        self.name = QLineEdit()
        self.name.setPlaceholderText("例如：早睡 / 背单词 / 健身")
        self.name.setMaxLength(20)
        self.v.addWidget(self.name)
        self.v.addWidget(QLabel("打卡频率"))
        self.freq = QComboBox()
        self.freq.addItems(["每天", "每周 N 次"])
        self.v.addWidget(self.freq)
        row = QHBoxLayout()
        row.addWidget(QLabel("每周目标次数"))
        self.spin = QSpinBox()
        self.spin.setRange(1, 7)
        self.spin.setValue(3)
        self.spin.setEnabled(False)
        self.freq.currentIndexChanged.connect(lambda i: self.spin.setEnabled(i == 1))
        row.addStretch(1)
        row.addWidget(self.spin)
        self.v.addLayout(row)
        btns = QHBoxLayout()
        btns.addStretch(1)
        c = ghost("取消")
        c.clicked.connect(self.reject)
        ok = primary("添加")
        ok.clicked.connect(self._ok)
        btns.addWidget(c)
        btns.addWidget(ok)
        self.v.addLayout(btns)

    def _ok(self):
        name = self.name.text().strip()
        if not name:
            self.name.setFocus()
            return
        self.result = {
            "name": name,
            "freq": "weekly" if self.freq.currentIndex() == 1 else "daily",
            "per_week": int(self.spin.value()),
        }
        self.accept()


class MakeUpDialog(ThemedDialog):
    def __init__(self, parent, pal: dict, store: Store, task_id: str):
        super().__init__(parent, pal, "补签")
        self.store = store
        self.task_id = task_id
        self.task = store.task_by_id(task_id)
        today = dt.date.today()
        self.year, self.month0 = today.year, today.month - 1
        head = QHBoxLayout()
        self.prev_btn = ghost("‹")
        self.next_btn = ghost("›")
        self.title = QLabel()
        self.title.setAlignment(Qt.AlignCenter)
        self.title.setStyleSheet("font-size: 15px; font-weight: 700;")
        self.prev_btn.clicked.connect(lambda: self._shift(-1))
        self.next_btn.clicked.connect(lambda: self._shift(+1))
        head.addWidget(self.prev_btn)
        head.addWidget(self.title, 1)
        head.addWidget(self.next_btn)
        self.v.addLayout(head)
        self.grid_host = QWidget()
        self.grid = QGridLayout(self.grid_host)
        self.grid.setContentsMargins(0, 0, 0, 0)
        self.grid.setHorizontalSpacing(6)
        self.grid.setVerticalSpacing(6)
        self.v.addWidget(self.grid_host)
        tip = muted_label("选择要补签的日期，补签后当天计为已打卡。")
        self.v.addWidget(tip)
        foot = QHBoxLayout()
        foot.addStretch(1)
        close = ghost("关闭")
        close.clicked.connect(self.accept)
        foot.addWidget(close)
        self.v.addLayout(foot)
        self._rebuild()

    def _shift(self, delta: int):
        m = self.month0 + delta
        y = self.year
        if m < 0:
            m = 11
            y -= 1
        elif m > 11:
            m = 0
            y += 1
        today = dt.date.today()
        if (y, m) > (today.year, today.month - 1):
            return
        self.year, self.month0 = y, m
        self._rebuild()

    def _rebuild(self):
        while self.grid.count():
            item = self.grid.takeAt(0)
            w = item.widget()
            if w is not None:
                w.hide()
                w.setParent(None)
                w.deleteLater()
        self.title.setText(f"{self.year}年{self.month0 + 1}月")
        today = dt.date.today()
        self.next_btn.setEnabled((self.year, self.month0) < (today.year, today.month - 1))
        for i, nm in enumerate(["一", "二", "三", "四", "五", "六", "日"]):
            lab = QLabel(nm)
            lab.setAlignment(Qt.AlignCenter)
            lab.setProperty("muted", True)
            self.grid.addWidget(lab, 0, i)
        dates = set(self.task.get("dates", [])) if self.task else set()
        weeks = Store.month_cells(self.year, self.month0)
        for wi, week in enumerate(weeks):
            for di, day in enumerate(week):
                if day is None or day.month - 1 != self.month0 or day.year != self.year:
                    continue
                b = QPushButton(str(day.day))
                b.setProperty("kind", "day")
                b.setFixedHeight(32)
                b.setCursor(Qt.PointingHandCursor)
                if day.isoformat() in dates:
                    b.setText("✓")
                    b.setEnabled(False)
                elif day > today:
                    b.setEnabled(False)
                else:
                    b.clicked.connect(lambda checked=False, d=day.isoformat(): self._pick(d))
                self.grid.addWidget(b, wi + 1, di)

    def _pick(self, day: str):
        self.store.add_date(self.task_id, day)
        self.accept()


# --------------------------------------------------------------------------- page: 岛
class IslandPage(QScrollArea):
    def __init__(self, store: Store, overlay, pal: dict):
        super().__init__()
        self.store = store
        self.overlay = overlay
        self.pal = pal
        self._loading = False
        self.setWidgetResizable(True)
        self.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)
        host = QWidget()
        self.setWidget(host)
        v = QVBoxLayout(host)
        v.setContentsMargins(16, 6, 16, 16)
        v.setSpacing(12)

        # 每日一句
        qcard = Card()
        qhead = QHBoxLayout()
        qhead.addWidget(muted_label("每日一句"))
        qhead.addStretch(1)
        refresh = ghost("换一句")
        refresh.clicked.connect(self._next_quote)
        qhead.addWidget(refresh)
        qcard.v.addLayout(qhead)
        self.quote_label = QLabel()
        self.quote_label.setObjectName("quote")
        self.quote_label.setWordWrap(True)
        qcard.v.addWidget(self.quote_label)
        v.addWidget(qcard)

        # 舞台
        self.stage = StageWidget(store, pal, 204)
        self.stage.clicked.connect(self._edit_text)
        v.addWidget(self.stage)

        # 显示内容
        card = Card()
        card.v.addWidget(section_label("显示内容"))
        grid = QGridLayout()
        grid.setHorizontalSpacing(8)
        grid.setVerticalSpacing(8)
        self.chips = {
            "show_clock": chip("时钟", True),
            "show_text": chip("文字", True),
            "show_countdown": chip("倒计时", True),
            "show_checkin": chip("打卡进度", True),
        }
        for i, (key, b) in enumerate(self.chips.items()):
            b.clicked.connect(lambda checked=False, k=key: self._toggle_module(k, checked))
            grid.addWidget(b, i // 2, i % 2)
        card.v.addLayout(grid)
        self.text_edit = QPlainTextEdit()
        self.text_edit.setPlaceholderText("自定义文字（可多行，直接输入）")
        self.text_edit.setFixedHeight(64)
        self.text_edit.textChanged.connect(self._on_text_changed)
        card.v.addWidget(self.text_edit)
        self._text_timer = QTimer(self)
        self._text_timer.setSingleShot(True)
        self._text_timer.setInterval(200)
        self._text_timer.timeout.connect(self._commit_text)

        self.countdown_btn = ghost("设置倒计时目标时间")
        self.countdown_btn.setSizePolicy(QSizePolicy.Expanding, QSizePolicy.Fixed)
        self.countdown_btn.clicked.connect(self._pick_countdown)
        card.v.addWidget(self.countdown_btn)

        row = QHBoxLayout()
        tbox = QVBoxLayout()
        tbox.setSpacing(1)
        row.addLayout(tbox, 1)
        self.handle_title = QLabel("右上角小按钮")
        self.handle_title.setStyleSheet("font-size: 13px; font-weight: 600;")
        tbox.addWidget(self.handle_title)
        tbox.addWidget(muted_label("长按锁定 / 解锁位置，折叠成圆点后也保留"))
        self.handle_switch = ToggleSwitch(pal)
        self.handle_switch.clicked.connect(self._toggle_handle)
        row.addWidget(self.handle_switch)
        card.v.addLayout(row)
        v.addWidget(card)

        hint = muted_label("在悬浮窗上直接拖动移动，右下角拖动改大小，双击折叠成圆点，右键更多选项。")
        v.addWidget(hint)
        v.addStretch(1)
        self.refresh()

    # ---------- actions
    def _next_quote(self):
        self.store.update(quote_offset=int(self.store.data.get("quote_offset", 0)) + 1)

    def _toggle_module(self, key: str, checked: bool):
        if self._loading:
            return
        self.store.update(**{key: checked})

    def _on_text_changed(self):
        if self._loading:
            return
        self._text_timer.start()

    def _commit_text(self):
        txt = self.text_edit.toPlainText().strip("\n")
        self.store.update(custom_text=txt)

    def _pick_countdown(self):
        dlg = CountdownDialog(self.window(), self.pal, int(self.store.data.get("countdown_target") or 0))
        if dlg.exec():
            self.store.update(countdown_target=int(dlg.result_target or 0))

    def _toggle_handle(self):
        if self._loading:
            return
        self.store.update(show_handle=bool(self.handle_switch.isChecked()))

    def _edit_text(self):
        dlg = TextDialog(self.window(), self.pal, str(self.store.data.get("custom_text") or ""))
        if dlg.exec():
            self.store.update(custom_text=dlg.text(), show_text=True)

    def refresh(self):
        self._loading = True
        d = self.store.data
        for key, b in self.chips.items():
            b.setChecked(bool(d.get(key)))
        if not self.text_edit.hasFocus():
            txt = str(d.get("custom_text") or "")
            if self.text_edit.toPlainText() != txt:
                self.text_edit.setPlainText(txt)
        target = int(d.get("countdown_target") or 0)
        self.countdown_btn.setText(
            f"倒计时目标：{target_datetime_text(target)}" if target > 0 else "设置倒计时目标时间"
        )
        self.handle_switch.setChecked(bool(d.get("show_handle", True)))
        self.quote_label.setText(quote_for_today(int(d.get("quote_offset", 0))))
        self.stage.update()
        self._loading = False


class TextDialog(ThemedDialog):
    def __init__(self, parent, pal: dict, current: str):
        super().__init__(parent, pal, "修改悬浮窗文字")
        self.v.addWidget(QLabel("自定义文字（可多行）"))
        self.edit = QPlainTextEdit()
        self.edit.setPlainText(current)
        self.edit.setFixedHeight(110)
        self.v.addWidget(self.edit)
        row = QHBoxLayout()
        row.addStretch(1)
        c = ghost("取消")
        c.clicked.connect(self.reject)
        ok = primary("保存")
        ok.clicked.connect(self.accept)
        row.addWidget(c)
        row.addWidget(ok)
        self.v.addLayout(row)

    def text(self) -> str:
        return self.edit.toPlainText().strip("\n")


class RedModeDialog(ThemedDialog):
    """Picks how missed check-ins are marked red for ONE task: off / manual / auto."""
    def __init__(self, parent, pal: dict, task: dict):
        super().__init__(parent, pal, f"漏卡标红 · {task.get('name', '')}")
        self.result_mode: str | None = None
        cur = task.get("red_mode", "off")
        self.v.addWidget(muted_label("选择打卡失败后的标红方式。只影响这一个任务的热力图，不影响“全部任务热力图”。"))
        options = [
            ("off", "关闭标红", "不标红，漏卡日期保持浅灰"),
            ("manual", "自己标红", "手动点击热力图里已过去、未打卡的日期来标红或取消"),
            ("auto", "自然日结束自动标红", "自然日结束仍未打卡就自动标红；每周任务在自然周结束未达目标时标红"),
        ]
        for key, title, desc in options:
            b = QPushButton(("● " if cur == key else "") + title)
            b.setCursor(Qt.PointingHandCursor)
            b.setMinimumHeight(52)
            sel = cur == key
            b.setStyleSheet(
                "QPushButton{text-align:left; padding:10px 12px; border-radius:14px; font-size:13px; font-weight:600;"
                + (" background:#D64545; color:#FFFFFF; border:1px solid #D64545;}" if sel else
                   f" background:{pal['field']}; color:{pal['text']}; border:1px solid {pal['outline_c']};}}")
                + "QPushButton:hover{border-color:#D64545;}"
            )
            b.setToolTip(desc)
            b.clicked.connect(lambda checked=False, k=key: self._choose(k))
            self.v.addWidget(b)
            d = QLabel(desc)
            d.setProperty("muted", True)
            d.setWordWrap(True)
            self.v.addWidget(d)
        row = QHBoxLayout()
        row.addStretch(1)
        cancel = ghost("取消")
        cancel.clicked.connect(self.reject)
        row.addWidget(cancel)
        self.v.addLayout(row)

    def _choose(self, key: str):
        self.result_mode = key
        self.accept()


# --------------------------------------------------------------------------- page: 打卡
class TaskBlock(QFrame):
    def __init__(self, store: Store, task: dict, year: int, month0: int, pal: dict):
        super().__init__()
        self.store = store
        self.task = task
        self.task_id = task["id"]
        self.setObjectName("card")
        v = QVBoxLayout(self)
        v.setContentsMargins(14, 12, 14, 12)
        v.setSpacing(8)

        top = QHBoxLayout()
        name = QLabel(task.get("name", ""))
        name.setStyleSheet("font-size: 15px; font-weight: 700;")
        top.addWidget(name)
        streak = store.checklist_streak(task)
        badge = QLabel(f"连续 {streak} 天")
        badge.setStyleSheet(f"color: {pal['accent']}; font-size: 12px; font-weight: 600; padding-left: 6px;")
        top.addWidget(badge)
        top.addStretch(1)
        v.addLayout(top)

        sub = QHBoxLayout()
        if task.get("freq") == "weekly":
            freq_text = f"每周 {task.get('per_week', 3)} 次 · 本周 {store.week_count(task)}/{task.get('per_week', 3)}"
        else:
            freq_text = "每天"
        fl = muted_label(freq_text)
        sub.addWidget(fl, 1)
        v.addLayout(sub)

        btns = QHBoxLayout()
        btns.setSpacing(8)
        done = store.is_checked_today(task)
        check_btn = chip("已打卡 ✓" if done else "打卡", True)
        check_btn.setChecked(done)
        check_btn.setFixedHeight(34)
        check_btn.clicked.connect(lambda: self.store.toggle_today(self.task_id))
        btns.addWidget(check_btn, 1)
        mode = task.get("red_mode", "off")
        red_btn = chip("● 自己标红" if mode == "manual" else ("● 自动标红" if mode == "auto" else "漏卡标红"))
        red_btn.setFixedHeight(34)
        if mode in ("manual", "auto"):
            red_btn.setStyleSheet(
                "QPushButton{background:#D64545;color:#FFFFFF;border:none;border-radius:14px;"
                "padding:7px 8px;font-weight:700;font-size:12px;}"
            )
        else:
            red_btn.setStyleSheet("font-size:12px;")
        red_btn.clicked.connect(self._pick_red_mode)
        btns.addWidget(red_btn)
        make_btn = ghost("补签")
        make_btn.clicked.connect(self._make_up)
        btns.addWidget(make_btn)
        del_btn = ghost("删除")
        del_btn.clicked.connect(self._delete)
        btns.addWidget(del_btn)
        v.addLayout(btns)

        hm = HeatmapWidget(store, pal, year, month0, task_id=self.task_id)
        v.addWidget(hm)
        if task.get("red_mode") == "manual":
            v.addWidget(muted_label("点热力图里已过去的未打卡日期可标红 / 取消标红（只影响这个任务）"))

    def _pick_red_mode(self):
        dlg = RedModeDialog(self.window(), make_palette(self.store.data["app_bg"]), self.task)
        if dlg.exec() and dlg.result_mode:
            self.store.set_red_mode(self.task_id, dlg.result_mode)

    def _make_up(self):
        dlg = MakeUpDialog(self.window(), make_palette(self.store.data["app_bg"]), self.store, self.task_id)
        dlg.exec()

    def _delete(self):
        box = QMessageBox(self.window())
        box.setWindowTitle("删除任务")
        box.setText(f"确定删除「{self.task.get('name', '')}」吗？打卡记录也会一起删除。")
        box.setIcon(QMessageBox.Question)
        yes = box.addButton("删除", QMessageBox.DestructiveRole)
        box.addButton("取消", QMessageBox.RejectRole)
        box.exec()
        if box.clickedButton() is yes:
            self.store.delete_task(self.task_id)


class CheckinPage(QScrollArea):
    def __init__(self, store: Store, pal: dict):
        super().__init__()
        self.store = store
        self.pal = pal
        self.setWidgetResizable(True)
        self.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)
        today = dt.date.today()
        self.year, self.month0 = today.year, today.month - 1
        self._sig = None

        host = QWidget()
        self.setWidget(host)
        v = QVBoxLayout(host)
        v.setContentsMargins(16, 6, 16, 16)
        v.setSpacing(12)

        # 月份切换
        mcard = Card()
        h = QHBoxLayout()
        self.prev_btn = ghost("‹")
        self.prev_btn.setFixedWidth(40)
        self.next_btn = ghost("›")
        self.next_btn.setFixedWidth(40)
        self.month_title = QLabel()
        self.month_title.setAlignment(Qt.AlignCenter)
        self.month_title.setStyleSheet("font-size: 15px; font-weight: 700;")
        self.today_btn = ghost("回到本月")
        self.prev_btn.clicked.connect(lambda: self._shift_month(-1))
        self.next_btn.clicked.connect(lambda: self._shift_month(1))
        self.today_btn.clicked.connect(self._back_to_current)
        h.addWidget(self.prev_btn)
        h.addWidget(self.month_title, 1)
        h.addWidget(self.next_btn)
        h.addWidget(self.today_btn)
        mcard.v.addLayout(h)
        v.addWidget(mcard)

        # 统计
        scard = Card()
        sh = QHBoxLayout()
        sh.setSpacing(4)
        self.stat_week = self._stat_col(sh, "本周打卡")
        self.stat_month = self._stat_col(sh, "本月打卡")
        self.stat_days = self._stat_col(sh, "本月坚持")
        scard.v.addLayout(sh)
        v.addWidget(scard)

        # 任务
        thead = QHBoxLayout()
        thead.addWidget(section_label("打卡任务"))
        thead.addStretch(1)
        add_btn = chip("＋ 添加任务")
        add_btn.setFixedHeight(32)
        add_btn.setSizePolicy(QSizePolicy.Fixed, QSizePolicy.Fixed)
        add_btn.clicked.connect(self._add_task)
        thead.addWidget(add_btn)
        v.addLayout(thead)

        self.tasks_box = QVBoxLayout()
        self.tasks_box.setSpacing(10)
        v.addLayout(self.tasks_box)

        # 全部任务热力图
        ocard = Card()
        ocard.v.addWidget(section_label("全部任务热力图"))
        ocard.v.addWidget(muted_label("颜色越深，表示当天完成的任务比例越高；随顶部月份切换。"))
        self.overall_hm = HeatmapWidget(store, pal, self.year, self.month0, task_id=None)
        ocard.v.addWidget(self.overall_hm)
        v.addWidget(ocard)
        v.addStretch(1)

        self.store.changed.connect(self._on_store)
        self.refresh()

    def _stat_col(self, parent_layout, name: str) -> QLabel:
        col = QVBoxLayout()
        col.setSpacing(2)
        val = QLabel("0")
        val.setAlignment(Qt.AlignCenter)
        val.setStyleSheet("font-size: 22px; font-weight: 700;")
        nm = QLabel(name)
        nm.setAlignment(Qt.AlignCenter)
        nm.setProperty("muted", True)
        col.addWidget(val)
        col.addWidget(nm)
        parent_layout.addLayout(col, 1)
        return val

    def _shift_month(self, delta: int):
        m = self.month0 + delta
        y = self.year
        if m < 0:
            m = 11
            y -= 1
        elif m > 11:
            m = 0
            y += 1
        today = dt.date.today()
        if (y, m) > (today.year, today.month - 1):
            return
        self.year, self.month0 = y, m
        self.refresh(force=True)

    def _back_to_current(self):
        today = dt.date.today()
        self.year, self.month0 = today.year, today.month - 1
        self.refresh(force=True)

    def _add_task(self):
        dlg = AddTaskDialog(self.window(), self.pal)
        if dlg.exec() and dlg.result:
            self.store.add_task(dlg.result["name"], dlg.result["freq"], dlg.result["per_week"])

    def _on_store(self):
        if self.store.data.get("app_bg") != self.pal.get("bg"):
            pass
        self.refresh()

    def refresh(self, force: bool = False):
        tasks = self.store.data.get("tasks", [])
        sig = json.dumps(tasks, sort_keys=True, ensure_ascii=False) + f"|{self.year}-{self.month0}"
        if force or sig != self._sig:
            self._sig = sig
            self._rebuild_tasks(tasks)
        today = dt.date.today()
        cur = (self.year, self.month0) == (today.year, today.month - 1)
        self.month_title.setText(f"{self.year}年{self.month0 + 1}月")
        self.next_btn.setEnabled(not cur)
        self.today_btn.setVisible(not cur)
        # 统计
        self.stat_week.setText(str(self.store.week_total()))
        self.stat_month.setText(str(self.store.month_total(self.year, self.month0)))
        self.stat_days.setText(str(self.store.month_days(self.year, self.month0)))
        # 更新统计卡标签文字（“本月/12月”）
        for lab in self.findChildren(QLabel):
            if lab.property("muted") and lab.parent() is not None:
                t = lab.text()
                if t.startswith("本月打卡"):
                    lab.setText(("本月打卡" if cur else f"{self.month0 + 1}月打卡"))
                elif t.startswith("本月坚持") or t.endswith("月坚持"):
                    lab.setText(("本月坚持" if cur else f"{self.month0 + 1}月坚持"))
        self.overall_hm.set_month(self.year, self.month0)

    def _rebuild_tasks(self, tasks):
        while self.tasks_box.count():
            item = self.tasks_box.takeAt(0)
            w = item.widget()
            if w is not None:
                w.hide()
                w.setParent(None)
                w.deleteLater()
        if not tasks:
            empty = Card()
            empty.v.addWidget(muted_label("还没有打卡任务。点右上角「添加任务」，给每天定一件小事。"))
            self.tasks_box.addWidget(empty)
            return
        for t in tasks:
            self.tasks_box.addWidget(TaskBlock(self.store, t, self.year, self.month0, self.pal))


# --------------------------------------------------------------------------- page: 外观
class AppearancePage(QScrollArea):
    def __init__(self, store: Store, pal: dict):
        super().__init__()
        self.store = store
        self.pal = pal
        self._loading = False
        self.setWidgetResizable(True)
        self.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)
        host = QWidget()
        self.setWidget(host)
        v = QVBoxLayout(host)
        v.setContentsMargins(16, 6, 16, 16)
        v.setSpacing(12)

        # App 背景色（原右上角「底色」按钮，收进外观页顶部；只改 App 自己的页面底色）
        abc = Card()
        abc.v.addWidget(section_label("App 背景色"))
        self.app_bg_grid = ColorGrid(APP_BG_PRESETS, pal, lambda c: self.store.update(app_bg=c), cols=6)
        abc.v.addWidget(self.app_bg_grid)
        self.app_bg_custom = ghost("自定义背景色…")
        self.app_bg_custom.clicked.connect(lambda: self._pick_custom_color("app_bg", "选择 App 背景色"))
        abc.v.addWidget(self.app_bg_custom)
        abc.v.addWidget(muted_label("只改变 App 自己的页面底色，不影响悬浮窗，也不改文字颜色。"))
        v.addWidget(abc)

        self.preview = StageWidget(store, pal, 150)
        v.addWidget(self.preview)

        # 皮肤
        sk = Card()
        sk.v.addWidget(section_label("皮肤预设"))
        grid = QGridLayout()
        grid.setHorizontalSpacing(8)
        grid.setVerticalSpacing(8)
        self.skin_cards: list[SkinCard] = []
        for i, skin in enumerate(SKINS):
            card = SkinCard(skin, pal, active=(skin["bg"].lower() == str(store.data["bg"]).lower()))
            card.on_click = self._apply_skin
            grid.addWidget(card, i // 2, i % 2)
            self.skin_cards.append(card)
        sk.v.addLayout(grid)
        v.addWidget(sk)

        # 形态
        fc = Card()
        fc.v.addWidget(section_label("悬浮窗形态"))
        fc.v.addWidget(muted_label("四种形态都在这里，随时切换。卡片信息全，胶囊一行 succinct，贴纸带图画，圆点只留关键值。".replace(" succinct", "简洁")))
        frow = QHBoxLayout()
        frow.setSpacing(8)
        self.form_chips: dict[str, QPushButton] = {}
        for key, label in FORMS:
            b = chip(label, True)
            b.clicked.connect(lambda checked=False, k=key: self._set_form(k))
            frow.addWidget(b)
            self.form_chips[key] = b
        fc.v.addLayout(frow)
        v.addWidget(fc)

        # 图画
        pc = Card()
        pc.v.addWidget(section_label("图画"))
        self.picture_chips: dict[str, QPushButton] = {}
        prow = QHBoxLayout()
        prow.setSpacing(6)
        for key, label in PICTURES:
            b = chip(label, True)
            b.setStyleSheet("padding: 7px 2px; font-size: 12px;")
            b.clicked.connect(lambda checked=False, k=key: self._set_picture(k))
            prow.addWidget(b)
            self.picture_chips[key] = b
        pc.v.addLayout(prow)

        self.pattern_row = QWidget()
        pl = QHBoxLayout(self.pattern_row)
        pl.setContentsMargins(0, 0, 0, 0)
        pl.setSpacing(6)
        self.pattern_chips: dict[str, QPushButton] = {}
        for key, label in PATTERNS:
            b = chip(label, True)
            b.setStyleSheet("padding: 6px 2px; font-size: 12px;")
            b.clicked.connect(lambda checked=False, k=key: self._set_pattern(k))
            pl.addWidget(b)
            self.pattern_chips[key] = b
        pc.v.addWidget(self.pattern_row)

        self.photo_row = QWidget()
        ph = QHBoxLayout(self.photo_row)
        ph.setContentsMargins(0, 0, 0, 0)
        ph.setSpacing(8)
        pick = ghost("选择图片…")
        pick.clicked.connect(self._pick_photo)
        self.photo_label = muted_label("未选择图片")
        self.photo_label.setWordWrap(False)
        clear = ghost("清除")
        clear.clicked.connect(lambda: self.store.update(photo_path=""))
        ph.addWidget(pick)
        ph.addWidget(self.photo_label, 1)
        ph.addWidget(clear)
        pc.v.addWidget(self.photo_row)

        self.growth_label = muted_label("")
        pc.v.addWidget(self.growth_label)

        self.scrim_row = SliderRow("图画压暗", 0, 80, int(round(float(store.data.get("scrim", 0.35)) * 100)),
                                   lambda v: f"{v}%", self._set_scrim, pal)
        pc.v.addWidget(self.scrim_row)
        v.addWidget(pc)

        # 高级自定义
        ac = Card()
        ac.v.addWidget(section_label("高级自定义"))
        ac.v.addWidget(muted_label("背景色（悬浮窗底色）"))
        self.bg_grid = ColorGrid(BG_SWATCHES, pal, lambda c: self.store.update(bg=c))
        ac.v.addWidget(self.bg_grid)
        self.bg_custom = ghost("自定义背景色…")
        self.bg_custom.clicked.connect(lambda: self._pick_custom_color("bg", "选择背景色"))
        ac.v.addWidget(self.bg_custom)

        ac.v.addWidget(muted_label("文字颜色"))
        self.text_grid = ColorGrid(TEXT_SWATCHES, pal, lambda c: self.store.update(text_color=c))
        ac.v.addWidget(self.text_grid)
        self.text_custom = ghost("自定义文字色…")
        self.text_custom.clicked.connect(lambda: self._pick_custom_color("text_color", "选择文字颜色"))
        ac.v.addWidget(self.text_custom)

        self.opacity_row = SliderRow("不透明度", 25, 100, int(round(float(store.data.get("opacity", 0.96)) * 100)),
                                     lambda v: f"{v}%", lambda v: self.store.update(opacity=v / 100.0), pal)
        self.size_row = SliderRow("字号", 12, 44, int(store.data.get("font_size", 22)),
                                  lambda v: f"{v}px", lambda v: self.store.update(font_size=v), pal)
        self.radius_row = SliderRow("圆角", 0, 28, int(store.data.get("radius", 18)),
                                    lambda v: f"{v}dp", lambda v: self.store.update(radius=v), pal)
        ac.v.addWidget(self.opacity_row)
        ac.v.addWidget(self.size_row)
        ac.v.addWidget(self.radius_row)

        ac.v.addWidget(muted_label("字体"))
        self.font_combo = QComboBox()
        self.font_combo.addItems(FONTS)
        self.font_combo.currentTextChanged.connect(self._set_font)
        ac.v.addWidget(self.font_combo)
        v.addWidget(ac)
        v.addStretch(1)

        self.store.changed.connect(self.refresh)
        self.refresh()

    # ---------- handlers
    def _apply_skin(self, skin: dict):
        self.store.apply_skin(skin)
        self.refresh()

    def _set_form(self, key: str):
        if self._loading:
            return
        self.store.set_form(key)

    def _set_picture(self, key: str):
        if self._loading:
            return
        self.store.update(picture=key)

    def _set_pattern(self, key: str):
        if self._loading:
            return
        self.store.update(pattern=key)
        if self.store.data.get("picture") != "pattern":
            self.store.update(picture="pattern")

    def _pick_photo(self):
        from PySide6.QtWidgets import QFileDialog
        path, _ = QFileDialog.getOpenFileName(
            self.window(), "选择悬浮窗图片", "",
            "图片 (*.png *.jpg *.jpeg *.bmp *.webp *.gif)"
        )
        if path:
            saved = self.store.import_photo(path, "overlay")
            if saved:
                self.store.update(photo_path=saved, picture="photo")
                self.refresh()

    def _set_scrim(self, v: int):
        if self._loading:
            return
        self.store.update(scrim=v / 100.0)

    def _set_font(self, text: str):
        if self._loading:
            return
        self.store.update(font=text)

    def _pick_custom_color(self, key: str, title: str):
        init = QColor(str(self.store.data.get(key, "#12352C")))
        col = QColorDialog.getColor(init, self.window(), title)
        if col.isValid():
            self.store.update(**{key: col.name()})

    def refresh(self):
        self._loading = True
        d = self.store.data
        for c in self.skin_cards:
            c.active = c.skin["bg"].lower() == str(d.get("bg", "")).lower()
            c.update()
        for k, b in self.form_chips.items():
            b.setChecked(d.get("form") == k)
        for k, b in self.picture_chips.items():
            b.setChecked(d.get("picture") == k)
        for k, b in self.pattern_chips.items():
            b.setChecked(d.get("pattern") == k)
        pic = d.get("picture")
        self.pattern_row.setVisible(pic == "pattern")
        self.photo_row.setVisible(pic == "photo")
        path = str(d.get("photo_path") or "")
        if path:
            name = path.replace("\\", "/").split("/")[-1]
            self.photo_label.setText(name if len(name) <= 22 else name[:20] + "…")
        else:
            self.photo_label.setText("未选择图片")
        self.growth_label.setVisible(pic == "growth" or pic == "none")
        days = self.store.best_current_streak()
        stage = growth_stage(days)
        self.growth_label.setText(
            f"按最长连续天数生长：1 天种子 · 7 天发芽 · 14 天小树 · 21 天成林\n当前最长连续 {days} 天 → {GROWTH_NAMES[stage]}"
        )
        self.app_bg_grid.set_current(str(d.get("app_bg", "")))
        self.bg_grid.set_current(str(d.get("bg", "")))
        self.text_grid.set_current(str(d.get("text_color", "")))
        self.opacity_row.set_value(int(round(float(d.get("opacity", 0.96)) * 100)))
        self.size_row.set_value(int(d.get("font_size", 22)))
        self.radius_row.set_value(int(d.get("radius", 18)))
        self.scrim_row.set_value(int(round(float(d.get("scrim", 0.35)) * 100)))
        cur_font = str(d.get("font", "Microsoft YaHei UI"))
        if self.font_combo.currentText() != cur_font:
            if cur_font in FONTS:
                self.font_combo.setCurrentText(cur_font)
            else:
                self.font_combo.addItem(cur_font)
                self.font_combo.setCurrentText(cur_font)
        self.preview.update()
        self._loading = False


# --------------------------------------------------------------------------- page: 时钟
_WEEKDAYS_CN = "一二三四五六日"


def hrow() -> tuple[QWidget, QHBoxLayout]:
    w = QWidget()
    h = QHBoxLayout(w)
    h.setContentsMargins(0, 0, 0, 0)
    h.setSpacing(8)
    return w, h


def _load_clock_photo(path: str) -> QPixmap | None:
    if not path or not os.path.isfile(path):
        return None
    pm = QPixmap(path)
    return None if pm.isNull() else pm


def _fmt_remaining(ms: int) -> str:
    sec = max(0, (int(ms) + 999) // 1000)
    h, rem = divmod(sec, 3600)
    m, s = divmod(rem, 60)
    return f"{h}:{m:02d}:{s:02d}" if h > 0 else f"{m:02d}:{s:02d}"


def _paint_clock_face(p: QPainter, w: int, h: int, data: dict, photo: QPixmap | None,
                      now: dt.datetime | None = None, hint: str = ""):
    """把大屏时钟的钟面画进 w × h 的区域（预览和全屏共用）。"""
    now = now or dt.datetime.now()
    if w <= 0 or h <= 0:
        return
    bg = QColor(str(data.get("clock_bg") or "#0D1613"))
    if not bg.isValid():
        bg = QColor("#0D1613")
    p.fillRect(0, 0, w, h, bg)
    has_photo = photo is not None and not photo.isNull()
    if has_photo:
        scaled = photo.scaled(w, h, Qt.KeepAspectRatioByExpanding, Qt.SmoothTransformation)
        p.drawPixmap((w - scaled.width()) // 2, (h - scaled.height()) // 2, scaled)
        p.fillRect(0, 0, w, h, QColor(0, 0, 0, 77))
    dark_text = (not has_photo) and bg.lightnessF() > 0.62
    fg = QColor("#18211E") if dark_text else QColor("#F4F8F6")
    shadow = None if dark_text else QColor(0, 0, 0, 110)

    show_sec = bool(data.get("clock_show_seconds", True))
    show_date = bool(data.get("clock_show_date", True))
    fam = "Microsoft YaHei UI"
    t_str = now.strftime("%H:%M")
    s_str = f"{now.second:02d}"

    def make(px, weight):
        f = QFont(fam)
        f.setPixelSize(max(1, int(round(px))))
        f.setWeight(weight)
        return f

    def metrics(px_t_):
        ft_ = make(px_t_, QFont.Weight.DemiBold)
        fmt_ = QFontMetricsF(ft_)
        tw_ = fmt_.horizontalAdvance(t_str)
        fs_ = make(px_t_ * 0.30, QFont.Weight.DemiBold) if show_sec else None
        fms_ = QFontMetricsF(fs_) if fs_ is not None else None
        sw_ = fms_.horizontalAdvance(s_str) if fms_ is not None else 0.0
        gp_ = px_t_ * 0.06 if show_sec else 0.0
        return ft_, fmt_, tw_, fs_, fms_, sw_, gp_, tw_ + gp_ + sw_

    limit_w = w * 0.88
    px_t = max(10.0, h * 0.42)
    ft, fm, tw, fs, fms, sw, gp, total = metrics(px_t)
    if total > limit_w and total > 0:
        px_t = px_t * limit_w / total
        ft, fm, tw, fs, fms, sw, gp, total = metrics(px_t)

    date_str = f"{now.year}年{now.month}月{now.day}日  星期{_WEEKDAYS_CN[now.weekday()]}"
    fdate = make(max(11.0, px_t * 0.15), QFont.Weight.Medium)
    fmd = QFontMetricsF(fdate)
    dw = fmd.horizontalAdvance(date_str)
    dgap = 0.0
    if show_date:
        if dw > limit_w and dw > 0:
            fdate = make(max(9.0, px_t * 0.15 * limit_w / dw), QFont.Weight.Medium)
            fmd = QFontMetricsF(fdate)
            dw = fmd.horizontalAdvance(date_str)
        dgap = h * 0.045

    block_h = fm.height() + ((fmd.height() + dgap) if show_date else 0.0)
    top = (h - block_h) / 2.0
    x0 = (w - total) / 2.0
    base_y = top + ((fmd.height() + dgap) if show_date else 0.0) + fm.ascent()

    def draw(text, font, x, y):
        p.setFont(font)
        if shadow is not None:
            off = max(1.0, h * 0.004)
            p.setPen(shadow)
            p.drawText(QPointF(x + off, y + off), text)
        p.setPen(fg)
        p.drawText(QPointF(x, y), text)

    if show_date:
        draw(date_str, fdate, (w - dw) / 2.0, top + fmd.ascent())
    draw(t_str, ft, x0, base_y)
    if show_sec and fs is not None:
        draw(s_str, fs, x0 + tw + gp, base_y)

    if hint:
        fh = make(max(10.0, h * 0.032), QFont.Weight.Normal)
        p.setFont(fh)
        p.setPen(QColor(0, 0, 0, 130) if dark_text else QColor(255, 255, 255, 150))
        p.drawText(QRectF(0, h - h * 0.09, w - w * 0.03, h * 0.07),
                   Qt.AlignRight | Qt.AlignVCenter, hint)


class ClockWindow(QWidget):
    """全屏桌面电子钟：底色或相册图片作背景，显示秒 / 日期可选，双击或按 Esc 退出。"""

    def __init__(self, store: Store):
        super().__init__(None, Qt.FramelessWindowHint | Qt.WindowStaysOnTopHint)
        self.store = store
        self.setWindowTitle("自律岛 · 大屏时钟")
        self.setAttribute(Qt.WA_QuitOnClose, False)
        self.setFocusPolicy(Qt.StrongFocus)
        self._photo_path: str | None = None
        self._photo: QPixmap | None = None
        self._hint_until = 0.0
        self._timer = QTimer(self)
        self._timer.setInterval(200)
        self._timer.timeout.connect(self.update)

    def show_full(self, screen=None):
        screen = screen or QApplication.primaryScreen()
        self._photo_path = None
        self._hint_until = time.time() + 4.0
        self.setCursor(Qt.BlankCursor)
        if screen is not None:
            self.setGeometry(screen.geometry())
        self.showFullScreen()
        self.raise_()
        self.activateWindow()
        self.setFocus()
        self._timer.start()
        self.update()

    def paintEvent(self, e):
        p = QPainter(self)
        path = str(self.store.data.get("clock_photo") or "")
        if path != self._photo_path:
            self._photo_path = path
            self._photo = _load_clock_photo(path)
        hint = "双击屏幕或按 Esc 退出" if time.time() < self._hint_until else ""
        _paint_clock_face(p, self.width(), self.height(), self.store.data, self._photo, hint=hint)
        p.end()

    def keyPressEvent(self, e):
        if e.key() in (Qt.Key_Escape, Qt.Key_Space, Qt.Key_Return, Qt.Key_Enter):
            self.close()
        else:
            super().keyPressEvent(e)

    def mouseDoubleClickEvent(self, e):
        if e.button() == Qt.LeftButton:
            self.close()

    def closeEvent(self, e):
        self._timer.stop()
        self.unsetCursor()
        super().closeEvent(e)


class ClockPreview(QWidget):
    """设置页里的大屏时钟预览（实时）。"""

    def __init__(self, store: Store):
        super().__init__()
        self.store = store
        self.setMinimumHeight(150)
        self.setMaximumHeight(190)
        self._photo_path: str | None = None
        self._photo: QPixmap | None = None

    def paintEvent(self, e):
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing, True)
        w, h = self.width(), self.height()
        clip = QPainterPath()
        clip.addRoundedRect(QRectF(0, 0, w, h), 18, 18)
        p.setClipPath(clip)
        path = str(self.store.data.get("clock_photo") or "")
        if path != self._photo_path:
            self._photo_path = path
            self._photo = _load_clock_photo(path)
        _paint_clock_face(p, w, h, self.store.data, self._photo)
        p.end()


class AddTodoDialog(ThemedDialog):
    """新建待办：按时长（分+秒 / 快捷时长）或按截止时刻。"""
    QUICK_MIN = [15, 25, 45, 60]

    def __init__(self, parent, pal: dict):
        super().__init__(parent, pal, "新建待办")
        self.result = None
        self.v.addWidget(QLabel("待办名称"))
        self.name = QLineEdit()
        self.name.setPlaceholderText("例如：写周报 / 背单词 / 泡茶")
        self.name.setMaxLength(24)
        self.v.addWidget(self.name)

        self.v.addWidget(QLabel("计时方式"))
        self.mode = QComboBox()
        self.mode.addItems(["按时长", "按截止时刻"])
        self.v.addWidget(self.mode)

        self.stack = QStackedWidget()
        # 页 0：按时长
        p0 = QWidget()
        l0 = QVBoxLayout(p0)
        l0.setContentsMargins(0, 0, 0, 0)
        l0.setSpacing(8)
        qrow = QHBoxLayout()
        qrow.setSpacing(6)
        for m in self.QUICK_MIN:
            b = chip(f"{m} 分")
            b.setStyleSheet("padding: 7px 2px; font-size: 12px;")
            b.clicked.connect(lambda checked=False, mm=m: self._quick(mm))
            qrow.addWidget(b)
        l0.addLayout(qrow)
        drow, dh = hrow()
        dh.addWidget(QLabel("时长"))
        self.min_spin = QSpinBox()
        self.min_spin.setRange(0, 1440)
        self.min_spin.setValue(25)
        self.sec_spin = QSpinBox()
        self.sec_spin.setRange(0, 59)
        self.sec_spin.setValue(0)
        dh.addWidget(self.min_spin, 1)
        dh.addWidget(QLabel("分"))
        dh.addWidget(self.sec_spin, 1)
        dh.addWidget(QLabel("秒"))
        l0.addWidget(drow)
        self.stack.addWidget(p0)
        # 页 1：按截止时刻
        p1 = QWidget()
        l1 = QVBoxLayout(p1)
        l1.setContentsMargins(0, 0, 0, 0)
        l1.setSpacing(8)
        l1.addWidget(muted_label("从现在到截止时刻就是倒计时总时长；到点后提醒你。"))
        self.dt_edit = QDateTimeEdit()
        self.dt_edit.setCalendarPopup(True)
        self.dt_edit.setDisplayFormat("yyyy-MM-dd  HH:mm")
        self.dt_edit.setDateTime(QDateTime.currentDateTime().addSecs(3600))
        self.dt_edit.setMinimumDateTime(QDateTime.currentDateTime())
        l1.addWidget(self.dt_edit)
        self.stack.addWidget(p1)
        self.v.addWidget(self.stack)

        self.err = QLabel("")
        self.err.setStyleSheet("color: #D64545; font-size: 12px;")
        self.err.setWordWrap(True)
        self.err.hide()
        self.v.addWidget(self.err)

        btns = QHBoxLayout()
        btns.addStretch(1)
        c = ghost("取消")
        c.clicked.connect(self.reject)
        ok = primary("添加")
        ok.clicked.connect(self._ok)
        btns.addWidget(c)
        btns.addWidget(ok)
        self.v.addLayout(btns)
        self.mode.currentIndexChanged.connect(self._on_mode)

    def _on_mode(self, i: int):
        self.stack.setCurrentIndex(1 if i == 1 else 0)
        self.err.hide()

    def _quick(self, m: int):
        self.min_spin.setValue(m)
        self.sec_spin.setValue(0)

    def _ok(self):
        name = self.name.text().strip()
        if not name:
            self.name.setFocus()
            return
        if self.mode.currentIndex() == 0:
            dur = int(self.min_spin.value()) * 60 + int(self.sec_spin.value())
            if dur <= 0:
                self.err.setText("时长需要大于 0 秒。")
                self.err.show()
                return
            self.result = {"name": name, "mode": "duration", "duration_sec": dur, "deadline_at": 0}
        else:
            ts = int(self.dt_edit.dateTime().toSecsSinceEpoch())
            if ts <= int(time.time()):
                self.err.setText("截止时刻已经过去了，请选一个未来的时间。")
                self.err.show()
                return
            self.result = {"name": name, "mode": "deadline", "duration_sec": 0, "deadline_at": ts}
        self.accept()


# --------------------------------------------------------------------------- 屏幕使用（时钟页）
_USAGE_APP_COLORS = ["#2BAE67", "#1F2024", "#FB7299", "#3B82F6", "#E07A5F", "#8B5CF6", "#0EA5E9", "#F59E0B"]


def _fmt_usage(seconds: int) -> str:
    sec = max(0, int(seconds))
    if sec < 60:
        return "0 分钟" if sec <= 0 else "不到 1 分钟"
    mins = sec // 60
    h, m = divmod(mins, 60)
    if h > 0 and m > 0:
        return f"{h} 小时 {m} 分"
    if h > 0:
        return f"{h} 小时"
    return f"{m} 分钟"


def _fmt_minutes(minutes: int) -> str:
    m = max(1, int(minutes))
    h, r = divmod(m, 60)
    if h > 0 and r > 0:
        return f"{h} 小时 {r} 分"
    if h > 0:
        return f"{h} 小时"
    return f"{m} 分钟"


class UsageBars(QWidget):
    """近 7 日使用时长柱状图，最右一根是今天。"""

    def __init__(self, store: Store, monitor=None, accent: str = "#1F7A5C", parent=None):
        super().__init__(parent)
        self.store = store
        self.monitor = monitor
        self.accent = accent
        self.setFixedHeight(94)

    def paintEvent(self, e):
        pend = self.monitor.pending() if self.monitor is not None else None
        days = self.store.usage_range_days(7, pend)
        vals = [v for _, v in days]
        mx = max(vals + [1])
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing, True)
        w, h = self.width(), self.height()
        pad_top, pad_bottom = 16, 18
        gap = 8.0
        bw = max(6.0, (w - gap * 6) / 7.0)
        base = h - pad_bottom
        wk = "一二三四五六日"
        for i, (day_s, v) in enumerate(days):
            x = i * (bw + gap)
            bh = max(3.0, (base - pad_top) * (v / mx)) if v > 0 else 2.0
            is_today = i == 6
            p.setPen(Qt.NoPen)
            p.setBrush(QColor(self.accent) if is_today else QColor("#B4DACB"))
            p.drawRoundedRect(QRectF(x, base - bh, bw, bh), 4, 4)
            try:
                dd = dt.date.fromisoformat(day_s)
                label = "今" if is_today else wk[dd.weekday()]
            except Exception:
                label = "今" if is_today else "·"
            f = QFont("Microsoft YaHei UI")
            f.setPixelSize(10)
            f.setBold(is_today)
            p.setFont(f)
            p.setPen(QColor(self.accent) if is_today else QColor("#8C9794"))
            p.drawText(QRectF(x - 6, base + 2, bw + 12, 15), Qt.AlignHCenter | Qt.AlignTop, label)
            if is_today and v > 0:
                txt = _fmt_usage(v).replace(" 分钟", "分").replace(" 小时 ", "h").replace(" 小时", "h")
                f2 = QFont("Microsoft YaHei UI")
                f2.setPixelSize(10)
                f2.setBold(True)
                p.setFont(f2)
                p.setPen(QColor(self.accent))
                p.drawText(QRectF(x - 26, base - bh - 16, bw + 52, 15), Qt.AlignHCenter | Qt.AlignBottom, txt)
        p.end()


class RemindDialog(ThemedDialog):
    """使用提醒：今日额度 / 倒计时两种模式，时长与震动可调。"""

    def __init__(self, parent, pal: dict, store: Store, monitor=None):
        super().__init__(parent, pal, "使用提醒")
        self.store = store
        self.monitor = monitor
        self.result = None
        d = store.data
        self.mode = str(d.get("usage_remind_mode") or "quota")
        self.minutes = int(d.get("usage_remind_minutes") or 60)
        self.v.addWidget(muted_label("到点后悬浮窗会变深红并显示「时间到」；轻点悬浮窗，或在时钟页点「知道了」即可解除。"))
        self.v.addWidget(QLabel("提醒方式"))
        mrow = QHBoxLayout()
        mrow.setSpacing(8)
        self.mode_chips: dict[str, QPushButton] = {}
        for key, label in (("quota", "今日额度"), ("countdown", "倒计时")):
            b = chip(label, True)
            b.clicked.connect(lambda checked=False, k=key: self._set_mode(k))
            mrow.addWidget(b)
            self.mode_chips[key] = b
        self.v.addLayout(mrow)
        self.mode_desc = muted_label("")
        self.v.addWidget(self.mode_desc)
        self.v.addWidget(QLabel("时长"))
        qrow = QHBoxLayout()
        qrow.setSpacing(6)
        self.quick_chips: list[tuple[int, QPushButton]] = []
        for m in (15, 30, 60, 90, 120):
            b = chip(f"{m} 分")
            b.setStyleSheet("padding: 6px 2px; font-size: 12px;")
            b.clicked.connect(lambda checked=False, mm=m: self._set_minutes(mm))
            qrow.addWidget(b)
            self.quick_chips.append((m, b))
        self.v.addLayout(qrow)
        self.spin = QSpinBox()
        self.spin.setRange(1, 600)
        self.spin.setValue(self.minutes)
        self.spin.setSuffix(" 分钟")
        self.spin.valueChanged.connect(self._on_spin)
        self.v.addWidget(self.spin)
        self.vib = QCheckBox("震动提醒")
        self.vib.setChecked(bool(d.get("usage_remind_vibrate", True)))
        self.v.addWidget(self.vib)
        self.info = muted_label("")
        self.info.setWordWrap(True)
        self.v.addWidget(self.info)
        btns = QHBoxLayout()
        btns.addStretch(1)
        c = ghost("取消")
        c.clicked.connect(self.reject)
        self.ok = primary("开启提醒")
        self.ok.clicked.connect(self._ok)
        btns.addWidget(c)
        btns.addWidget(self.ok)
        self.v.addLayout(btns)
        self.setMinimumWidth(380)
        self._sync()

    def _set_mode(self, key: str):
        self.mode = key
        self._sync()

    def _set_minutes(self, m: int):
        self.minutes = int(m)
        self.spin.blockSignals(True)
        self.spin.setValue(self.minutes)
        self.spin.blockSignals(False)
        self._sync()

    def _on_spin(self, v: int):
        self.minutes = int(v)
        self._sync()

    def _sync(self):
        for k, b in self.mode_chips.items():
            b.setChecked(k == self.mode)
        for m, b in self.quick_chips:
            b.setChecked(m == self.minutes)
        if self.mode == "quota":
            self.mode_desc.setText("每天使用电脑累计达到额度时提醒一次")
            self.ok.setText("开启提醒")
        else:
            self.mode_desc.setText("从现在开始倒计时，时间到提醒一次")
            self.ok.setText("开始倒计时提醒")
        pend = self.monitor.pending() if self.monitor is not None else None
        today = self.store.usage_today_seconds(pend)
        if self.mode == "quota":
            limit = self.minutes * 60
            if limit <= today:
                self.info.setStyleSheet("color: #B23A3A; font-size: 12px;")
                self.info.setText(f"今日已用 {_fmt_usage(today)}，已超过该额度，开启后会立刻提醒。")
            else:
                self.info.setStyleSheet("")
                self.info.setText(f"今日已用 {_fmt_usage(today)}，额度还剩 {_fmt_usage(limit - today)}。")
        else:
            self.info.setStyleSheet("")
            self.info.setText(f"将在 {_fmt_minutes(self.minutes)}后提醒；同一时刻只跑一个倒计时提醒。")

    def _ok(self):
        self.result = (self.mode, int(self.minutes), bool(self.vib.isChecked()))
        self.accept()


class ClockPage(QScrollArea):
    """时钟页：上面「屏幕使用」（今日/近7日、使用提醒、各应用明细），下面「大屏时钟」。"""

    def __init__(self, store: Store, pal: dict, monitor=None):
        super().__init__()
        self.store = store
        self.pal = pal
        self.monitor = monitor
        self._range = 0            # 0 今日 / 1 近7日
        self._expanded = False     # 各应用明细是否展开
        self._clock_win: ClockWindow | None = None
        self._app_sig: str | None = None
        self.setWidgetResizable(True)
        self.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)

        host = QWidget()
        self.setWidget(host)
        v = QVBoxLayout(host)
        v.setContentsMargins(16, 6, 16, 16)
        v.setSpacing(12)

        # ---------- 屏幕使用 ----------
        ucard = Card()
        head = QHBoxLayout()
        head.addWidget(section_label("屏幕使用"))
        head.addStretch(1)
        self.range_chips: list[QPushButton] = []
        for i, label in enumerate(("今日", "近7日")):
            b = chip(label, True)
            b.setFixedHeight(30)
            b.clicked.connect(lambda checked=False, idx=i: self._set_range(idx))
            head.addWidget(b)
            self.range_chips.append(b)
        ucard.v.addLayout(head)

        self.alert_row = QWidget()
        al = QHBoxLayout(self.alert_row)
        al.setContentsMargins(10, 6, 8, 6)
        al.setSpacing(8)
        self.alert_lbl = QLabel("⏰ 时间到啦，放下电脑歇一会儿吧")
        self.alert_lbl.setStyleSheet("color: #9B2F2F; font-size: 13px; font-weight: 700;")
        self.alert_lbl.setWordWrap(True)
        al.addWidget(self.alert_lbl, 1)
        ack = ghost("知道了")
        ack.clicked.connect(self._dismiss_alert)
        al.addWidget(ack)
        self.alert_row.setStyleSheet("QWidget { background: #FBE6E6; border-radius: 12px; }")
        self.alert_row.hide()
        ucard.v.addWidget(self.alert_row)

        self.total_lbl = QLabel("0 分钟")
        self.total_lbl.setStyleSheet("font-size: 28px; font-weight: 700;")
        ucard.v.addWidget(self.total_lbl)
        self.sub_lbl = muted_label("今日已用")
        ucard.v.addWidget(self.sub_lbl)
        self.bars = UsageBars(store, monitor, accent=pal["accent"])
        self.bars.hide()
        ucard.v.addWidget(self.bars)

        rrow = QHBoxLayout()
        rrow.setSpacing(8)
        rt = QVBoxLayout()
        rt.setSpacing(2)
        self.remind_title = QLabel("使用提醒 · 今日额度")
        self.remind_title.setStyleSheet("font-size: 13px; font-weight: 700;")
        self.remind_desc = muted_label("")
        self.remind_desc.setWordWrap(True)
        rt.addWidget(self.remind_title)
        rt.addWidget(self.remind_desc)
        rrow.addLayout(rt, 1)
        self.remind_btn = ghost("设置")
        self.remind_btn.clicked.connect(self._open_remind)
        rrow.addWidget(self.remind_btn)
        self.remind_switch = ToggleSwitch(pal)
        self.remind_switch.clicked.connect(self._toggle_remind)
        rrow.addWidget(self.remind_switch)
        ucard.v.addLayout(rrow)
        self.prog = QProgressBar()
        self.prog.setRange(0, 1000)
        self.prog.setTextVisible(False)
        self.prog.setFixedHeight(6)
        ucard.v.addWidget(self.prog)

        self.detail_btn = ghost("查看各应用明细 ▾")
        self.detail_btn.clicked.connect(self._toggle_detail)
        ucard.v.addWidget(self.detail_btn)
        self.app_host = QWidget()
        self.app_box = QVBoxLayout(self.app_host)
        self.app_box.setContentsMargins(0, 2, 0, 0)
        self.app_box.setSpacing(7)
        self.app_host.hide()
        ucard.v.addWidget(self.app_host)
        v.addWidget(ucard)

        # ---------- 大屏时钟 ----------
        ccard = Card()
        ccard.v.addWidget(section_label("大屏时钟"))
        ccard.v.addWidget(muted_label("全屏桌面电子钟：底色可换，也可以用你相册里的图片；显示秒、显示日期可分别开关。"))
        self.preview = ClockPreview(store)
        ccard.v.addWidget(self.preview)
        go = primary("进入大屏时钟")
        go.setFixedHeight(38)
        go.clicked.connect(self._open_fullscreen)
        ccard.v.addWidget(go)
        opts, oh = hrow()
        self.sec_chip = chip("显示秒", True)
        self.date_chip = chip("显示日期", True)
        self.sec_chip.clicked.connect(lambda: self._set_flag("clock_show_seconds", self.sec_chip.isChecked()))
        self.date_chip.clicked.connect(lambda: self._set_flag("clock_show_date", self.date_chip.isChecked()))
        oh.addWidget(self.sec_chip)
        oh.addWidget(self.date_chip)
        ccard.v.addWidget(opts)
        ccard.v.addWidget(muted_label("底色"))
        self.bg_grid = ColorGrid(CLOCK_BG_PRESETS, pal, self._set_bg, cols=5)
        ccard.v.addWidget(self.bg_grid)
        self.bg_custom = ghost("自定义底色…")
        self.bg_custom.clicked.connect(self._pick_bg)
        ccard.v.addWidget(self.bg_custom)
        ccard.v.addWidget(muted_label("相册图片（作为大屏时钟背景，会自动压暗 30% 让时间更清晰）"))
        prow, ph = hrow()
        pick = ghost("选择图片…")
        pick.clicked.connect(self._pick_photo)
        self.photo_label = muted_label("未选择图片")
        self.photo_label.setWordWrap(False)
        clear = ghost("清除")
        clear.clicked.connect(lambda: self.store.update(clock_photo=""))
        ph.addWidget(pick)
        ph.addWidget(self.photo_label, 1)
        ph.addWidget(clear)
        ccard.v.addWidget(prow)
        v.addWidget(ccard)
        v.addStretch(1)

        self._timer = QTimer(self)
        self._timer.setInterval(2000)
        self._timer.timeout.connect(self._refresh_usage)
        self._timer.start()
        self.store.changed.connect(self._on_store)
        self.refresh(force=True)

    # ---------- 大屏时钟设置 ----------
    def _set_flag(self, key: str, val: bool):
        self.store.update(**{key: bool(val)})

    def _set_bg(self, col: str):
        self.store.update(clock_bg=col)

    def _pick_bg(self):
        cur = QColor(str(self.store.data.get("clock_bg") or "#0D1613"))
        col = QColorDialog.getColor(cur, self.window(), "选择大屏时钟底色")
        if col.isValid():
            self.store.update(clock_bg=col.name())

    def _pick_photo(self):
        cur = str(self.store.data.get("clock_photo") or "")
        start = os.path.dirname(cur) if cur and os.path.isdir(os.path.dirname(cur)) else ""
        path, _ = QFileDialog.getOpenFileName(
            self.window(), "选择大屏时钟背景图片", start,
            "图片文件 (*.png *.jpg *.jpeg *.bmp *.webp *.gif)",
        )
        if path:
            saved = self.store.import_photo(path, "clock")
            if saved:
                self.store.update(clock_photo=saved)

    def _open_fullscreen(self):
        if self._clock_win is None:
            self._clock_win = ClockWindow(self.store)
        scr = None
        win = self.window()
        if win is not None:
            try:
                scr = win.screen()
            except Exception:
                scr = None
        self._clock_win.show_full(scr)

    # ---------- 屏幕使用 ----------
    def _set_range(self, idx: int):
        self._range = 0 if idx == 0 else 1
        self._refresh_usage()

    def _toggle_detail(self):
        self._expanded = not self._expanded
        self.app_host.setVisible(self._expanded)
        self.detail_btn.setText("收起各应用明细 ▴" if self._expanded else "查看各应用明细 ▾")
        self._app_sig = None
        self._refresh_usage()

    def _toggle_remind(self):
        on = bool(self.remind_switch.isChecked())
        if on:
            self.store.remind_set(on=True, mode=str(self.store.data.get("usage_remind_mode") or "quota"),
                                  minutes=int(self.store.data.get("usage_remind_minutes") or 60), start=True)
        else:
            self.store.remind_set(on=False)
        self._refresh_usage()

    def _open_remind(self):
        dlg = RemindDialog(self.window(), self.pal, self.store, self.monitor)
        if dlg.exec() and dlg.result:
            mode, minutes, vib = dlg.result
            self.store.remind_set(on=True, mode=mode, minutes=minutes, vibrate=vib, start=True)
            self._refresh_usage()

    def _dismiss_alert(self):
        self.store.remind_dismiss()
        self._refresh_usage()

    def _clear_app_rows(self):
        while self.app_box.count():
            item = self.app_box.takeAt(0)
            w = item.widget()
            if w is not None:
                w.hide()
                w.setParent(None)
                w.deleteLater()

    def _rebuild_app_rows(self, apps: list[tuple[str, int]]):
        self._clear_app_rows()
        if not apps:
            self.app_box.addWidget(muted_label("暂时没有应用使用记录（打包运行时会统计前台程序）。"))
            return
        mx = max([v for _, v in apps] + [1])
        for i, (name, sec) in enumerate(apps[:8]):
            row = QWidget()
            h = QHBoxLayout(row)
            h.setContentsMargins(0, 0, 0, 0)
            h.setSpacing(8)
            dot = QLabel(name[:1])
            dot.setAlignment(Qt.AlignCenter)
            dot.setFixedSize(22, 22)
            col = _USAGE_APP_COLORS[i % len(_USAGE_APP_COLORS)]
            dot.setStyleSheet(f"background: {col}; color: white; border-radius: 6px; font-size: 11px; font-weight: 700;")
            h.addWidget(dot)
            nm = QLabel(name)
            nm.setFixedWidth(88)
            nm.setToolTip(name)
            fm = QFontMetricsF(nm.font())
            nm.setText(fm.elidedText(name, Qt.ElideRight, 84))
            h.addWidget(nm)
            bar = QProgressBar()
            bar.setRange(0, 1000)
            bar.setValue(int(sec * 1000 / mx))
            bar.setTextVisible(False)
            bar.setFixedHeight(6)
            h.addWidget(bar, 1)
            val = QLabel(_fmt_usage(sec))
            val.setStyleSheet(f"color: {self.pal['muted']}; font-size: 11px;")
            val.setAlignment(Qt.AlignRight | Qt.AlignVCenter)
            val.setFixedWidth(84)
            h.addWidget(val)
            self.app_box.addWidget(row)

    def _refresh_usage(self):
        d = self.store.data
        pend = self.monitor.pending() if self.monitor is not None else None
        days = self.store.usage_range_days(7, pend)
        today = days[-1][1] if days else 0
        week = sum(v for _, v in days)
        shown = today if self._range == 0 else week
        self.total_lbl.setText(_fmt_usage(shown))
        if self._range == 0:
            self.sub_lbl.setText("今日已用")
        else:
            self.sub_lbl.setText(f"近7日累计 · 日均 {_fmt_usage(week // 7)}")
        self.bars.setVisible(self._range == 1)
        for i, b in enumerate(self.range_chips):
            b.setChecked(i == self._range)
        if self._range == 1:
            self.bars.update()

        mode = str(d.get("usage_remind_mode") or "quota")
        minutes = int(d.get("usage_remind_minutes") or 60)
        limit = max(1, minutes) * 60
        cd_end_ms = int(d.get("usage_remind_cd_end") or 0)
        now_ms = int(time.time() * 1000)
        self.remind_title.setText("使用提醒 · " + ("倒计时" if mode == "countdown" else "今日额度"))
        if mode == "countdown":
            if cd_end_ms > now_ms:
                desc = f"还剩 {_fmt_remaining(cd_end_ms - now_ms)}后提醒"
                frac = max(0.0, min(1.0, (cd_end_ms - now_ms) / (limit * 1000.0)))
            else:
                desc = f"{_fmt_minutes(minutes)}后提醒"
                frac = 0.0
        else:
            left = max(0, limit - today)
            desc = f"每日上限 {_fmt_minutes(minutes)} · " + ("今日额度已用完" if left <= 0 else f"今日还剩 {_fmt_usage(left)}")
            frac = max(0.0, min(1.0, today / float(limit)))
        self.remind_desc.setText(desc)
        self.remind_switch.setChecked(bool(d.get("usage_remind_on")))
        self.prog.setValue(int(frac * 1000))
        self.alert_row.setVisible(bool(d.get("usage_alert_active")))

        if self._expanded:
            sig = f"{self._range}|{today}|{week}|" + ",".join(f"{k}:{v}" for k, v in self.store.usage_apps(1 if self._range == 0 else 7, pend))
            if sig != self._app_sig:
                self._app_sig = sig
                apps = self.store.usage_apps(1 if self._range == 0 else 7, pend)
                self._rebuild_app_rows(apps)

    # ---------- 刷新 ----------
    def _on_store(self):
        self.refresh()

    def _sync_clock_ui(self):
        d = self.store.data
        self.sec_chip.setChecked(bool(d.get("clock_show_seconds", True)))
        self.date_chip.setChecked(bool(d.get("clock_show_date", True)))
        self.bg_grid.set_current(str(d.get("clock_bg") or ""))
        path = str(d.get("clock_photo") or "")
        self.photo_label.setText(os.path.basename(path) if path else "未选择图片")
        self.photo_label.setToolTip(path)

    def refresh(self, force: bool = False):
        self._sync_clock_ui()
        self.preview.update()
        self._refresh_usage()
        if self.monitor is None:
            try:
                self.store.check_reminder(self.store.usage_today_seconds(None))
            except Exception:
                pass


# --------------------------------------------------------------------------- 待办页（待办清单 + 待办番茄钟）
class PlanRow(QFrame):
    """待办清单的一行：单击划掉 / 恢复（多选模式下勾选），长按约 0.5 秒进入多选。"""

    clicked = Signal(str)
    long_pressed = Signal(str)

    def __init__(self, item: dict, pal: dict, select_mode: bool = False, picked: bool = False, parent=None):
        super().__init__(parent)
        self.item = item
        self.pal = pal
        self.select_mode = select_mode
        self.picked = picked
        self._long_fired = False
        self._timer = QTimer(self)
        self._timer.setSingleShot(True)
        self._timer.setInterval(480)
        self._timer.timeout.connect(self._fire_long)
        self.setCursor(Qt.PointingHandCursor)
        self.setFixedHeight(42)
        self._apply_style()

    def _apply_style(self):
        bg = self.pal["accent_soft"] if self.picked else "transparent"
        self.setStyleSheet(
            f"PlanRow {{ background: {bg}; border: none; border-bottom: 1px solid {self.pal['outline']}; }}"
        )

    def mousePressEvent(self, e):
        if e.button() == Qt.LeftButton:
            self._long_fired = False
            self._timer.start()
            e.accept()
        else:
            super().mousePressEvent(e)

    def mouseReleaseEvent(self, e):
        if e.button() == Qt.LeftButton:
            self._timer.stop()
            if not self._long_fired:
                self.clicked.emit(str(self.item.get("id")))
            e.accept()
        else:
            super().mouseReleaseEvent(e)

    def _fire_long(self):
        self._long_fired = True
        self.long_pressed.emit(str(self.item.get("id")))

    def paintEvent(self, e):
        p = QPainter(self)
        p.setRenderHint(QPainter.Antialiasing, True)
        w, h = self.width(), self.height()
        done = bool(self.item.get("done"))
        accent = QColor(self.pal["accent"])
        if self.select_mode:
            cx, cy, r = 24.0, h / 2.0, 9.0
            if self.picked:
                p.setPen(Qt.NoPen)
                p.setBrush(accent)
                p.drawEllipse(QPointF(cx, cy), r, r)
                p.setPen(QPen(QColor("white"), 1.8, Qt.SolidLine, Qt.RoundCap, Qt.RoundJoin))
                p.drawLine(QPointF(cx - 4.2, cy), QPointF(cx - 1.2, cy + 3.4))
                p.drawLine(QPointF(cx - 1.2, cy + 3.4), QPointF(cx + 4.4, cy - 3.2))
            else:
                p.setBrush(Qt.NoBrush)
                p.setPen(QPen(QColor("#B9C6C1"), 1.8))
                p.drawEllipse(QPointF(cx, cy), r, r)
            tx = 44.0
            right_pad = 16.0
        else:
            bx, s = w - 34.0, 20.0
            by = h / 2.0 - s / 2.0
            if done:
                p.setPen(Qt.NoPen)
                p.setBrush(accent)
                p.drawRoundedRect(QRectF(bx, by, s, s), 6, 6)
                p.setPen(QPen(QColor("white"), 2.0, Qt.SolidLine, Qt.RoundCap, Qt.RoundJoin))
                p.drawLine(QPointF(bx + 4.4, by + 10.4), QPointF(bx + 8.4, by + 14.2))
                p.drawLine(QPointF(bx + 8.4, by + 14.2), QPointF(bx + 15.4, by + 6.2))
            else:
                p.setPen(QPen(QColor("#B9C6C1"), 1.8))
                p.setBrush(Qt.NoBrush)
                p.drawRoundedRect(QRectF(bx, by, s, s), 6, 6)
            tx = 16.0
            right_pad = 54.0
        f = QFont("Microsoft YaHei UI")
        f.setPixelSize(14)
        f.setStrikeOut(done)
        p.setFont(f)
        p.setPen(QColor(self.pal["subtle"]) if done else QColor(self.pal["text"]))
        max_w = max(40.0, w - tx - right_pad)
        txt = QFontMetricsF(f).elidedText(str(self.item.get("text") or ""), Qt.ElideRight, max_w)
        p.drawText(QRectF(tx, 0, max_w, h), Qt.AlignVCenter | Qt.AlignLeft, txt)
        p.end()


class PlanPage(QScrollArea):
    """待办页：待办清单（未完成 / 已完成，长按多选删除）+ 待办番茄钟（原时钟页的倒计时）。"""

    def __init__(self, store: Store, pal: dict):
        super().__init__()
        self.store = store
        self.pal = pal
        self._selected: set[str] = set()
        self._select_mode = False
        self._cd_sig: str | None = None
        self._plan_sig: str | None = None
        self._finished_text = ""
        self.cd_time_lbl: QLabel | None = None
        self.cd_bar: QProgressBar | None = None
        self.cd_pause_btn: QPushButton | None = None
        self.cd_detail_lbl: QLabel | None = None
        self.setWidgetResizable(True)
        self.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)

        host = QWidget()
        self.setWidget(host)
        v = QVBoxLayout(host)
        v.setContentsMargins(16, 6, 16, 16)
        v.setSpacing(12)

        # 添加一条待办
        addrow, ah = hrow()
        self.plan_input = QLineEdit()
        self.plan_input.setPlaceholderText("添加一条待办…")
        self.plan_input.setMaxLength(120)
        self.plan_input.returnPressed.connect(self._add_plan)
        ah.addWidget(self.plan_input, 1)
        addb = primary("＋")
        addb.setFixedSize(44, 38)
        addb.setStyleSheet("font-size: 20px; padding: 0;")
        addb.setToolTip("添加待办")
        addb.clicked.connect(self._add_plan)
        ah.addWidget(addb)
        v.addWidget(addrow)

        # 待办番茄钟（顶部：未运行时一行，运行时大卡）
        tcard = Card()
        self.cd_host = QWidget()
        self.cd_box = QVBoxLayout(self.cd_host)
        self.cd_box.setContentsMargins(0, 0, 0, 0)
        self.cd_box.setSpacing(8)
        tcard.v.addWidget(self.cd_host)
        v.addWidget(tcard)

        # 多选提示栏
        self.select_bar = QWidget()
        sl = QHBoxLayout(self.select_bar)
        sl.setContentsMargins(12, 6, 8, 6)
        sl.setSpacing(6)
        self.select_lbl = QLabel("已选 0 条")
        self.select_lbl.setStyleSheet(f"color: {pal['accent']}; font-size: 12px; font-weight: 700;")
        sl.addWidget(self.select_lbl, 1)
        allb = ghost("全选")
        allb.clicked.connect(self._select_all)
        sl.addWidget(allb)
        cancelb = ghost("取消")
        cancelb.clicked.connect(self._exit_select)
        sl.addWidget(cancelb)
        self.select_bar.setStyleSheet(f"QWidget {{ background: {pal['accent_soft']}; border-radius: 12px; }}")
        self.select_bar.hide()
        v.addWidget(self.select_bar)

        # 未完成
        hrow1 = QHBoxLayout()
        self.undone_title = section_label("未完成")
        self.undone_count = QLabel("0")
        self.undone_count.setStyleSheet(
            f"background: {pal['accent_soft']}; color: {pal['accent']}; border-radius: 9px;"
            " padding: 1px 7px; font-size: 11px; font-weight: 700;"
        )
        hrow1.addWidget(self.undone_title)
        hrow1.addWidget(self.undone_count)
        hrow1.addStretch(1)
        self.plan_hint = muted_label("点右侧方框划掉 · 长按一条进入多选删除")
        hrow1.addWidget(self.plan_hint)
        v.addLayout(hrow1)
        self.undone_host = QWidget()
        self.undone_box = QVBoxLayout(self.undone_host)
        self.undone_box.setContentsMargins(0, 0, 0, 0)
        self.undone_box.setSpacing(0)
        v.addWidget(self.undone_host)

        # 已完成
        hrow2 = QHBoxLayout()
        self.done_title = section_label("已完成")
        self.done_count = QLabel("0")
        self.done_count.setStyleSheet(
            f"background: {pal['field']}; color: {pal['muted']}; border-radius: 9px;"
            " padding: 1px 7px; font-size: 11px; font-weight: 700;"
        )
        hrow2.addWidget(self.done_title)
        hrow2.addWidget(self.done_count)
        hrow2.addStretch(1)
        self.done_hint = muted_label("点方框可恢复")
        hrow2.addWidget(self.done_hint)
        v.addLayout(hrow2)
        self.done_host = QWidget()
        self.done_box = QVBoxLayout(self.done_host)
        self.done_box.setContentsMargins(0, 0, 0, 0)
        self.done_box.setSpacing(0)
        v.addWidget(self.done_host)

        # 底部删除条
        self.del_bar = QWidget()
        dl = QHBoxLayout(self.del_bar)
        dl.setContentsMargins(12, 6, 8, 6)
        dl.setSpacing(8)
        self.del_lbl = QLabel("已选 0 条")
        self.del_lbl.setStyleSheet("color: #9B2F2F; font-size: 12px; font-weight: 600;")
        dl.addWidget(self.del_lbl, 1)
        self.del_btn = QPushButton("删除")
        self.del_btn.setCursor(Qt.PointingHandCursor)
        self.del_btn.setStyleSheet(
            "QPushButton { background: #D64545; color: white; border: none; border-radius: 14px;"
            " padding: 6px 14px; font-size: 12px; font-weight: 700; }"
            "QPushButton:disabled { background: #D9B4B4; }"
        )
        self.del_btn.clicked.connect(self._confirm_delete)
        dl.addWidget(self.del_btn)
        self.del_bar.setStyleSheet("QWidget { background: transparent; border: 1px solid #F0C2C2; border-radius: 14px; }")
        self.del_bar.hide()
        v.addWidget(self.del_bar)
        v.addStretch(1)

        self._timer = QTimer(self)
        self._timer.setInterval(200)
        self._timer.timeout.connect(self._tick)
        self.store.changed.connect(self._on_store)
        self.refresh(force=True)

    # ---------- 待办清单 ----------
    def _add_plan(self):
        text = self.plan_input.text().strip()
        if not text:
            return
        self.store.add_plan(text)
        self.plan_input.clear()

    def _clear_box(self, box: QVBoxLayout):
        while box.count():
            item = box.takeAt(0)
            w = item.widget()
            if w is not None:
                w.hide()
                w.setParent(None)
                w.deleteLater()

    def _rebuild_plans(self):
        self._clear_box(self.undone_box)
        self._clear_box(self.done_box)
        plans = self.store.data.get("plans") or []
        undone = [p for p in plans if not p.get("done")]
        done = [p for p in plans if p.get("done")]
        self.undone_count.setText(str(len(undone)))
        self.done_count.setText(str(len(done)))
        if undone:
            for p in undone:
                row = PlanRow(p, self.pal, self._select_mode, p.get("id") in self._selected)
                row.clicked.connect(self._on_row_clicked)
                row.long_pressed.connect(self._on_row_long)
                self.undone_box.addWidget(row)
        else:
            self.undone_box.addWidget(muted_label("还没有待办，写一条吧"))
        if done:
            for p in done:
                row = PlanRow(p, self.pal, self._select_mode, p.get("id") in self._selected)
                row.clicked.connect(self._on_row_clicked)
                row.long_pressed.connect(self._on_row_long)
                self.done_box.addWidget(row)
        else:
            self.done_box.addWidget(muted_label("划掉的待办会出现在这里"))
        self._sync_select_ui()

    def _sync_select_ui(self):
        n = len(self._selected)
        self.select_bar.setVisible(self._select_mode)
        self.del_bar.setVisible(self._select_mode)
        self.select_lbl.setText(f"已选 {n} 条")
        self.del_lbl.setText(f"已选 {n} 条")
        self.del_btn.setText(f"删除（{n}）")
        self.del_btn.setEnabled(n > 0)
        self.plan_hint.setVisible(not self._select_mode)
        self.done_hint.setVisible(not self._select_mode)
        self.plan_input.setEnabled(not self._select_mode)

    def _on_row_clicked(self, pid: str):
        if self._select_mode:
            if pid in self._selected:
                self._selected.discard(pid)
            else:
                self._selected.add(pid)
            self._rebuild_plans()
        else:
            self.store.toggle_plan(pid)

    def _on_row_long(self, pid: str):
        if not self._select_mode:
            self._select_mode = True
            self._selected = {pid}
        else:
            self._selected.add(pid)
        self._rebuild_plans()

    def _select_all(self):
        self._selected = {str(p.get("id")) for p in (self.store.data.get("plans") or [])}
        self._rebuild_plans()

    def _exit_select(self):
        self._select_mode = False
        self._selected = set()
        self._plan_sig = None
        self._rebuild_plans()

    def _confirm_delete(self):
        selected = [p for p in (self.store.data.get("plans") or []) if p.get("id") in self._selected]
        if not selected:
            return
        names = "、".join(f"「{p.get('text', '')}」" for p in selected[:8])
        more = "" if len(selected) <= 8 else f" 等 {len(selected)} 条"
        box = QMessageBox(self.window())
        box.setWindowTitle("删除待办")
        box.setText(f"删除选中的 {len(selected)} 条待办？\n{names}{more}\n删除后无法恢复。")
        box.setIcon(QMessageBox.Question)
        yes = box.addButton("删除", QMessageBox.DestructiveRole)
        box.addButton("取消", QMessageBox.RejectRole)
        box.exec()
        if box.clickedButton() is yes:
            self.store.delete_plans(self._selected)

    # ---------- 刷新 ----------
    def _on_store(self):
        self.refresh()

    def refresh(self, force: bool = False):
        d = self.store.data
        plan_sig = json.dumps(d.get("plans") or [], sort_keys=True, ensure_ascii=False)
        if force or plan_sig != self._plan_sig:
            self._plan_sig = plan_sig
            # 已删除的条目从选中集合里移除
            alive = {str(p.get("id")) for p in (d.get("plans") or [])}
            self._selected = {i for i in self._selected if i in alive}
            if not self._selected and self._select_mode and not force:
                # 删除完成：退出多选
                self._select_mode = False
            self._rebuild_plans()
        sig = "|".join([
            str(d.get("cd_id") or ""),
            "1" if d.get("cd_running") else "0",
            json.dumps(d.get("todos") or [], sort_keys=True, ensure_ascii=False),
        ])
        if force or sig != self._cd_sig:
            self._cd_sig = sig
            self._rebuild_cd()
        if d.get("cd_id"):
            if not self._timer.isActive():
                self._timer.start()
            self._tick()
        else:
            self._timer.stop()

    # ---------- 待办番茄钟 ----------
    def _clear_cd_box(self):
        self.cd_time_lbl = None
        self.cd_bar = None
        self.cd_pause_btn = None
        self.cd_detail_lbl = None
        self._clear_box(self.cd_box)

    def _todo_detail(self, todo: dict) -> str:
        if todo.get("mode") == "deadline":
            ts = int(todo.get("deadline_at") or 0)
            return f"截至 {target_datetime_text(ts)}" if ts > 0 else "未设置截止时刻"
        return f"时长 {_fmt_remaining(int(todo.get('duration_sec') or 0) * 1000)}"

    def _rebuild_cd(self):
        self._clear_cd_box()
        d = self.store.data
        if d.get("cd_id"):
            self._build_active(d)
            return
        if self._finished_text:
            lab = QLabel(self._finished_text)
            lab.setStyleSheet(f"color: {self.pal['accent']}; font-size: 13px; font-weight: 700;")
            lab.setWordWrap(True)
            self.cd_box.addWidget(lab)
        row, h = hrow()
        info = QVBoxLayout()
        info.setSpacing(2)
        title = QLabel("待办番茄钟")
        title.setStyleSheet("font-size: 14px; font-weight: 700;")
        info.addWidget(title)
        info.addWidget(muted_label("未开始 · 同一时刻只跑一个"))
        h.addLayout(info, 1)
        start = primary("开始")
        start.clicked.connect(self._pick_tomato)
        h.addWidget(start)
        self.cd_box.addWidget(row)

    def _pick_tomato(self):
        todos = self.store.data.get("todos") or []
        if not todos:
            self._add_todo()
            return
        menu = QMenu(self)
        now = time.time()
        for todo in todos:
            detail = self._todo_detail(todo)
            if todo.get("mode") == "deadline" and int(todo.get("deadline_at") or 0) <= now:
                detail = "已过期"
            act = menu.addAction(f"{todo.get('name', '待办')} · {detail}")
            act.triggered.connect(lambda checked=False, t=dict(todo): self._start_todo(t))
        menu.addSeparator()
        menu.addAction("＋ 新建番茄钟").triggered.connect(self._add_todo)
        btn = self.sender()
        if isinstance(btn, QWidget):
            menu.exec(btn.mapToGlobal(btn.rect().bottomLeft()))
        else:
            menu.exec(self.mapToGlobal(self.rect().center()))

    def _build_active(self, d: dict):
        name = str(d.get("cd_name") or "待办")
        nm = QLabel(f"⏳ {name}")
        nm.setStyleSheet("font-size: 15px; font-weight: 700;")
        nm.setWordWrap(True)
        self.cd_box.addWidget(nm)
        self.cd_time_lbl = QLabel("00:00")
        self.cd_time_lbl.setAlignment(Qt.AlignCenter)
        self.cd_time_lbl.setStyleSheet(
            "font-family: Consolas, 'Microsoft YaHei UI'; font-size: 40px; font-weight: 700;"
        )
        self.cd_box.addWidget(self.cd_time_lbl)
        self.cd_bar = QProgressBar()
        self.cd_bar.setRange(0, 1000)
        self.cd_bar.setTextVisible(False)
        self.cd_bar.setFixedHeight(10)
        self.cd_box.addWidget(self.cd_bar)
        self.cd_detail_lbl = muted_label("")
        self.cd_detail_lbl.setAlignment(Qt.AlignCenter)
        self.cd_box.addWidget(self.cd_detail_lbl)
        row, h = hrow()
        h.addStretch(1)
        self.cd_pause_btn = ghost("暂停")
        self.cd_pause_btn.setFixedWidth(92)
        self.cd_pause_btn.clicked.connect(self._toggle_pause)
        end = ghost("结束")
        end.setFixedWidth(92)
        end.clicked.connect(self._end_cd)
        h.addWidget(self.cd_pause_btn)
        h.addWidget(end)
        h.addStretch(1)
        self.cd_box.addWidget(row)

    def _tick(self):
        d = self.store.data
        if not d.get("cd_id"):
            return
        running = bool(d.get("cd_running"))
        if running:
            remaining = int(d.get("cd_end_at", 0)) - int(time.time() * 1000)
        else:
            remaining = int(d.get("cd_left", 0))
        if remaining <= 0:
            name = str(d.get("cd_name") or "待办")
            fresh = running and (-remaining) <= 20000
            self._finished_text = f"⏰ 「{name}」倒计时结束"
            self.store.cd_clear()
            if fresh:
                self._notify_finished(name)
            return
        total = max(1, int(d.get("cd_total") or 0))
        if self.cd_time_lbl is not None:
            self.cd_time_lbl.setText(_fmt_remaining(remaining))
        if self.cd_bar is not None:
            self.cd_bar.setValue(int(max(0, min(1000, remaining * 1000 / total))))
        if self.cd_detail_lbl is not None:
            state = "进行中" if running else "已暂停"
            self.cd_detail_lbl.setText(f"共 {_fmt_remaining(total)} · {state}")
        if self.cd_pause_btn is not None:
            self.cd_pause_btn.setText("暂停" if running else "继续")

    def _notify_finished(self, name: str):
        try:
            QApplication.beep()
        except Exception:
            pass
        win = self.window()
        tray = getattr(win, "tray", None) if win is not None else None
        if tray is not None:
            try:
                tray.showMessage("待办番茄钟结束", f"⏰ 「{name}」倒计时结束", 8000)
            except Exception:
                pass

    def _start_todo(self, todo: dict):
        ok, msg = self.store.cd_start(todo)
        if not ok:
            QMessageBox.information(self.window(), "无法开始番茄钟", msg)
            return
        self._finished_text = ""

    def _toggle_pause(self):
        if self.store.data.get("cd_running"):
            self.store.cd_pause()
        else:
            self.store.cd_resume()

    def _end_cd(self):
        name = str(self.store.data.get("cd_name") or "待办")
        box = QMessageBox(self.window())
        box.setWindowTitle("结束番茄钟")
        box.setText(f"确定结束「{name}」的倒计时吗？")
        box.setIcon(QMessageBox.Question)
        yes = box.addButton("结束", QMessageBox.DestructiveRole)
        box.addButton("继续计时", QMessageBox.RejectRole)
        box.exec()
        if box.clickedButton() is yes:
            self.store.cd_stop()

    def _add_todo(self):
        dlg = AddTodoDialog(self.window(), self.pal)
        if dlg.exec() and dlg.result:
            r = dlg.result
            todo = self.store.add_todo(r["name"], r["mode"], r["duration_sec"], r["deadline_at"])
            # 新建后直接开始这个番茄钟
            self._start_todo(todo)


# --------------------------------------------------------------------------- main window
class MainWindow(QWidget):
    def __init__(self, store: Store, overlay, monitor=None):
        super().__init__()
        self.store = store
        self.overlay = overlay
        self.usage_monitor = monitor
        self.pal = make_palette(store.data.get("app_bg", "#F4F1EA"))
        self.setObjectName("root")
        self.setWindowTitle("自律岛")
        self.resize(478, 840)
        self.setMinimumSize(420, 640)
        self._tray_tip_shown = False

        root = QVBoxLayout(self)
        root.setContentsMargins(0, 0, 0, 0)
        root.setSpacing(0)

        # Header
        header = QWidget()
        hv = QHBoxLayout(header)
        hv.setContentsMargins(18, 12, 14, 4)
        hv.setSpacing(8)
        title_box = QVBoxLayout()
        title_box.setSpacing(0)
        self.title_label = QLabel("自律岛")
        self.title_label.setObjectName("title")
        self.sub_label = QLabel(f"Windows 桌面版 · v{APP_VERSION}")
        self.sub_label.setProperty("subtle", True)
        title_box.addWidget(self.title_label)
        title_box.addWidget(self.sub_label)
        hv.addLayout(title_box, 1)
        self.overlay_btn = chip("悬浮窗 开", True)
        self.overlay_btn.setFixedHeight(32)
        self.overlay_btn.setSizePolicy(QSizePolicy.Fixed, QSizePolicy.Fixed)
        self.overlay_btn.clicked.connect(self._toggle_overlay)
        hv.addWidget(self.overlay_btn)
        root.addWidget(header)

        # Pages
        self.stack = QStackedWidget()
        self.island_page = IslandPage(store, overlay, self.pal)
        self.checkin_page = CheckinPage(store, self.pal)
        self.plan_page = PlanPage(store, self.pal)
        self.clock_page = ClockPage(store, self.pal, self.usage_monitor)
        self.appearance_page = AppearancePage(store, self.pal)
        self.stack.addWidget(self.island_page)
        self.stack.addWidget(self.checkin_page)
        self.stack.addWidget(self.plan_page)
        self.stack.addWidget(self.clock_page)
        self.stack.addWidget(self.appearance_page)
        root.addWidget(self.stack, 1)

        # Bottom nav
        nav = QFrame()
        nav.setObjectName("navbar")
        nh = QHBoxLayout(nav)
        nh.setContentsMargins(10, 6, 10, 8)
        nh.setSpacing(6)
        self.nav_group = QButtonGroup(self)
        self.nav_group.setExclusive(True)
        self.nav_btns = []
        for i, label in enumerate(["岛", "打卡", "待办", "时钟", "外观"]):
            b = QPushButton(label)
            b.setProperty("kind", "nav")
            b.setCheckable(True)
            b.setCursor(Qt.PointingHandCursor)
            b.setSizePolicy(QSizePolicy.Expanding, QSizePolicy.Fixed)
            b.clicked.connect(lambda checked=False, idx=i: self._switch_tab(idx))
            self.nav_group.addButton(b, i)
            nh.addWidget(b)
            self.nav_btns.append(b)
        self.nav_btns[0].setChecked(True)
        root.addWidget(nav)

        self._apply_theme()
        self.store.changed.connect(self._on_store_changed)
        self._sync_overlay_btn()

    # ---------- theme
    def _apply_theme(self):
        self.pal.clear()
        self.pal.update(make_palette(self.store.data.get("app_bg", "#F4F1EA")))
        self.setStyleSheet(build_qss(self.pal))
        for w in (self.island_page, self.checkin_page, self.plan_page, self.clock_page, self.appearance_page,
                  self.island_page.stage, self.appearance_page.preview, self.clock_page.preview):
            w.update()

    def _switch_tab(self, idx: int):
        self.stack.setCurrentIndex(idx)
        for i, b in enumerate(self.nav_btns):
            b.setChecked(i == idx)
        if idx == 0:
            self.island_page.refresh()
        elif idx == 1:
            self.checkin_page.refresh(force=True)
        elif idx == 2:
            self.plan_page.refresh()
        elif idx == 3:
            self.clock_page.refresh()
        else:
            self.appearance_page.refresh()

    # ---------- overlay
    def _toggle_overlay(self):
        visible = not bool(self.store.data.get("overlay_visible", True))
        self.store.update(overlay_visible=visible)
        self.overlay.setVisible(visible)
        self._sync_overlay_btn()

    def set_overlay_visible(self, visible: bool):
        self.store.update(overlay_visible=visible)
        self.overlay.setVisible(visible)
        self._sync_overlay_btn()

    def _sync_overlay_btn(self):
        visible = bool(self.store.data.get("overlay_visible", True)) and self.overlay.isVisible()
        self.overlay_btn.setChecked(visible)
        self.overlay_btn.setText("悬浮窗 开" if visible else "悬浮窗 关")

    # ---------- store changes
    def _on_store_changed(self):
        if self.store.data.get("app_bg") != self.pal.get("bg"):
            self._apply_theme()
            self.checkin_page.pal = self.pal
            self.plan_page.pal = self.pal
            self.clock_page.pal = self.pal
            self.appearance_page.pal = self.pal
            self.island_page.pal = self.pal
            self.island_page.refresh()
            self.plan_page.refresh(force=True)
            self.appearance_page.refresh()
            self.clock_page.refresh(force=True)
        self.island_page.refresh()
        self._sync_overlay_btn()

    # ---------- close to tray
    def closeEvent(self, e):
        e.ignore()
        self.hide()
        if not self._tray_tip_shown:
            self._tray_tip_shown = True
            tray = getattr(self, "tray", None)
            if tray is not None:
                try:
                    tray.showMessage("自律岛仍在后台运行", "悬浮窗保持显示；右键托盘图标可打开设置或退出。", 3000)
                except Exception:
                    pass
