"""Rectilinear routing and geometry checks for the editable Chen diagrams."""
from bisect import bisect_left, bisect_right
import heapq
import itertools
import math
import re
import xml.etree.ElementTree as ET


def box(cell):
    g = cell.find('mxGeometry')
    x,y,w,h = (float(g.get(k)) for k in ('x','y','width','height'))
    return x,y,x+w,y+h


def segment_hits(a, b, rect):
    """Open rectangle intersection; travelling along its boundary is allowed."""
    left,top,right,bottom = rect
    lo,hi = 0.0,1.0
    for start,delta,low,high in ((a[0],b[0]-a[0],left,right),
                                (a[1],b[1]-a[1],top,bottom)):
        if abs(delta) < 1e-9:
            if not low < start < high:
                return False
        else:
            t1,t2 = sorted(((low-start)/delta,(high-start)/delta))
            lo,hi = max(lo,t1),min(hi,t2)
    return lo+1e-8 < hi


def simplify(route):
    result = []
    for pt in route:
        if result and math.dist(result[-1],pt) < 1e-7:
            continue
        while len(result) >= 2:
            a,b = result[-2:]
            ab,bc = (b[0]-a[0],b[1]-a[1]),(pt[0]-b[0],pt[1]-b[1])
            if abs(ab[0]*bc[1]-ab[1]*bc[0]) > 1e-6 or ab[0]*bc[0]+ab[1]*bc[1] <= 0:
                break
            result.pop()
        result.append(pt)
    return result


def offset_route(route, distance):
    normals=[]
    for a,b in zip(route,route[1:]):
        length=math.dist(a,b)
        normals.append((-(b[1]-a[1])/length,(b[0]-a[0])/length))
    shifted=[]
    for i,(x,y) in enumerate(route):
        n = (normals[0] if i == 0 else normals[-1] if i == len(route)-1
             else tuple(a+b for a,b in zip(normals[i-1],normals[i])))
        shifted.append((x+n[0]*distance,y+n[1]*distance))
    return shifted


def set_route(cell, route, cells):
    g=cell.find('mxGeometry')
    for arr in list(g.findall('Array')):
        g.remove(arr)
    if len(route)>2:
        arr=ET.SubElement(g,'Array',{'as':'points'})
        for x,y in route[1:-1]:
            ET.SubElement(arr,'mxPoint',x=str(round(x,3)),y=str(round(y,3)))
    style=re.sub(r'(?:exit|entry)(?:X|Y|Perimeter)=[^;]*;', '', cell.get('style',''))
    for name,prefix,pt in ((cell.get('source'),'exit',route[0]),(cell.get('target'),'entry',route[-1])):
        x,y,right,bottom=box(cells[name])
        style += f'{prefix}X={(pt[0]-x)/(right-x)};{prefix}Y={(pt[1]-y)/(bottom-y)};{prefix}Perimeter=0;'
    cell.set('style',style)


class Router:
    clearance=16

    def __init__(self, page, cells):
        self.page,self.cells=page,cells
        self.rects={}
        for name,c in cells.items():
            if c.get('vertex')!='1' or c.get('cardinality') is not None:
                continue
            rect=box(c)
            if c.get('style','').startswith('text;') and rect[1]<220:
                continue
            pad=self.clearance
            self.rects[name]=(rect[0]-pad,rect[1]-pad,rect[2]+pad,rect[3]+pad)
        xs,ys={32.0,float(page['width']-32)},{240.0,float(page['height']-32)}
        self.ports={}
        for name,c in cells.items():
            if c.get('vertex')!='1' or c.get('style','').startswith('text;'):
                continue
            x,y,right,bottom=box(c)
            cx,cy=(x+right)/2,(y+bottom)/2
            pad=self.clearance
            candidates=[((cx,y),(cx,y-pad),0,2),
                        ((cx,bottom),(cx,bottom+pad),0,2),
                        ((x,cy),(x-pad,cy),90,1),
                        ((right,cy),(right+pad,cy),90,1)]
            if c.get('definition')=='complete':
                # Reserve the left/right midpoints for the attribute fans.
                candidates=candidates[:2]
                for offset in (-70,70):
                    candidates.extend([((cx+offset,y),(cx+offset,y-pad),25,2),
                                       ((cx+offset,bottom),(cx+offset,bottom+pad),25,2)])
                for other in cells.values():
                    if not (other.get('source_fk') or other.get('overview_fk')):
                        continue
                    left,_,r,_=box(other)
                    aligned=(left+r)/2
                    if x+20<aligned<right-20:
                        candidates.extend([((aligned,y),(aligned,y-pad),10,2),
                                           ((aligned,bottom),(aligned,bottom+pad),10,2)])
            self.ports[name]=candidates
            for _,escape,_,_ in candidates:
                xs.add(escape[0]);ys.add(escape[1])
        for left,top,right,bottom in self.rects.values():
            xs.update((left,right));ys.update((top,bottom))
        self.xs=sorted(x for x in xs if 32<=x<=page['width']-32)
        self.ys=sorted(y for y in ys if 240<=y<=page['height']-32)
        self.xi={x:i for i,x in enumerate(self.xs)}
        self.yi={y:i for i,y in enumerate(self.ys)}
        nx,ny=len(self.xs),len(self.ys)
        self.horizontal=[bytearray(nx-1) for _ in range(ny)]
        self.vertical=[bytearray(ny-1) for _ in range(nx)]
        for left,top,right,bottom in self.rects.values():
            xa,xb=bisect_left(self.xs,left),bisect_left(self.xs,right)
            ya,yb=bisect_left(self.ys,top),bisect_left(self.ys,bottom)
            # Grid coordinates include every obstacle boundary. A segment
            # between adjacent coordinates therefore cannot skip an obstacle.
            for j in range(bisect_right(self.ys,top),bisect_left(self.ys,bottom)):
                self.horizontal[j][xa:xb]=b'\1'*(xb-xa)
            for i in range(bisect_right(self.xs,left),bisect_left(self.xs,right)):
                self.vertical[i][ya:yb]=b'\1'*(yb-ya)

    def usable_ports(self, name):
        result=[]
        for boundary,escape,penalty,direction in self.ports[name]:
            if escape[0] not in self.xi or escape[1] not in self.yi:
                continue
            if any(other!=name and (segment_hits(boundary,escape,r) or
                   r[0]<escape[0]<r[2] and r[1]<escape[1]<r[3])
                   for other,r in self.rects.items()):
                continue
            result.append((boundary,escape,penalty,direction))
        return result

    def route(self, source, target):
        starts,ends=self.usable_ports(source),self.usable_ports(target)
        assert starts and ends,('No clear connector port',source,target)
        goals={(self.xi[e[1][0]],self.yi[e[1][1]]):e for e in ends}
        serial=itertools.count()
        queue=[];cost={};previous={};origin={}

        def heuristic(i,j):
            x,y=self.xs[i],self.ys[j]
            return min(abs(x-e[1][0])+abs(y-e[1][1]) for e in ends)

        for port in starts:
            i,j=self.xi[port[1][0]],self.yi[port[1][1]]
            state=(i,j,port[3]);g=port[2]
            if g>=cost.get(state,float('inf')):
                continue
            cost[state]=g;origin[state]=port
            heapq.heappush(queue,(g+heuristic(i,j),next(serial),g,state))
        winner=None;best=float('inf')
        while queue:
            estimate,_,g,state=heapq.heappop(queue)
            if g!=cost.get(state) or estimate>=best:
                continue
            i,j,direction=state
            if (i,j) in goals:
                end=goals[(i,j)]
                total=g+(0 if direction==end[3] else 65)
                if total<best:
                    winner,best=state,total
                continue
            for ni,nj,nd,blocked in (
                (i-1,j,1,i==0 or self.horizontal[j][i-1]),
                (i+1,j,1,i==len(self.xs)-1 or self.horizontal[j][i]),
                (i,j-1,2,j==0 or self.vertical[i][j-1]),
                (i,j+1,2,j==len(self.ys)-1 or self.vertical[i][j])):
                if blocked:
                    continue
                distance=abs(self.xs[ni]-self.xs[i])+abs(self.ys[nj]-self.ys[j])
                ng=g+distance+(65 if nd!=direction else 0)
                nxt=(ni,nj,nd)
                if ng>=cost.get(nxt,float('inf')):
                    continue
                cost[nxt]=ng;previous[nxt]=state;origin[nxt]=origin[state]
                heapq.heappush(queue,(ng+heuristic(ni,nj),next(serial),ng,nxt))
        assert winner is not None,('No obstacle-free route',source,target)
        state=winner;path=[]
        while True:
            path.append((self.xs[state[0]],self.ys[state[1]]))
            if state not in previous:
                break
            state=previous[state]
        start=origin[winner];end=goals[winner[:2]]
        return simplify([start[0],*reversed(path),end[0]])


def move_cardinality(page, cells, line, route):
    label=next((c for c in cells.values() if c.get('cardinality') and
                c.get('relation')==line.get('relation') and
                c.get('participation_side')==line.get('participation_side')),None)
    if label is None:
        return
    obstacles=[box(c) for c in cells.values() if c.get('vertex')=='1' and c is not label
               and (c.get('cardinality') is None or c.get('cardinality_placed')=='true')
               and not (c.get('style','').startswith('text;') and box(c)[1]<220)]
    route=list(reversed(route))
    length_total=sum(math.dist(a,b) for a,b in zip(route,route[1:]))
    for distance in (min(35,length_total/2),55,75,95,115):
        remaining=distance
        for a,b in zip(route,route[1:]):
            length=math.dist(a,b)
            if remaining>length:
                remaining-=length
                continue
            ux,uy=(b[0]-a[0])/length,(b[1]-a[1])/length
            for offset in (-28,28,-18,18,-45,45,-62,62):
                x=a[0]+remaining*ux-offset*uy-20
                y=a[1]+remaining*uy+offset*ux-17
                if any(x<r and x+40>l and y<bt and y+34>t for l,t,r,bt in obstacles):
                    continue
                g=label.find('mxGeometry');g.set('x',str(round(x,2)));g.set('y',str(round(y,2)))
                label.set('cardinality_placed','true')
                return
            break
    raise AssertionError(('No space for cardinality',page['title'],line.get('relation'),route))


def route_page(page):
    cells={c.get('id'):c for c in page['root']}
    router=Router(page,cells)
    groups={}
    for c in cells.values():
        if c.get('edge')!='1' or cells[c.get('target')].get('source_field'):
            continue
        key=(c.get('source'),c.get('target'),c.get('relation'),c.get('participation_side'))
        groups.setdefault(key,[]).append(c)
    for (source,target,_,_),lines in groups.items():
        route=router.route(source,target)
        for i,line in enumerate(lines):
            shifted=offset_route(route,(-4 if i==0 else 4) if len(lines)==2 else 0)
            set_route(line,shifted,cells)
        move_cardinality(page,cells,lines[0],route)


def edge_route(cell, cells):
    def port(name,prefix,toward):
        c=cells[name];x,y,right,bottom=box(c)
        cx,cy=(x+right)/2,(y+bottom)/2
        style=cell.get('style','')
        px=re.search(prefix+r'X=([^;]+)',style)
        py=re.search(prefix+r'Y=([^;]+)',style)
        if px and py:
            return x+float(px[1])*(right-x),y+float(py[1])*(bottom-y)
        dx,dy=toward[0]-cx,toward[1]-cy
        if 'shape=ellipse;' in c.get('style',''):
            scale=1/math.sqrt((dx/((right-x)/2))**2+(dy/((bottom-y)/2))**2)
        elif 'shape=rhombus;' in c.get('style',''):
            scale=1/(abs(dx)/((right-x)/2)+abs(dy)/((bottom-y)/2))
        else:
            scale=min(((right-x)/2)/abs(dx) if dx else 1e20,((bottom-y)/2)/abs(dy) if dy else 1e20)
        return cx+scale*dx,cy+scale*dy
    def center(name):
        x,y,right,bottom=box(cells[name]);return (x+right)/2,(y+bottom)/2
    a,b=cell.get('source'),cell.get('target')
    pts=[(float(p.get('x')),float(p.get('y'))) for p in cell.findall('.//mxPoint')]
    return [port(a,'exit',pts[0] if pts else center(b)),*pts,
            port(b,'entry',pts[-1] if pts else center(a))]


def verify_clear_edges(page):
    cells={c.get('id'):c for c in page['root']}
    shapes={name:box(c) for name,c in cells.items() if c.get('vertex')=='1'
            and not c.get('style','').startswith('text;')}
    for line in cells.values():
        if line.get('edge')!='1':
            continue
        route=edge_route(line,cells)
        for name,rect in shapes.items():
            if name in (line.get('source'),line.get('target')):
                continue
            assert not any(segment_hits(a,b,rect) for a,b in zip(route,route[1:])), (
                page['title'],line.get('relation') or line.get('id'),cells[name].get('value'),'edge hidden by shape')
