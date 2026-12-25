"""自律岛 Windows 桌面版 · 数据层（JSON 持久化，功能对齐 Android v0.5.0）."""
from __future__ import annotations

import calendar
import copy
import datetime as dt
import json
import os
import time
import uuid

from PySide6.QtCore import QObject, Signal

APP_NAME = "DisciplineIsland"
APP_VERSION = "0.7.0-win"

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
    "form_sizes": {},        # 每种形态各自记住的 [宽, 高]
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
    # 时钟页：大屏时钟 + 待办倒计时
    "clock_bg": "#0D1613",
    "clock_photo": "",
    "clock_show_seconds": True,
    "clock_show_date": True,
    "todos": [],
    "cd_id": "",
    "cd_name": "",
    "cd_total": 0,
    "cd_end_at": 0,
    "cd_left": 0,
    "cd_running": False,
    # 待办页：待办清单（未完成 / 已完成）
    "plans": [],
    # 时钟页：屏幕使用（按天记录的前台应用时长，单位秒）与使用提醒
    "usage_days": {},
    "usage_remind_on": False,
    "usage_remind_mode": "quota",     # quota 今日额度 / countdown 倒计时
    "usage_remind_minutes": 60,
    "usage_remind_vibrate": True,
    "usage_remind_cd_end": 0,         # 倒计时模式结束时刻（ms），0 = 未开始
    "usage_quota_alert_day": "",      # 今日额度已提醒过的日期
    "usage_alert_active": False,      # 悬浮窗深红「时间到」状态
}

FORMS = [("card", "卡片"), ("capsule", "胶囊"), ("sticker", "贴纸"), ("dot", "圆点")]
PATTERNS = [("diagonal", "斜纹"), ("dots", "波点"), ("grid", "格纹"), ("paper", "纸纹"), ("stars", "星空")]
PICTURES = [("none", "无图画"), ("pattern", "内置纹样"), ("photo", "相册图片"), ("growth", "生长图画")]

# 悬浮窗形态对应的默认尺寸（逻辑像素）
FORM_SIZES = {"card": (264, 136), "capsule": (320, 60), "sticker": (220, 232), "dot": (64, 64)}
FORM_MINS = {"card": (150, 76), "capsule": (150, 44), "sticker": (150, 150), "dot": (40, 40)}
FORM_MAXES = {"card": (480, 300), "capsule": (480, 160), "sticker": (480, 320), "dot": (120, 120)}
RED_MODES = ("off", "manual", "auto")
CLOCK_BG_PRESETS = [
    "#0D1613", "#101214", "#1A2330", "#1E2A25", "#2A1F2E",
    "#2C2418", "#0F2A2A", "#12161A", "#F2F5F2", "#FAF6EC",
]

# 6 套皮肤预设
SKINS = [
    {"name": "薄荷夜", "bg": "#12352C", "text": "#E6FFF5", "opacity": 0.96, "font": "Microsoft YaHei UI", "radius": 18},
    {"name": "纸白", "bg": "#F7F2E4", "text": "#24211B", "opacity": 0.97, "font": "Microsoft YaHei UI", "radius": 16},
    {"name": "暗金", "bg": "#1F1A12", "text": "#EBD6A0", "opacity": 0.96, "font": "SimSun", "radius": 14},
    {"name": "樱粉", "bg": "#33202A", "text": "#FFDDE8", "opacity": 0.95, "font": "Microsoft YaHei UI", "radius": 20},
    {"name": "赛博紫", "bg": "#171131", "text": "#CFC2FF", "opacity": 0.95, "font": "Consolas", "radius": 12},
    {"name": "极简透明", "bg": "#101214", "text": "#F2F2F2", "opacity": 0.55, "font": "Microsoft YaHei UI", "radius": 22},
]

APP_BG_PRESETS = [
    "#F4F1EA", "#F2F5F2", "#FAF6EC", "#EEF3FA", "#FBEEF0",
    "#EDF7EF", "#F3EFFA", "#12161A", "#141C28", "#1D1830", "#1E2A25",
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
        for t in self.data["tasks"]:
            if not isinstance(t, dict):
                continue
            if t.get("red_mode") not in RED_MODES:
                t["red_mode"] = "off"
            if not isinstance(t.get("red_dates"), list):
                t["red_dates"] = []
        if not isinstance(self.data.get("form_sizes"), dict):
            self.data["form_sizes"] = {}
        if not isinstance(self.data.get("todos"), list):
            self.data["todos"] = []
        if not isinstance(self.data.get("plans"), list):
            self.data["plans"] = []
        for p in self.data["plans"]:
            if not isinstance(p, dict):
                continue
            if not p.get("id"):
                p["id"] = uuid.uuid4().hex[:12]
            p["text"] = str(p.get("text") or "").strip()
            p["done"] = bool(p.get("done"))
        self.data["plans"] = [p for p in self.data["plans"] if isinstance(p, dict) and p["text"]]
        if not isinstance(self.data.get("usage_days"), dict):
            self.data["usage_days"] = {}
        if self.data.get("usage_remind_mode") not in ("quota", "countdown"):
            self.data["usage_remind_mode"] = "quota"
        try:
            self.data["usage_remind_minutes"] = max(1, min(600, int(self.data.get("usage_remind_minutes") or 60)))
        except Exception:
            self.data["usage_remind_minutes"] = 60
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

    def clamp_size(self, form: str, w, h) -> tuple[int, int]:
        mn = FORM_MINS.get(form, (150, 76))
        mx = FORM_MAXES.get(form, (480, 300))
        try:
            w, h = int(w), int(h)
        except Exception:
            w, h = FORM_SIZES.get(form, (264, 136))
        if form == "dot":
            d = max(mn[0], min(mx[0], max(w, h)))
            return d, d
        return max(mn[0], min(mx[0], w)), max(mn[1], min(mx[1], h))

    def set_form(self, form: str):
        if form == self.data["form"]:
            return
        cur = self.data.get("form", "card")
        sizes = dict(self.data.get("form_sizes") or {})
        try:
            sizes[cur] = [int(self.data.get("w") or FORM_SIZES[cur][0]),
                          int(self.data.get("h") or FORM_SIZES[cur][1])]
        except Exception:
            pass
        nw, nh = self.clamp_size(form, *sizes.get(form, FORM_SIZES.get(form, (264, 136))))
        self.update(form=form, collapsed=False, w=nw, h=nh, form_sizes=sizes)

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
            "red_mode": "off",
            "red_dates": [],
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

    # ---------- missed-day red marking (per task, never touches all-tasks heatmap) ----------
    def set_red_mode(self, tid: str, mode: str):
        t = self.task_by_id(tid)
        if not t:
            return
        t["red_mode"] = mode if mode in RED_MODES else "off"
        if not isinstance(t.get("red_dates"), list):
            t["red_dates"] = []
        self.save()
        self.changed.emit()

    def toggle_red_date(self, tid: str, day: str):
        """Manual mode: tap a past, unchecked day to toggle its red mark."""
        t = self.task_by_id(tid)
        if not t:
            return
        d = parse_day(day)
        if d is None or day >= today_str():
            return
        if day in set(t.get("dates", [])):
            return
        reds = set(t.get("red_dates", []))
        if day in reds:
            reds.discard(day)
        else:
            reds.add(day)
        t["red_dates"] = sorted(reds)
        self.save()
        self.changed.emit()

    def red_days_for(self, task: dict, year: int, month0: int) -> set[str]:
        """Days painted red on THIS task's heatmap for the month."""
        mode = task.get("red_mode", "off")
        if mode == "off":
            return set()
        today = dt.date.today()
        today_s = today.isoformat()
        prefix = f"{year:04d}-{month0 + 1:02d}-"
        checked = set(task.get("dates", []))
        n_days = calendar.monthrange(year, month0 + 1)[1]
        month_days = [f"{prefix}{d:02d}" for d in range(1, n_days + 1)]
        if mode == "manual":
            return {d for d in task.get("red_dates", [])
                    if d.startswith(prefix) and d < today_s and d not in checked}
        if mode == "auto":
            if task.get("freq") == "weekly":
                out: set[str] = set()
                per = max(1, int(task.get("per_week", 3) or 3))
                first = dt.date(year, month0 + 1, 1)
                mon = first - dt.timedelta(days=first.weekday())
                last = dt.date(year, month0 + 1, n_days)
                while mon <= last:
                    sun = mon + dt.timedelta(days=6)
                    if sun < today:
                        cnt = sum(1 for dd in checked if mon.isoformat() <= dd <= sun.isoformat())
                        if cnt < per:
                            for i in range(7):
                                k = (mon + dt.timedelta(days=i)).isoformat()
                                if k.startswith(prefix) and k < today_s and k not in checked:
                                    out.add(k)
                    mon += dt.timedelta(days=7)
                return out
            return {d for d in month_days if d < today_s and d not in checked}
        return set()

    # ---------- todos & countdown (clock tab) ----------
    def add_todo(self, name: str, mode: str = "duration", duration_sec: int = 1500, deadline_at: int = 0) -> dict:
        todo = {
            "id": uuid.uuid4().hex[:12],
            "name": (name or "").strip() or "待办",
            "mode": "deadline" if mode == "deadline" else "duration",
            "duration_sec": max(1, min(24 * 3600, int(duration_sec or 1))),
            "deadline_at": int(deadline_at or 0),
        }
        todos = list(self.data.get("todos") or [])
        todos.append(todo)
        self.update(todos=todos)
        return todo

    def delete_todo(self, tid: str):
        self.update(todos=[t for t in (self.data.get("todos") or []) if t.get("id") != tid])

    def cd_start(self, todo: dict) -> tuple[bool, str]:
        if self.data.get("cd_id"):
            return False, "已有一个倒计时在跑，先结束它再开始新的"
        now_ms = int(time.time() * 1000)
        if todo.get("mode") == "deadline":
            total_ms = int(todo.get("deadline_at") or 0) * 1000 - now_ms
            if total_ms <= 0:
                return False, "这个待办的截止时刻已经过了"
        else:
            total_ms = int(todo.get("duration_sec") or 0) * 1000
            if total_ms <= 0:
                return False, "请设置大于 0 的时长"
        self.update(cd_id=todo["id"], cd_name=todo.get("name", "待办"), cd_total=total_ms,
                    cd_end_at=now_ms + total_ms, cd_left=total_ms, cd_running=True)
        return True, ""

    def cd_pause(self):
        if not self.data.get("cd_running"):
            return
        left = max(0, int(self.data.get("cd_end_at", 0)) - int(time.time() * 1000))
        self.update(cd_running=False, cd_left=left)

    def cd_resume(self):
        if self.data.get("cd_running") or not self.data.get("cd_id"):
            return
        left = int(self.data.get("cd_left", 0))
        if left <= 0:
            self.cd_clear()
            return
        self.update(cd_running=True, cd_end_at=int(time.time() * 1000) + left)

    def cd_stop(self):
        self.cd_clear()

    def cd_clear(self):
        self.update(cd_id="", cd_name="", cd_total=0, cd_end_at=0, cd_left=0, cd_running=False)

    # ---------- photos ----------
    def import_photo(self, src: str, prefix: str = "overlay") -> str:
        """把选中的图片复制进应用目录（重启后原图被移走也不怕）；同类前缀的旧图会被清掉，
        悬浮窗图片与时钟背景各用各的前缀，互不删除。"""
        try:
            if not src or not os.path.isfile(src):
                return ""
            photo_dir = os.path.join(APP_DIR, "photos")
            os.makedirs(photo_dir, exist_ok=True)
            ext = os.path.splitext(src)[1].lower() or ".jpg"
            dest = os.path.join(photo_dir, f"{prefix}_{int(time.time() * 1000)}{ext}")
            import shutil
            shutil.copyfile(src, dest)
            for name in os.listdir(photo_dir):
                if name.startswith(prefix + "_") and name != os.path.basename(dest):
                    try:
                        os.remove(os.path.join(photo_dir, name))
                    except Exception:
                        pass
            return dest
        except Exception:
            return src

    # ---------- 待办清单（待办页） ----------
    def add_plan(self, text: str) -> dict | None:
        text = (text or "").strip()
        if not text:
            return None
        item = {"id": uuid.uuid4().hex[:12], "text": text, "done": False}
        plans = list(self.data.get("plans") or [])
        plans.insert(0, item)
        self.update(plans=plans)
        return item

    def toggle_plan(self, pid: str):
        plans = [dict(p) for p in (self.data.get("plans") or [])]
        idx = next((i for i, p in enumerate(plans) if p.get("id") == pid), -1)
        if idx < 0:
            return
        item = plans.pop(idx)
        item["done"] = not bool(item.get("done"))
        if item["done"]:
            first_done = next((i for i, p in enumerate(plans) if p.get("done")), len(plans))
            plans.insert(first_done, item)
        else:
            plans.insert(0, item)
        self.update(plans=plans)

    def delete_plans(self, ids):
        ids = set(ids or [])
        if not ids:
            return
        self.update(plans=[p for p in (self.data.get("plans") or []) if p.get("id") not in ids])

    # ---------- 屏幕使用（前台应用时长，单位秒） ----------
    def usage_add_bulk(self, pending: dict):
        """把监控累计的 {日期: {应用: 秒}} 并入 usage_days 并保存（不触发界面刷新）。"""
        if not pending:
            return
        days = {k: dict(v) for k, v in (self.data.get("usage_days") or {}).items()}
        changed = False
        for d, apps in pending.items():
            if not apps:
                continue
            slot = days.setdefault(d, {})
            for app, sec in apps.items():
                if sec and sec > 0:
                    slot[app] = int(slot.get(app, 0)) + int(sec)
                    changed = True
        if not changed:
            return
        cutoff = (dt.date.today() - dt.timedelta(days=30)).isoformat()
        self.data["usage_days"] = {k: v for k, v in days.items() if k >= cutoff}
        self.save()

    def usage_day_total(self, day: str | None = None) -> int:
        day = day or today_str()
        return int(sum(((self.data.get("usage_days") or {}).get(day) or {}).values()))

    def usage_today_seconds(self, pending: dict | None = None) -> int:
        day = today_str()
        total = self.usage_day_total(day)
        if pending and day in pending:
            total += sum(int(v) for v in pending[day].values())
        return total

    def usage_range_days(self, n: int = 7, pending: dict | None = None) -> list[tuple[str, int]]:
        base = dt.date.today()
        out = []
        for i in range(n - 1, -1, -1):
            d = (base - dt.timedelta(days=i)).isoformat()
            total = self.usage_day_total(d)
            if pending and d in pending:
                total += sum(int(v) for v in pending[d].values())
            out.append((d, total))
        return out

    def usage_apps(self, days: int = 1, pending: dict | None = None) -> list[tuple[str, int]]:
        base = dt.date.today()
        acc: dict[str, int] = {}
        for i in range(max(0, days - 1), -1, -1):
            d = (base - dt.timedelta(days=i)).isoformat()
            for app, sec in ((self.data.get("usage_days") or {}).get(d) or {}).items():
                acc[app] = acc.get(app, 0) + int(sec)
            if pending and d in pending:
                for app, sec in pending[d].items():
                    acc[app] = acc.get(app, 0) + int(sec)
        return sorted(acc.items(), key=lambda kv: kv[1], reverse=True)

    # ---------- 使用提醒（今日额度 / 倒计时） ----------
    def remind_set(self, on: bool | None = None, mode: str | None = None,
                   minutes: int | None = None, vibrate: bool | None = None, start: bool = False):
        d = self.data
        mode = mode or d.get("usage_remind_mode", "quota")
        minutes = max(1, min(600, int(minutes or d.get("usage_remind_minutes") or 60)))
        now_ms = int(time.time() * 1000)
        kw: dict = {"usage_remind_mode": mode, "usage_remind_minutes": minutes}
        if vibrate is not None:
            kw["usage_remind_vibrate"] = bool(vibrate)
        if on is not None:
            kw["usage_remind_on"] = bool(on)
        if start:
            kw["usage_remind_on"] = True
            kw["usage_alert_active"] = False
            kw["usage_quota_alert_day"] = ""
            if mode == "countdown":
                kw["usage_remind_cd_end"] = now_ms + minutes * 60_000
            else:
                kw["usage_remind_cd_end"] = 0
        elif mode == "countdown" and not kw.get("usage_remind_on", d.get("usage_remind_on")):
            kw["usage_remind_cd_end"] = 0
        self.update(**kw)

    def remind_dismiss(self):
        self.update(usage_alert_active=False)

    def check_reminder(self, today_seconds: int | None = None) -> bool:
        """每秒由监控调用；达到条件就打开深红「时间到」并返回 True。"""
        d = self.data
        if not d.get("usage_remind_on") or d.get("usage_alert_active"):
            return False
        mode = d.get("usage_remind_mode", "quota")
        minutes = int(d.get("usage_remind_minutes") or 60)
        now_ms = int(time.time() * 1000)
        if mode == "countdown":
            end = int(d.get("usage_remind_cd_end") or 0)
            if end > 0 and now_ms >= end:
                self.update(usage_remind_cd_end=0, usage_remind_on=False, usage_alert_active=True)
                return True
            return False
        day = today_str()
        if d.get("usage_quota_alert_day") == day:
            return False
        total = today_seconds if today_seconds is not None else self.usage_today_seconds()
        if total >= minutes * 60:
            self.update(usage_quota_alert_day=day, usage_alert_active=True)
            return True
        return False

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
