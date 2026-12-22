from PIL import Image, ImageDraw, ImageFont
from pathlib import Path
out=Path("store-assets");out.mkdir(exist_ok=True)
BG="#09090b"; PANEL="#111114"; TEXT="#fafafa"; MUTED="#a1a1aa"; EMERALD="#34d399"
def clock(draw,cx,cy,radius,stroke):
    draw.ellipse((cx-radius,cy-radius,cx+radius,cy+radius),outline=EMERALD,width=stroke)
    points=[(cx,cy-int(radius*.63)),(cx,cy),(cx+int(radius*.47),cy+int(radius*.25))]
    draw.line(points,fill=EMERALD,width=stroke,joint="curve")
    for x,y in (points[0],points[-1]):
        r=stroke//2;draw.ellipse((x-r,y-r,x+r,y+r),fill=EMERALD)
icon=Image.new("RGBA",(512,512),BG);clock(ImageDraw.Draw(icon),256,256,153,25);icon.save(out/"icon-512.png")
banner=Image.new("RGB",(1024,500),BG);d=ImageDraw.Draw(banner)
regular="/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf";bold="/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
d.rounded_rectangle((704,94,960,406),radius=32,fill=PANEL,outline="#27272a",width=2)
clock(d,832,250,90,12)
d.text((64,100),"PONTO PESSOAL",font=ImageFont.truetype(bold,24),fill=EMERALD)
d.text((64,162),"Sua jornada.",font=ImageFont.truetype(bold,54),fill=TEXT)
d.text((64,233),"Seu controle.",font=ImageFont.truetype(bold,54),fill=TEXT)
d.text((64,346),"Offline · Sem anúncios",font=ImageFont.truetype(regular,25),fill=MUTED)
banner.save(out/"feature-1024x500.png")
assert icon.size==(512,512) and banner.size==(1024,500)
