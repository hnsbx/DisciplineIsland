"""悬浮窗绘制：背景、四种图画（纹样 / 相册 / 生长）、文字排版与四种形态。"""
from __future__ import annotations

import datetime as dt
import math
import random

from PySide6.QtCore import QPointF, QRectF, Qt
from PySide6.QtGui import (QBrush, QColor, QFont, QFontMetricsF, QImage, QPainter,
                           QPainterPath, QPen, QPixmap, QRadialGradient)

from store import (FORM_SIZES, countdown_parts, countdown_text, growth_stage)

_photo_cache: dict[str, QPixmap] = {}


def qc(hex_color: str, alpha: float = 1.0) -> QColor:
    c = QColor(hex_color)
    if not c.isValid():
        c = QColor("#12352C")
    c.setAlphaF(max(0.0, min(1.0, alpha)))
    return c


def is_light(hex_color: str) -> bool:
    c = QColor(hex_color)
    return c.lightnessF() > 0.55


# --------------------------------------------------------------------------- texts
def build_texts(data: dict, store, now: dt.datetime | None = None):
    """返回 (card_lines, capsule_text, dot_text)。"""
    now = now or dt.datetime.now()
    lines: list[str] = []
    parts: list[str] = []
    if data.get("show_clock"):
        lines.append(now.strftime("%H:%M:%S"))
        parts.append(now.strftime("%H:%M"))
    if data.get("show_text") and (data.get("custom_text") or "").strip():
        for ln in str(data["custom_text"]).splitlines():
            if ln.strip():
                lines.append(ln.strip())
        parts.append(str(data["custom_text"]).strip().splitlines()[0])
    if data.get("show_countdown"):
        ct = countdown_text(int(data.get("countdown_target") or 0), int(now.timestamp()))
        lines.append(ct)
        c = countdown_parts(int(data.get("countdown_target") or 0), int(now.timestamp()))
        if not c["set"]:
            parts.append("倒计时未设置")
        elif c["over"]:
            parts.append("目标已到达")
        elif c["days"] > 0:
            parts.append(f"剩 {c['days']} 天")
        else:
            parts.append(f"剩 {c['hours']:02d}:{c['minutes']:02d}")
    if data.get("show_checkin"):
        tasks = data.get("tasks", [])
        if tasks:
            done = sum(1 for t in tasks if store.is_checked_today(t))
            lines.append(f"今日打卡 {done}/{len(tasks)}")
            parts.append(f"打卡 {done}/{len(tasks)}")
        else:
            lines.append("还没有打卡任务")

    if not lines:
        lines = ["点击输入文字"]
    if not parts:
        parts = ["点击输入文字"]

    # 圆点形态：只显示一个最关键的值
    dot = "岛"
    c = countdown_parts(int(data.get("countdown_target") or 0), int(now.timestamp()))
    if data.get("show_countdown") and c["set"] and not c["over"]:
        if c["days"] > 0:
            dot = f"{c['days']}天"
        else:
            dot = f"{c['hours']:02d}:{c['minutes']:02d}"
    elif data.get("show_checkin") and data.get("tasks"):
        tasks = data["tasks"]
        done = sum(1 for t in tasks if store.is_checked_today(t))
        dot = f"{done}/{len(tasks)}"
    elif data.get("show_clock"):
        dot = now.strftime("%H:%M")
    elif data.get("show_text") and (data.get("custom_text") or "").strip():
        s = str(data["custom_text"]).strip().replace("\n", "")
        dot = s[:2] if s else "岛"

    return lines, " · ".join(parts), dot


# --------------------------------------------------------------------------- art
def _art_palette():
    return {
        "seed": QColor("#C99A6B"), "seed_dark": QColor("#9A7047"),
        "trunk": QColor("#A9774F"), "trunk_dark": QColor("#8A5E3C"),
        "leaf": QColor("#6FCF97"), "leaf_dark": QColor("#3E9B6C"),
        "leaf_light": QColor("#A7E8BF"), "gold": QColor("#F2C94C"),
    }


def paint_pattern(p: QPainter, rect: QRectF, kind: str, tint: QColor):
    """在 rect 内绘制内置纹样（调用方负责裁剪与背景）。"""
    p.save()
    p.setClipRect(rect)
    w, h = rect.width(), rect.height()
    unit = max(10.0, min(w, h))
    spacing = max(10.0, unit / 7.5)
    base = QColor(tint)
    base.setAlpha(46)

    if kind == "diagonal":
        pen = QPen(base, max(1.0, unit * 0.015))
        p.setPen(pen)
        x = rect.left() - h
        while x < rect.right() + h:
            p.drawLine(QPointF(x, rect.bottom()), QPointF(x + h, rect.top()))
            x += spacing
    elif kind == "dots":
        p.setPen(Qt.NoPen)
        p.setBrush(base)
        r = spacing * 0.15
        y = rect.top() + spacing / 2
        row = 0
        while y < rect.bottom() + spacing:
            x = rect.left() + (spacing / 2 if row % 2 == 0 else spacing)
            while x < rect.right() + spacing:
                p.drawEllipse(QPointF(x, y), r, r)
                x += spacing
            y += spacing * 0.86
            row += 1
    elif kind == "grid":
        pen = QPen(base, max(1.0, unit * 0.016))
        p.setPen(pen)
        x = rect.left() + spacing
        while x < rect.right():
            p.drawLine(QPointF(x, rect.top()), QPointF(x, rect.bottom()))
            x += spacing
        y = rect.top() + spacing
        while y < rect.bottom():
            p.drawLine(QPointF(rect.left(), y), QPointF(rect.right(), y))
            y += spacing
    elif kind == "paper":
        rnd = random.Random(20261223)
        n = int(max(20, (w * h) / 900))
        for _ in range(n):
            x = rect.left() + rnd.random() * w
            y = rect.top() + rnd.random() * h
            ln = rnd.uniform(unit * 0.05, unit * 0.20)
            c = QColor(tint)
            c.setAlpha(rnd.randint(16, 40))
            p.setPen(QPen(c, max(1.0, unit * 0.012)))
            p.drawLine(QPointF(x, y), QPointF(x + ln, y + rnd.uniform(-1.5, 1.5)))
    elif kind == "stars":
        rnd = random.Random(77)
        for _ in range(int(max(14, (w * h) / 2600))):
            x = rect.left() + rnd.random() * w
            y = rect.top() + rnd.random() * h
            r = rnd.uniform(unit * 0.012, unit * 0.03)
            c = QColor(tint)
            c.setAlpha(rnd.randint(60, 150))
            p.setPen(Qt.NoPen)
            p.setBrush(c)
            p.drawEllipse(QPointF(x, y), r, r)
        for _ in range(4):
            x = rect.left() + w * rnd.uniform(0.12, 0.88)
            y = rect.top() + h * rnd.uniform(0.12, 0.70)
            s = unit * rnd.uniform(0.035, 0.06)
            c = QColor(tint)
            c.setAlpha(120)
            p.setPen(QPen(c, max(1.0, unit * 0.012)))
            p.drawLine(QPointF(x - s, y), QPointF(x + s, y))
            p.drawLine(QPointF(x, y - s), QPointF(x, y + s))
            p.setBrush(Qt.NoBrush)
    p.restore()


def _draw_tree(p: QPainter, cx: float, base_y: float, height: float, idx: int = 0):
    pal = _art_palette()
    trunk_w = max(2.0, height * 0.10)
    trunk_h = height * 0.42
    # trunk
    p.setPen(Qt.NoPen)
    p.setBrush(pal["trunk"])
    p.drawRoundedRect(QRectF(cx - trunk_w / 2, base_y - trunk_h, trunk_w, trunk_h),
                      trunk_w * 0.4, trunk_w * 0.4)
    # canopy
    r = height * 0.27
    cy = base_y - trunk_h - r * 0.55
    p.setBrush(pal["leaf_dark"])
    p.drawEllipse(QPointF(cx - r * 0.62, cy + r * 0.20), r * 0.72, r * 0.62)
    p.drawEllipse(QPointF(cx + r * 0.62, cy + r * 0.18), r * 0.74, r * 0.64)
    p.setBrush(pal["leaf"])
    p.drawEllipse(QPointF(cx, cy - r * 0.05), r, r * 0.92)
    p.setBrush(pal["leaf_light"])
    p.setOpacity(0.55)
    p.drawEllipse(QPointF(cx - r * 0.30, cy - r * 0.34), r * 0.32, r * 0.26)
    p.setOpacity(1.0)


def paint_growth(p: QPainter, rect: QRectF, stage: int, dim: float = 1.0):
    """生长图画：1 种子 / 2 发芽 / 3 小树 / 4 成林。"""
    if stage <= 0:
        return
    pal = _art_palette()
    p.save()
    p.setRenderHint(QPainter.Antialiasing, True)
    cx = rect.center().x()
    base_y = rect.bottom() - rect.height() * 0.14
    unit = min(rect.width(), rect.height()) * dim

    # 地面阴影
    p.setPen(Qt.NoPen)
    sh = QColor(0, 0, 0, 46)
    p.setBrush(sh)
    p.drawEllipse(QPointF(cx, base_y), unit * 0.30, max(2.0, unit * 0.045))

    if stage == 1:
        # 种子
        rw, rh = unit * 0.15, unit * 0.105
        p.save()
        p.translate(cx, base_y - rh * 0.85)
        p.rotate(-14)
        p.setBrush(pal["seed"])
        p.drawEllipse(QPointF(0, 0), rw, rh)
        p.setBrush(pal["seed_dark"])
        p.drawEllipse(QPointF(-rw * 0.18, rh * 0.15), rw * 0.55, rh * 0.55)
        p.restore()
        # 小芽尖
        p.setPen(QPen(pal["leaf_dark"], max(1.6, unit * 0.022)))
        p.setBrush(Qt.NoBrush)
        path = QPainterPath()
        path.moveTo(cx + unit * 0.01, base_y - rh * 1.9)
        path.quadTo(cx + unit * 0.03, base_y - rh * 2.5, cx + unit * 0.09, base_y - rh * 2.7)
        p.drawPath(path)
    elif stage == 2:
        # 发芽
        stem_h = unit * 0.30
        pen = QPen(pal["leaf_dark"], max(2.2, unit * 0.036))
        pen.setCapStyle(Qt.RoundCap)
        p.setPen(pen)
        p.setBrush(Qt.NoBrush)
        path = QPainterPath()
        path.moveTo(cx, base_y)
        path.quadTo(cx - unit * 0.03, base_y - stem_h * 0.55, cx + unit * 0.01, base_y - stem_h)
        p.drawPath(path)
        # 两片叶
        p.setPen(Qt.NoPen)
        p.setBrush(pal["leaf"])
        leaf1 = QPainterPath()
        lx, ly = cx + unit * 0.01, base_y - stem_h
        leaf1.moveTo(lx, ly)
        leaf1.quadTo(lx + unit * 0.16, ly - unit * 0.16, lx + unit * 0.22, ly - unit * 0.02)
        leaf1.quadTo(lx + unit * 0.12, ly + unit * 0.05, lx, ly)
        p.drawPath(leaf1)
        p.setBrush(pal["leaf_light"])
        leaf2 = QPainterPath()
        leaf2.moveTo(lx, ly + unit * 0.01)
        leaf2.quadTo(lx - unit * 0.15, ly - unit * 0.12, lx - unit * 0.21, ly - unit * 0.01)
        leaf2.quadTo(lx - unit * 0.11, ly + unit * 0.06, lx, ly + unit * 0.01)
        p.drawPath(leaf2)
        # 种子壳
        p.setBrush(pal["seed"])
        p.drawEllipse(QPointF(cx - unit * 0.06, base_y - unit * 0.02), unit * 0.07, unit * 0.045)
    elif stage == 3:
        _draw_tree(p, cx, base_y, unit * 0.66)
    else:
        # 成林：三棵 + 小太阳
        _draw_tree(p, cx - unit * 0.24, base_y, unit * 0.44)
        _draw_tree(p, cx + unit * 0.25, base_y, unit * 0.42)
        _draw_tree(p, cx, base_y + unit * 0.02, unit * 0.64)
        p.setPen(Qt.NoPen)
        p.setBrush(QColor(242, 201, 76, 210))
        p.drawEllipse(QPointF(rect.right() - unit * 0.22, rect.top() + unit * 0.20),
                      unit * 0.075, unit * 0.075)
    p.restore()


def _load_photo(path: str) -> QPixmap:
    if not path:
        return QPixmap()
    if path in _photo_cache:
        return _photo_cache[path]
    pm = QPixmap(path)
    if pm.isNull():
        img = QImage(path)
        if not img.isNull():
            pm = QPixmap.fromImage(img)
    _photo_cache[path] = pm
    return pm


def _draw_cover(p: QPainter, pm: QPixmap, target: QRectF):
    if pm.isNull() or target.width() <= 0 or target.height() <= 0:
        return
    tw, th = max(1, int(round(target.width()))), max(1, int(round(target.height())))
    src_ratio = pm.width() / max(1, pm.height())
    dst_ratio = tw / max(1, th)
    if src_ratio > dst_ratio:
        nh = th
        nw = int(round(th * src_ratio))
    else:
        nw = tw
        nh = int(round(tw / src_ratio))
    scaled = pm.scaled(max(nw, 1), max(nh, 1), Qt.KeepAspectRatioByExpanding, Qt.SmoothTransformation)
    x = target.x() + (target.width() - scaled.width()) / 2.0
    y = target.y() + (target.height() - scaled.height()) / 2.0
    p.drawPixmap(QPointF(x, y), scaled)


# --------------------------------------------------------------------------- text layout
def draw_lines(p: QPainter, rect: QRectF, lines: list[str], font_family: str, px: float,
               color: QColor, weight: QFont.Weight = QFont.DemiBold, min_px: float = 9.0):
    if not lines or rect.width() <= 4 or rect.height() <= 4:
        return
    size = max(min_px, px)
    while True:
        font = QFont(font_family)
        font.setPixelSize(max(1, int(round(size))))
        font.setWeight(weight)
        fm = QFontMetricsF(font)
        lh = size * 1.34
        total = lh * len(lines)
        widest = 0.0
        for ln in lines:
            f2 = QFont(font)
            wln = QFontMetricsF(f2).horizontalAdvance(ln)
            widest = max(widest, wln)
        if (total <= rect.height() and widest <= rect.width()) or size <= min_px:
            break
        size -= 0.5
    font.setPixelSize(max(1, int(round(size))))
    p.setFont(font)
    p.setPen(QPen(color))
    lh = size * 1.34
    total = lh * len(lines)
    y = rect.center().y() - total / 2.0
    for ln in lines:
        el = fm.elidedText(ln, Qt.ElideRight, rect.width())
        p.drawText(QRectF(rect.left(), y, rect.width(), lh), int(Qt.AlignHCenter | Qt.AlignVCenter), el)
        y += lh


# --------------------------------------------------------------------------- island
def island_radius(data: dict, rect: QRectF, dot: bool) -> float:
    if dot:
        return min(rect.width(), rect.height()) / 2.0
    w, h = rect.width(), rect.height()
    r = float(data.get("radius", 18))
    if data.get("form") == "capsule":
        r = h / 2.0
    return max(0.0, min(r, min(w, h) / 2.0))


def paint_island(p: QPainter, rect: QRectF, data: dict, store, *,
                 collapsed: bool = False, force_form: str | None = None,
                 scale: float = 1.0, show_border: bool = True, now: dt.datetime | None = None,
                 force_art_growth: bool = False):
    """把整个悬浮窗画进 rect。scale 用于按比例缩放字号与内边距。"""
    p.save()
    p.setRenderHint(QPainter.Antialiasing, True)
    p.setRenderHint(QPainter.TextAntialiasing, True)
    form = force_form or data.get("form", "card")
    dot = form == "dot" or collapsed
    radius = island_radius(dict(data, form=form), rect, dot)
    path = QPainterPath()
    path.addRoundedRect(rect, radius, radius)
    p.setClipPath(path)

    bg = QColor(data.get("bg", "#12352C"))
    bg.setAlphaF(max(0.0, min(1.0, float(data.get("opacity", 0.96)))))
    text_color = QColor(data.get("text_color", "#FFFFFF"))
    picture = data.get("picture", "none")

    lines, capsule, dot_text = build_texts(data, store, now)
    family = data.get("font", "Microsoft YaHei UI")
    base_px = float(data.get("font_size", 22)) * scale

    if dot:
        p.fillPath(path, QBrush(bg))
        if picture == "photo" and data.get("photo_path"):
            pm = _load_photo(data["photo_path"])
            _draw_cover(p, pm, rect)
            p.fillRect(rect, QColor(0, 0, 0, int(255 * float(data.get("scrim", 0.35)))))
        elif picture == "pattern":
            paint_pattern(p, rect, data.get("pattern", "diagonal"), text_color)
        elif picture == "growth":
            days = store.best_current_streak()
            paint_growth(p, rect.adjusted(rect.width() * 0.14, rect.height() * 0.16,
                                          -rect.width() * 0.14, -rect.height() * 0.20),
                         growth_stage(days), dim=0.9)
        dot_px = max(11.0, base_px * 0.60)
        draw_lines(p, rect.adjusted(0, 4 * scale, 0, -2 * scale), [dot_text], family, dot_px, text_color,
                   QFont.Bold, min_px=9 * scale)
    else:
        p.fillPath(path, QBrush(bg))
        if form == "sticker":
            art_kind = picture if picture != "none" else "growth"
            art_rect = QRectF(rect.left(), rect.top(), rect.width(), rect.height() * 0.50)
            _paint_art_region(p, rect, art_rect, data, store, art_kind, text_color, scale, force_art_growth=True)
            text_rect = QRectF(rect.left() + 12 * scale, rect.top() + rect.height() * 0.52,
                               rect.width() - 24 * scale, rect.height() * 0.44)
            draw_lines(p, text_rect, lines, family, base_px * 0.86, text_color, QFont.DemiBold, min_px=8 * scale)
        else:
            if form == "capsule":
                _paint_art_region(p, rect, rect, data, store, picture, text_color, scale)
                cpx = max(11.0, base_px * 0.72)
                draw_lines(p, rect.adjusted(24 * scale, 0, -24 * scale, 0), [capsule], family, cpx,
                           text_color, QFont.DemiBold, min_px=8 * scale)
            else:
                _paint_art_region(p, rect, rect, data, store, picture, text_color, scale,
                                  force_art_growth=force_art_growth)
                text_rect = rect.adjusted(14 * scale, 10 * scale, -14 * scale, -10 * scale)
                draw_lines(p, text_rect, lines, family, base_px, text_color, QFont.DemiBold, min_px=9 * scale)
    p.restore()

    # 边框
    if show_border:
        p.save()
        p.setBrush(Qt.NoBrush)
        border = QColor(255, 255, 255, 36) if not is_light(bg.name()) else QColor(0, 0, 0, 26)
        p.setPen(QPen(border, max(1.0, 1.0 * scale)))
        p.drawRoundedRect(rect.adjusted(0.5, 0.5, -0.5, -0.5), radius, radius)
        p.restore()


def _paint_art_region(p: QPainter, full: QRectF, art_rect: QRectF, data: dict, store,
                      kind: str, text_color: QColor, scale: float, force_art_growth: bool = False):
    if kind == "none":
        return
    if kind == "photo":
        pm = _load_photo(data.get("photo_path", ""))
        if pm.isNull():
            return
        _draw_cover(p, pm, art_rect)
        scrim = float(data.get("scrim", 0.35))
        if scrim > 0:
            p.fillRect(art_rect, QColor(0, 0, 0, int(255 * scrim)))
    elif kind == "pattern":
        paint_pattern(p, art_rect, data.get("pattern", "diagonal"), text_color)
    elif kind == "growth":
        days = store.best_current_streak()
        stage = growth_stage(days)
        if stage <= 0:
            return
        if full == art_rect:
            # 卡片/胶囊：淡作背景底纹
            p.save()
            p.setOpacity(0.30)
            inner = art_rect.adjusted(art_rect.width() * 0.22, art_rect.height() * 0.08,
                                      -art_rect.width() * 0.22, -art_rect.height() * 0.06)
            paint_growth(p, inner, stage)
            p.restore()
        else:
            inner = art_rect.adjusted(art_rect.width() * 0.22, art_rect.height() * 0.06,
                                      -art_rect.width() * 0.22, -art_rect.height() * 0.02)
            paint_growth(p, inner, stage)
