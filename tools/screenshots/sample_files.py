"""Draws the sample pictures and PDF used in the README screenshots."""
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import math, random, sys
W,H=1200,1200
def sky(a,b):
    im=Image.new('RGB',(1,H)); [im.putpixel((0,y),tuple(int(a[i]+(b[i]-a[i])*y/H) for i in range(3))) for y in range(H)]
    return im.resize((W,H))
def hills(d,layers,seed):
    r=random.Random(seed)
    for base,amp,col in layers:
        p,q=r.random()*6,r.random()*6
        d.polygon([(0,H)]+[(x,base+amp*math.sin(x/230+p)+amp*.5*math.sin(x/95+q)) for x in range(0,W+10,10)]+[(W,H)],fill=col)
OUT = sys.argv[1]
def save(im,n): im.save(f'{OUT}/{n}',quality=90)
im=sky((255,150,110),(255,224,160)); d=ImageDraw.Draw(im); d.ellipse((760,300,960,500),fill=(255,244,214)); hills(d,[(720,70,(190,110,130)),(840,60,(120,80,120)),(980,40,(60,50,90))],1); save(im,'sunrise.jpg')
im=sky((110,190,235),(225,245,255)); d=ImageDraw.Draw(im); hills(d,[(560,60,(130,190,140)),(680,50,(80,160,100))],2)
for i in range(14): d.arc((-300,760+i*40,1500,1360+i*40),190,350,fill=(46,125,80) if i%2 else (92,176,104),width=26)
save(im,'tea.jpg')
im=sky((60,120,190),(170,215,240)); d=ImageDraw.Draw(im); hills(d,[(520,60,(70,110,130)),(600,40,(50,90,100))],3); d.rectangle((0,680,W,H),fill=(70,140,180)); r=random.Random(3)
for _ in range(120): x,y=r.randrange(W),r.randrange(690,H); d.line((x,y,x+r.randrange(40,160),y),fill=(130,190,215),width=5)
d.polygon([(420,860),(780,860),(720,930),(480,930)],fill=(200,70,60)); d.polygon([(600,560),(600,840),(780,840)],fill=(255,250,240)); d.line((600,540,600,860),fill=(80,50,40),width=10); save(im,'lake.jpg')
im=sky((22,20,60),(90,50,110)); d=ImageDraw.Draw(im); r=random.Random(5)
for i in range(70):
    x,y,s=r.randrange(W),r.randrange(150,820),r.randrange(16,60); d.ellipse((x-s,y-s,x+s,y+s),fill=r.choice([(255,190,80),(255,120,90),(255,225,140),(240,90,130)]))
im=im.filter(ImageFilter.GaussianBlur(9)); d=ImageDraw.Draw(im)
for x in range(0,W,240): d.rectangle((x+15,900,x+225,H),fill=(35,25,55)); [d.polygon([(x+k*42+6,840),(x+k*42+48,840),(x+k*42+48,910),(x+k*42+6,910)],fill=(230,70,70) if k%2 else (250,240,230)) for k in range(5)]
save(im,'market.jpg')
im=sky((250,240,225),(240,215,185)); d=ImageDraw.Draw(im); d.ellipse((230,330,970,1070),fill=(255,255,255)); d.ellipse((300,400,900,1000),fill=(110,65,40)); d.ellipse((430,530,770,870),fill=(235,205,165)); d.polygon([(600,820),(480,690),(520,610),(600,660),(680,610),(720,690)],fill=(110,65,40)); save(im,'coffee.jpg')
F='app/src/main/res/font/be_vietnam_pro_%s.ttf'
pg=Image.new('RGB',(1240,1754),'white'); d=ImageDraw.Draw(pg); b=lambda s:ImageFont.truetype(F%'extrabold',s); t=lambda s:ImageFont.truetype(F%'regular',s)
d.rectangle((0,0,1240,330),fill=(47,59,214)); d.text((90,90),'Da Lat trip plan',font=b(92),fill='white'); d.text((94,215),'3 days · 4 friends · one hashtag',font=t(40),fill=(220,225,255)); y=400
for h,ls in (('Day 1',['07:30  Bus from Saigon','14:00  Check in, coffee on the hill','18:00  Night market']),('Day 2',['05:00  Sunrise at the lookout','09:00  Tea hills','15:00  Boat on Xuan Huong lake']),('Day 3',['08:00  Flower garden','11:00  Lunch, then home'])):
    d.rounded_rectangle((90,y,1150,y+70+len(ls)*62),24,outline=(27,26,58),width=5); d.text((120,y+14),h,font=b(44),fill=(27,26,58))
    for i,l in enumerate(ls): d.text((330,y+24+i*62),l,font=t(38),fill=(87,87,122))
    y+=130+len(ls)*62
pg.save(f'{OUT}/plan.pdf',resolution=150)
