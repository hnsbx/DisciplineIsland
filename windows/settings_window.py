"""主界面：三 Tab（岛 / 打卡 / 外观）+ 每日一句 + 热力图 + 皮肤 + 形状与图画设置。"""
from __future__ import annotations

import datetime as dt
import json

from PySide6.QtCore import QDateTime, QPointF, QRectF, QSize, QTimer, Qt, Signal
from PySide6.QtGui import QColor, QFont, QFontMetricsF, QPainter, QPainterPath, QPen
from PySide6.QtWidgets import (
    QAbstractButton, QApplication, QButtonGroup, QCheckBox, QColorDialog, QComboBox,
    QDateTimeEdit, QDialog, QFrame, QGridLayout, QHBoxLayout, QLabel, QLineEdit,
    QMessageBox, QPlainTextEdit, QPushButton, QScrollArea, QSizePolicy, QSlider,
    QSpinBox, QStackedWidget, QVBoxLayout, QWidget,
)

from quotes import quote_for_today
from render import island_radius, paint_island
from store import (
    APP_VERSION, BG_SWATCHES, FONTS, FORM_MINS, FORM_SIZES, FORMS, GROWTH_NAMES,
    PATTERNS, PICTURES, SKINS, TEXT_SWATCHES, Store, growth_stage, target_datetime_text,
    today_str,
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
                if filled_ratio > 0 and not future:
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
        if key == "show_text" and checked and not (self.store.data.get("custom_text") or "").strip():
            self.store.update(custom_text="专注当下")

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
        make_btn = ghost("补签")
        make_btn.clicked.connect(self._make_up)
        btns.addWidget(make_btn)
        del_btn = ghost("删除")
        del_btn.clicked.connect(self._delete)
        btns.addWidget(del_btn)
        v.addLayout(btns)

        hm = HeatmapWidget(store, pal, year, month0, task_id=self.task_id)
        v.addWidget(hm)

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
            self.store.update(photo_path=path, picture="photo")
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


# --------------------------------------------------------------------------- main window
class MainWindow(QWidget):
    def __init__(self, store: Store, overlay):
        super().__init__()
        self.store = store
        self.overlay = overlay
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
        self.bg_btn = ghost("底色")
        self.bg_btn.setFixedHeight(32)
        self.bg_btn.setToolTip("修改主界面背景色")
        self.bg_btn.clicked.connect(self._pick_app_bg)
        hv.addWidget(self.bg_btn)
        root.addWidget(header)

        # Pages
        self.stack = QStackedWidget()
        self.island_page = IslandPage(store, overlay, self.pal)
        self.checkin_page = CheckinPage(store, self.pal)
        self.appearance_page = AppearancePage(store, self.pal)
        self.stack.addWidget(self.island_page)
        self.stack.addWidget(self.checkin_page)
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
        for i, label in enumerate(["岛", "打卡", "外观"]):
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
        for w in (self.island_page, self.checkin_page, self.appearance_page,
                  self.island_page.stage, self.appearance_page.preview):
            w.update()

    def _pick_app_bg(self):
        col = QColorDialog.getColor(QColor(self.store.data.get("app_bg", "#F4F1EA")), self, "选择主界面背景色")
        if col.isValid():
            self.store.update(app_bg=col.name())

    def _switch_tab(self, idx: int):
        self.stack.setCurrentIndex(idx)
        for i, b in enumerate(self.nav_btns):
            b.setChecked(i == idx)
        if idx == 0:
            self.island_page.refresh()
        elif idx == 1:
            self.checkin_page.refresh(force=True)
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
            self.appearance_page.pal = self.pal
            self.island_page.pal = self.pal
            self.island_page.refresh()
            self.appearance_page.refresh()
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
