"""自律岛 Windows 桌面版 · 数据层（JSON 持久化，功能对齐 Android v0.5.0）."""
from __future__ import annotations

import calendar
import copy
import datetime as dt
import json
import os
import uuid

from PySide6.QtCore import QObject, Signal

APP_NAME = "DisciplineIsland"
APP_VERSION = "0.5.0-win"

APP_DIR = os.path.join(os.environ.get("APPDATA") or os.path.expanduser("~"), APP_NAME)
STATE_PATH = os.path.join(APP_DIR, "state.json")

DEFAULTS = {
    # 悬浮窗外观
    "bg": "#12352C",
    "text_color": "#E6FFF5",
    "opacity": 0.96,
    "font_size": 22,
    "font": "Microsoft YaHei UI",
    "radius": 18,
    # 内容模块开关
    "show_clock": True,
    "show_text": True,
    "custom_text": "专注当下",
    "show_countdown": False,
    "countdown_target": 0,
    "show_checkin": True,
    # 形态与小按钮
    "form": "card",          # card / capsule / sticker / dot
    "show_handle": True,
    "locked": False,
    "collapsed": False,
    # 位置与尺寸
    "x": None,
    "y": None,
    "w": 264,
    "h": 136,
    # 图画
    "picture": "none",       # none / pattern / photo / growth
    "pattern": "diagonal",   # diagonal / dots / grid / paper / stars
    "photo_path": "",
    "scrim": 0.35,
    # 主界面
    "app_bg": "#F4F1EA",
    "quote_offset": 0,
    "overlay_visible": True,
    # 任务
    "tasks": [],
}

FORMS = [("card", "卡片"), ("capsule", "胶囊"), ("sticker", "贴纸"), ("dot", "圆点")]
PATTERNS = [("diagonal", "斜纹"), ("dots", "波点"), ("grid", "格纹"), ("paper", "纸纹"), ("stars", "星空")]
PICTURES = [("none", "无图画"), ("pattern", "内置纹样"), ("photo", "相册图片"), ("growth", "生长图画")]

# 悬浮窗形态对应的默认尺寸（逻辑像素）
FORM_SIZES = {"card": (264, 136), "capsule": (320, 60), "sticker": (220, 232), "dot": (64, 64)}
FORM_MINS = {"card": (150, 76), "capsule": (150, 48), "sticker": (150, 150), "dot": (64, 64)}

# 6 套皮肤预设
SKINS = [
    {"name": "薄荷夜", "bg": "#12352C", "text": "#E6FFF5", "opacity": 0.96, "font": "Microsoft YaHei UI", "radius": 18},
    {"name": "纸白", "bg": "#F7F2E4", "text": "#24211B", "opacity": 0.97, "font": "Microsoft YaHei UI", "radius": 16},
    {"name": "暗金", "bg": "#1F1A12", "text": "#EBD6A0", "opacity": 0.96, "font": "SimSun", "radius": 14},
    {"name": "樱粉", "bg": "#33202A", "text": "#FFDDE8", "opacity": 0.95, "font": "Microsoft YaHei UI", "radius": 20},
    {"name": "赛博紫", "bg": "#171131", "text": "#CFC2FF", "opacity": 0.95, "font": "Consolas", "radius": 12},
    {"name": "极简透明", "bg": "#101214", "text": "#F2F2F2", "opacity": 0.55, "font": "Microsoft YaHei UI", "radius": 22},
]

BG_SWATCHES = [
    "#12352C", "#0F211C", "#101214", "#1B1F24", "#23282E", "#2C3138",
    "#1F1A12", "#33202A", "#171131", "#10202F", "#1A2B3C", "#2A1E12",
    "#F7F2E4", "#FEFBEF", "#FFFFFF", "#E9EEF5", "#F3E7EC", "#EAF3EE",
    "#FDE9C8", "#FAD7D4", "#D9E8FF", "#D8F3DC", "#E8DDF8", "#E2E2E2",
]
TEXT_SWATCHES = [
    "#FFFFFF", "#E6FFF5", "#24211B", "#000000", "#EBD6A0", "#FFDDE8",
    "#CFC2FF", "#9BE7C4", "#8ED0FF", "#FFB4A2", "#FFE08A", "#B8C0CC",
    "#F2F2F2", "#5B6B66", "#1F7A5C", "#B3261E",
]
FONTS = [
    "Microsoft YaHei UI", "Microsoft YaHei", "DengXian", "SimHei", "SimSun",
    "KaiTi", "FangSong", "Consolas", "Segoe UI", "Georgia", "Comic Sans MS", "Impact",
]


def today_str() -> str:
    return dt.date.today().isoformat()


def parse_day(s: str) -> dt.date | None:
    try:
        return dt.date.fromisoformat(s)
    except Exception:
        return None


class Store(QObject):
    changed = Signal()

    def __init__(self, path: str = STATE_PATH):
        super().__init__()
        self.path = path
        self.data = copy.deepcopy(DEFAULTS)
        self.load()

    # ---------- persistence ----------
    def load(self):
        if os.path.exists(self.path):
            try:
                with open(self.path, "r", encoding="utf-8") as f:
                    raw = json.load(f)
                if isinstance(raw, dict):
                    for k in DEFAULTS:
                        if k in raw:
                            self.data[k] = raw[k]
            except Exception:
                pass
        # 校验
        if self.data["form"] not in [f[0] for f in FORMS]:
            self.data["form"] = "card"
        if self.data["picture"] not in [p[0] for p in PICTURES]:
            self.data["picture"] = "none"
        if self.data["pattern"] not in [p[0] for p in PATTERNS]:
            self.data["pattern"] = "diagonal"
        if not isinstance(self.data["tasks"], list):
            self.data["tasks"] = []
        try:
            self.data["opacity"] = max(0.2, min(1.0, float(self.data["opacity"])))
            self.data["scrim"] = max(0.0, min(0.85, float(self.data["scrim"])))
            self.data["font_size"] = max(10, min(64, int(self.data["font_size"])))
            self.data["radius"] = max(0, min(40, int(self.data["radius"])))
        except Exception:
            self.data["opacity"] = DEFAULTS["opacity"]
            self.data["scrim"] = DEFAULTS["scrim"]
            self.data["font_size"] = DEFAULTS["font_size"]
            self.data["radius"] = DEFAULTS["radius"]

    def save(self):
        try:
            os.makedirs(os.path.dirname(self.path), exist_ok=True)
            with open(self.path, "w", encoding="utf-8") as f:
                json.dump(self.data, f, ensure_ascii=False, indent=1)
        except Exception:
            pass

    def update(self, **kw):
        dirty = False
        for k, v in kw.items():
            if k in DEFAULTS and self.data.get(k) != v:
                self.data[k] = v
                dirty = True
        if dirty:
            self.save()
            self.changed.emit()

    def apply_skin(self, skin: dict):
        self.update(bg=skin["bg"], text_color=skin["text"], opacity=skin["opacity"],
                    font=skin["font"], radius=skin["radius"])

    def set_form(self, form: str):
        if form == self.data["form"]:
            return
        w, h = FORM_SIZES.get(form, (264, 136))
        self.update(form=form, collapsed=False, w=w, h=h)

    # ---------- tasks ----------
    def task_by_id(self, tid: str) -> dict | None:
        for t in self.data["tasks"]:
            if t.get("id") == tid:
                return t
        return None

    def add_task(self, name: str, freq: str = "daily", per_week: int = 3) -> dict:
        name = (name or "").strip() or "新任务"
        task = {
            "id": uuid.uuid4().hex[:12],
            "name": name,
            "freq": "weekly" if freq == "weekly" else "daily",
            "per_week": max(1, min(7, int(per_week))),
            "dates": [],
        }
        self.data["tasks"].append(task)
        self.save()
        self.changed.emit()
        return task

    def delete_task(self, tid: str):
        self.data["tasks"] = [t for t in self.data["tasks"] if t.get("id") != tid]
        self.save()
        self.changed.emit()

    def toggle_today(self, tid: str):
        t = self.task_by_id(tid)
        if not t:
            return
        day = today_str()
        dates = set(t.get("dates", []))
        if day in dates:
            dates.discard(day)
        else:
            dates.add(day)
        t["dates"] = sorted(dates)
        self.save()
        self.changed.emit()

    def add_date(self, tid: str, day: str):
        t = self.task_by_id(tid)
        if not t or parse_day(day) is None:
            return
        if parse_day(day) and parse_day(day) > dt.date.today():
            return
        dates = set(t.get("dates", []))
        dates.add(day)
        t["dates"] = sorted(dates)
        self.save()
        self.changed.emit()

    def remove_date(self, tid: str, day: str):
        t = self.task_by_id(tid)
        if not t:
            return
        dates = set(t.get("dates", []))
        dates.discard(day)
        t["dates"] = sorted(dates)
        self.save()
        self.changed.emit()

    # ---------- statistics ----------
    @staticmethod
    def is_checked_today(task: dict) -> bool:
        return today_str() in set(task.get("dates", []))

    @staticmethod
    def checklist_streak(task: dict, today: dt.date | None = None) -> int:
        dates = set(task.get("dates", []))
        cur = today or dt.date.today()
        if cur.isoformat() not in dates:
            cur = cur - dt.timedelta(days=1)
        n = 0
        while cur.isoformat() in dates:
            n += 1
            cur -= dt.timedelta(days=1)
        return n

    @staticmethod
    def week_count(task: dict, today: dt.date | None = None) -> int:
        cur = today or dt.date.today()
        monday = cur - dt.timedelta(days=cur.weekday())
        start = monday.isoformat()
        end = (monday + dt.timedelta(days=6)).isoformat()
        return sum(1 for d in task.get("dates", []) if start <= d <= end)

    def best_current_streak(self) -> int:
        return max([Store.checklist_streak(t) for t in self.data["tasks"]] or [0])

    def task_done_for_day(self, task: dict, day: str) -> bool:
        if day in set(task.get("dates", [])):
            return True
        # 每周任务：任意已打卡日期即可算完成？这里按“当天有打卡”计
        return False

    def week_total(self) -> int:
        today = dt.date.today()
        monday = today - dt.timedelta(days=today.weekday())
        start, end = monday.isoformat(), (monday + dt.timedelta(days=6)).isoformat()
        return sum(1 for t in self.data["tasks"] for d in t.get("dates", []) if start <= d <= end)

    def month_total(self, year: int, month0: int) -> int:
        prefix = f"{year:04d}-{month0 + 1:02d}-"
        return sum(1 for t in self.data["tasks"] for d in t.get("dates", []) if d.startswith(prefix))

    def month_days(self, year: int, month0: int) -> int:
        prefix = f"{year:04d}-{month0 + 1:02d}-"
        days = {d for t in self.data["tasks"] for d in t.get("dates", []) if d.startswith(prefix)}
        return len(days)

    def day_ratio(self, day: str) -> float:
        """当天完成比例（用于全部任务热力图着色）。"""
        tasks = self.data["tasks"]
        if not tasks:
            return 0.0
        done = sum(1 for t in tasks if day in set(t.get("dates", [])))
        return done / len(tasks)

    @staticmethod
    def month_cells(year: int, month0: int):
        """返回按周排列（周一开头）的日期网格：list[list[date|None]]。"""
        cal = calendar.Calendar(firstweekday=0)
        weeks = cal.monthdatescalendar(year, month0 + 1)
        return weeks


def countdown_parts(target: int, now: int | None = None) -> dict:
    now = now if now is not None else int(dt.datetime.now().timestamp())
    if not target or target <= 0:
        return {"set": False, "over": False, "days": 0, "hours": 0, "minutes": 0, "seconds": 0}
    diff = target - now
    if diff <= 0:
        return {"set": True, "over": True, "days": 0, "hours": 0, "minutes": 0, "seconds": 0}
    return {
        "set": True, "over": False,
        "days": diff // 86400,
        "hours": (diff % 86400) // 3600,
        "minutes": (diff % 3600) // 60,
        "seconds": diff % 60,
    }


def countdown_text(target: int, now: int | None = None) -> str:
    c = countdown_parts(target, now)
    if not c["set"]:
        return "未设置倒计时"
    if c["over"]:
        return "目标已到达"
    if c["days"] > 0:
        return f"还有 {c['days']} 天 {c['hours']:02d}:{c['minutes']:02d}:{c['seconds']:02d}"
    return f"还有 {c['hours']:02d}:{c['minutes']:02d}:{c['seconds']:02d}"


def target_datetime_text(target: int) -> str:
    if not target or target <= 0:
        return "未设置目标时间"
    return dt.datetime.fromtimestamp(target).strftime("%Y-%m-%d %H:%M")


def growth_stage(days: int) -> int:
    """0 无 / 1 种子 / 2 发芽 / 3 小树 / 4 成林。"""
    if days >= 21:
        return 4
    if days >= 14:
        return 3
    if days >= 7:
        return 2
    if days >= 1:
        return 1
    return 0


GROWTH_NAMES = {0: "尚未开始", 1: "种子", 2: "发芽", 3: "小树", 4: "成林"}
