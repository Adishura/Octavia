import json, cairosvg
from shapely.geometry import LineString, box
from shapely import affinity
OLD=json.load(open("/home/claude/icons/concepts.json"))["A  Octopus"]
import re
paths=re.findall(r'<path ([^>]*)/>',OLD)
# split: first path is head+eyes; rest tentacles/rings
head_full=re.search(r'd="([^"]*)"',paths[0]).group(1)
HEAD=head_full.split(" M")[0]           # outline only, no eyes
rest="".join(f'<path {p}/>' for p in paths[1:])
def poly_path(g):
    c=list(g.exterior.coords)
    return "M"+" L".join(f"{x:.2f},{y:.2f}" for x,y in c[:-1])+"Z"
chev=LineString([(43.4,35.6),(51.0,41.4),(43.4,47.2)]).buffer(2.15, cap_style=1, join_style=2, mitre_limit=3)
under=LineString([(55.0,47.2),(65.0,47.2)]).buffer(2.15, cap_style=1)
PROMPT=poly_path(chev)+" "+poly_path(under)
headp=f'<path fill="{{fg}}" fill-rule="evenodd" d="{HEAD} {PROMPT}"/>'
BODY=headp+rest
json.dump({"HEAD":HEAD,"PROMPT":PROMPT,"REST":rest},open("termocto.json","w"))
def icon(body,fg,bg,cid):
    return f'<defs><clipPath id="{cid}"><circle cx="54" cy="54" r="54"/></clipPath></defs><g clip-path="url(#{cid})"><rect width="108" height="108" fill="{bg}"/>{body.replace("{fg}",fg)}</g>'
pals=[("Classic indigo","#BAC3FF","#1E1F3D"),("Terminal mint","#5EE6D0","#0B1620"),("Phosphor green","#7CF29A","#0E1A12")]
W=1000;H=80+len(pals)*170+150
s=f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}"><rect width="{W}" height="{H}" fill="#E9EBF0"/>'
for r,(n,fg,bg) in enumerate(pals):
    y=30+r*170
    s+=f'<text x="24" y="{y+80}" font-family="Inter" font-weight="bold" font-size="20" fill="#222">{n}</text>'
    s+=f'<g transform="translate(230,{y}) scale(1.4)">{icon(BODY,fg,bg,f"a{r}")}</g>'
    for j,sz in enumerate([96,64,44,30]):
        s+=f'<g transform="translate({420+[0,120,205,270][j]},{y+30+(96-sz)//2}) scale({sz/108})">{icon(BODY,fg,bg,f"s{r}{j}")}</g>'
    s+=f'<g transform="translate(760,{y+10}) scale(1.2)"><defs><clipPath id="q{r}"><rect width="108" height="108" rx="26"/></clipPath></defs><g clip-path="url(#q{r})"><rect width="108" height="108" fill="{bg}"/>{BODY.replace("{fg}",fg)}</g></g>'
y=30+len(pals)*170
s+=f'<text x="24" y="{y+70}" font-family="Inter" font-weight="bold" font-size="20" fill="#222">Themed (13+)</text>'
for i,(fg,bg) in enumerate([("#3B4F45","#CFE8DC"),("#5B3B53","#F3D9E8"),("#2F3B5C","#DCE2F9")]):
    s+=f'<g transform="translate({230+i*150},{y})">{icon(BODY,fg,bg,f"t{i}")}</g>'
s+='</svg>'
cairosvg.svg2png(bytestring=s.encode(),write_to="termocto.png")
