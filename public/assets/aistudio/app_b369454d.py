"""
DoseKeeper - Medicine Reminder & Expiry Tracker  (MOBILE / ANDROID VERSION)

Phone-sized layout with a bottom navigation bar, following the mobile screens of the
Figma design. Same data and features as the desktop app.

Run with:
    pip install streamlit
    streamlit run app_mobile.py
Then open it in your browser (it is already phone-width), or on your phone using the
"Network URL" Streamlit prints, with the phone on the same Wi-Fi.
"""

import base64
import copy
import csv
import functools
import io
import os
import random
import re
import uuid
import zlib
from datetime import date, datetime, time, timedelta
from html import escape as esc
from urllib.parse import quote

import streamlit as st

try:                      # notifications (notify.py must be next to this file)
    import notify
except Exception:
    notify = None

import db                 # saves everything in dosekeeper.db (db.py must be next to this file)
import mailer             # sends the verification / password-reset emails (mailer.py next to this file)
db.init()

# --- Logo: put logo.png in an "assets" folder next to app.py (falls back to an emoji) ---
try:
    _HERE = os.path.dirname(os.path.abspath(__file__))
except NameError:               # some browser-based environments have no __file__
    _HERE = "."
LOGO_PATH = os.path.join(_HERE, "assets", "logo.png")
FAVICON_PATH = os.path.join(_HERE, "assets", "favicon.png")

st.set_page_config(page_title="DoseKeeper", layout="centered", initial_sidebar_state="collapsed",
                   page_icon=FAVICON_PATH if os.path.exists(FAVICON_PATH) else "💊")

@functools.lru_cache(maxsize=1)
def _logo_b64():
    try:
        with open(LOGO_PATH, "rb") as f:
            return base64.b64encode(f.read()).decode()
    except OSError:
        return ""


def logo_html(size=44):
    """The DoseKeeper logo + name. `size` is the logo height in pixels."""
    b64 = _logo_b64()
    icon = (f'<img src="data:image/png;base64,{b64}" style="height:{size}px;width:auto" alt="DoseKeeper">'
            if b64 else "<i>💙</i>")
    return f'<div class="logo">{icon}DoseKeeper</div>'

TODAY = date.today()
GRACE_MIN = 60                  # a dose is "missed" this long after its time
LOW_STOCK_DOSES = 7             # fewer than this many doses left = low stock
EXPIRY_WARN_DAYS = 30
FORMS = ["Tablet", "Capsule", "Syrup", "Drops", "Injection", "Cream", "Other"]
RELATIONS = ["Father", "Mother", "Child", "Spouse", "Sibling", "Grandparent", "Other"]
PAGES = ["Dashboard", "My Medicines", "Reminders", "Expiry & Stock", "Family Profiles"]
PAGE_ICONS = {"Dashboard": "▦", "My Medicines": "💊", "Reminders": "🔔",
              "Expiry & Stock": "📦", "Family Profiles": "👥"}
PARENT = {"Add Medicine": "My Medicines", "Profile": "Family Profiles"}


# ----------------------------------------------------------------------------
# Sample data (replace with a database in the real system)
# ----------------------------------------------------------------------------
def make_sample():
    n = [0]

    def mk(name, dose, form, times, stock, total, exp, start, end=None, paused=False, instr=""):
        n[0] += 1
        return {"id": f"m{n[0]}", "name": name, "dose": dose, "form": form, "times": times,
                "stock": stock, "total": total, "expiry": TODAY + timedelta(days=exp),
                "start": TODAY + timedelta(days=start),
                "end": TODAY + timedelta(days=end) if end is not None else None,
                "paused": paused, "reminders": True, "instr": instr}

    meds = {
        "Humaira": [
            mk("Paracetamol", "500 mg", "Tablet", ["08:00"], 20, 30, 240, -9, 4),
            mk("Vitamin D", "1,000 IU", "Capsule", ["09:00"], 18, 30, 300, -34, 57, instr="With breakfast"),
            mk("Calcium", "500 mg", "Tablet", ["13:00"], 5, 30, 12, -25, 26),
            mk("Cetirizine", "10 mg", "Tablet", ["21:00"], 12, 30, 140, -19, 10),
        ],
        "Upama": [
            mk("Metformin", "500 mg", "Tablet", ["08:00", "20:00"], 60, 90, 420, -63),
            mk("Losartan", "50 mg", "Tablet", ["09:00"], 22, 30, 200, -63),
        ],
        "Diba": [
            mk("Napa", "250 mg / 5 ml", "Syrup", ["07:00"], 60, 100, 540, -3, 2),
        ],
    }
    people = {
        "Humaira": {"full": "Humaira", "relation": "Me", "age": 23, "sex": "Female",
                  "conditions": "None reported", "allergies": "No known medicine allergies",
                  "contact": "Humaira · Self", "phone": "01911111111"},
        "Upama": {"full": "Upama", "relation": "Grandparent", "age": 68, "sex": "Female",
                   "conditions": "Type 2 diabetes, hypertension", "allergies": "No known medicine allergies",
                   "contact": "Upama · Self", "phone": "01922222222"},
        "Diba": {"full": "Diba", "relation": "Child", "age": 10, "sex": "Male",
                   "conditions": "Seasonal allergies", "allergies": "No known medicine allergies",
                   "contact": "Humaira · Mother", "phone": ")1811111111"},
    }
    log = {("Humaira", "m1", "08:00"): "taken", ("Humaira", "m2", "09:00"): "taken",
           ("Upama", "m5", "08:00"): "taken", ("Upama", "m6", "09:00"): "taken"}
    return meds, people, log, n[0]


ss = st.session_state
if "meds" not in ss:
    ss.meds, ss.people, ss.log, ss.hist = {}, {}, {}, {}    # filled from the database after login
    ss.auth = False
    ss.auth_mode = "signup"
    ss.owner = ""
    ss.owner_full = ""
    ss.user_id = None
    ss.created_day = TODAY
    ss.page = "Dashboard"
    ss.view_person = None
    ss.edit_target = None
    ss.am_nonce = 0
    ss.show_add_member = False
    ss.notif_read = False
    ss.med_page = 0
    ss.rem_date = TODAY

if "flash" in ss:
    st.toast(ss.pop("flash"))

# ----------------------------------------------------------------------------
# Styling: light green page, white cards, one dark-green summary card
# ----------------------------------------------------------------------------
PAL = {
    "INK": "#12302B", "MUTED": "#52695F", "LINE": "#DCE8E1", "BG": "#EEF6F1",
    "PRIMARY": "#1F8A64", "PRIMARY_D": "#166B4D", "PRIMARY_BG": "#DDF0E6",
    "GREEN": "#34A56F", "GREEN_D": "#1E7B4F", "GREEN_BG": "#E3F4EB",
    "RED": "#C0474D", "RED_BG": "#FCEBEB", "AMBER": "#8A5A00", "AMBER_BG": "#FEF3DC",
    "DARK": "#123B30", "MINT": "#7EE0B8",
}

CSS = """
<style>
@import url('https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap');
.stApp, .stApp p, .stApp label, .stApp h1, .stApp h2, .stApp h3, .stApp button,
.stApp input, .stApp li, div[data-testid="stMetricValue"] { font-family: 'Inter', sans-serif; }
.stApp { background: @BG@; color: @INK@; }
header[data-testid="stHeader"] { background: transparent; }
.block-container { padding-top: 1.2rem; max-width: 1280px; }
section[data-testid="stSidebar"] { background: #fff; border-right: 1px solid @LINE@; }

html, body, [data-testid="stMain"], section.main, [data-testid="stSidebar"] * {
  scrollbar-width: thin; scrollbar-color: #9AA7A1 transparent; }
::-webkit-scrollbar { width: 10px; height: 10px; }
::-webkit-scrollbar-track { background: transparent; }
::-webkit-scrollbar-thumb { background: #9AA7A1; border-radius: 999px;
  border: 2px solid transparent; background-clip: padding-box; }
::-webkit-scrollbar-thumb:hover { background: #6F7F78; background-clip: padding-box; }

.stApp [data-testid="stMarkdownContainer"] *, .stApp label, .stApp label *,
.stApp [data-testid="stCaptionContainer"], .stApp [data-testid="stCaptionContainer"] *,
.stApp h1, .stApp h2, .stApp h3 { color: @INK@; }
.stApp [data-testid="stSidebar"] label, .stApp [data-testid="stSidebar"] label * { color: @INK@ !important; }
.stApp [data-testid="stWidgetLabel"] { background: transparent !important; }
.stApp label[data-baseweb="checkbox"]:has(input:not(:checked)) > :first-child {
  background-color: #D9DEDC !important; }
.stApp [data-testid="stAlert"], .stApp [data-testid="stAlert"] * { color: @INK@ !important; }
.stApp input, .stApp textarea, .stApp [data-baseweb="select"] > div,
.stApp [data-baseweb="input"], .stApp [data-baseweb="base-input"] {
  background: #fff !important; color: @INK@ !important; -webkit-text-fill-color: @INK@; }
.stApp [data-baseweb="input"], .stApp [data-baseweb="select"] > div { border-radius: 10px; }
.stApp [data-baseweb="tag"] { background: @PRIMARY_BG@ !important; }
.stApp [data-baseweb="tag"] * { color: @INK@ !important; }

.stApp .stButton button, .stApp [data-testid="stPopover"] button { border-radius: 10px; font-weight: 600; }
.stApp .stButton button[kind="primary"], .stApp .stButton button[data-testid="stBaseButton-primary"] {
  background: @PRIMARY@ !important; border: none !important; }
.stApp .stButton button[kind="primary"] *, .stApp .stButton button[data-testid="stBaseButton-primary"] * {
  color: #fff !important; }
.stApp .stButton button[kind="secondary"], .stApp .stButton button[data-testid="stBaseButton-secondary"],
.stApp [data-testid="stPopover"] button { background: #fff !important; border: 1px solid @LINE@ !important; }
.stApp .stButton button[kind="secondary"] *, .stApp .stButton button[data-testid="stBaseButton-secondary"] *,
.stApp [data-testid="stPopover"] button * { color: @INK@ !important; }
.stApp .stDownloadButton button { background: #fff !important; border: 1px solid @LINE@ !important; border-radius: 10px; }
.stApp .stDownloadButton button * { color: @INK@ !important; }
.stApp [data-testid="stSidebar"] .stButton button {
  width: 100%; justify-content: flex-start; text-align: left; padding: .6rem .9rem;
  font-weight: 500; box-shadow: none; }
.stApp [data-testid="stSidebar"] .stButton button[kind="secondary"],
.stApp [data-testid="stSidebar"] .stButton button[data-testid="stBaseButton-secondary"] {
  background: transparent !important; border: none !important; }
.stApp [data-testid="stSidebar"] .stButton button[kind="secondary"] *,
.stApp [data-testid="stSidebar"] .stButton button[data-testid="stBaseButton-secondary"] * {
  color: @MUTED@ !important; }
.stApp [data-testid="stSidebar"] .stButton button[kind="primary"],
.stApp [data-testid="stSidebar"] .stButton button[data-testid="stBaseButton-primary"] {
  background: @PRIMARY_BG@ !important; }
.stApp [data-testid="stSidebar"] .stButton button[kind="primary"] *,
.stApp [data-testid="stSidebar"] .stButton button[data-testid="stBaseButton-primary"] * {
  color: @PRIMARY_D@ !important; }
.stApp [class*="st-key-skip"] button, .stApp [class*="st-key-link"] button {
  background: transparent !important; border: none !important; box-shadow: none; min-height: 1.6rem; padding: 0; }
.stApp [class*="st-key-skip"] button *, .stApp [class*="st-key-link"] button * {
  color: @MUTED@ !important; font-weight: 500; font-size: .85rem; }
.stApp [class*="st-key-link"] button * { color: @PRIMARY_D@ !important; }

.stApp div[data-testid="stVerticalBlockBorderWrapper"] {
  background: #fff; border: 1px solid @LINE@; border-radius: 16px; }
.stApp .logo { display:flex; align-items:center; gap:10px; font-size:1.3rem; font-weight:700; margin: .2rem 0 .1rem 0; }
.stApp .logo i { display:inline-flex; width:36px; height:36px; border-radius:10px; background:@PRIMARY@;
  align-items:center; justify-content:center; font-style:normal; }
.stApp .brandsub { color:@MUTED@; font-size:.8rem; margin-bottom:1.2rem; }
.stApp .care { background:@GREEN_BG@; border-radius:14px; padding:14px 16px; margin-top:1rem; }
.stApp .care b { display:block; margin-bottom:4px; }
.stApp .care span { color:@MUTED@; font-size:.85rem; }
.stApp .who { display:flex; align-items:center; gap:10px; justify-content:flex-end; }
.stApp .who b { display:block; font-size:.95rem; }
.stApp .who span { color:@MUTED@; font-size:.8rem; }
.stApp .av { width:40px; height:40px; border-radius:50%; background:@PRIMARY@; display:flex;
  align-items:center; justify-content:center; font-weight:700; flex:none; }
.stApp .av, .stApp .av * { color:#fff !important; }
.stApp .av.lg { width:64px; height:64px; font-size:1.5rem; }
.stApp h1.hello { font-size:2rem; font-weight:700; margin:0; }
.stApp p.sub { color:@MUTED@; margin:.2rem 0 0 0; }
.stApp .when { text-align:right; color:@MUTED@; font-size:.85rem; margin-bottom:.4rem; }
.stApp .crumb { color:@PRIMARY_D@; font-size:.9rem; }
.stApp .stat { background:#fff; border:1px solid @LINE@; border-radius:16px; padding:16px 18px; }
.stApp .stat .lab { color:@MUTED@; font-size:.9rem; display:flex; justify-content:space-between; }
.stApp .stat .num { font-size:2.2rem; font-weight:700; margin:8px 0 2px 0; }
.stApp .stat .cap { color:@MUTED@; font-size:.82rem; }
.stApp .stat2 { display:flex; align-items:center; gap:14px; background:#fff; border:1px solid @LINE@;
  border-radius:16px; padding:18px; }
.stApp .stat2 .ico { width:48px; height:48px; border-radius:12px; display:flex; align-items:center;
  justify-content:center; font-size:1.3rem; }
.stApp .stat2 b { font-size:1.8rem; display:block; line-height:1; }
.stApp .stat2 span { color:@MUTED@; font-size:.85rem; }
.stApp .cardhead { display:flex; justify-content:space-between; align-items:center; }
.stApp .ct { font-size:1.2rem; font-weight:600; }
.stApp .lnk { color:@PRIMARY@; font-weight:600; font-size:.9rem; }
.stApp .subrow { display:flex; justify-content:space-between; color:@MUTED@; font-size:.9rem; margin:.6rem 0 .4rem 0; }
.stApp .subrow .ok { color:@GREEN_D@; font-weight:600; }
.stApp .rowline { border-top:1px solid @LINE@; margin:2px 0; }
.stApp .ic { width:40px; height:40px; border-radius:12px; background:@PRIMARY_BG@; display:flex;
  align-items:center; justify-content:center; }
.stApp .mname { font-weight:600; }
.stApp .mmeta { color:@MUTED@; font-size:.82rem; }
.stApp .tm { text-align:right; font-weight:600; }
.stApp .tmr { text-align:right; }
.stApp .th { color:@MUTED@; font-size:.76rem; font-weight:600; }
.stApp .td { font-size:.88rem; }
.stApp .okc { color:@GREEN_D@; font-weight:600; font-size:.85rem; }
.stApp .st { display:inline-block; padding:2px 10px; border-radius:999px; font-weight:600; font-size:.78rem; }
.stApp .st.taken, .stApp .st.ok { background:@GREEN_BG@; color:@GREEN_D@; }
.stApp .st.upcoming { background:@PRIMARY_BG@; color:@PRIMARY_D@; }
.stApp .st.due { background:@PRIMARY@; color:#fff; }
.stApp .st.missed, .stApp .st.out, .stApp .st.expired { background:@RED_BG@; color:@RED@; }
.stApp .st.skipped, .stApp .st.low, .stApp .st.soon { background:@AMBER_BG@; color:@AMBER@; }
.stApp .note { color:@MUTED@; font-size:.82rem; margin-top:.6rem; }
.stApp .rem { display:flex; align-items:center; gap:12px; padding:8px 0; }
.stApp .rem .grow { flex:1; }
.stApp .rem .t { color:@PRIMARY_D@; font-weight:600; font-size:.9rem; }
.stApp .al { border-radius:14px; padding:14px 16px; margin-bottom:12px; border:1px solid; }
.stApp .al b { display:block; margin-bottom:4px; }
.stApp .al p { margin:0 0 6px 0; font-size:.88rem; }
.stApp .al.amber { background:@AMBER_BG@; border-color:#F6E3B4; }
.stApp .al.amber, .stApp .al.amber * { color:@AMBER@; }
.stApp .al.red { background:@RED_BG@; border-color:#F6CFCF; }
.stApp .al.red, .stApp .al.red * { color:@RED@; }
.stApp .al .go { font-weight:600; font-size:.88rem; }
.stApp .chip { font-size:.85rem; color:@MUTED@; margin:4px 0; }
.stApp .callout { background:@PRIMARY_BG@; border-radius:12px; padding:12px 16px; margin-top:1rem; font-size:.88rem; }
.stApp .callout b { display:block; color:@PRIMARY_D@; margin-bottom:2px; }
.stApp .callout.green { background:@GREEN_BG@; }
.stApp .tiles { display:grid; grid-template-columns:1fr 1fr; gap:12px; margin:12px 0; }
.stApp .tile { background:@BG@; border-radius:12px; padding:12px 14px; }
.stApp .tile b { font-size:1.6rem; display:block; }
.stApp .tile span { color:@MUTED@; font-size:.82rem; }
.stApp .kv { margin-bottom:10px; }
.stApp .kv span { display:block; color:@MUTED@; font-size:.78rem; }
.stApp .kv b { font-weight:600; font-size:.92rem; }
.stApp .bar { height:6px; border-radius:999px; background:#E1EEE7; overflow:hidden; margin-top:4px; }
.stApp .bar i { display:block; height:100%; }
.stApp .grp { display:flex; justify-content:space-between; align-items:baseline; }
.stApp .grp small { color:@MUTED@; margin-left:8px; font-size:.8rem; }
.stApp .day { text-align:center; }
.stApp .tl { position:relative; height:60px; margin:10px 12px 0 12px; }
.stApp .tl-line { position:absolute; top:19px; left:0; right:0; height:4px; background:#D5E3DC; border-radius:2px; }
.stApp .tl-dot { position:absolute; top:10px; width:22px; height:22px; border-radius:50%;
  transform:translateX(-50%); border:3px solid #fff; box-sizing:border-box; }
.stApp .tl-dot.taken { background:@GREEN@; }
.stApp .tl-dot.skipped { background:#E0A83A; }
.stApp .tl-dot.missed { background:@RED@; }
.stApp .tl-dot.due { background:@DARK@; }
.stApp .tl-dot.upcoming { background:#fff; border:3px solid @PRIMARY@; }
.stApp .tl-now { position:absolute; top:2px; width:2px; height:38px; background:@DARK@; transform:translateX(-50%); }
.stApp .tl-h { position:absolute; top:40px; transform:translateX(-50%); font-size:.85rem; color:@MUTED@; }
.stApp .legend { display:flex; gap:14px; font-size:.82rem; color:@MUTED@; }
.stApp .legend i { display:inline-block; width:9px; height:9px; border-radius:50%; margin-right:5px; }
.stApp .wk { display:flex; gap:14px; align-items:flex-end; margin-top:.8rem; }
.stApp .wk-col { flex:1; text-align:center; }
.stApp .wk-bar { height:150px; display:flex; flex-direction:column-reverse; border-radius:8px; overflow:hidden; background:#E1EEE7; }
.stApp .wk-lab { font-size:.85rem; margin-top:6px; color:@MUTED@; }
.stApp .wk-lab.today { color:@PRIMARY_D@; font-weight:700; }
.stApp .dk { background:@DARK@; border-radius:16px; padding:22px 24px; min-height:330px; }
.stApp .dk, .stApp .dk * { color:#fff; }
.stApp .dk .ct { margin-bottom:1rem; }
.stApp .dk .nums { display:flex; gap:28px; }
.stApp .dk .nums b { display:block; font-size:2rem; color:@MINT@; }
.stApp .dk .nums span { font-size:.82rem; color:#B6D3C6; }
.stApp .dk .mini { display:flex; gap:8px; align-items:flex-end; height:80px; margin:1.2rem 0 .8rem 0; }
.stApp .dk .mini div { flex:1; background:@MINT@; border-radius:4px; opacity:.85; }
.stApp .dk .foot { font-size:.85rem; color:#B6D3C6; }
.stApp .pagefoot { display:flex; justify-content:space-between; color:@MUTED@; font-size:.82rem; margin-top:1rem; }
.stApp .eyebrow { color:@PRIMARY_D@; font-size:.78rem; font-weight:600; letter-spacing:.06em; }
.stApp .auth-panel { background:@PRIMARY_BG@; border-radius:24px; padding:60px 40px; min-height:640px; display:flex;
  flex-direction:column; justify-content:center; align-items:center; text-align:center; }
.stApp .auth-panel h2 { font-size:2.1rem; line-height:1.25; margin:0 0 14px 0; }
.stApp .auth-panel p { color:@MUTED@; max-width:420px; }
.stApp .tagchip { display:inline-block; background:#fff; border-radius:999px; padding:6px 14px; font-size:.85rem; margin:4px; }
</style>
"""
for _k, _v in PAL.items():
    CSS = CSS.replace(f"@{_k}@", _v)
st.markdown(CSS, unsafe_allow_html=True)

# ----------------------------------------------------------------------------
# Data helpers
# ----------------------------------------------------------------------------
def to_time(s):
    h, m = s.split(":")
    return time(int(h), int(m))


def fmt(s):
    return to_time(s).strftime("%I:%M %p").lstrip("0")


def age_txt(inf):
    return f"{inf['age']} years old" if inf.get("age") else "Age not set"


def initials(name):
    return "".join(w[0] for w in name.split()[:2]).upper() or "?"


def full(p):
    return ss.people[p]["full"]


def rel(p):
    return "My Profile" if p == ss.owner else ss.people[p]["relation"]


def find_med(person, mid):
    return next((m for m in ss.meds.get(person, []) if m["id"] == mid), None)


def active_on(m, d):
    return (not m["paused"]) and m["start"] <= d and (m["end"] is None or m["end"] >= d)


def doses_on(person, d=None):
    d = d or TODAY
    if d < ss.get("created_day", date.min):
        return []
    items = [(t, m) for m in ss.meds[person] if active_on(m, d) for t in m["times"]]
    return sorted(items, key=lambda x: x[0])


def dose_status(person, m, t, now_dt, on=None):
    if on and on < TODAY:
        return ss.hist.get((str(on), person, m["id"], t), "missed")     # real history from the database
    if on and on > TODAY:
        return "upcoming"
    logged = ss.log.get((person, m["id"], t))
    if logged:
        return logged
    sched = datetime.combine(TODAY, to_time(t))
    if now_dt > sched + timedelta(minutes=GRACE_MIN):
        return "missed"
    if now_dt >= sched - timedelta(minutes=15):
        return "due"
    return "upcoming"


def family_doses(now_dt, d=None, who=None):
    out = []
    for person in ss.meds:
        if who and person != who:
            continue
        for t, m in doses_on(person, d):
            out.append((person, m, t, dose_status(person, m, t, now_dt, d)))
    return sorted(out, key=lambda x: x[2])


LABEL = {"taken": "Taken", "skipped": "Skipped", "missed": "Missed", "due": "Due now",
         "upcoming": "Upcoming", "ok": "Available", "low": "Low Stock", "out": "Out of Stock",
         "expired": "Expired", "soon": "Expiring Soon"}


def pill(s):
    return f'<span class="st {s}">● {LABEL[s]}</span>'


def stock_state(m):
    return "out" if m["stock"] <= 0 else "low" if m["stock"] < LOW_STOCK_DOSES else "ok"


def expiry_state(m):
    d = (m["expiry"] - TODAY).days
    return "expired" if d < 0 else "soon" if d <= EXPIRY_WARN_DAYS else "ok"


def build_alerts():
    out = []
    for person, meds in ss.meds.items():
        for m in meds:
            d = (m["expiry"] - TODAY).days
            es = expiry_state(m)
            if es != "ok":
                out.append({"kind": "expiry", "state": es, "rank": d, "person": person, "med": m, "days": d})
            ss_ = stock_state(m)
            if ss_ != "ok":
                out.append({"kind": "stock", "state": ss_, "rank": m["stock"], "person": person, "med": m,
                            "days": m["stock"] // max(1, len(m["times"]))})
    return sorted(out, key=lambda a: (a["kind"], a["rank"]))


def alert_card(title, detail, action, level):
    return f'<div class="al {level}"><b>{title}</b><p>{detail}</p><span class="go">{action}</span></div>'


def dash_alert(a):
    m, p = a["med"], esc(a["person"])
    who = f'{esc(m["name"])} · {p}'
    if a["kind"] == "expiry":
        txt = (f'Expired {-a["days"]} days ago. Do not use; replace it.' if a["days"] < 0
               else f'Expires {m["expiry"]:%d %b %Y}, in {a["days"]} days. Plan a replacement.')
        return alert_card("Medicine Expiry Alert", f"{who} · {txt}", "Review expiry →", "red")
    txt = ("No doses left. Arrange a refill." if a["state"] == "out"
           else f'{m["stock"]} left. About {a["days"]} day(s) of supply remaining.')
    return alert_card("Low Stock Warning" if a["state"] == "low" else "Out of Stock", f"{who} · {txt}",
                      "Update quantity →", "amber" if a["state"] == "low" else "red")


def build_notifications(now_dt):
    items = []
    up = [d for d in family_doses(now_dt) if d[3] in ("due", "upcoming")]
    if up:
        p, m, t, s = up[0]
        mins = int((datetime.combine(TODAY, to_time(t)) - now_dt).total_seconds() // 60)
        when = "Due now" if mins <= 0 else f"In {mins // 60} h {mins % 60} min" if mins >= 60 else f"In {mins} min"
        items.append(("🕒", f"{m['name']} is due at {fmt(t)}", f"{p} · {m['dose']}", when))
    al = build_alerts()
    for a in al:
        if a["kind"] == "stock":
            m = a["med"]
            items.append(("📦", f"Time to refill {m['name']}", f"{a['person']} · Only {m['stock']} of {m['total']} remaining", "Refill soon"))
            break
    for a in al:
        if a["kind"] == "expiry" and a["state"] == "expired":
            m = a["med"]
            items.append(("📅", f"{m['name']} has expired", f"{a['person']} · Expired {m['expiry']:%d %b} · Do not use", "Replace it"))
            break
    missed = [d for d in family_doses(now_dt) if d[3] == "missed"]
    if missed:
        p, m, t, s = missed[0]
        items.append(("⚠️", "A dose was missed", f"{p} · {m['name']} · Scheduled for {fmt(t)}", "Check in"))
    return items


def day_counts(person, day):
    """(taken, skipped, missed, scheduled) for a past day, from the saved dose records."""
    ds = doses_on(person, day)
    sts = [dose_status(person, m, t, datetime.combine(day, time(23, 59)), day) for t, m in ds]
    return sts.count("taken"), sts.count("skipped"), sts.count("missed"), len(ds)


def weekly_history(person, today_counts, per_day):
    """Past six days come from the saved records; today is live."""
    rows = []
    for d in range(6, 0, -1):
        day = TODAY - timedelta(days=d)
        tk, sk, ms, total = day_counts(person, day)
        rows.append((day.strftime("%a"), tk, sk, ms, max(1, total), False))
    tk, sk, ms = today_counts
    rows.append((TODAY.strftime("%a"), tk, sk, ms, max(1, per_day), True))
    return rows


def history_rows(person, now_dt, days=7):
    """Newest first, from the saved dose records."""
    rows = []
    for t, m in doses_on(person):
        s_ = dose_status(person, m, t, now_dt)
        if s_ in ("taken", "skipped", "missed"):
            rows.append((datetime.combine(TODAY, to_time(t)), m["name"], m["dose"], s_))
    for back in range(1, days):
        d = TODAY - timedelta(days=back)
        for t, m in doses_on(person, d):
            rows.append((datetime.combine(d, to_time(t)), m["name"], m["dose"], dose_status(person, m, t, now_dt, d)))
    return sorted(rows, key=lambda r: r[0], reverse=True)


# ----------------------------------------------------------------------------
# Actions (used as button callbacks)
# ----------------------------------------------------------------------------
def go(page, **state):
    ss.page = page
    for k, v in state.items():
        ss[k] = v


def nav(page):
    go(page, view_person=None, edit_target=None, show_add_member=False)


def set_status(person, mid, tstr, status):
    key = (person, mid, tstr)
    med = find_med(person, mid)
    prev = ss.log.get(key)
    if status == "taken" and prev != "taken":
        med["stock"] = max(0, med["stock"] - 1)
    if prev == "taken" and status != "taken":
        med["stock"] = min(med["total"], med["stock"] + 1)
    if status is None:
        ss.log.pop(key, None)
    else:
        ss.log[key] = status
    db.set_log(ss.user_id, TODAY, person, mid, tstr, status)
    db.set_stock(ss.user_id, mid, med["stock"], med["total"])


def delete_med(person, mid):
    ss.meds[person] = [m for m in ss.meds[person] if m["id"] != mid]
    for k in [k for k in ss.log if k[0] == person and k[1] == mid]:
        ss.log.pop(k)
    db.delete_med(ss.user_id, mid)
    ss.flash = "Medicine deleted."


def update_qty(person, mid, key):
    m = find_med(person, mid)
    m["stock"] = int(ss[key])
    m["total"] = max(m["total"], m["stock"])
    db.set_stock(ss.user_id, mid, m["stock"], m["total"])
    ss.flash = f"Updated {m['name']} quantity."


def delete_person(person):
    if person == ss.owner:
        return
    ss.meds.pop(person, None)
    ss.people.pop(person, None)
    for k in [k for k in ss.log if k[0] == person]:
        ss.log.pop(k)
    db.delete_person(ss.user_id, person)
    ss.profile = ss.owner
    ss.view_person = None
    if ss.page == "Profile":
        ss.page = "Family Profiles"
    ss.flash = f"Deleted the profile for {person}."


def save_profile_edit(person, key):
    ss.people[person]["full"] = ss[f"{key}-full"].strip() or ss.people[person]["full"]
    ss.people[person]["age"] = int(ss[f"{key}-age"])
    if person != ss.owner:
        ss.people[person]["relation"] = ss[f"{key}-rel"]
    else:
        ss.owner_full = ss.people[person]["full"]
    db.upsert_person(ss.user_id, person, ss.people[person], owner=(person == ss.owner))
    ss.flash = "Profile updated."


def add_member():
    name = ss.nm_full.strip()
    if not name:
        ss.nm_error = "Please enter a name."
        return
    short = name.split()[0]
    base, n = short, 2
    while short in ss.people:
        short, n = f"{base}{n}", n + 1
    ss.people[short] = {"full": name, "relation": ss.nm_rel, "age": int(ss.nm_age), "sex": ss.nm_sex,
                        "conditions": "Not added yet", "allergies": "Not added yet",
                        "contact": f"{ss.owner_full} · Caregiver", "phone": "Not added yet"}
    ss.meds[short] = []
    db.upsert_person(ss.user_id, short, ss.people[short], order=len(ss.people))
    ss.show_add_member = False
    ss.nm_error = ""
    ss.nm_full = ""
    ss.flash = f"Added {name} to your family."


def mark_all_read():
    ss.notif_read = True


def logout():
    if notify:
        notify.stop(ss.get("user_id"))
    db.delete_session(st.query_params.get("s"))
    try:
        st.query_params.clear()
    except Exception:
        pass
    for k in list(ss.keys()):
        try:
            del ss[k]
        except Exception:
            pass
    ss.auth_mode = "login"


def pop(label, **kw):
    """Popover if this Streamlit has it, expander otherwise."""
    return st.popover(label, **kw) if hasattr(st, "popover") else st.expander(label)

# ---- accounts: sign up, log in, demo ----
def load_user(uid):
    """Load a user's saved data from the database into the app."""
    d = db.load_all(uid)
    ss.user_id = uid
    ss.email = d["user"]["email"]
    ss.meds, ss.people = d["meds"], d["people"]
    ss.owner, ss.owner_full = d["owner"], d["full_name"]
    ss.created_day = d["created_day"]
    ss.log, ss.hist = db.load_log(uid, TODAY)
    ss.log_day = str(TODAY)
    p = d["prefs"]
    ss.push_enabled, ss.push_names = p["push_enabled"], p["push_names"]
    if p["push_topic"]:
        ss.push_topic = p["push_topic"]
    if p["push_reply"]:
        ss.push_reply = p["push_reply"]
    ss._prefs_saved = None
    ss.profile = ss.owner
    ss.auth = True
    ss.page = "Dashboard"


def begin_session(uid):
    """Load the user and remember the login (a token in the page address) so a refresh keeps them signed in."""
    load_user(uid)
    st.query_params["s"] = db.create_session(uid)


def demo_history(meds):
    """Sample records for the last 6 days so the demo's charts and history are not empty."""
    rng = random.Random(7)
    rows = []
    for back in range(1, 7):
        day = TODAY - timedelta(days=back)
        for person, ms in meds.items():
            for m in ms:
                if m["paused"] or m["start"] > day or (m["end"] and m["end"] < day):
                    continue
                for t in m["times"]:
                    r = rng.random()
                    if r < 0.86:
                        rows.append((day, person, m["id"], t, "taken"))
                    elif r < 0.92:
                        rows.append((day, person, m["id"], t, "skipped"))
    return rows


def start_demo():
    meds, people, log, _ = make_sample()
    begin_session(db.create_demo(meds, people, log, demo_history(meds), TODAY))


# ----------------------------------------------------------------------------
# Mobile-only styling: phone-width page, no sidebar, fixed bottom navigation
# ----------------------------------------------------------------------------
# ---- Edit / delete icons (drawn as small SVG pictures, used by the CSS below) ----
_EDIT_SVG = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100"><path d="M58 21H29a17 17 0 0 0-17 17v34a17 17 0 0 0 17 17h42a17 17 0 0 0 17-17V48" fill="none" stroke="#00A859" stroke-width="7.5" stroke-linecap="round" stroke-linejoin="round"/><g transform="translate(33 70) rotate(-45)"><path d="M0 0 L13 -12 H44 V12 H13 Z" fill="#00A859" stroke="#00A859" stroke-width="4" stroke-linejoin="round"/><path d="M44 -12 H56 Q66 -12 66 -2 V2 Q66 12 56 12 H44 Z" fill="#145A38" stroke="#145A38" stroke-width="4" stroke-linejoin="round"/></g></svg>'
_DELETE_SVG = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" fill="none" stroke="#111" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"><path d="M40 21V15Q40 10 45 10H58Q63 10 64 15V25"/><rect x="12" y="25" width="76" height="11" rx="5.5" transform="rotate(11 50 30.5)"/><path d="M16 38L21 85Q22 91 28 91H72Q78 91 79 85L84 41"/><path d="M33 47V79M50 47V79M67 47V79"/></svg>'
ICON_EDIT = 'url("data:image/svg+xml;utf8,' + quote(_EDIT_SVG) + '")'
ICON_DELETE = 'url("data:image/svg+xml;utf8,' + quote(_DELETE_SVG) + '")'

ICON_CSS = """
/* pencil-in-square icon on every Edit button, trash-can icon on every Delete button */
.stApp [class*="st-key-edit-"] button, .stApp [class*="st-key-popedit-"] button,
.stApp [class*="st-key-del-"] button, .stApp [class*="st-key-popdel"] button {
  display: flex; align-items: center; justify-content: center; gap: 8px; }
.stApp [class*="st-key-edit-"] button::before, .stApp [class*="st-key-popedit-"] button::before,
.stApp [class*="st-key-del-"] button::before, .stApp [class*="st-key-popdel"] button::before {
  content: ""; flex: none; width: 22px; height: 22px; background-repeat: no-repeat;
  background-position: center; background-size: contain; }
.stApp [class*="st-key-edit-"] button::before, .stApp [class*="st-key-popedit-"] button::before { background-image: @ICON_EDIT@; }
.stApp [class*="st-key-del-"] button::before, .stApp [class*="st-key-popdel"] button::before { background-image: @ICON_DELETE@; }
/* the small delete button next to "Edit" in the family cards shows only the icon */
.stApp [class*="st-key-popdelsm-"] button p { display: none; }
"""


MOBILE_CSS = """
<style>
[data-testid="stSidebar"], [data-testid="collapsedControl"], [data-testid="stSidebarCollapsedControl"] { display: none !important; }
.block-container { max-width: 460px !important; padding: .8rem 1rem 6.5rem 1rem !important; }
[data-testid="stHorizontalBlock"] { flex-wrap: nowrap !important; gap: .6rem !important; }
[data-testid="stColumn"], [data-testid="column"] { min-width: 0 !important; }
.stApp .stButton button, .stApp [data-testid="stPopover"] button { width: 100%; min-height: 2.6rem; }
.stApp [class*="st-key-skip"] button, .stApp [class*="st-key-link"] button { min-height: 1.8rem; justify-content: flex-start; }
.stApp [class*="st-key-link"] button { justify-content: flex-end; }
.stApp h1.hello { font-size: 1.7rem; }
.stApp .mdate { color: @MUTED@; font-size: .8rem; letter-spacing: .04em; text-transform: uppercase; margin-top: .4rem; }
.stApp .mgrid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin: 14px 0; }
.stApp .mgrid3 { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 10px; margin: 14px 0; }
.stApp .mgrid .stat .num { font-size: 2rem; }
.stApp .mgrid3 .stat { padding: 12px; text-align: center; }
.stApp .mgrid3 .stat .num { font-size: 1.6rem; margin: 4px 0; }
.stApp .mtop { display: flex; justify-content: space-between; align-items: center; }
.stApp .mtime { font-size: 1.35rem; font-weight: 700; }
.stApp .wk-bar { height: 110px; }
.stApp .dk { min-height: 0; }
.stApp [class*="st-key-missed-"] { border: 1.5px solid @RED@ !important; border-radius: 16px; }
.stApp .st-key-bottomnav { position: fixed; bottom: 0; left: 50%; transform: translateX(-50%);
  width: min(100%, 460px); background: #fff; border-top: 1px solid @LINE@; z-index: 999;
  padding: 6px 8px 10px 8px; }
.stApp .st-key-bottomnav [data-testid="stHorizontalBlock"] { gap: .2rem !important; }
.stApp .st-key-bottomnav button { border: none !important; background: transparent !important; box-shadow: none;
  min-height: 3rem; padding: 2px 0; }
.stApp .st-key-bottomnav button p { white-space: pre-line; line-height: 1.15; font-size: .68rem; text-align: center; }
.stApp .st-key-bottomnav button[kind="secondary"] *, .stApp .st-key-bottomnav button[data-testid="stBaseButton-secondary"] * { color: @MUTED@ !important; }
.stApp .st-key-bottomnav button[kind="primary"], .stApp .st-key-bottomnav button[data-testid="stBaseButton-primary"] {
  background: @PRIMARY_BG@ !important; border-radius: 12px; }
.stApp .st-key-bottomnav button[kind="primary"] *, .stApp .st-key-bottomnav button[data-testid="stBaseButton-primary"] * { color: @PRIMARY_D@ !important; }
@ICON_CSS@
</style>
"""
for _k, _v in PAL.items():
    MOBILE_CSS = MOBILE_CSS.replace(f"@{_k}@", _v)
MOBILE_CSS = MOBILE_CSS.replace("@ICON_CSS@", ICON_CSS).replace("@ICON_EDIT@", ICON_EDIT).replace("@ICON_DELETE@", ICON_DELETE)
st.markdown(MOBILE_CSS, unsafe_allow_html=True)


def kbox(key):
    """A plain (borderless) container with a name, so the CSS can find it. Falls back on older Streamlit."""
    try:
        return st.container(key=re.sub(r"[^A-Za-z0-9_-]", "", key))
    except TypeError:
        return st.container()


def box(key=None):
    """A white card. Uses a named container when this Streamlit supports it."""
    if key:
        try:
            return st.container(border=True, key=re.sub(r"[^A-Za-z0-9_-]", "", key))
        except TypeError:
            pass
    return st.container(border=True)


# ============================================================================
# SIGN UP / LOGIN (phone layout)
# ============================================================================
def mask_email(email):
    """a***@gmail.com - so the screen doesn't show the whole address."""
    local, _, domain = email.partition("@")
    return (local[:1] + "***@" + domain) if local else email


def send_code(email, purpose):
    """Make a 6-digit code and email it. Returns (level, message): level is 'ok', 'warn' or 'error'."""
    ss.dev_code = None
    status, value = db.issue_code(email, purpose)
    if status == "cooldown":
        return "warn", f"Please wait {value} seconds before asking for another code."
    if status == "limit":
        return "error", "Too many codes were requested for this email. Please try again in an hour."
    if status == "nouser":
        return "ok", ""                      # nothing to send (unknown email, or already verified)
    out = mailer.deliver_code(email, value, purpose, db.CODE_TTL_MIN)
    if out["error"]:
        return "error", out["error"]
    ss.dev_code = out["dev_code"]            # only set in demo mode (DOSEKEEPER_DEV_MODE=1)
    return "ok", ""


_LEVEL = {"ok": "success", "warn": "warning", "error": "error", "info": "info"}
_CODE_PROBLEM = {
    "wrong": "That code isn't right. Check the email and try again.",
    "expired": "That code has expired. Tap “Send a new code” to get another one.",
    "locked": "Too many wrong tries for that code. Tap “Send a new code” to get another one.",
    "none": "There is no active code for this email. Tap “Send a new code”.",
}


def show_notice(key):
    notice = ss.pop(key, None)
    if notice:
        getattr(st, _LEVEL.get(notice[0], "info"))(notice[1])


def goto(mode, **extra):
    ss.update(auth_mode=mode, **extra)


def resend_verify():
    level, msg = send_code(ss.get("pending_email", ""), "verify")
    ss.code_notice = (level, msg) if msg else ("ok", "A new code is on its way. It can take a minute to arrive.")


def resend_reset():
    send_code(ss.get("pending_email", ""), "reset")        # always the same answer, so nobody can probe for accounts
    ss.code_notice = ("ok", "If an account exists for that email, a new code is on its way.")


def email_is_ready():
    """False when the server owner has not set up email (and demo mode is off)."""
    return mailer.is_configured() or mailer.dev_mode()


def dev_code_box():
    if ss.get("dev_code"):
        st.info(f"Demo mode: email isn't set up, so here is your code: **{ss.dev_code}**")


def signup_form():
    st.markdown('<div class="eyebrow">YOUR HEALTH, A LITTLE SIMPLER</div>'
                '<h1 class="hello" style="margin-top:.4rem">Better care starts here.</h1>'
                '<p class="sub">Create your account and build a healthier routine for you and your family.</p>',
                unsafe_allow_html=True)
    name = st.text_input("Full Name", placeholder="Enter your full name", key="su_name")
    email = st.text_input("Email", placeholder="you@example.com", key="su_email")
    phone = st.text_input("Phone", placeholder="+880 0000-0000", key="su_phone")
    pw = st.text_input("Password", type="password", placeholder="Create a strong password", key="su_pw")
    pw2 = st.text_input("Confirm Password", type="password", placeholder="Re-enter your password", key="su_pw2")
    st.caption("Use 8 or more characters with letters and numbers. We’ll email you a code to confirm your address.")
    if st.button("Create Account", type="primary", key="auth_go"):
        errs = []
        if not name.strip():
            errs.append("Enter your full name.")
        if not db.looks_like_email(email):
            errs.append("Enter a valid email address.")
        errs += db.password_problems(pw, pw2)
        if not errs and not email_is_ready():
            errs.append("Email isn't set up on this server yet, so we can't send your code. "
                        "The app owner needs to add the email settings (see EMAIL_SETUP.md).")
        if errs:
            for e in errs:
                st.error(e)
        else:
            try:
                uid = db.create_user(email, name, phone, pw)
            except ValueError as exc:
                st.error(str(exc))
            else:
                level, msg = send_code(email, "verify")
                ss.update(auth_mode="verify", pending_email=db.clean_email(email), pending_uid=uid)
                if msg:
                    ss.code_notice = (level, msg)
                st.rerun()
    st.button("Already have an account? Log in", key="link-switch", on_click=goto, args=("login",))


def login_form():
    st.markdown('<div class="eyebrow">YOUR HEALTH, A LITTLE SIMPLER</div>'
                '<h1 class="hello" style="margin-top:.4rem">Welcome back.</h1>'
                '<p class="sub">Log in to see today’s doses for your family.</p>', unsafe_allow_html=True)
    email = st.text_input("Email", placeholder="you@example.com", key="su_email")
    pw = st.text_input("Password", type="password", placeholder="Enter your password", key="su_pw")
    if st.button("Log in", type="primary", key="auth_go"):
        if not db.looks_like_email(email) or not pw:
            st.error("Enter your email and password.")
        else:
            status, uid, verified = db.verify_user(email, pw)
            if status == "locked":
                st.error(f"Too many wrong passwords. Please wait {db.LOCKOUT_MIN} minutes, or reset your password.")
            elif status == "bad":
                st.error("Wrong email or password.")
            elif not verified:                       # right password, but the email was never confirmed
                level, msg = send_code(email, "verify")
                ss.update(auth_mode="verify", pending_email=db.clean_email(email), pending_uid=uid)
                ss.code_notice = (level, msg) if msg else ("warn", "Please confirm your email first. We sent you a code.")
                st.rerun()
            else:
                begin_session(uid)
                st.rerun()
    st.button("Forgot your password?", key="link-forgot", on_click=goto, args=("forgot",))
    st.button("New here? Create an account", key="link-switch", on_click=goto, args=("signup",))


def verify_form():
    email = ss.get("pending_email", "")
    if not email:
        goto("login")
        st.rerun()
    st.markdown('<div class="eyebrow">ONE QUICK STEP</div><h1 class="hello" style="margin-top:.4rem">Check your email</h1>'
                f'<p class="sub">We sent a 6-digit code to <b>{esc(mask_email(email))}</b>. Enter it below to confirm your '
                f'address. The code works for {db.CODE_TTL_MIN} minutes.</p>', unsafe_allow_html=True)
    show_notice("code_notice")
    dev_code_box()
    code = st.text_input("6-digit code", max_chars=6, placeholder="123456", key="v_code")
    if st.button("Verify email", type="primary", key="v_go"):
        result = db.check_code(email, "verify", code)
        if result == "ok":
            db.mark_verified(email)
            uid = ss.get("pending_uid") or (db.get_user_by_email(email) or {}).get("id")
            for k in ("pending_email", "pending_uid", "dev_code"):
                ss.pop(k, None)
            begin_session(uid)
            ss.flash = "Email confirmed. Welcome to DoseKeeper!"
            st.rerun()
        else:
            st.error(_CODE_PROBLEM[result])
    st.button("Send a new code", key="link-resend", on_click=resend_verify)
    st.button("Use a different account", key="link-back", on_click=goto, args=("login",))


def forgot_form():
    st.markdown('<div class="eyebrow">NO WORRIES</div><h1 class="hello" style="margin-top:.4rem">Reset your password</h1>'
                '<p class="sub">Enter the email you signed up with and we’ll send you a 6-digit code.</p>', unsafe_allow_html=True)
    email = st.text_input("Email", placeholder="you@example.com", key="su_email")
    if st.button("Send reset code", type="primary", key="f_go"):
        if not db.looks_like_email(email):
            st.error("Enter a valid email address.")
        elif not email_is_ready():
            st.error("Email isn't set up on this server yet, so we can't send codes. "
                     "The app owner needs to add the email settings (see EMAIL_SETUP.md).")
        else:
            send_code(email, "reset")
            ss.update(auth_mode="reset", pending_email=db.clean_email(email))
            ss.code_notice = ("ok", "If an account exists for that email, we’ve sent a code. It can take a minute to arrive.")
            st.rerun()
    st.button("Back to log in", key="link-back", on_click=goto, args=("login",))


def reset_form():
    email = ss.get("pending_email", "")
    if not email:
        goto("forgot")
        st.rerun()
    st.markdown('<div class="eyebrow">ALMOST DONE</div><h1 class="hello" style="margin-top:.4rem">Choose a new password</h1>'
                f'<p class="sub">Enter the 6-digit code sent to <b>{esc(mask_email(email))}</b> and pick a new password.</p>',
                unsafe_allow_html=True)
    show_notice("code_notice")
    dev_code_box()
    code = st.text_input("6-digit code", max_chars=6, placeholder="123456", key="r_code")
    pw = st.text_input("New password", type="password", placeholder="Create a strong password", key="r_pw")
    pw2 = st.text_input("Confirm new password", type="password", placeholder="Re-enter your password", key="r_pw2")
    st.caption("Use 8 or more characters with letters and numbers.")
    if st.button("Reset password", type="primary", key="r_go"):
        errs = db.password_problems(pw, pw2)
        if errs:
            for e in errs:
                st.error(e)
        else:
            result = db.check_code(email, "reset", code)
            if result == "ok":
                db.set_password(email, pw)              # also signs the account out everywhere
                for k in ("pending_email", "pending_uid", "dev_code"):
                    ss.pop(k, None)
                ss.update(auth_mode="login", auth_notice=("ok", "Password updated. Please log in with your new password."))
                st.rerun()
            else:
                st.error(_CODE_PROBLEM[result])
    st.button("Send a new code", key="link-resend", on_click=resend_reset)
    st.button("Back to log in", key="link-back", on_click=goto, args=("login",))


def auth_page():
    st.markdown(logo_html(64) + '<div class="brandsub">Medicine Reminder &amp; Expiry Tracker</div>', unsafe_allow_html=True)
    show_notice("auth_notice")
    mode = ss.get("auth_mode", "signup")
    {"signup": signup_form, "login": login_form, "verify": verify_form,
     "forgot": forgot_form, "reset": reset_form}.get(mode, signup_form)()
    if mode in ("signup", "login"):
        st.button("Try the demo account", key="link-demo", on_click=start_demo)
        st.caption("By creating an account, you agree to our Terms of Service and Privacy Policy. "
                   "Your information is saved in this app’s database.")
    st.markdown('<div class="note">🛡 Your health information stays private and secure.</div>', unsafe_allow_html=True)


if not ss.auth:                      # came back with a saved login token in the address?
    _uid = db.user_for_token(st.query_params.get("s"))
    if _uid:
        load_user(_uid)
    elif st.query_params.get("s"):
        try:
            st.query_params.clear()
        except Exception:
            pass

if not ss.auth:
    auth_page()
    st.stop()

if ss.get("log_day") != str(TODAY):    # a new day started: reload the records
    ss.log, ss.hist = db.load_log(ss.user_id, TODAY)
    ss.log_day = str(TODAY)

OWNER, OWNER_FULL = ss.owner, ss.owner_full


# ----------------------------------------------------------------------------
# Top bar + settings
# ----------------------------------------------------------------------------
def top_bar():
    c1, c2, c3 = st.columns([3.4, 1, 1], vertical_alignment="center")
    c1.markdown(logo_html(34), unsafe_allow_html=True)
    with c3:
        with pop(initials(OWNER_FULL)):
            st.markdown(f'<div class="ct">{esc(OWNER_FULL)}</div><div class="mmeta" style="margin-bottom:.6rem">Family caregiver · {esc(ss.get("email", ""))}</div>',
                        unsafe_allow_html=True)
            who = st.selectbox("Viewing profile", list(ss.people.keys()), key="profile")
            st.caption("Demo controls")
            if st.toggle("Use the real clock", value=True, key="use_real"):
                t_now = datetime.now().time().replace(second=0, microsecond=0)
            else:
                t_now = st.slider("Pretend it is", value=time(9, 0), step=timedelta(minutes=15), key="pretend")
            st.caption("Move the clock to see doses change from upcoming to due to missed.")
            if notify:
                st.divider()
                notify.settings_ui(st)
                st.divider()
            st.button("↪  Logout", key="logout", on_click=logout)
    dt_now = datetime.combine(TODAY, t_now)
    items = build_notifications(dt_now)
    n = 0 if ss.notif_read else len(items)
    with c2:
        with pop(f"🔔 {n}" if n else "🔔"):
            st.markdown(f'<div class="cardhead"><span class="ct">Notifications</span>'
                        f'<span class="st upcoming">{n} new</span></div>', unsafe_allow_html=True)
            if not items:
                st.write("You’re all caught up.")
            for icon, title, meta, when in items:
                st.markdown(f'<div class="rem"><div class="ic">{icon}</div><div class="grow">'
                            f'<div class="mname">{esc(title)}</div><div class="mmeta">{esc(meta)}</div>'
                            f'<div class="mmeta">{esc(when)}</div></div></div>', unsafe_allow_html=True)
            st.button("Mark all as read", key="mark-read", on_click=mark_all_read)
            st.button("View all reminders", key="notif-all", type="primary", on_click=nav, args=("Reminders",))
    return who, t_now, dt_now


profile, now_t, now_dt = top_bar()
page = ss.page


def current_now():
    """The app's current time, honouring the demo 'pretend it is' clock."""
    if ss.get("use_real", True):
        t = datetime.now().time().replace(second=0, microsecond=0)
    else:
        t = ss.get("pretend", time(9, 0))
    return datetime.combine(TODAY, t)

_prefs = (bool(ss.get("push_enabled", False)), ss.get("push_topic", ""), ss.get("push_reply", ""),
          bool(ss.get("push_names", True)))
if ss.get("_prefs_saved") != _prefs:
    db.save_prefs(ss.user_id, *_prefs)           # remember each user's alert settings
    ss._prefs_saved = _prefs

if notify:
    notify.sync(st, ss)                                                    # phone / lock-screen alerts
    notify.handle(st, ss, family_doses, fmt, set_status, current_now)      # pop-up with Taken/Skip + phone replies


# ----------------------------------------------------------------------------
# Building blocks
# ----------------------------------------------------------------------------
def title(text, sub=None):
    st.markdown(f'<div class="mdate">{TODAY:%A, %d %B %Y}</div><h1 class="hello">{text}</h1>'
                + (f'<p class="sub">{sub}</p>' if sub else ""), unsafe_allow_html=True)


def add_med_button(for_person=None, key="add-top"):
    st.button("＋  Add New Medicine", key=key, type="primary", on_click=go, args=("Add Medicine",),
              kwargs={"edit_target": None, "am_for": for_person or profile})


def mstat(label, icon, num):
    return (f'<div class="stat"><div style="font-size:1.1rem">{icon}</div>'
            f'<div class="num">{num:02d}</div><div class="cap">{label}</div></div>')


def dose_card(person, m, t, s, prefix, day=None):
    """One dose as a phone card: time + status, medicine, then the action buttons."""
    day = day or TODAY
    safe_t = t.replace(":", "")
    with box(f"{'missed' if s == 'missed' else 'dose'}-{prefix}-{m['id']}-{safe_t}"):
        st.markdown(f'<div class="mtop"><span class="mtime">{fmt(t)}</span>{pill(s)}</div>'
                    f'<div class="rem" style="margin-top:6px"><div class="ic">💊</div><div class="grow">'
                    f'<div class="mname">{esc(m["name"])}</div>'
                    f'<div class="mmeta">{esc(m["dose"])} · {m["form"].lower()}</div>'
                    f'<div class="mmeta">{esc(person)} · {esc(rel(person) if person == OWNER else ss.people[person]["relation"])}</div>'
                    f'</div></div>', unsafe_allow_html=True)
        edit = dict(on_click=go, args=("Add Medicine",), kwargs={"edit_target": (person, m["id"])})
        if day != TODAY:
            if s == "taken":
                st.markdown('<span class="okc">✓ Recorded</span>', unsafe_allow_html=True)
        elif s in ("taken", "skipped"):
            a, b, c = st.columns([1.5, 0.8, 1.3], vertical_alignment="center")
            a.markdown('<span class="okc">✓ Recorded today</span>', unsafe_allow_html=True)
            b.button("Undo", key=f"skip-undo-{prefix}-{m['id']}-{safe_t}", on_click=set_status,
                     args=(person, m["id"], t, None))
            c.button("Edit Reminder", key=f"link-edit-{prefix}-{m['id']}-{safe_t}", **edit)
        else:
            st.button("✓  Mark as Taken", key=f"taken-{prefix}-{m['id']}-{safe_t}", type="primary",
                      on_click=set_status, args=(person, m["id"], t, "taken"))
            a, b = st.columns(2, vertical_alignment="center")
            a.button("Skip Dose", key=f"skip-{prefix}-{m['id']}-{safe_t}", on_click=set_status,
                     args=(person, m["id"], t, "skipped"))
            b.button("Edit Reminder", key=f"link-edit-{prefix}-{m['id']}-{safe_t}", **edit)


def timeline_html(doses, person):
    start, end = 300, 1440

    def pos(minutes):
        return max(0, min(100, (minutes - start) / (end - start) * 100))

    parts = ['<div class="tl"><div class="tl-line"></div>']
    for h in (6, 9, 12, 15, 18, 21):
        parts.append(f'<span class="tl-h" style="left:{pos(h * 60):.1f}%">{time(h).strftime("%I %p").lstrip("0")}</span>')
    for t, m in doses:
        tm = to_time(t)
        s = dose_status(person, m, t, now_dt)
        parts.append(f'<span class="tl-dot {s}" style="left:{pos(tm.hour * 60 + tm.minute):.1f}%" '
                     f'title="{fmt(t)} - {esc(m["name"])} ({LABEL[s]})"></span>')
    parts.append(f'<span class="tl-now" style="left:{pos(now_dt.hour * 60 + now_dt.minute):.1f}%"></span></div>')
    return "".join(parts)


def next_dose_text(person):
    for t, m in doses_on(person):
        if dose_status(person, m, t, now_dt) in ("due", "upcoming"):
            return f"{m['name']} · Today, {fmt(t)}"
    tomorrow = doses_on(person, TODAY + timedelta(days=1))
    return f"{tomorrow[0][1]['name']} · Tomorrow, {fmt(tomorrow[0][0])}" if tomorrow else "No upcoming doses"


# ============================================================================
# PAGE: Home (dashboard)
# ============================================================================
def page_dashboard():
    all_doses = doses_on(profile)
    statuses = [dose_status(profile, m, t, now_dt) for t, m in all_doses]
    n_taken, n_skipped, n_missed = (statuses.count(x) for x in ("taken", "skipped", "missed"))
    n_total = len(statuses)
    n_up = statuses.count("upcoming") + statuses.count("due")
    alerts = build_alerts()
    greeting = "Good Morning" if now_t.hour < 12 else "Good Afternoon" if now_t.hour < 18 else "Good Evening"
    n_active = sum(1 for m in ss.meds[profile] if not m["paused"] and (m["end"] is None or m["end"] >= TODAY))

    title(f"{greeting}, {esc(OWNER)}!", "Here is your medicine overview for today.")
    st.markdown('<div class="mgrid">' + mstat("Total Medicines", "💊", n_active) + mstat("Taken Today", "✅", n_taken)
                + mstat("Upcoming Doses", "🕒", n_up)
                + mstat("Expiry Alerts", "📅", sum(1 for a in alerts if a["kind"] == "expiry")) + '</div>',
                unsafe_allow_html=True)
    add_med_button()

    st.write("")
    with box():
        st.markdown('<div class="ct">Your day at a glance</div>', unsafe_allow_html=True)
        if all_doses:
            st.markdown(timeline_html(all_doses, profile), unsafe_allow_html=True)
            st.markdown('<div class="legend" style="margin-top:.2rem;flex-wrap:wrap"><span><i style="background:#34A56F"></i>Taken</span>'
                        '<span><i style="background:#E0A83A"></i>Skipped</span><span><i style="background:#C0474D"></i>Missed</span>'
                        '<span><i style="background:#fff;border:2px solid #1F8A64"></i>Upcoming</span></div>', unsafe_allow_html=True)
        else:
            st.write("No doses scheduled today.")

    a, b = st.columns([2, 1], vertical_alignment="center")
    a.markdown('<div class="ct" style="margin-top:.8rem">Today’s medicines</div>', unsafe_allow_html=True)
    b.button("View all", key="link-viewall", on_click=nav, args=("Reminders",))
    who_label = "My Profile" if profile == OWNER else ss.people[profile]["full"]
    st.markdown(f'<div class="mmeta" style="margin-bottom:.5rem">{esc(who_label)} · {n_taken} of {n_total} doses taken</div>',
                unsafe_allow_html=True)
    if not all_doses:
        st.info("No doses today. Add a medicine to get started.")
    for t, m in all_doses:
        dose_card(profile, m, t, dose_status(profile, m, t, now_dt), "home")

    upcoming = [d for d in family_doses(now_dt) if d[3] in ("due", "upcoming")][:3]
    with box():
        st.markdown('<div class="ct" style="margin-bottom:.4rem">Upcoming Reminders</div>', unsafe_allow_html=True)
        if not upcoming:
            st.write("No more doses today.")
        for person, m, t, s in upcoming:
            st.markdown(f'<div class="rem"><div class="ic">🔔</div><div class="grow"><div class="mname">{esc(m["name"])} · {fmt(t)}</div>'
                        f'<div class="mmeta">{esc(person)} · {esc(m["dose"])}</div></div></div>', unsafe_allow_html=True)
        for person, m, t, s in [d for d in family_doses(now_dt) if d[3] == "missed"][:3]:
            st.markdown(f'<div class="rowline"></div><div class="chip">{pill("missed")} &nbsp;{esc(person)} · {esc(m["name"])} · {fmt(t)}</div>',
                        unsafe_allow_html=True)
    st.write("")
    for k in ("stock", "expiry"):
        al = next((a for a in alerts if a["kind"] == k), None)
        if al:
            st.markdown(dash_alert(al), unsafe_allow_html=True)
    if len(alerts) > 2:
        st.button(f"See {len(alerts) - 2} more alerts →", key="link-morealerts", on_click=nav, args=("Expiry & Stock",))

    rows = weekly_history(profile, (n_taken, n_skipped, n_missed), n_total)
    with box():
        first = TODAY - timedelta(days=6)
        cols = []
        for label, tk, sk, ms, tot, is_today in rows:
            segs = (f'<div style="height:{tk / tot * 100:.0f}%;background:{PAL["GREEN"]}"></div>'
                    f'<div style="height:{sk / tot * 100:.0f}%;background:#E0A83A"></div>'
                    f'<div style="height:{ms / tot * 100:.0f}%;background:{PAL["RED"]}"></div>')
            cols.append(f'<div class="wk-col"><div class="wk-bar">{segs}</div>'
                        f'<div class="wk-lab{" today" if is_today else ""}">{label[0]}</div></div>')
        st.markdown(f'<div class="ct">Weekly adherence</div><div class="mmeta" style="margin:.4rem 0">{first:%d %b} – {TODAY:%d %b} · {esc(profile)}</div>'
                    f'<div class="legend"><span><i style="background:{PAL["GREEN"]}"></i>Taken</span>'
                    f'<span><i style="background:{PAL["RED"]}"></i>Missed</span>'
                    f'<span><i style="background:#E0A83A"></i>Skipped</span></div>'
                    f'<div class="wk">{"".join(cols)}</div>', unsafe_allow_html=True)
    st.write("")
    done = sum(r[1] for r in rows)
    logged = sum(r[1] + r[2] + r[3] for r in rows)
    pct = round(done / logged * 100) if logged else 0
    mini = "".join(f'<div style="height:{max(8, round(r[1] / max(1, r[1] + r[2] + r[3]) * 100))}%"></div>' for r in rows)
    st.markdown(f'<div class="dk"><div class="ct">Your week, in balance</div>'
                f'<div class="nums"><div><b>{pct}%</b><span>Adherence</span></div><div><b>{done}</b><span>Doses taken</span></div>'
                f'<div><b>{sum(r[3] for r in rows):02d}</b><span>Doses missed</span></div></div>'
                f'<div class="mini">{mini}</div><div class="foot">{done} of {logged} logged doses taken. {n_up} more due today.</div></div>',
                unsafe_allow_html=True)


# ============================================================================
# PAGE: Medicines
# ============================================================================
def page_medicines():
    title("My Medicines", "A clear, up-to-date view of every medicine in your family’s care.")
    add_med_button(key="add-meds")
    everything = [(p, m) for p, ms in ss.meds.items() for m in ms]
    tabs = {"All": everything, "Mine": [x for x in everything if x[0] == OWNER],
            "Family": [x for x in everything if x[0] != OWNER]}
    tab = st.radio("View", list(tabs), horizontal=True, label_visibility="collapsed", key="med_tab",
                   format_func=lambda k: f"{k} {len(tabs[k]):02d}")
    q = st.text_input("Find a medicine", placeholder="Search by medicine name...", key="med_q").strip().lower()
    c1, c2 = st.columns(2)
    ftype = c1.selectbox("Medicine type", ["All types"] + FORMS, key="med_type")
    fmem = c2.selectbox("Family member", ["All members"] + list(ss.people), key="med_mem")
    rows = [(p, m) for p, m in tabs[tab] if (not q or q in m["name"].lower())
            and (ftype == "All types" or m["form"] == ftype) and (fmem == "All members" or p == fmem)]
    st.markdown(f'<div class="mmeta" style="margin:.4rem 0">{len(rows)} medicines · {len({p for p, _ in rows})} family members</div>',
                unsafe_allow_html=True)
    if not rows:
        st.info("No medicines match your filters.")
    for p, m in rows:
        s = stock_state(m)
        colr = {"ok": PAL["GREEN"], "low": "#B7791F", "out": PAL["RED"]}[s]
        pct = round(m["stock"] / max(1, m["total"]) * 100)
        es = expiry_state(m)
        ecol = {"expired": PAL["RED"], "soon": "#8A5A00", "ok": PAL["INK"]}[es]
        end_txt = m["end"].strftime("%d %b %y") if m["end"] else "Ongoing"
        per_day = "Paused · refill needed" if m["paused"] else str(len(m["times"])) + "× / day · " + " · ".join(fmt(t) for t in m["times"])
        with box():
            st.markdown(
                f'<div class="mtop"><div class="rem" style="padding:0"><div class="ic">💊</div><div class="grow">'
                f'<div class="mname">{esc(m["name"])}</div><div class="mmeta">{esc(m["dose"])} · {m["form"]}</div></div></div>{pill(s)}</div>'
                f'<div class="tiles" style="margin:10px 0"><div class="kv"><span>Member</span><b>{esc(p)} · {esc(ss.people[p]["relation"])}</b></div>'
                f'<div class="kv"><span>Daily times</span><b>{per_day}</b></div>'
                f'<div class="kv"><span>Start / End</span><b>{m["start"]:%d %b %y} → {end_txt}</b></div>'
                f'<div class="kv"><span>Expiry</span><b style="color:{ecol}">{m["expiry"]:%d %b %y}</b></div></div>'
                f'<div style="display:flex;justify-content:space-between"><b style="color:{colr}">{m["stock"]} / {m["total"]} remaining</b>'
                f'<span class="mmeta">{pct}%</span></div><div class="bar"><i style="width:{pct}%;background:{colr}"></i></div>',
                unsafe_allow_html=True)
            a, b = st.columns(2)
            a.button("Edit", key=f"edit-{m['id']}", on_click=go, args=("Add Medicine",), kwargs={"edit_target": (p, m["id"])})
            b.button("Delete", key=f"del-{m['id']}", on_click=delete_med, args=(p, m["id"]))
    st.markdown('<div class="callout"><b>Keep your medicine cabinet up to date</b>Medicine details are for your '
                'records. Check labels and follow your clinician’s instructions before changing a dose.</div>', unsafe_allow_html=True)


# ============================================================================
# PAGE: Add / Edit Medicine
# ============================================================================
def default_times(n):
    return {1: ["08:00"], 2: ["08:00", "20:00"], 3: ["08:00", "14:00", "20:00"],
            4: ["07:00", "12:00", "17:00", "22:00"], 5: ["07:00", "10:00", "13:00", "17:00", "21:00"],
            6: ["06:00", "09:00", "12:00", "15:00", "18:00", "21:00"]}[n]


def cancel_add():
    ss.am_nonce += 1
    go("My Medicines", edit_target=None)


def page_add_medicine():
    target = ss.get("edit_target")
    person0, editing = None, None
    if target:
        person0, mid0 = target
        editing = find_med(person0, mid0)
    base = f"am{ss.am_nonce}-{editing['id'] if editing else 'new'}"
    people = list(ss.people)
    st.button("← Back to My Medicines", key="link-back", on_click=cancel_add)
    title("Edit Medicine" if editing else "Add New Medicine", "Set up the details once. We’ll help you remember every dose.")
    with box():
        st.markdown('<div class="ct">Medicine details</div>', unsafe_allow_html=True)
        name = st.text_input("Medicine name *", value=editing["name"] if editing else "", placeholder="e.g. Omega-3", key=f"{base}-name")
        dose = st.text_input("Dosage *", value=editing["dose"] if editing else "", placeholder="e.g. 1,000 mg", key=f"{base}-dose")
        c, d = st.columns(2)
        form = c.selectbox("Form *", FORMS, index=FORMS.index(editing["form"]) if editing and editing["form"] in FORMS else 0, key=f"{base}-form")
        default_p = person0 or ss.get("am_for", profile)
        person = d.selectbox("Family member *", people, index=people.index(default_p) if default_p in people else 0, key=f"{base}-person")
    with box():
        st.markdown('<div class="ct">Schedule &amp; reminders</div>', unsafe_allow_html=True)
        n = st.selectbox("Times per day *", [1, 2, 3, 4, 5, 6], index=(len(editing["times"]) - 1) if editing else 0, key=f"{base}-n")
        defaults = editing["times"] if editing and len(editing["times"]) == n else default_times(n)
        tcols = st.columns(2)
        times = [tcols[k % 2].time_input(f"Reminder time {k + 1} *", value=to_time(defaults[k]), key=f"{base}-t{n}-{k}").strftime("%H:%M")
                 for k in range(n)]
        rem_on = st.toggle("Reminders on", value=editing["reminders"] if editing else True, key=f"{base}-rem")
        g, h = st.columns(2)
        start = g.date_input("Start date *", value=editing["start"] if editing else TODAY, key=f"{base}-start")
        end = h.date_input("End date (optional)", value=editing["end"] if editing else None, key=f"{base}-end")
        instr = st.text_input("Instructions (optional)", value=editing["instr"] if editing else "",
                              placeholder="e.g. Take one capsule with breakfast.", key=f"{base}-instr")
    with box():
        st.markdown('<div class="ct">Expiry &amp; inventory</div>', unsafe_allow_html=True)
        expiry = st.date_input("Expiry date *", value=editing["expiry"] if editing else TODAY + timedelta(days=365), key=f"{base}-exp")
        i, j = st.columns(2)
        total = i.number_input("Total quantity *", min_value=1, value=editing["total"] if editing else 30, step=1, key=f"{base}-total")
        remaining = j.number_input("Remaining *", min_value=0, value=editing["stock"] if editing else 30, step=1, key=f"{base}-left")
        st.caption("We’ll alert you when fewer than 7 doses remain or expiry is within 30 days.")
    upcoming_t = next((t for t in sorted(times) if to_time(t) > now_t), None)
    nxt = f"Today, {fmt(upcoming_t)}" if upcoming_t else f"Tomorrow, {fmt(sorted(times)[0])}"
    with box():
        st.markdown(
            f'<div class="ct">Your medicine preview</div><div class="rem"><div class="ic">💊</div><div class="grow">'
            f'<div class="mname" style="font-size:1.2rem">{esc(name) or "Medicine name"}</div>'
            f'<div class="mmeta">{esc(dose) or "Dosage"} · {form} · <b>{"Editing" if editing else "Draft"}</b></div></div></div>'
            f'<div class="kv"><span>Assigned to</span><b>{esc(full(person))}</b></div>'
            f'<div class="kv"><span>Next reminder</span><b>{nxt if rem_on else "Reminders off"}</b></div>'
            f'<div class="kv"><span>Daily routine</span><b>{esc(instr) or str(n) + " time(s) per day"}</b></div>'
            f'<div class="kv"><span>Available supply</span><b>{int(remaining) // max(1, n)} days</b></div>'
            '<div class="note">This draft is not in your medicine library until you select Save Medicine.</div>', unsafe_allow_html=True)
    if st.button("✓  Save Medicine", key="am-save", type="primary"):
        errs = []
        if not name.strip():
            errs.append("Enter a medicine name.")
        if not dose.strip():
            errs.append("Enter the dosage.")
        if remaining > total:
            errs.append("Remaining quantity cannot be more than the total quantity.")
        if end and end < start:
            errs.append("The end date must be after the start date.")
        if len(set(times)) < len(times):
            errs.append("Each reminder needs a different time.")
        if errs:
            for er in errs:
                st.error(er)
        else:
            data = {"name": name.strip(), "dose": dose.strip(), "form": form, "times": sorted(times),
                    "stock": int(remaining), "total": int(total), "expiry": expiry, "start": start, "end": end,
                    "paused": False, "reminders": rem_on, "instr": instr.strip()}
            if editing:
                if person != person0:
                    ss.meds[person0] = [m for m in ss.meds[person0] if m["id"] != editing["id"]]
                    for k in [k for k in ss.log if k[0] == person0 and k[1] == editing["id"]]:
                        ss.log.pop(k)
                    db.clear_med_log(ss.user_id, editing["id"])
                    saved = {**editing, **data}
                    ss.meds[person].append(saved)
                else:
                    editing.update(data)
                    saved = editing
            else:
                saved = {"id": "m" + uuid.uuid4().hex[:10], **data}
                ss.meds[person].append(saved)
            db.upsert_med(ss.user_id, person, saved)
            ss.flash = f"Saved {name.strip()} for {person}."
            ss.am_nonce += 1
            go("My Medicines", edit_target=None)
            st.rerun()
    st.button("Cancel", key="am-cancel", on_click=cancel_add)
    st.markdown('<div class="mmeta">* Required fields</div>', unsafe_allow_html=True)


# ============================================================================
# PAGE: Reminders
# ============================================================================
GROUPS = [("Morning", "🌅", 6, 12), ("Afternoon", "☀️", 12, 17), ("Evening", "🌇", 17, 21), ("Night", "🌙", 21, 30)]


def page_reminders():
    day = ss.rem_date
    title("Reminders", day.strftime("%A, %d %B %Y"))
    who = st.selectbox("Family member", ["All family members"] + list(ss.people), key="rem_who", label_visibility="collapsed")
    doses = family_doses(now_dt, day, None if who == "All family members" else who)
    cols = st.columns(5)
    for k, col in enumerate(cols):
        d = day + timedelta(days=k - 2)
        col.button(f"{d:%a}"[0] + f"\n{d.day:02d}", key=f"wk-{d}", type="primary" if d == day else "secondary",
                   on_click=lambda d=d: ss.update(rem_date=d))
    if day != TODAY:
        st.button("← Back to today", key="link-today", on_click=lambda: ss.update(rem_date=TODAY))
    sts = [d[3] for d in doses]
    st.markdown(f'<div style="margin:.6rem 0">{pill("taken")} <b>{sts.count("taken"):02d}</b> &nbsp;'
                f'{pill("upcoming")} <b>{sts.count("upcoming") + sts.count("due"):02d}</b> &nbsp;'
                f'{pill("missed")} <b>{sts.count("missed"):02d}</b></div>', unsafe_allow_html=True)
    missed = [d for d in doses if d[3] == "missed"]
    if missed:
        p, m, t, s = missed[0]
        st.markdown(f'<div class="al red"><b>{"A missed dose needs" if len(missed) == 1 else f"{len(missed)} missed doses need"} a check-in</b>'
                    f'<p>Confirm {esc(p)}’s {esc(m["name"])} dose at {fmt(t)} with their caregiver. Never double a dose.</p></div>',
                    unsafe_allow_html=True)
    if not doses:
        st.info("No doses scheduled for this day.")
    for gname, gicon, lo, hi in GROUPS:
        gd = [d for d in doses if lo <= to_time(d[2]).hour + (24 if to_time(d[2]).hour < 6 and lo == 21 else 0) < hi]
        if not gd:
            continue
        st.markdown(f'<div class="grp" style="margin:.8rem 0 .4rem 0"><span class="ct">{gicon} {gname}</span>'
                    f'<span class="mmeta">{len(gd)} dose{"s" if len(gd) != 1 else ""}</span></div>', unsafe_allow_html=True)
        for p, m, t, s in gd:
            dose_card(p, m, t, s, "rem", day)
    paused = [(p, m) for p, ms in ss.meds.items() for m in ms if m["paused"]]
    note = "Reminders are enabled."
    if paused:
        note += f" {paused[0][1]['name']} is paused until {paused[0][0]}’s expired medicine is replaced."
    st.markdown(f'<div class="note">🔔 {esc(note)}</div>', unsafe_allow_html=True)


# ============================================================================
# PAGE: Expiry & Stock
# ============================================================================
def page_expiry():
    title("Expiry & Stock", "A safer medicine cabinet starts with a little forward planning.")
    everything = [(p, m) for p, ms in ss.meds.items() for m in ms]
    n_low = sum(1 for _, m in everything if stock_state(m) == "low")
    n_out = sum(1 for _, m in everything if stock_state(m) == "out")
    st.markdown('<div class="mgrid3">' + mstat("Available", "📦", len(everything) - n_out)
                + mstat("Low stock", "⚠️", n_low) + mstat("Out of stock", "🚫", n_out) + '</div>', unsafe_allow_html=True)
    exp = sorted([a for a in build_alerts() if a["kind"] == "expiry"], key=lambda a: a["days"])
    st.markdown(f'<div class="cardhead"><span class="ct">Expiry Alerts</span>'
                f'<span class="mmeta">{sum(1 for a in exp if a["state"] == "expired")} expired · '
                f'{sum(1 for a in exp if a["state"] == "soon")} soon</span></div>', unsafe_allow_html=True)
    if not exp:
        st.success("Nothing is expired or expiring in the next 30 days.")
    for a in exp:
        m = a["med"]
        if a["state"] == "expired":
            st.markdown(alert_card("Expired medicine · Do not use",
                                   f'{esc(a["person"])}’s {esc(m["name"])} expired {-a["days"]} days ago. Safely dispose of the old pack and arrange a refill.',
                                   "Review medicine →", "red"), unsafe_allow_html=True)
        else:
            st.markdown(alert_card("A replacement is due soon",
                                   f'{esc(a["person"])}’s {esc(m["name"])} expires in {a["days"]} days. Plan a fresh supply before {m["expiry"]:%d %B}.',
                                   "Plan a refill →", "amber"), unsafe_allow_html=True)
    st.markdown('<div class="ct" style="margin-top:.6rem">Stock Monitoring</div>'
                f'<div class="mmeta" style="margin-bottom:.4rem">Updated today at {fmt(now_t.strftime("%H:%M"))} · All family members</div>',
                unsafe_allow_html=True)
    flt = st.selectbox("Status", ["All stock statuses", "Available", "Low Stock", "Out of Stock"], key="stock_filter", label_visibility="collapsed")
    want = {"All stock statuses": None, "Available": "ok", "Low Stock": "low", "Out of Stock": "out"}[flt]
    for p, m in everything:
        s = stock_state(m)
        if want and s != want:
            continue
        pct = round(m["stock"] / max(1, m["total"]) * 100)
        colr = {"ok": PAL["GREEN"], "low": "#B7791F", "out": PAL["RED"]}[s]
        unit = " ml" if m["form"] == "Syrup" else ""
        with box():
            st.markdown(f'<div class="mtop"><div><div class="mname">{esc(m["name"])}</div>'
                        f'<div class="mmeta">{esc(m["dose"])} · {m["form"]} · {esc(p)}</div></div>{pill(s)}</div>'
                        f'<div style="display:flex;justify-content:space-between;margin-top:8px"><b style="color:{colr}">{m["stock"]} / {m["total"]}{unit}</b>'
                        f'<span class="mmeta">{pct}%</span></div><div class="bar"><i style="width:{pct}%;background:{colr}"></i></div>',
                        unsafe_allow_html=True)
            with pop("Update Quantity"):
                qk = f"qty-{m['id']}"
                st.number_input("Remaining quantity", min_value=0, max_value=100000, value=m["stock"], step=1, key=qk)
                st.button("Save", key=f"qty-save-{m['id']}", type="primary", on_click=update_qty, args=(p, m["id"], qk))
    st.markdown('<div class="note">Low stock means fewer than 7 scheduled doses remain. Expired medicines should not be taken, '
                'even if the pack still has tablets left.</div>', unsafe_allow_html=True)


# ============================================================================
# PAGE: Family Profiles
# ============================================================================
def person_status_line(person):
    for m in ss.meds[person]:
        if expiry_state(m) == "expired" or stock_state(m) == "out":
            return "🟠", f"{m['name']} needs a fresh refill"
    ds = [(t, m, dose_status(person, m, t, now_dt)) for t, m in doses_on(person)]
    miss = [x for x in ds if x[2] == "missed"]
    if miss:
        return "🔴", f"Today’s {fmt(miss[0][0])} dose was missed"
    done = sum(1 for x in ds if x[2] == "taken")
    return "🟢", f"{done} of {len(ds)} doses taken today" if ds else "No doses scheduled today"


def profile_form(person, key):
    inf = ss.people[person]
    st.text_input("Full name", value=inf["full"], key=f"{key}-full")
    st.number_input("Age", min_value=0, max_value=120, value=int(inf["age"]), key=f"{key}-age")
    if person != OWNER:
        st.selectbox("Relationship", RELATIONS, index=RELATIONS.index(inf["relation"]) if inf["relation"] in RELATIONS else 0, key=f"{key}-rel")
    st.button("Save changes", key=f"{key}-save", type="primary", on_click=save_profile_edit, args=(person, key))


def delete_box(person, key):
    st.markdown(f'Delete **{esc(full(person))}** and all of their medicines? This can’t be undone.')
    st.button("Yes, delete profile", key=f"{key}-confirm", type="primary", on_click=delete_person, args=(person,))


def page_family():
    title("Family Profiles", "One calm place to look after the people you love.")
    st.button("＋  Add New Family Member", key="add-member", type="primary", on_click=lambda: ss.update(show_add_member=True))
    st.markdown(f'<div class="mmeta" style="margin:.5rem 0"><b>{len(ss.people)} family members</b> · '
                f'{sum(len(v) for v in ss.meds.values())} medicines · Managed by {esc(OWNER_FULL)}</div>', unsafe_allow_html=True)
    if ss.show_add_member:
        with box():
            st.markdown('<div class="ct">Add a family member</div>', unsafe_allow_html=True)
            st.text_input("Full name", key="nm_full", placeholder="e.g. Grandmother Rose")
            a, b = st.columns(2)
            a.selectbox("Relationship", RELATIONS, key="nm_rel")
            b.number_input("Age", min_value=0, max_value=120, value=40, key="nm_age")
            st.selectbox("Sex", ["Female", "Male", "Other"], key="nm_sex")
            if ss.get("nm_error"):
                st.error(ss.nm_error)
            st.button("Add profile", key="nm_add", type="primary", on_click=add_member)
            st.button("Cancel", key="nm_cancel", on_click=lambda: ss.update(show_add_member=False, nm_error=""))
    for person in ss.people:
        inf = ss.people[person]
        ds = doses_on(person)
        n_up = sum(1 for t, m in ds if dose_status(person, m, t, now_dt) in ("due", "upcoming"))
        icon, line = person_status_line(person)
        with box():
            st.markdown(
                f'<div class="rem"><div class="av lg">{esc(initials(inf["full"]))}</div><div class="grow">'
                f'<div class="ct">{esc(inf["full"])}</div><div class="mmeta">'
                f'{"My Profile" if person == OWNER else esc(inf["relation"])} · {age_txt(inf)}</div></div></div>'
                f'<div class="tiles"><div class="tile"><b>{len(ss.meds[person]):02d}</b><span>Medicines</span></div>'
                f'<div class="tile"><b style="color:{PAL["PRIMARY"]}">{n_up:02d}</b><span>Upcoming reminders</span></div></div>'
                f'<div class="td">🕒 {esc(next_dose_text(person))}</div>'
                f'<div class="mmeta" style="margin:6px 0 10px 0">{icon} {esc(line)}</div>', unsafe_allow_html=True)
            st.button("View Profile", key=f"vp-{person}", type="primary", on_click=go, args=("Profile",), kwargs={"view_person": person})
            b1, b2, b3 = st.columns([2, 1, 0.8])
            b1.button("Manage Medicines", key=f"mm-{person}", on_click=go, args=("My Medicines",))
            with b2:
                with kbox(f"popedit-{person}"), pop("Edit"):
                    profile_form(person, f"pe-{person}")
            with b3:
                with kbox(f"popdelsm-{person}"), pop("Delete"):
                    if person == OWNER:
                        st.write("Your own profile can’t be deleted.")
                    else:
                        delete_box(person, f"pd-{person}")
    st.markdown('<div class="callout"><b>Care is better together</b>Keep each person’s medicines separate, review '
                'their reminders, and check in when a dose needs attention.</div>', unsafe_allow_html=True)


# ============================================================================
# PAGE: Profile details
# ============================================================================
def history_card(person):
    hist = history_rows(person, now_dt)
    with box():
        st.markdown('<div class="cardhead"><span class="ct">Medication history</span><span class="lnk">Last 7 days</span></div>',
                    unsafe_allow_html=True)
        for when, name, dose, s in hist[:6]:
            label = f"Today, {when:%I:%M %p}".replace(" 0", " ") if when.date() == TODAY else f"{when:%d %b}, {when:%I:%M %p}"
            st.markdown(f'<div class="rowline"></div><div class="mtop"><div><div class="mname">{esc(name)}</div>'
                        f'<div class="mmeta">{label} · {esc(dose)}</div></div>{pill(s)}</div>', unsafe_allow_html=True)
        buf = io.StringIO()
        w = csv.writer(buf)
        w.writerow(["Date", "Time", "Medicine", "Dose", "Status"])
        for when, name, dose, s in hist:
            w.writerow([f"{when:%Y-%m-%d}", f"{when:%H:%M}", name, dose, LABEL[s]])
        st.download_button("Download history (CSV)", buf.getvalue(), file_name=f"{person}_history.csv", mime="text/csv", key="dl-hist")


def page_profile():
    person = ss.view_person
    if person not in ss.people:
        nav("Family Profiles")
        st.rerun()
    inf = ss.people[person]
    st.button("← Family Profiles", key="link-crumb", on_click=nav, args=("Family Profiles",))
    with box():
        st.markdown(f'<div class="rem"><div class="av lg">{esc(initials(inf["full"]))}</div><div class="grow">'
                    f'<h1 class="hello" style="font-size:1.5rem">{esc(inf["full"])}</h1><div class="mmeta">'
                    f'{"My Profile" if person == OWNER else esc(inf["relation"])} · {age_txt(inf)}{" · " + inf["sex"] if inf["sex"] else ""}</div>'
                    f'<div style="margin-top:6px"><span class="st taken">● Active</span></div></div></div>'
                    f'<div class="mmeta" style="margin-top:6px">Care managed by {esc(OWNER_FULL)}</div>', unsafe_allow_html=True)
        st.button("Manage Medicines", key="pp-manage", type="primary", on_click=go, args=("My Medicines",))
        x, y = st.columns(2)
        with x:
            with kbox(f"popedit-profile-{person}"), pop("Edit Profile"):
                profile_form(person, f"pp-{person}")
        with y:
            with kbox(f"popdel-profile-{person}"), pop("Delete"):
                if person == OWNER:
                    st.write("Your own profile can’t be deleted.")
                else:
                    delete_box(person, f"ppd-{person}")
    ds = doses_on(person)
    sts = [dose_status(person, m, t, now_dt) for t, m in ds]
    with box():
        st.markdown(f'<div class="cardhead"><span class="ct">Today’s reminders</span><span class="okc">{sts.count("taken")} of {len(sts)} taken</span></div>'
                    f'<div class="mmeta">{TODAY:%d %B %Y}</div>', unsafe_allow_html=True)
        for (t, m), s in zip(ds, sts):
            st.markdown(f'<div class="rowline"></div><div class="mtop"><div><div class="mname">{fmt(t)}</div>'
                        f'<div class="mmeta">{esc(m["name"])}</div></div>{pill(s)}</div>', unsafe_allow_html=True)
        nxt = next(((t, m) for (t, m), s in zip(ds, sts) if s in ("due", "upcoming", "missed")), None)
        if nxt:
            st.button("✓  Mark as Taken", key="pp-taken", type="primary", on_click=set_status, args=(person, nxt[1]["id"], nxt[0], "taken"))
        elif not ds:
            st.write("No doses today.")
    with box():
        meds = ss.meds[person]
        st.markdown(f'<div class="ct">Medicine list</div><div class="mmeta">{sum(1 for m in meds if not m["paused"])} active medicines · Long-term care plan</div>',
                    unsafe_allow_html=True)
        if not meds:
            st.info("No medicines yet.")
        for m in meds:
            st.markdown(f'<div class="rowline"></div><div class="mtop"><div class="rem" style="padding:4px 0"><div class="ic">💊</div><div class="grow">'
                        f'<div class="mname">{esc(m["name"])}</div><div class="mmeta">{esc(m["dose"])} · {m["form"]}</div>'
                        f'<div class="lnk" style="font-size:.82rem">{" &amp; ".join(fmt(t) for t in m["times"])}</div></div></div>'
                        f'<div class="tmr">{pill(stock_state(m))}<div class="mmeta">{m["stock"]} / {m["total"]}</div></div></div>',
                        unsafe_allow_html=True)
        st.button("＋ Add medicine", key="addmed-profile", on_click=go, args=("Add Medicine",), kwargs={"edit_target": None, "am_for": person})
    history_card(person)
    with box():
        st.markdown(f'<div class="ct" style="margin-bottom:.6rem">Care information</div>'
                    f'<div class="kv"><span>Health conditions</span><b>{esc(inf["conditions"])}</b></div>'
                    f'<div class="kv"><span>Allergies</span><b>{esc(inf["allergies"])}</b></div>'
                    f'<div class="kv"><span>Primary contact</span><b>{esc(inf["contact"])}</b></div>'
                    f'<div class="kv"><span>Contact number</span><b>{esc(inf["phone"])}</b></div>', unsafe_allow_html=True)
    nd = next(((t, m) for t, m in ds if dose_status(person, m, t, now_dt) in ("due", "upcoming")), None)
    if nd:
        checkin = f"Ask {esc(person)} about the {fmt(nd[0])} dose of {esc(nd[1]['name'])}."
    else:
        checkin = f"Today’s doses are done for {esc(person)}."
    st.markdown(f'<div class="callout green"><b>Next check-in</b>{checkin} A small check-in can make all the difference.</div>',
                unsafe_allow_html=True)


# ----------------------------------------------------------------------------
# Router + bottom navigation
# ----------------------------------------------------------------------------
{"Dashboard": page_dashboard, "My Medicines": page_medicines, "Add Medicine": page_add_medicine,
 "Reminders": page_reminders, "Expiry & Stock": page_expiry, "Family Profiles": page_family,
 "Profile": page_profile}[page]()

NAV = [("🏠", "Home", "Dashboard"), ("💊", "Medicines", "My Medicines"), ("🔔", "Reminders", "Reminders"),
       ("📦", "Stock", "Expiry & Stock"), ("👥", "Family", "Family Profiles")]
active_nav = PARENT.get(page, page)
try:
    nav_box = st.container(key="bottomnav")
except TypeError:           # older Streamlit: the bar is not pinned, but still works
    nav_box = st.container()
with nav_box:
    for col, (icon, label, target) in zip(st.columns(5), NAV):
        col.button(f"{icon}\n{label}", key=f"nav-{target}", type="primary" if active_nav == target else "secondary",
                   on_click=nav, args=(target,))
