#!/usr/bin/env python3
"""Export local SVG / HTML previews of the generated Chen shapes, without dependencies."""
from pathlib import Path
import html
import math
import re
import textwrap
import xml.etree.ElementTree as ET

BASE = Path(__file__).resolve().parents[2] / 'docs/diagrams'
NS = 'http://www.w3.org/2000/svg'
ET.register_namespace('', NS)


def add(parent, tag, **attrs):
    return ET.SubElement(parent, '{'+NS+'}'+tag, {k:str(v) for k,v in attrs.items()})


def plain(value):
    return html.unescape(re.sub('<[^>]+>', '', value.replace('<br>', '\n')))


def route_path(route, style):
    """Use the same quadratic bends/rounded corners as the editable connectors."""
    def point(p):
        return f'{p[0]:.2f},{p[1]:.2f}'

    commands = ['M '+point(route[0])]
    if 'curved=1;' in style and len(route) > 2:
        for i in range(1, len(route)-1):
            end = (tuple((a+b)/2 for a,b in zip(route[i],route[i+1]))
                   if i < len(route)-2 else route[-1])
            commands.append('Q '+point(route[i])+' '+point(end))
    elif 'rounded=1;' in style and len(route) > 2:
        for previous,corner,following in zip(route,route[1:],route[2:]):
            before,after = math.dist(previous,corner),math.dist(corner,following)
            radius = min(28,before/2,after/2)
            if not before or not after:
                continue
            entry=tuple(c+(p-c)*radius/before for p,c in zip(previous,corner))
            leave=tuple(c+(p-c)*radius/after for p,c in zip(following,corner))
            commands.extend(['L '+point(entry),'Q '+point(corner)+' '+point(leave)])
        commands.append('L '+point(route[-1]))
    else:
        commands.extend('L '+point(p) for p in route[1:])
    return ' '.join(commands)


def render(diagram):
    model = diagram.find('mxGraphModel')
    width, height = float(model.get('pageWidth')), float(model.get('pageHeight'))
    root = model.find('root')
    svg = ET.Element('{'+NS+'}svg', width=str(int(width)), height=str(int(height)),
                     viewBox=f'0 0 {width} {height}', role='img', **{'aria-label':diagram.get('name')})
    add(svg, 'rect', x=0,y=0,width=width,height=height,fill='white')
    vertices = {}
    for c in root:
        if c.get('vertex') == '1':
            g = c.find('mxGeometry')
            vertices[c.get('id')] = (*[float(g.get(k)) for k in ('x','y','width','height')], c)

    def center(ident):
        x,y,w,h,_ = vertices[ident]
        return x+w/2, y+h/2

    def boundary(ident, toward):
        x,y,w,h,c = vertices[ident]
        cx,cy = center(ident)
        dx,dy = toward[0]-cx,toward[1]-cy
        if not dx and not dy:
            return cx,cy
        st = c.get('style','')
        if 'shape=ellipse;' in st:
            scale = 1/math.sqrt((dx/(w/2))**2+(dy/(h/2))**2)
        elif 'shape=rhombus;' in st:
            scale = 1/(abs(dx)/(w/2)+abs(dy)/(h/2))
        else:
            scale = min((w/2)/abs(dx) if dx else 1e20, (h/2)/abs(dy) if dy else 1e20)
        return cx+scale*dx,cy+scale*dy

    for c in root:
        if c.get('edge') != '1':
            continue
        a,b = c.get('source'), c.get('target')
        pts = [(float(pt.get('x')),float(pt.get('y'))) for pt in c.findall('.//mxPoint')]
        style = c.get('style','')
        def port(ident, prefix, fallback):
            px=re.search(prefix+r'X=([-0-9.]+);',style)
            py=re.search(prefix+r'Y=([-0-9.]+);',style)
            if px and py:
                x,y,w,h,_=vertices[ident]
                return x+float(px[1])*w,y+float(py[1])*h
            return boundary(ident,fallback)
        route = [port(a,'exit',pts[0] if pts else center(b))]+pts+[port(b,'entry',pts[-1] if pts else center(a))]
        attrs = {'fill':'none','stroke':'#222','stroke-width':1.5}
        if 'dashed=1;' in style:
            attrs['stroke-dasharray'] = '8 6'
        attrs.update({'stroke-linecap':'round','stroke-linejoin':'round'})
        add(svg, 'path', d=route_path(route,style), **attrs)
        if 'shape=link;' in style:
            add(svg, 'path', d=route_path([(x+5,y) for x,y in route],style), **attrs)
        if c.get('value'):
            p1,p2 = (route[-1],route[-2]) if 'shape=rhombus;' in vertices[a][4].get('style','') else (route[0],route[1])
            length = math.dist(p1,p2)
            k = min(55/length,.4) if length else 0
            x = p1[0]+k*(p2[0]-p1[0]); y=p1[1]+k*(p2[1]-p1[1])-10
            t=add(svg,'text',x=x,y=y,fill='#111',**{'font-family':'Arial, sans-serif','font-size':17,'text-anchor':'middle','paint-order':'stroke','stroke':'white','stroke-width':6})
            t.text=plain(c.get('value'))

    for x,y,w,h,c in vertices.values():
        st=c.get('style',''); value=c.get('value',''); txt=plain(value); cx=x+w/2; cy=y+h/2
        common=dict(fill='white',stroke='#222',**{'stroke-width':1.5})
        parent=svg
        if c.get('link','').startswith('data:page/id,'):
            parent=add(svg,'a',href='#'+c.get('link').split(',',1)[1])
        group=add(parent,'g')
        if c.get('tooltip'):
            add(group,'title').text=c.get('tooltip')
        is_text=st.startswith('text;')
        if 'shape=ellipse;' in st:
            add(group,'ellipse',cx=cx,cy=cy,rx=w/2,ry=h/2,**common)
            if 'double=1;' in st:
                add(group,'ellipse',cx=cx,cy=cy,rx=w/2-5,ry=h/2-5,**common)
        elif 'shape=rhombus;' in st:
            add(group,'polygon',points=f'{cx},{y} {x+w},{cy} {cx},{y+h} {x},{cy}',**common)
            if 'double=1;' in st:
                add(group,'polygon',points=f'{cx},{y+6} {x+w-10},{cy} {cx},{y+h-6} {x+10},{cy}',**common)
        elif 'shape=triangle;' in st:
            add(group,'polygon',points=f'{x},{y} {x+w},{y} {cx},{y+h}',**common)
        elif not is_text:
            add(group,'rect',x=x,y=y,width=w,height=h,**common)
            if 'shape=ext;' in st and 'double=1;' in st:
                add(group,'rect',x=x+6,y=y+6,width=w-12,height=h-12,**common)
        size=int(re.search(r'fontSize=(\d+)',st)[1])
        limit=max(8,int((w-(25 if is_text else 35))/(size*.54)))
        lines=[]
        for part in txt.split('\n'):
            lines.extend(textwrap.wrap(part,width=limit,break_long_words=False,break_on_hyphens=False) or [''])
        tx=x if is_text else cx
        ty=y+size if is_text else cy-(len(lines)-1)*size*.61+size*.35
        t=add(group,'text',x=tx,y=ty,fill='#111',**{'font-family':'Arial, sans-serif','font-size':size,'text-anchor':'start' if is_text else 'middle','font-weight':'bold' if 'fontStyle=1;' in st else 'normal'})
        for i,label in enumerate(lines):
            span=add(t,'tspan',x=tx,dy=0 if i==0 else size*1.22)
            if '<u>' in value and i==0:
                span.set('text-decoration','underline')
            span.text=label
        if c.get('partial_key')=='true':
            length=min(w-30,len(lines[0])*size*.54)
            add(group,'line',x1=cx-length/2,x2=cx+length/2,y1=ty+4,y2=ty+4,
                stroke='#111',**{'stroke-width':1.3,'stroke-dasharray':'3 3'})
    return ET.tostring(svg,encoding='unicode')


diagrams = list(ET.parse(BASE/'retailvision-eerd.drawio').getroot())
svgs = [render(d) for d in diagrams]
(BASE/'retailvision-eerd-preview.svg').write_text('<?xml version="1.0" encoding="utf-8"?>\n'+svgs[0])
for index,name in [(9,'access'),(10,'catalog'),(11,'planogram')]:
    (BASE/f'retailvision-eerd-{name}.svg').write_text('<?xml version="1.0" encoding="utf-8"?>\n'+svgs[index])
options=''.join(f'<option value="{i}">{html.escape(d.get("name"))}</option>' for i,d in enumerate(diagrams))
sections=''.join(f'<section data-page="{i}" data-id="{diagrams[i].get("id")}"'+(' hidden' if i else '')+'>'+svg+'</section>' for i,svg in enumerate(svgs))
viewer='''<!doctype html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>RetailVision — Full Chen/EER</title><style>
*{box-sizing:border-box}body{margin:0;background:#e5e7eb;color:#171717;font:15px system-ui}header{height:78px;background:white;border-bottom:1px solid #ccc;display:flex;align-items:center;gap:12px;padding:12px 20px;position:sticky;top:0;z-index:1}select{max-width:44vw}select,button{padding:8px;font:inherit}#stage{height:calc(100vh - 78px);overflow:auto;padding:20px}section{width:max-content;background:white;box-shadow:0 2px 12px #0002}svg{display:block}span{white-space:nowrap}a{color:#1456a0} @media(max-width:800px){header{height:auto;flex-wrap:wrap}#stage{height:80vh}}
</style><header><strong>RetailVision · Chen/EER đầy đủ</strong><select aria-label="Trang sơ đồ" id="pages">OPTIONS</select><button id="out" aria-label="Thu nhỏ">−</button><span id="scale"></span><button id="in" aria-label="Phóng to">+</button><button id="fit">Vừa chiều rộng</button><button id="actual">100%</button><a href="retailvision-eerd.drawio" download>Tải draw.io</a></header><main id="stage">SECTIONS</main>
<script>const stage=document.querySelector('#stage'),sections=[...document.querySelectorAll('section')],picker=document.querySelector('#pages');let current=0,scale=1;
function draw(){const svg=sections[current].querySelector('svg'),v=svg.viewBox.baseVal;svg.style.width=(v.width*scale)+'px';svg.style.height=(v.height*scale)+'px';document.querySelector('#scale').textContent=Math.round(scale*100)+'%'}
function fit(){scale=Math.min(1,(stage.clientWidth-40)/sections[current].querySelector('svg').viewBox.baseVal.width);draw()}
picker.onchange=()=>{sections[current].hidden=true;current=+picker.value;sections[current].hidden=false;stage.scrollTop=0;stage.scrollLeft=0;fit()};
document.querySelector('#fit').onclick=fit;document.querySelector('#actual').onclick=()=>{scale=1;draw()};document.querySelector('#in').onclick=()=>{scale=Math.min(3,scale*1.3);draw()};document.querySelector('#out').onclick=()=>{scale=Math.max(.05,scale/1.3);draw()};
const params=new URLSearchParams(location.search),initial=Number(params.get('page')||0);if(initial>=0&&initial<sections.length){picker.value=String(initial);picker.onchange()}else fit();if(params.has('zoom')){scale=Math.max(.05,Math.min(3,Number(params.get('zoom'))));draw()}
for(const link of document.querySelectorAll('svg a[href^="#full-"]'))link.onclick=e=>{e.preventDefault();const i=sections.findIndex(s=>s.dataset.id===link.getAttribute('href').slice(1));if(i>=0){picker.value=String(i);picker.onchange()}};
</script></html>'''
(BASE/'retailvision-eerd-preview.html').write_text(viewer.replace('OPTIONS',options).replace('SECTIONS',sections))
print('Exported complete SVG + interactive local HTML viewer,',len(diagrams),'pages.')
