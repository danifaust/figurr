"""Rebuild original Figurr vectors, raster exports and app tokens; no network.

Tooling: Python 3 + Pillow + fonttools. Font is bundled under OFL-1.1.
The Android application does not depend on Python or these modules.
"""
from pathlib import Path
import hashlib, html, json, math, shutil, sys
try:
    import fontTools
except ImportError:
    sys.path.insert(0, str(Path(__file__).resolve().parents[2] / 'android-tools/brand-python'))
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.boundsPen import BoundsPen
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
PROJECT = ROOT.parent
ASSETS = ROOT / 'assets'
ASSETS.mkdir(exist_ok=True)
T = json.loads((ROOT / 'tokens.json').read_text(encoding='utf-8'))
C = T['color']
APP = PROJECT / 'app/src/main'
PAGE = 'M184 104H328Q384 104 384 160V296L280 408H184Q128 408 128 352V160Q128 104 184 104Z'
FOLD = 'M280 408V352Q280 296 336 296H384Z'
F = 'M212 176H296A22 22 0 0 1 296 220H234V244H272A22 22 0 0 1 272 288H234V318A22 22 0 0 1 190 318V198A22 22 0 0 1 212 176Z'

def svg(body, box='0 0 512 512', title='Figurr'):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{box}" role="img" aria-label="{title}"><title>{title}</title>{body}</svg>\n'

def mark(bg=True, mono=False, inverse=False, rounded=False):
    backdrop = f'<rect width="512" height="512" rx="{112 if rounded else 0}" fill="{C["primary"]}"/>' if bg else ''
    page = '#FFFFFF' if (bg or inverse) else C['primary']
    letter = C['primary'] if (bg or inverse) else '#FFFFFF'
    fold = '#D8C4FA' if (bg or inverse) else C['primary-pressed']
    if mono:
        # Compound silhouette uses evenodd: F is an actual cutout on any background.
        return f'<path fill="currentColor" fill-rule="evenodd" d="{PAGE}{F}"/>'
    return backdrop + f'<path fill="{page}" d="{PAGE}"/><path fill="{fold}" d="{FOLD}"/><path fill="{letter}" d="{F}"/>'

# Outline lettering so brand files do not require an installed font.
font = TTFont(ROOT / 'fonts/Manrope-variable.ttf')
glyphs = font.getGlyphSet(location={'wght': 800})
cmap = font.getBestCmap()
letters = []; advance = 0; ymin = 0; ymax = 0
for char in 'figurr':
    glyph = glyphs[cmap[ord(char)]]
    pen = SVGPathPen(glyphs); glyph.draw(pen)
    bounds=BoundsPen(glyphs);glyph.draw(bounds)
    ymin=min(ymin,bounds.bounds[1]);ymax=max(ymax,bounds.bounds[3])
    letters.append(f'<path transform="translate({advance} 0)" d="{pen.getCommands()}"/>')
    advance += glyph.width - 25
word = ''.join(letters)
# Font units > SVG paths with y pointing down; generous descender margin.
wordheight=ymax-ymin+40
wordbody = f'<g transform="translate(20 {ymax+20}) scale(1 -1)">{word}</g>'
wordbox = f'0 0 {int(advance + 40)} {int(wordheight)}'
for name, body, box in [
    ('figurr-symbol', mark(False), '96 72 320 368'),
    ('figurr-icon', mark(), '0 0 512 512'),
    ('figurr-symbol-inverse', mark(False, inverse=True), '96 72 320 368'),
    ('figurr-symbol-mono', mark(False, mono=True), '96 72 320 368'),
    ('figurr-wordmark', f'<g fill="{C["primary"]}">{wordbody}</g>', wordbox),
    ('figurr-wordmark-inverse', f'<g fill="#FFFFFF">{wordbody}</g>', wordbox),
]:
    (ASSETS / f'{name}.svg').write_text(svg(body, box), encoding='utf-8')
for name, color in [('figurr-lockup', C['primary']), ('figurr-lockup-inverse', '#FFFFFF')]:
    body = f'<g transform="translate(-96 -72)">{mark(False, inverse=color == "#FFFFFF")}</g>'
    scale=200/wordheight
    body += f'<g transform="translate(360 84) scale({scale})" fill="{color}">{wordbody}</g>'
    (ASSETS / f'{name}.svg').write_text(svg(body, f'0 0 {int(380 + (advance+40) * scale)} 368'), encoding='utf-8')

# Antialiased, full-bleed square store icon. Geometry matches vector originals.
S = 4
def q(a,b,c,n=18):
    return [((1-t)**2*a[0]+2*(1-t)*t*b[0]+t*t*c[0], (1-t)**2*a[1]+2*(1-t)*t*b[1]+t*t*c[1]) for t in [i/n for i in range(n+1)]]
page = [(184,104),(328,104)] + q((328,104),(384,104),(384,160)) + [(384,296),(280,408),(184,408)] + q((184,408),(128,408),(128,352)) + [(128,160)] + q((128,160),(128,104),(184,104))
fold = [(280,408),(280,352)] + q((280,352),(280,296),(336,296)) + [(384,296)]
def raster_icon(size=512):
    im=Image.new('RGB',(512*S,512*S),C['primary']); d=ImageDraw.Draw(im)
    d.polygon([(x*S,y*S) for x,y in page],fill='white')
    d.polygon([(x*S,y*S) for x,y in fold],fill='#D8C4FA')
    for r in [(190,176,234,340),(190,176,318,220),(190,244,294,288)]:
        d.rounded_rectangle(tuple(v*S for v in r), radius=22*S, fill=C['primary'])
    return im.resize((size,size),Image.Resampling.LANCZOS)
raster_icon().convert('RGBA').save(ASSETS/'figurr-play-icon-512.png')
raster_icon(192).save(ASSETS/'figurr-icon-192.png')

def font_at(size,weight=650):
    f=ImageFont.truetype(str(ROOT/'fonts/Manrope-variable.ttf'),size)
    f.set_variation_by_axes([weight]); return f

# Store graphic: artwork rather than an imaginary screenshot or user content.
W,H=1024,500; im=Image.new('RGB',(W*S,H*S),C['inverse']); d=ImageDraw.Draw(im)
def txt(x,y,text,size=20,fill='white',weight=650):
    d.text((x*S,y*S),text,font=font_at(size*S,weight),fill=fill)
txt(64,34,'figurr',53,weight=800)
txt(66,151,'Ideias viram',57,weight=800);txt(66,217,'figurinhas.',57,weight=800)
txt(68,323,'Crie. Edite. Expresse.',23,C['inverse-muted'],500)
d.rounded_rectangle((68*S,393*S,330*S,439*S),radius=23*S,fill=C['accent'])
txt(88,404,'Crie do seu jeito.',18,C['on-accent'],700)
# Creative cards extend the brand without repeating the store icon.
tile=Image.new('RGBA',(270*S,270*S));td=ImageDraw.Draw(tile)
td.rounded_rectangle((0,0,270*S,270*S),radius=63*S,fill=C['primary-container'])
td.rounded_rectangle((12*S,12*S,258*S,258*S),radius=54*S,fill=C['primary'])
for x in [82,166]:td.rounded_rectangle((x*S,88*S,(x+18)*S,117*S),radius=9*S,fill='white')
td.arc((87*S,122*S,183*S,191*S),0,180,fill='white',width=11*S)
td.polygon([(205*S,205*S),(258*S,205*S),(205*S,258*S)],fill='#D8C4FA')
tile=tile.rotate(-10,resample=Image.Resampling.BICUBIC,expand=True)
im.paste(tile,(650*S,116*S),tile)
d=ImageDraw.Draw(im);d.ellipse((633*S,57*S,713*S,137*S),fill=C['accent']);d.ellipse((650*S,74*S,696*S,120*S),outline=C['inverse'],width=4*S)
im.resize((W,H),Image.Resampling.LANCZOS).save(ASSETS/'figurr-play-feature-1024x500.png')

# Shareable identity board, kept separate from the store feature graphic.
W,H=1600,1120;im=Image.new('RGB',(W*S,H*S),C['background']);d=ImageDraw.Draw(im)
d.rectangle((0,0,W*S,558*S),fill=C['inverse'])
txt(78,48,'figurr',88,'white',800)
txt(82,178,'IDENTIDADE VISUAL / 1.0',14,C['inverse-muted'],700)
txt(78,235,'Crie do seu jeito.',74,'white',800)
txt(82,351,'Um espaço para ideias, reações e novas formas de expressão.',23,C['inverse-muted'],400)
txt(82,461,'PÚRPURA  /  MANROPE  /  FORMAS SUAVES',14,C['accent'],700)
tile=raster_icon(310*S).convert('RGBA');mask=Image.new('L',tile.size);md=ImageDraw.Draw(mask);md.rounded_rectangle((0,0,tile.width,tile.height),radius=70*S,fill=255);tile.putalpha(mask)
tile=tile.rotate(-8,resample=Image.Resampling.BICUBIC,expand=True);im.paste(tile,(1165*S,100*S),tile);d=ImageDraw.Draw(im)
txt(82,604,'A paleta Figurr',26,C['ink'],800)
for i,(name,key,fg) in enumerate([('Púrpura','primary','surface'),('Ameixa','inverse','surface'),('Lavanda','primary-container','on-primary-container'),('Damasco','accent','on-accent')]):
    x=82+i*364;d.rounded_rectangle((x*S,664*S,(x+338)*S,844*S),radius=23*S,fill=C[key])
    txt(x+23,688,name,24,C[fg],700);txt(x+23,787,C[key],17,C[fg],500)
txt(82,899,'Manrope',38,C['ink'],800);txt(82,957,'Expressiva nos títulos. Clara em cada detalhe.',18,C['muted'],400)
d.rounded_rectangle((800*S,912*S,1098*S,972*S),radius=16*S,fill=C['primary']);txt(838,927,'+ Criar figurinha',19,'white',700)
d.rounded_rectangle((1120*S,912*S,1510*S,972*S),radius=16*S,fill=C['primary-container']);txt(1156,927,'Importar pacote',19,C['on-primary-container'],700)
txt(82,1055,'FIGURR   ·   GRATUITO, SEM ANÚNCIOS   ·   DEZEMBRO 2026',12,C['muted'],600)
im.resize((W,H),Image.Resampling.LANCZOS).save(ASSETS/'figurr-identity-board.png')

# Shared, generated app tokens. Keep semantic feedback independent of brand.
css='/* Generated from design/tokens.json by design/generate.py. */\n'
css+='@font-face{font-family:Manrope;src:url("/manrope-variable.ttf") format("truetype");font-weight:200 800;font-style:normal;font-display:swap}\n'
aliases={'bg':'background','paper':'surface','primary-dark':'primary-pressed','accent-soft':'accent-container','lavender':'primary-container','line':'outline'}
css+=':root{\n'+''.join(f'  --{k}:{v};\n' for k,v in C.items())+''.join(f'  --{k}:var(--{v});\n' for k,v in aliases.items())
css+='  --font-family:Manrope,system-ui,sans-serif;\n'
css+=''.join(f'  --space-{n}:{n}px;\n' for n in T['space'])
css+=''.join(f'  --radius-{k}:{v}px;\n' for k,v in T['radius'].items())
for k,v in T['type'].items():
    css+=f'  --type-{k}-size:{v["size"]}px;\n  --type-{k}-line:{v["lineHeight"]};\n  --type-{k}-weight:{v["weight"]};\n'
css+=f'  --target-min:{T["interaction"]["targetMin"]}px;\n  --duration-fast:{T["interaction"]["transitionMs"]}ms;\n'
css+=''.join(f'  --elevation-{k}:{v};\n' for k,v in T['elevation'].items())+'}\n'
(APP/'assets/tokens.css').write_text(css,encoding='utf-8')
(ROOT/'tokens.css').write_text(css.replace('/manrope-variable.ttf','fonts/Manrope-variable.ttf'),encoding='utf-8')
shutil.copyfile(ROOT/'fonts/Manrope-variable.ttf',APP/'assets/manrope-variable.ttf')
shutil.copyfile(ASSETS/'figurr-icon.svg',APP/'assets/figurr-icon.svg')

def vector(body):
    return '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="512" android:viewportHeight="512">'+body+'</vector>\n'
def path(color,data,extra=''):
    return f'<path android:fillColor="{color}" android:pathData="{data}" {extra}/>'
draw=APP/'res/drawable';draw.mkdir(exist_ok=True,parents=True)
fg=path('#FFFFFF',PAGE)+path('#D8C4FA',FOLD)+path(C['primary'],F)
(ASSETS/'figurr-android-legacy.xml').write_text(vector(path(C['primary'],'M0 0H512V512H0Z')+fg),encoding='utf-8')
(draw/'ic_launcher_foreground.xml').write_text(vector(fg),encoding='utf-8')
(draw/'ic_launcher_monochrome.xml').write_text(vector(path('#FFFFFF',PAGE+F,'android:fillType="evenOdd"')),encoding='utf-8')
for directory,mono in [('mipmap-anydpi',True)]:
    folder=APP/'res'/directory;folder.mkdir(exist_ok=True)
    (folder/'ic_launcher.xml').write_text('<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@color/figurr_primary"/><foreground android:drawable="@drawable/ic_launcher_foreground"/>'+('<monochrome android:drawable="@drawable/ic_launcher_monochrome"/>' if mono else '')+'</adaptive-icon>\n',encoding='utf-8')
values=APP/'res/values';values.mkdir(exist_ok=True)
(values/'colors.xml').write_text(f'<resources><color name="figurr_primary">{C["primary"]}</color><color name="figurr_background">{C["background"]}</color></resources>\n',encoding='utf-8')
(values/'strings.xml').write_text('<resources><string name="app_name">Figurr</string></resources>\n',encoding='utf-8')

def luminance(color):
    rgb=[int(color.lstrip('#')[i:i+2],16)/255 for i in (0,2,4)]
    rgb=[v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4 for v in rgb]
    return sum(v*w for v,w in zip(rgb,[.2126,.7152,.0722]))
rows=[]
for fg,bg in [('surface','primary'),('surface','primary-pressed'),('ink','background'),('muted','background'),('muted','surface'),('on-primary-container','primary-container'),('inverse-muted','inverse'),('on-accent','accent'),('success','success-container'),('warning','warning-container'),('danger','danger-container')]:
    a,b=sorted([luminance(C[fg]),luminance(C[bg])]);ratio=(b+.05)/(a+.05)
    assert ratio>=4.5,(fg,bg,ratio)
    rows.append({'foreground':fg,'background':bg,'ratio':round(ratio,2),'AA_normal':True})
for fg,bg in [('outline-strong','surface'),('outline-strong','background'),('primary','background'),('accent','inverse')]:
    a,b=sorted([luminance(C[fg]),luminance(C[bg])]);ratio=(b+.05)/(a+.05)
    assert ratio>=3,(fg,bg,ratio)
    rows.append({'foreground':fg,'background':bg,'ratio':round(ratio,2),'kind':'control/focus','minimum':3,'passes':True})
(ROOT/'contrast.json').write_text(json.dumps(rows,indent=2)+'\n',encoding='utf-8')
(ROOT/'font-provenance.json').write_text(json.dumps({'family':'Manrope','source':'https://github.com/google/fonts/tree/main/ofl/manrope','file':'fonts/Manrope-variable.ttf','license':'OFL-1.1','sha256':hashlib.sha256((ROOT/'fonts/Manrope-variable.ttf').read_bytes()).hexdigest()},indent=2)+'\n',encoding='utf-8')
print('Figurr: vectors, store exports, Android icons, font and tokens generated; 11 text pairs pass AA.')
