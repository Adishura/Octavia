"""Renders Octavia's README graphics (banner, how-it-works, features) with headless Chrome."""
import json, random, re, sys
from playwright.sync_api import sync_playwright

OUT = sys.argv[1] if len(sys.argv) > 1 else "."

# ---- Icon paths (Material, 24x24) ----
I = {
 "home": "M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z",
 "repo": "M18,2H6c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM6,4h5v8l-2.5,-1.5L6,12V4z",
 "star": "M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z",
 "star_o": "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03L22,9.24zM12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 -3.32,2.88 1,4.28L12,15.4z",
 "bell": "M12 22c1.1 0 2-.9 2-2h-4c0 1.1.89 2 2 2zm6-6v-5c0-3.07-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2z",
 "search": "M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
 "back": "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z",
 "logout": "M17,7l-1.41,1.41L18.17,11H8v2h10.17l-2.58,2.58L17,17l5,-5zM4,5h8V3H4c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h8v-2H4V5z",
 "open": "M19,19H5V5h7V3H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2v-7h-2v7zM14,3v2h3.59l-9.83,9.83 1.41,1.41L19,6.41V10h2V3h-7z",
 "fork": "M14,4l2.29,2.29 -2.88,2.88 1.42,1.42 2.88,-2.88L20,10V4h-6zM10,4H4v6l2.29,-2.29 4.71,4.7V20h2v-8.41l-5.29,-5.3L10,4z",
 "folder": "M10,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z",
 "file": "M14,2H6c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V8l-6,-6zM16,18H8v-2h8v2zM16,14H8v-2h8v2zM13,9V3.5L18.5,9H13z",
 "lock": "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z",
 "cloud_off": "M19.35 10.04C18.67 6.59 15.64 4 12 4c-1.48 0-2.85.43-4.01 1.17l1.46 1.46C10.21 6.23 11.08 6 12 6c3.04 0 5.5 2.46 5.5 5.5v.5H19c1.66 0 3 1.34 3 3 0 1.13-.64 2.11-1.56 2.62l1.45 1.45C23.16 18.16 24 16.68 24 15c0-2.64-2.05-4.78-4.65-4.96zM3 5.27l2.75 2.74C2.56 8.15 0 10.77 0 14c0 3.31 2.69 6 6 6h11.73l2 2L21 20.73 4.27 4 3 5.27zM7.73 10l8 8H6c-2.21 0-4-1.79-4-4s1.79-4 4-4h1.73z",
 "palette": "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8zm-5.5 9c-.83 0-1.5-.67-1.5-1.5S5.67 9 6.5 9 8 9.67 8 10.5 7.33 12 6.5 12zm3-4C8.67 8 8 7.33 8 6.5S8.67 5 9.5 5s1.5.67 1.5 1.5S10.33 8 9.5 8zm5 0c-.83 0-1.5-.67-1.5-1.5S13.67 5 14.5 5s1.5.67 1.5 1.5S15.33 8 14.5 8zm3 4c-.83 0-1.5-.67-1.5-1.5S16.67 9 17.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z",
 "bug": "M20 8h-2.81c-.45-.78-1.07-1.45-1.82-1.96L17 4.41 15.59 3l-2.17 2.17C12.96 5.06 12.49 5 12 5c-.49 0-.96.06-1.41.17L8.41 3 7 4.41l1.62 1.63C7.88 6.55 7.26 7.22 6.81 8H4v2h2.09c-.05.33-.09.66-.09 1v1H4v2h2v1c0 .34.04.67.09 1H4v2h2.81c1.04 1.79 2.97 3 5.19 3s4.15-1.21 5.19-3H20v-2h-2.09c.05-.33.09-.66.09-1v-1h2v-2h-2v-1c0-.34-.04-.67-.09-1H20V8zm-6 8h-4v-2h4v2zm0-4h-4v-2h4v2z",
 "grid": "M4 4h4v4H4zm6 0h4v4h-4zm6 0h4v4h-4zM4 10h4v4H4zm6 0h4v4h-4zm6 0h4v4h-4zM4 16h4v4H4zm6 0h4v4h-4zm6 0h4v4h-4z",
 "infinite": "M18.6 6.62c-1.44 0-2.8.56-3.77 1.53L12 10.66 10.48 12h.01L7.8 14.39c-.64.64-1.49.99-2.4.99-1.87 0-3.39-1.51-3.39-3.38S3.53 8.62 5.4 8.62c.91 0 1.76.35 2.44 1.03l1.13 1 1.51-1.34L9.22 8.2C8.2 7.18 6.84 6.62 5.4 6.62 2.42 6.62 0 9.04 0 12s2.42 5.38 5.4 5.38c1.44 0 2.8-.56 3.77-1.53l2.83-2.5.01.01L13.52 12h-.01l2.69-2.39c.64-.64 1.49-.99 2.4-.99 1.87 0 3.39 1.51 3.39 3.38s-1.52 3.38-3.39 3.38c-.9 0-1.76-.35-2.44-1.03l-1.14-1.01-1.51 1.34 1.27 1.12c1.02 1.01 2.37 1.57 3.82 1.57 2.98 0 5.4-2.41 5.4-5.38s-2.42-5.37-5.4-5.37z",
 "speed": "M20.38 8.57l-1.23 1.85a8 8 0 0 1-.22 7.58H5.07A8 8 0 0 1 15.58 6.85l1.85-1.23A10 10 0 0 0 3.35 19a2 2 0 0 0 1.72 1h13.85a2 2 0 0 0 1.74-1 10 10 0 0 0-.27-10.44zm-9.79 6.84a2 2 0 0 0 2.83 0l5.66-8.49-8.49 5.66a2 2 0 0 0 0 2.83z",
 "key": "M12.65 10C11.83 7.67 9.61 6 7 6c-3.31 0-6 2.69-6 6s2.69 6 6 6c2.61 0 4.83-1.67 5.65-4H17v4h4v-4h2v-4H12.65zM7 14c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z",
 "touch": "M9 11.24V7.5C9 6.12 10.12 5 11.5 5S14 6.12 14 7.5v3.74c1.21-.81 2-2.18 2-3.74C16 5.01 13.99 3 11.5 3S7 5.01 7 7.5c0 1.56.79 2.93 2 3.74zm9.84 4.63l-4.54-2.26c-.17-.07-.35-.11-.54-.11H13v-6c0-.83-.67-1.5-1.5-1.5S10 6.67 10 7.5v10.74l-3.43-.72c-.08-.01-.15-.03-.24-.03-.31 0-.59.13-.79.33l-.79.8 4.94 4.94c.27.27.65.44 1.06.44h6.79c.75 0 1.33-.55 1.44-1.28l.75-5.27c.01-.07.02-.14.02-.2 0-.62-.38-1.16-.91-1.38z",
 "upload": "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM14,13v4h-4v-4H7l5,-5 5,5h-3z",
 "refresh": "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z",
 "tag": "M21.41 11.58l-9-9C12.05 2.22 11.55 2 11 2H4c-1.1 0-2 .9-2 2v7c0 .55.22 1.05.59 1.42l9 9c.36.36.86.58 1.41.58.55 0 1.05-.22 1.41-.59l7-7c.37-.36.59-.86.59-1.41 0-.55-.23-1.06-.59-1.42zM5.5 7C4.67 7 4 6.33 4 5.5S4.67 4 5.5 4 7 4.67 7 5.5 6.33 7 5.5 7z",
 "done_all": "M18,7l-1.41,-1.41 -6.34,6.34 1.41,1.41L18,7zM22.24,5.59L11.66,16.17 7.48,12l-1.41,1.41L11.66,19l12,-12 -1.42,-1.41zM0.41,13.41L6,19l1.41,-1.41L1.83,12 0.41,13.41z",
}
def ic(name, size=20, color="currentColor"):
    return f'<svg width="{size}" height="{size}" viewBox="0 0 24 24"><path fill="{color}" d="{I[name]}"/></svg>'

# Octavia logo (icon A) from the concepts file
import os
body = open(os.path.join(os.path.dirname(__file__), "octavia_logo.svgfrag")).read()
def logo(size, color=None):
    # The kraken icon on its light background, as it appears on the home screen.
    return f'<svg width="{size}" height="{size}" viewBox="0 0 108 108"><circle cx="54" cy="54" r="54" fill="#000000"/>{body}</svg>'

ACC = "#AAB6FF"      # accent (indigo, dynamic-colour style)
ACC2 = "#7C8CFF"
CSS = """
* { box-sizing: border-box; margin: 0; padding: 0; }
body { font-family: 'Inter', sans-serif; color: #E4E3EC; background: #0D0D12; -webkit-font-smoothing: antialiased; }
.mono { font-family: 'DejaVu Sans Mono', monospace; }
.stage { position: relative; overflow: hidden;
  background: radial-gradient(ellipse 70% 55% at 30% 0%, rgba(90,100,220,.34), transparent 70%),
              radial-gradient(ellipse 50% 50% at 100% 100%, rgba(120,90,200,.14), transparent 70%), #0D0D12; }
.grid-bg { position:absolute; inset:0; background-image:
  linear-gradient(rgba(255,255,255,.025) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,.025) 1px, transparent 1px);
  background-size: 44px 44px; mask-image: radial-gradient(ellipse at 30% 30%, #000 30%, transparent 75%); }
/* phone */
.phone { width: 360px; height: 760px; border-radius: 46px; padding: 10px; background: #1B1B22;
  box-shadow: 0 0 0 1.5px #34343F, 0 40px 80px rgba(0,0,0,.55), inset 0 0 0 1px #000; position: relative; }
.screen { width: 100%; height: 100%; border-radius: 37px; overflow: hidden; background: #121318; position: relative;
  display: flex; flex-direction: column; font-size: 13px; }
.status { height: 34px; display:flex; align-items:center; justify-content:space-between; padding: 0 22px; font-size: 12px; font-weight: 600; color:#DADAE4; flex: none;}
.camera { width: 10px; height: 10px; border-radius: 50%; background: #000; position:absolute; top: 12px; left: 50%; transform: translateX(-50%); }
.topbar { display:flex; align-items:center; padding: 6px 8px 0 8px; height: 48px; flex: none; }
.iconbtn { width: 40px; height: 40px; display:flex; align-items:center; justify-content:center; color:#C7C6D3; border-radius: 50%; }
.largetitle { font-size: 28px; font-weight: 400; padding: 8px 20px 14px; letter-spacing: -.2px; flex: none; }
.content { flex: 1; overflow: hidden; }
.navbar { flex: none; height: 76px; background: #1E1F26; display:flex; justify-content: space-around; align-items: flex-start; padding-top: 10px; }
.navitem { display:flex; flex-direction:column; align-items:center; gap: 4px; font-size: 11px; font-weight: 500; color:#C7C6D3; width: 64px; }
.navitem .pill { width: 56px; height: 30px; border-radius: 15px; display:flex; align-items:center; justify-content:center; }
.navitem.on .pill { background: #3A3F6B; color: #DDE1FF; }
.navitem.on { color: #E4E3EC; }
.card { background: #1C1D24; border-radius: 16px; margin: 6px 14px; padding: 14px; box-shadow: 0 1px 2px rgba(0,0,0,.4); }
.av { border-radius: 50%; flex: none; background: conic-gradient(from 200deg, #7C8CFF, #C59BFF, #7CD5FF, #7C8CFF); }
.muted { color: #A6A5B4; }
.chip { display:inline-flex; align-items:center; border-radius: 8px; border:1px solid #46464F; padding: 4px 10px; font-size: 11.5px; color:#C7C6D3; }
.tag { font-size: 10px; padding: 2px 8px; border-radius: 10px; background:#3A3F6B; color:#DDE1FF; }
.stats { display:flex; align-items:center; gap: 14px; font-size: 11.5px; color:#C7C6D3; margin-top: 10px; }
.stats span { display:flex; align-items:center; gap: 4px; }
.dot { width: 9px; height: 9px; border-radius: 50%; display:inline-block; }
"""

random.seed(11)
WEEKS = 18
counts = [[0 if random.random() < .3 else int(random.expovariate(.22)) for _ in range(7)] for _ in range(WEEKS)]
counts[-1] = counts[-1][:4]
MAX = max(max(w) for w in counts)
def lvl(c):
    if c <= 0: return 0
    return 4 if c >= MAX*.75 else 3 if c >= MAX*.5 else 2 if c >= MAX*.25 else 1
LV = ["#34343F", "rgba(170,182,255,.30)", "rgba(170,182,255,.55)", "rgba(170,182,255,.80)", ACC]

def chart(cell=11, gap=3, partial=None):
    """partial: None = full; else float 0..1 animation progress (newest first)."""
    out = []
    total = WEEKS * 7; last_idx = (WEEKS - 1) * 7 + 3
    for x, w in enumerate(counts):
        col = []
        for d, c in enumerate(w):
            L = lvl(c); color = LV[L]; scale = 1
            if partial is not None and L:
                rank = last_idx - (x * 7 + d); start = rank / total * .75
                t = max(0, min(1, (partial - start) / .25))
                if t <= 0: color = LV[0]
                scale = 1 if t >= 1 else max(t * 1.1, .2)
            col.append(f'<div style="width:{cell}px;height:{cell}px;border-radius:3px;background:{LV[0]};position:relative">'
                       f'<div style="position:absolute;inset:0;border-radius:3px;background:{color};transform:scale({scale})"></div></div>')
        out.append(f'<div style="display:flex;flex-direction:column;gap:{gap}px">{"".join(col)}</div>')
    return f'<div style="display:flex;gap:{gap}px">{"".join(out)}</div>'

def chart_card(partial=None, total_text="1,284"):
    months = "".join(f'<span style="width:{4*14}px">{m}</span>' for m in ["Aug", "Sep", "Oct", "Nov"])
    return f'''<div class="card">
      <div style="font-weight:600;font-size:13.5px;margin-bottom:10px">{total_text} contributions in the last year</div>
      <div style="display:flex;gap:6px">
        <div class="muted" style="display:flex;flex-direction:column;font-size:9.5px;padding-top:14px;gap:0">
          <span style="height:14px"></span><span style="height:14px;line-height:14px">Mon</span><span style="height:14px"></span>
          <span style="height:14px;line-height:14px">Wed</span><span style="height:14px"></span><span style="height:14px;line-height:14px">Fri</span></div>
        <div><div class="muted" style="display:flex;font-size:9.5px;height:14px">{months}</div>{chart(11, 3, partial)}</div>
      </div>
      <div style="display:flex;justify-content:space-between;align-items:center;margin-top:10px;font-size:9.5px">
        <span style="color:#8F8E9C">Tap to replay</span>
        <span class="muted" style="display:flex;align-items:center;gap:3px">Less {"".join(f'<i style="width:10px;height:10px;border-radius:3px;background:{c};display:inline-block"></i>' for c in LV)} More</span>
      </div></div>'''

def repo_card(owner, name, desc, lang, lcol, stars, forks, upd, priv=False):
    return f'''<div class="card">
      <div style="display:flex;align-items:center;gap:8px"><div class="av" style="width:20px;height:20px"></div>
        <span class="muted" style="font-size:12px;font-weight:500;flex:1">{owner}</span>{'<span class="tag">Private</span>' if priv else ''}</div>
      <div style="font-size:15px;font-weight:600;margin-top:6px">{name}</div>
      <div class="muted" style="font-size:12px;margin-top:3px;line-height:1.4">{desc}</div>
      <div class="stats"><span><i class="dot" style="background:{lcol}"></i>{lang}</span>
        <span>{ic("star",14,"#A6A5B4")}{stars}</span><span>{ic("fork",14,"#A6A5B4")}{forks}</span>
        <span style="margin-left:auto;font-size:10.5px" class="muted">Updated {upd}</span></div></div>'''

def navbar(on):
    items = [("home", "Home"), ("repo", "Repos"), ("star_o", "Stars"), ("bell", "Inbox"), ("search", "Search")]
    out = []
    for i, (icn, lab) in enumerate(items):
        if i == on and icn == "star_o": icn = "star"
        out.append(f'<div class="navitem {"on" if i == on else ""}"><div class="pill">{ic(icn, 22)}</div>{lab}</div>')
    return f'<div class="navbar">{"".join(out)}</div>'

def phone(inner, extra=""):
    return f'''<div class="phone" {extra}><div class="screen"><div class="camera"></div>
      <div class="status"><span>9:41</span><span style="display:flex;gap:5px;align-items:center">
      <svg width="16" height="11" viewBox="0 0 16 11"><path fill="#DADAE4" d="M1 9h2v2H1zm4-3h2v5H5zm4-3h2v8H9zm4-3h2v11h-2z"/></svg>
      <svg width="22" height="11" viewBox="0 0 22 11"><rect x=".5" y=".5" width="18" height="10" rx="3" fill="none" stroke="#DADAE4"/><rect x="2" y="2" width="12" height="7" rx="1.5" fill="#DADAE4"/><rect x="19.5" y="3.5" width="2" height="4" rx="1" fill="#DADAE4"/></svg></span></div>
      {inner}</div></div>'''

def home_screen(partial=None):
    return phone(f'''
      <div class="topbar"><span style="flex:1;font-size:21px;padding-left:12px">Octavia</span><div class="iconbtn">{ic("logout",22)}</div></div>
      <div class="content">
        <div style="display:flex;align-items:center;gap:14px;padding:0 20px">
          <div class="av" style="width:62px;height:62px"></div>
          <div><div style="font-size:20px;font-weight:500">Adishura</div><div class="muted" style="font-size:12.5px">@Adishura-05</div></div></div>
        <div style="font-size:12.5px;padding:10px 20px 0;line-height:1.45">Biology teacher building classroom simulations.</div>
        <div style="display:flex;gap:16px;padding:10px 20px 8px;font-size:12.5px">
          <span><b style="font-size:14px">128</b> <span class="muted">followers</span></span>
          <span><b style="font-size:14px">42</b> <span class="muted">following</span></span>
          <span><b style="font-size:14px">36</b> <span class="muted">repos</span></span></div>
        {chart_card(partial)}
        <div style="font-size:15px;font-weight:500;padding:12px 20px 2px">Recently updated</div>
        {repo_card("Adishura-05","Octavia","A Material You client for GitHub.","Kotlin","#A97BFF","24","3","2h ago")}
      </div>
      {navbar(0)}''')

def repo_screen():
    readme = '''<div style="padding:14px 18px;font-size:12.5px;line-height:1.55">
      <div style="font-size:20px;font-weight:700;border-bottom:1px solid #46464F;padding-bottom:6px;margin-bottom:8px">F3Nyx</div>
      <div class="muted">Simple, private file sharing for Android. Send files, folders or text with a short code or a QR code.</div>
      <div style="font-size:15px;font-weight:700;margin:12px 0 6px">How it works</div>
      <div class="muted">1. Pick files<br>2. Show or scan the QR<br>3. Done. No account, no cable.</div>
      <div class="mono" style="background:#292A2F;border-radius:8px;padding:9px 11px;margin-top:10px;font-size:11px;color:#C9CCF8">gradle assembleStandardRelease</div></div>'''
    return phone(f'''
      <div class="topbar"><div class="iconbtn">{ic("back",22)}</div><span style="flex:1;font-size:19px;padding-left:6px">F3Nyx</span>
        <div class="iconbtn" style="color:{ACC}">{ic("star",22)}</div><div class="iconbtn">{ic("open",20)}</div></div>
      <div style="padding:6px 18px 0">
        <div style="display:flex;align-items:center;gap:8px"><div class="av" style="width:20px;height:20px"></div><span style="font-size:12.5px;font-weight:600;color:{ACC}">Adishura-05</span></div>
        <div style="display:flex;align-items:center;gap:8px;margin-top:6px"><span style="font-size:23px">F3Nyx</span><span class="tag">Public</span></div>
        <div class="muted" style="font-size:12px;margin-top:4px;line-height:1.4">Simple, private file sharing for Android, built on croc.</div>
        <div style="display:flex;gap:6px;margin-top:8px"><span class="chip">GPL-3.0</span><span class="chip">android</span><span class="chip">croc</span><span class="chip">kotlin</span></div>
        <div class="stats" style="margin-bottom:8px"><span><i class="dot" style="background:#A97BFF"></i>Kotlin</span><span>{ic("star",14,"#A6A5B4")}58</span><span>{ic("fork",14,"#A6A5B4")}9</span></div></div>
      <div style="display:flex;border-bottom:1px solid #34343F;flex:none">
        <div style="flex:1;text-align:center;padding:12px 0 10px;font-weight:600;color:{ACC};border-bottom:3px solid {ACC};border-radius:0 0 0 0">README</div>
        <div class="muted" style="flex:1;text-align:center;padding:12px 0 10px;font-weight:600">Files</div></div>
      <div class="content">{readme}</div>''')

def login_screen():
    return phone(f'''
      <div class="content" style="display:flex;flex-direction:column;align-items:center;padding:70px 26px 0">
        <div style="width:112px;height:112px;border-radius:28px;background:#000000;display:flex;align-items:center;justify-content:center;overflow:hidden">{logo(112)}</div>
        <div style="font-size:34px;margin-top:22px">Octavia</div>
        <div class="muted" style="font-size:13.5px;margin-top:2px">A Material You client for GitHub</div>
        <div style="width:100%;margin-top:34px;border:1.5px solid {ACC};border-radius:6px;height:54px;position:relative;display:flex;align-items:center;padding:0 14px">
          <span style="position:absolute;top:-8px;left:10px;background:#121318;padding:0 4px;font-size:11px;color:{ACC}">Personal access token</span>
          <span style="letter-spacing:3px;font-size:16px">••••••••••••••••••</span></div>
        <div class="muted" style="font-size:11px;align-self:flex-start;margin:5px 0 0 14px">Needs scopes: repo, notifications, read:user</div>
        <div style="width:100%;height:46px;border-radius:23px;background:{ACC};color:#1B2A83;font-weight:600;display:flex;align-items:center;justify-content:center;margin-top:14px">Sign in</div>
        <div style="width:100%;height:44px;border-radius:22px;border:1px solid #5A5A66;color:{ACC};font-weight:600;display:flex;align-items:center;justify-content:center;margin-top:10px;font-size:13px">Create a token on GitHub</div>
        <div class="muted" style="font-size:11px;text-align:center;margin-top:18px;line-height:1.5;display:flex;gap:6px;align-items:center">{ic("lock",13,"#A6A5B4")} Encrypted on this device with Android Keystore</div>
      </div>''')

def page(body, w, h):
    return f'<html><head><style>{CSS}</style></head><body><div class="stage" style="width:{w}px;height:{h}px">{body}</div></body></html>'

# ---------- Banner ----------
banner = page(f'''<div class="grid-bg"></div>
  <div style="position:absolute;left:96px;top:150px;width:780px">
    <div class="mono" style="color:{ACC};letter-spacing:7px;font-size:19px;display:flex;align-items:center;gap:18px">
      <span style="width:44px;height:2px;background:{ACC}"></span>GITHUB FOR ANDROID</div>
    <div style="display:flex;align-items:center;gap:26px;margin-top:30px">
      <div style="width:116px;height:116px;border-radius:50%;background:#000000;display:flex;align-items:center;justify-content:center;overflow:hidden;box-shadow:0 0 60px rgba(255,255,255,.18),inset 0 0 0 1px rgba(255,255,255,.22)">{logo(116)}</div>
      <div style="font-size:120px;font-weight:800;letter-spacing:-4px;line-height:1;background:linear-gradient(180deg,#FFFFFF,#C9CEF0);-webkit-background-clip:text;color:transparent">Octavia</div></div>
    <div style="font-size:33px;line-height:1.35;margin-top:34px;color:#D2D2DC"><b style="color:#fff">Your GitHub,</b> in Material You.<br><span style="color:#B5B5C2">Fast, light and built for stability.</span></div>
    <div style="display:flex;flex-wrap:wrap;gap:12px;margin-top:38px;width:760px">
      {"".join(f'<div style="display:flex;align-items:center;gap:10px;padding:13px 22px;border-radius:30px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.12);font-size:21px">{ic(i,22,ACC)}{t}</div>' for i,t in [("palette","Material You"),("grid","Live chart"),("upload","Upload files"),("tag","Releases"),("cloud_off","Offline mode")])}
    </div></div>
  <div class="mono" style="position:absolute;left:96px;bottom:54px;letter-spacing:5px;font-size:17px;color:#8E8EA0">RC VII · NAUTILUS · OPEN SOURCE · APACHE 2.0</div>
  <div style="position:absolute;right:300px;top:96px;transform:scale(.92);transform-origin:top right;opacity:.96">{repo_screen()}</div>
  <div style="position:absolute;right:40px;top:150px;transform:scale(.92);transform-origin:top right">{home_screen()}</div>
''', 1774, 886)

# ---------- How it works ----------
def step(n, title, sub, screen):
    return f'''<div style="display:flex;flex-direction:column;align-items:center;width:460px">
      {screen}
      <div class="mono" style="margin-top:44px;width:58px;height:58px;border-radius:50%;border:2px solid {ACC};color:{ACC};display:flex;align-items:center;justify-content:center;font-size:24px">{n}</div>
      <div style="font-size:40px;font-weight:700;margin-top:18px">{title}</div>
      <div style="font-size:26px;color:#A6A5B4;margin-top:6px">{sub}</div></div>'''
arrow = f'<div style="width:60px;display:flex;align-items:center;justify-content:center;height:780px;color:#6C6C7A">{ic("back",40)}</div>'.replace('d="M20 11H7.83', 'transform="rotate(180 12 12)" d="M20 11H7.83')
how = page(f'''<div style="display:flex;justify-content:center;align-items:flex-start;gap:24px;padding-top:70px">
    {step("01","Sign in","Paste a token once",login_screen())}{arrow}
    {step("02","Your profile","Tap the chart to replay it",home_screen(partial=.55))}{arrow}
    {step("03","Explore","READMEs, files and stars",repo_screen())}
  </div>''', 1800, 1130)

# ---------- Features ----------
feats = [
 ("grid", "Live contribution chart", "Tap it to watch your year fill in"),
 ("palette", "Material You", "Colours follow your wallpaper"),
 ("upload", "Upload files", "Pick, share or drag in split screen"),
 ("refresh", "Pull to refresh", "Repos update with one pull"),
 ("repo", "Repos and files", "Code, Markdown and images"),
 ("star", "Stars", "Star, unstar and browse"),
 ("bell", "Inbox", "Notifications, mark all as read"),
 ("search", "Search", "Repositories and people"),
 ("cloud_off", "Offline mode", "Saved pages, no network needed"),
 ("speed", "Light on your limit", "Unchanged pages don't count"),
 ("tag", "Releases", "Draft, attach APKs, publish"),
 ("bug", "Crash reports", "Saved and ready to share"),
 ("lock", "Encrypted token", "Kept safe by Android Keystore"),
 ("touch", "Light and dark icon", "Black or white with your theme"),
]
cards = "".join(f'''<div style="display:flex;align-items:center;gap:22px;padding:26px 26px;border-radius:24px;background:rgba(27,27,34,.92);border:1px solid #2A2A33">
   <div style="width:76px;height:76px;border-radius:50%;background:rgba(124,140,255,.12);border:1px solid rgba(170,182,255,.28);display:flex;align-items:center;justify-content:center;flex:none">{ic(i,34,ACC)}</div>
   <div><div style="font-size:31px;font-weight:600;letter-spacing:-.3px">{t}</div><div style="font-size:24px;color:#9E9DAB;white-space:nowrap;margin-top:6px">{s}</div></div></div>''' for i, t, s in feats)
features = page(f'''<div style="padding:66px 48px 0">
   <div class="mono" style="text-align:center;color:{ACC};letter-spacing:8px;font-size:21px">OCTAVIA · NAUTILUS</div>
   <div style="text-align:center;font-size:62px;font-weight:700;margin:18px 0 48px;letter-spacing:-1px">What it can do</div>
   <div style="display:grid;grid-template-columns:1fr 1fr;gap:20px">{cards}</div></div>''', 1200, 1300)

with sync_playwright() as p:
    b = p.chromium.launch(args=["--no-sandbox"])
    pg = b.new_page(device_scale_factor=1)
    for name, html, w, h in [("banner", banner, 1774, 886), ("how-it-works", how, 1800, 1130), ("features", features, 1200, 1300)]:
        pg.set_viewport_size({"width": w, "height": h})
        pg.set_content(html)
        pg.wait_for_timeout(300)
        pg.screenshot(path=f"{OUT}/{name}.png", clip={"x": 0, "y": 0, "width": w, "height": h})
    b.close()
print("rendered")
