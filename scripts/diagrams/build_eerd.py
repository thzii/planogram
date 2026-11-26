#!/usr/bin/env python3
"""Build and check the complete source-backed Chen/EER diagram (stdlib only)."""
from pathlib import Path
from collections import Counter
import html
import hashlib
import json
import math
import re
import textwrap
import xml.etree.ElementTree as ET
from route_eerd import route_page, verify_clear_edges

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'docs/diagrams'
JAVA = ROOT / 'backend/planogram-backend/src/main/java/com/planogram/planogrambackend'
SCHEMA = ROOT / 'backend/planogram-backend/database/schema.sql'


def parse_sql():
    source = SCHEMA.read_text()
    tables, fks = {}, []

    def foreign_keys(table, body):
        for m in re.finditer(
            r'CONSTRAINT\s+(\w+)\s+FOREIGN KEY\s*\((\w+)\)\s*'
            r'REFERENCES\s+`?(\w+)`?\s*\((\w+)\)\s*'
            r'ON UPDATE\s+(CASCADE|RESTRICT|SET NULL)\s+ON DELETE\s+(CASCADE|RESTRICT|SET NULL)', body):
            name, col, parent, key, update, delete = m.groups()
            fks.append(dict(name=name, child=table, column=col, parent=parent,
                            parent_column=key, on_update=update, on_delete=delete))

    for m in re.finditer(r'CREATE TABLE\s+`?(\w+)`?\s*\((.*?)\)\s*ENGINE=', source, re.S):
        name, body = m.groups()
        cols = []
        for line in body.splitlines():
            c = re.match(r'\s*(\w+)\s+((?:VARCHAR|CHAR|DECIMAL)\([^)]+\)|ENUM\([^)]+\)|'
                         r'LONGTEXT|TEXT|DATETIME|DATE|BOOLEAN|BIGINT(?: UNSIGNED)?|INT(?: UNSIGNED)?)\s+'
                         r'(NOT NULL|NULL)(.*)', line)
            if c:
                col, typ, null, suffix = c.groups()
                cols.append(dict(name=col, type=typ, nullable=null == 'NULL', definition=line.strip().rstrip(',')))
        pk = re.search(r'PRIMARY KEY\s*\(([^)]+)\)', body)[1].replace(' ', '').split(',')
        unique = {u[0]: re.sub(r'\s+', '', u[1]).split(',')
                  for u in re.findall(r'UNIQUE KEY\s+(\w+)\s*\(([^)]+)\)', body)}
        indexes = {u[0]: re.sub(r'\s+', '', u[1]).split(',')
                   for u in re.findall(r'(?m)^\s*INDEX\s+(\w+)\s*\(([^)]+)\)', body)}
        tables[name] = dict(fields=cols, pk=pk, unique=unique, indexes=indexes)
        foreign_keys(name, body)
    for m in re.finditer(r'ALTER TABLE\s+`?(\w+)`?\s+(.*?);', source, re.S):
        foreign_keys(m[1], m[2])
    # Independently count declarations so unsupported SQL syntax cannot silently disappear.
    assert len(tables) == len(re.findall(r'(?m)^CREATE TABLE\b', source))
    assert len(fks) == len(re.findall(r'\bFOREIGN KEY\s*\(', source))
    for name, t in tables.items():
        body = re.search(r'CREATE TABLE\s+`?' + name + r'`?\s*\((.*?)\)\s*ENGINE=', source, re.S)[1]
        declarations = [s.strip().split()[0] for s in body.splitlines()
                        if re.match(r'\s*\w+\s+(?:VARCHAR|CHAR|DECIMAL|ENUM|TEXT|LONGTEXT|DATETIME|DATE|BOOLEAN|BIGINT|INT)\b', s)]
        assert declarations == [f['name'] for f in t['fields']], name
    return tables, fks


def parse_java():
    classes = {}
    paths = sorted(set(JAVA.glob('*/document/**/*.java')) | set(JAVA.glob('*/entity/*.java')))
    paths += sorted((JAVA / 'common/entity').glob('*.java'))
    for path in paths:
        raw = path.read_text()
        source = re.sub(r'/\*.*?\*/|//[^\n]*', '', raw, flags=re.S)
        for m in re.finditer(r'public\s+(?:static\s+|abstract\s+)?class\s+(\w+)([^{}]*)\{', source):
            name = m[1]
            end, depth = m.end(), 1
            while depth:
                depth += (source[end] == '{') - (source[end] == '}')
                end += 1
            body = source[m.end():end-1]
            fields, previous = [], 0
            for fm in re.finditer(r'private\s+([\w<>, ?]+)\s+(\w+)\s*(?:=[^;]+)?;', body):
                if body[:fm.start()].count('{') != body[:fm.start()].count('}'):
                    continue
                annotations = body[previous:fm.start()]
                previous = fm.end()
                typ, field = fm.groups()
                mapping = re.findall(r'@Field\("([^"]+)"\)', annotations)
                column = re.findall(r'@(?:Column|JoinColumn)\(name\s*=\s*"([^"]+)"', annotations)
                physical = mapping[-1] if mapping else ('_id' if re.search(r'@Id\b', annotations) else field)
                fields.append(dict(name=physical, type=typ, java_name=field,
                                   column=column[-1] if column else None,
                                   inverse='@OneToMany' in annotations,
                                   embedded_id='@EmbeddedId' in annotations,
                                   annotations=annotations.strip()))
            prefix = source[:m.start()]
            coll = re.search(r'@Document\(collection\s*=\s*"([^"]+)"\)', prefix)
            table = re.search(r'@Table\(name\s*=\s*"`?([^"`]+)`?"', prefix)
            extends = re.search(r'extends\s+(\w+)', m[2])
            classes[name] = dict(fields=fields, collection=coll[1] if coll else None,
                                 table=table[1] if table else None,
                                 extends=extends[1] if extends else None,
                                 source=str(path.relative_to(ROOT)))
    return classes


tables, foreign_keys = parse_sql()
classes = parse_java()
documents = {n: c for n, c in classes.items() if c['collection']}
embedded = {n: c for n, c in classes.items() if '/document/' in c['source'] and not c['collection']}

# Conceptual identifiers use existing mandatory, owner-scoped business keys.
# Surrogate SQL PKs remain in the drawing/inventory as technical attributes.
weak_entities = {
    'product': dict(owner='organization', owner_column='OrgID', partial_key=['SKU_Code'],
                    identifying_fk='fk_product_organization'),
    'planogram': dict(owner='store', owner_column='StoreID', partial_key=['Code'],
                      identifying_fk='fk_planogram_store'),
}
for name, rule in weak_entities.items():
    identifier=[rule['owner_column'],*rule['partial_key']]
    assert identifier in tables[name]['unique'].values()
    assert all(not field['nullable'] for field in tables[name]['fields'] if field['name'] in identifier)
    assert any(f['name']==rule['identifying_fk'] and f['parent']==rule['owner'] and f['child']==name
               for f in foreign_keys)


def jpa_columns(name):
    c = classes[name]
    result = set()
    if c['extends']:
        result.update(jpa_columns(c['extends']))
    for f in c['fields']:
        if f['inverse']:
            continue
        if f['embedded_id']:
            result.update(jpa_columns(f['type']))
        elif f['column']:
            result.add(f['column'])
    return result


entities = {n: c for n, c in classes.items() if c['table']}
assert {c['table'] for c in entities.values()} == set(tables)
for n, c in entities.items():
    assert jpa_columns(n) == {f['name'] for f in tables[c['table']]['fields']}, (n, jpa_columns(n))

mx = ET.Element('mxfile', host='app.diagrams.net', agent='Codex', version='24.7.17')
sequence = 0
pages = []
coverage = {}
fk_coverage = {}
embedded_links = []

def page(title, subtitle, width, height):
    ident = f'full-{len(pages)+1}'
    d = ET.SubElement(mx, 'diagram', id=ident, name=title)
    m = ET.SubElement(d, 'mxGraphModel', grid='0', gridSize='10', guides='1', tooltips='1', connect='1',
                      arrows='1', fold='1', page='1', pageScale='1', pageWidth=str(width), pageHeight=str(height),
                      background='#ffffff', math='0', shadow='0')
    r = ET.SubElement(m, 'root')
    ET.SubElement(r, 'mxCell', id='0'); ET.SubElement(r, 'mxCell', id='1', parent='0')
    data = dict(id=ident, title=title, root=r, width=width, height=height,
                auto_route=title.startswith(('01','10','11','12')))
    pages.append(data)
    shape(data, title, 60, 25, width-120, 60, 'text', size=30)
    shape(data, subtitle, 60, 95, width-120, 120, 'text', size=18)
    return data


def shape(p, label, x, y, w, h, kind='rectangle', key=False, multi=False, size=18, tooltip=None, partial=False, **metadata):
    global sequence
    sequence += 1
    ident = f's{sequence}'
    style = (f'shape={kind};html=1;whiteSpace=wrap;rounded=0;fillColor=#ffffff;strokeColor=#222222;'
             f'strokeWidth=1.5;fontColor=#111111;fontFamily=Helvetica;fontSize={size};align=center;verticalAlign=middle;')
    if multi:
        style += 'double=1;'
    if kind in ('rectangle','ext'):
        style += 'fontStyle=1;'
    if partial:
        # Native draw.io Weak Key Attribute: underline + dotted underline (4|16).
        style += 'fontStyle=20;'
    if kind == 'text':
        style = f'text;html=1;whiteSpace=wrap;align=left;verticalAlign=top;fontFamily=Helvetica;fontSize={size};fontColor=#222222;'
    value = html.escape(label).replace('\n', '<br>')
    if key:
        first, *rest = value.split('<br>')
        value = '<u>' + first + '</u>' + ('<br>'+'<br>'.join(rest) if rest else '')
    attributes = dict(id=ident, value=value, style=style, vertex='1', parent='1', **metadata)
    if tooltip:
        attributes['tooltip'] = tooltip
    c = ET.SubElement(p['root'], 'mxCell', attributes)
    ET.SubElement(c, 'mxGeometry', x=str(round(x, 2)), y=str(round(y, 2)), width=str(w), height=str(h), **{'as': 'geometry'})
    return ident


def edge(p, a, b, label='', points=(), double=False, dashed=False, **metadata):
    global sequence
    sequence += 1
    st = ('endArrow=none;startArrow=none;html=1;rounded=0;strokeColor=#222222;strokeWidth=1.5;'
          'fontFamily=Helvetica;fontSize=17;labelBackgroundColor=#ffffff;')
    if double:
        st += 'shape=link;'
    if dashed:
        st += 'dashed=1;'
    c = ET.SubElement(p['root'], 'mxCell', id=f's{sequence}', value=html.escape(label), style=st,
                      edge='1', parent='1', source=a, target=b, **metadata)
    g = ET.SubElement(c, 'mxGeometry', relative='1', **{'as': 'geometry'})
    if points:
        ar = ET.SubElement(g, 'Array', **{'as': 'points'})
        for x, y in points:
            ET.SubElement(ar, 'mxPoint', x=str(x), y=str(y))
    return c


def full_object(p, name, model, cx, cy, kind='sql', poster=False):
    """One individually traceable ellipse per persisted attribute, no filtering."""
    sql = kind == 'sql'
    embedded_object = kind == 'embedded'
    weak = weak_entities.get(name) if sql else None
    scope = ('sql.' if sql else 'mongo.') + name
    title = textwrap.fill(name.replace('_',' ').upper(),width=19,break_long_words=False) if sql and poster else name if sql else model.get('collection') or name + '\n{embedded object}'
    root_id = shape(p, title, cx-145, cy-50, 290, 100,
                    'ellipse' if embedded_object else 'ext' if weak else 'rectangle',
                    multi=bool(weak),
                    source_scope=scope, definition='complete',size=24 if poster else 18)
    if weak:
        cell=next(c for c in p['root'] if c.get('id')==root_id)
        cell.set('weak_owner',weak['owner'])
        cell.set('style',cell.get('style')+'margin=6;')
    primary_definition = scope not in coverage
    if primary_definition:
        coverage[scope] = dict(page=p['title'], page_id=p['id'], fields=[], entity_id=root_id)
    count = len(model['fields'])
    left_count = math.ceil(count/2)
    groups = [model['fields'][:left_count], model['fields'][left_count:]]
    fk_columns = {f['column'] for f in foreign_keys if f['child'] == name} if sql else set()
    for side, group in zip([-1, 1], groups):
        for i, field in enumerate(group):
            label, typ = field['name'], field['type']
            multi = typ.startswith('List<') if not sql else False
            child_type = re.sub(r'^List<(.*)>$', r'\1', typ)
            physical_key = label in model['pk'] if sql else label == '_id'
            key = physical_key and not weak
            partial = bool(weak and label in weak['partial_key'])
            suffix = (' [surrogate PK]' if physical_key and weak else ' [PK]' if key else '') + (' [FK]' if label in fk_columns else '')
            null = ' · NULL' if sql and field['nullable'] else (' · NOT NULL' if sql else '')
            shorttype = 'ENUM' if typ.startswith('ENUM(') else typ
            value = label if poster else label + suffix + '\n' + shorttype + null
            if child_type in embedded:
                value += '\n↪ ' + child_type + ' (detail)'
            attr_width=300 if poster else 330
            if poster:
                top_count = math.ceil(len(group)/2)
                upper = i < top_count
                rank = i if upper else i-top_count
                # A stable, slightly asymmetric leaf arc, rather than two
                # identical columns. Keep horizontal/vertical relation lanes free.
                seed = hashlib.sha256(f'{scope}:{side}:{upper}'.encode()).digest()
                start = 138 + seed[0] % 19
                offset_y = (start + rank*88) * (-1 if upper else 1)
                reach = 430*math.sqrt(1-(abs(offset_y)/640)**2)
                reach += (seed[1] % 17)-8
                ay = cy + offset_y - 36
            else:
                ay = cy + (i-(len(group)-1)/2)*100 - 36
                reach = 465 - 45*(abs(ay+36-cy)/max(100,len(group)*50))**2
            ax = cx + side*reach - attr_width/2
            tooltip=field.get('definition') or f"{model['source']}\n{field['java_name']} : {typ}"
            if physical_key and weak:
                tooltip += '\nPhysical surrogate PK; conceptual identifier: '+', '.join([weak['owner_column'],*weak['partial_key']])
            attr_id = shape(p, value, ax, ay, attr_width, 72, 'ellipse', key=key, partial=partial, multi=multi, size=22 if poster else 15,
                            tooltip=tooltip,
                            source_scope=scope, source_field=label, source_type=typ)
            if partial:
                next(c for c in p['root'] if c.get('id')==attr_id).set('partial_key','true')
            exit_y = .5
            spoke = edge(p, root_id, attr_id)
            # Anchor at the inward-facing oval edge, so steep spokes remain in
            # the empty centre corridor instead of crossing other attributes.
            # Exactly one midpoint per side for every attribute in that fan.
            spoke.set('style', spoke.get('style') +
                      'curved=0;'
                      f'exitX={0 if side < 0 else 1};exitY={exit_y};exitPerimeter=0;'
                      f'entryX={1 if side < 0 else 0};entryY=0.5;entryPerimeter=0;')
            if primary_definition:
                coverage[scope]['fields'].append(dict(name=label, type=typ, shape_id=attr_id))
            if child_type in embedded:
                embedded_links.append((p, attr_id, child_type, scope, label, multi))
    if sql:
        unique = '; '.join('UQ ('+', '.join(cols)+')' for cols in model['unique'].values())
        text = f"{len(model['fields'])} attributes · PK ({', '.join(model['pk'])})"
        if unique:
            text += '\n'+unique
        if not poster:
            shape(p, text, cx-630, cy+410, 530, 90, 'text', size=16)
        next(c for c in p['root'] if c.get('id') == root_id).set('tooltip',
            text+'\nIndexes: '+json.dumps(model['indexes']))
    else:
        shape(p, f"{len(model['fields'])} attributes · source: {Path(model['source']).name}",
              cx-590, cy+(max(map(len,groups))-1)*50+100, 1180, 60, 'text', size=16)
    return root_id


def semantic_name(fk):
    by_pair = {
        ('organization','store'): 'Owns', ('organization','user'): 'Has member',
        ('organization','product'): 'Owns', ('user','user_store'): 'Receives\nassignment',
        ('store','user_store'): 'Is assigned', ('brand','product'): 'Brands',
        ('category','product'): 'Classifies', ('product','product_image'): 'Has reference',
        ('product_image','product_image_embedding'): 'Encoded by', ('store','planogram'): 'Uses',
        ('planogram','planogram_product'): 'Contains', ('product','planogram_product'): 'Appears in',
        ('user','user_session'): 'Opens', ('user','password_reset_token'): 'Requests',
        ('user','organization_registration'): 'Reviews',
    }
    if fk['column'] in {'CreatedBy','UpdatedBy','AssignedBy'}:
        return {'CreatedBy':'Creates','UpdatedBy':'Updates','AssignedBy':'Assigns'}[fk['column']]
    return by_pair[(fk['parent'],fk['child'])]


def bounds(p, ident):
    c = next(c for c in p['root'] if c.get('id') == ident)
    g = c.find('mxGeometry')
    return tuple(float(g.get(k)) for k in ('x','y','width','height'))


def endpoint(p, ident, toward):
    x,y,w,h = bounds(p,ident)
    cx,cy = x+w/2,y+h/2
    dx,dy = toward[0]-cx,toward[1]-cy
    c = next(c for c in p['root'] if c.get('id') == ident)
    if 'shape=rhombus;' in c.get('style',''):
        ratio = 1/(abs(dx)/(w/2)+abs(dy)/(h/2))
    else:
        ratio = min((w/2)/abs(dx) if dx else 1e20,(h/2)/abs(dy) if dy else 1e20)
    return cx+ratio*dx,cy+ratio*dy


def participation(p, entity, diamond, cardinality, total=False, via=(), relation=None, side=None):
    """Chen participation rendered as real parallel edges, never crow's-foot markers."""
    ex,ey,ew,eh = bounds(p,entity)
    dx,dy,dw,dh = bounds(p,diamond)
    entity_center = (ex+ew/2,ey+eh/2)
    diamond_center = (dx+dw/2,dy+dh/2)
    start = endpoint(p,entity,via[0] if via else diamond_center)
    if via:
        # Keep an offset route vertical/horizontal right up to the entity,
        # rather than clipping a diagonal ray from its centre.
        vx,vy = via[0]
        if ex <= vx <= ex+ew and (vy < ey or vy > ey+eh):
            start = (vx, ey if vy < ey else ey+eh)
        elif ey <= vy <= ey+eh and (vx < ex or vx > ex+ew):
            start = (ex if vx < ex else ex+ew, vy)
    path = [start,*via,
            endpoint(p,diamond,via[-1] if via else entity_center)]
    # Remove redundant collinear bends before offsetting the two mandatory
    # strokes, so both stay truly horizontal/vertical between corners.
    clean = []
    for point in path:
        while len(clean) >= 2:
            a,b = clean[-2:]
            ab = (b[0]-a[0],b[1]-a[1])
            bc = (point[0]-b[0],point[1]-b[1])
            if abs(ab[0]*bc[1]-ab[1]*bc[0]) > 1e-6 or ab[0]*bc[0]+ab[1]*bc[1] <= 0:
                break
            clean.pop()
        clean.append(point)
    path = clean
    # Offset both participation strokes together, retaining the same rounded route.
    offsets = [-4,4] if total else [0]
    for index, offset in enumerate(offsets):
        directions = []
        for a,b in zip(path,path[1:]):
            length = math.dist(a,b)
            assert length > 0
            directions.append((-(b[1]-a[1])/length,(b[0]-a[0])/length))
        shifted = []
        for i,pt in enumerate(path):
            if i == 0: normal = directions[0]
            elif i == len(path)-1: normal = directions[-1]
            else: normal = (directions[i-1][0]+directions[i][0],directions[i-1][1]+directions[i][1])
            shifted.append((pt[0]+normal[0]*offset,pt[1]+normal[1]*offset))
        line = edge(p,entity,diamond,points=shifted[1:-1],
                    participation='total' if total else 'partial',
                    participation_side=side or '', relation=relation or '', parallel=str(index))
        sx,sy = shifted[0]; tx,ty = shifted[-1]
        line.set('style',line.get('style')+
                 f'exitX={(sx-ex)/ew};exitY={(sy-ey)/eh};exitPerimeter=0;'
                 f'entryX={(tx-dx)/dw};entryY={(ty-dy)/dh};entryPerimeter=0;')
    # Cardinality belongs beside the relationship diamond, on its respective arm.
    a,b = path[-1],path[-2]
    distance = math.dist(a,b)
    ux,uy = (b[0]-a[0])/distance,(b[1]-a[1])/distance
    px,py = a[0]+60*ux+25*uy,a[1]+60*uy-25*ux
    label = shape(p,cardinality,px-20,py-17,40,34,'text',size=23, cardinality=cardinality,
                  relation=relation or '',participation_side=side or '')
    cell = next(c for c in p['root'] if c.get('id') == label)
    cell.set('style',cell.get('style')+'align=center;fontStyle=1;')


def chen_relation(p, fk, parent, child, cx, cy, parent_via=(), child_via=(), complete=False):
    if p['auto_route']:
        # Place the verb diamond in a nearby free corridor, rather than under
        # an attribute merely because it is the arithmetic midpoint.
        obstacles=[]
        for c in p['root']:
            if c.get('vertex')=='1' and not c.get('style','').startswith('text;'):
                x,y,w,h=bounds(p,c.get('id'))
                obstacles.append((x-20,y-20,x+w+20,y+h+20))
        choices=sorted(((dx,dy) for dx in range(-640,641,40) for dy in range(-640,641,40)),
                       key=lambda pt: (pt[0]**2+pt[1]**2,abs(pt[0])+abs(pt[1])))
        for dx,dy in choices:
            x,y=cx+dx,cy+dy
            if x<160 or x>p['width']-160 or y<300 or y>p['height']-110:
                continue
            if not any(x-120<r and x+120>l and y-65<b and y+65>t for l,t,r,b in obstacles):
                cx,cy=x,y
                break
        else:
            raise AssertionError(('No room for relation diamond',fk['name']))
        parent_via=child_via=()
    metadata = {'source_fk' if complete else 'overview_fk':fk['name']}
    d = shape(p,semantic_name(fk),cx-120,cy-65,240,130,'rhombus',size=20,
              tooltip=f"{fk['name']}\n{fk['child']}.{fk['column']} → {fk['parent']}.{fk['parent_column']}",**metadata)
    if any(rule['identifying_fk']==fk['name'] for rule in weak_entities.values()):
        diamond=next(c for c in p['root'] if c.get('id')==d)
        diamond.set('style',diamond.get('style')+'double=1;')
        diamond.set('identifying_relationship','true')
    nullable = next(f['nullable'] for f in tables[fk['child']]['fields'] if f['name'] == fk['column'])
    participation(p,parent,d,'1',via=parent_via,relation=fk['name'],side='parent')
    participation(p,child,d,'N',total=not nullable,via=child_via,relation=fk['name'],side='child')
    if complete:
        fk_coverage[fk['name']] = dict(page=p['title'],shape_id=d)
    return d


def specialization(p,user,cx,cy,branch_y,centres):
    # Conventional EER specialization circle: d = disjoint. Double superclass
    # participation encodes total coverage; subtypes inherit the UserID key.
    discriminator = shape(p,'d',cx-48,cy-48,96,96,'ellipse',size=30,
                          tooltip='Disjoint, total specialization by User.Role')
    ux,uy,uw,uh = bounds(p,user)
    parent_cx = ux+uw/2
    via = [(parent_cx+90,uy+uh+200),(parent_cx+90,cy-360),(cx,cy-360)] if parent_cx != cx else []
    participation(p,user,discriminator,'',total=True,via=via,relation='ISA-USER',side='supertype')
    shape(p,'ISA · Role\ntotal, disjoint',cx+80,cy-45,300,100,'text',size=22)
    for role,x in zip(['SYSTEM_ADMIN','ADMIN','SALES_MANAGER','FIELD_AGENT'],centres):
        subtype = shape(p,role,x-155,branch_y,310,90,size=22)
        edge(p,discriminator,subtype,points=[(cx,branch_y-250),(x,branch_y-250)],
             subtype_of='user',discriminator='Role')
    return discriminator


def ref(p, name, x, y, fields, target_scope=None, embedded_ref=False):
    """Explicit reference, never counted as a full entity definition."""
    ident = shape(p, name+'\n[reference]', x, y, 280, 85,
                  'ellipse' if embedded_ref else 'rectangle', reference='true')
    if target_scope in coverage:
        next(c for c in p['root'] if c.get('id') == ident).set('link', 'data:page/id,'+coverage[target_scope]['page_id'])
    for i, f in enumerate(fields):
        ax=x+45+(i-(len(fields)-1)/2)*210
        a = shape(p, f, ax, y-105, 190, 60, 'ellipse', key=f in ('_id','UserID','OrgID') or f.endswith('ID'))
        spoke=edge(p, ident, a)
        spoke.set('style',spoke.get('style')+'exitX=0.5;exitY=0;exitPerimeter=0;entryX=0.5;entryY=1;entryPerimeter=0;')
    return ident


def fk_triplet(p, fk, x, y):
    parent, child = fk['parent'], fk['child']
    a = ref(p, parent, x, y, [fk['parent_column']], 'sql.'+parent)
    b = ref(p, child, x+940, y, tables[child]['pk'], 'sql.'+child)
    d = chen_relation(p,fk,a,b,x+585,y+42.5,complete=True)
    shape(p, fk['name']+'\n'+f"{child}.{fk['column']} → {parent}.{fk['parent_column']}\nON UPDATE {fk['on_update']} · ON DELETE {fk['on_delete']}",
          x, y+125, 1220, 110, 'text', size=16)
    fk_coverage[fk['name']] = dict(page=p['title'], shape_id=d)


# Compact, hand-composed domain branches. Orthogonal routing does not require
# entity centres to occupy a uniform lattice.
p = page('01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM',
         'CHEN / EER NOTATION     Solid underline = independent key; dotted underline = partial key     1 / N beside the relationship diamond\n'
         'Single participation line = partial (optional)     Double participation line = total (mandatory)\n'
         'All 14 entities and 152 attributes are retained. USER_STORE and PLANOGRAM_PRODUCT preserve associative identities.\n'
         'Audit relationships, including self-references, use the same notation on sheet 03; MongoDB and embedded definitions follow.', 5800, 4100)
positions = {
    'brand':(650,590),'category':(1880,560),'user_session':(4580,570),'password_reset_token':(4990,1460),
    'product':(1030,1440),'organization':(3250,690),'user':(3680,1600),'organization_registration':(5000,2400),
    'product_image':(650,2390),'store':(2380,2000),'user_store':(3650,2550),
    'product_image_embedding':(1300,3270),'planogram':(2570,3350),'planogram_product':(3890,3450),
}
sql_ids = {n:full_object(p,n,tables[n],*pos,poster=True) for n,pos in positions.items()}
audit_columns = {'CreatedBy','UpdatedBy','AssignedBy','ReviewedBy'}
for fk in foreign_keys:
    if fk['column'] in audit_columns and fk['child'] != 'organization_registration':
        continue
    sx,sy = positions[fk['parent']]; tx,ty = positions[fk['child']]
    dx,dy = (sx+tx)/2,(sy+ty)/2
    parent_via,child_via = (),()
    if fk['parent']=='product' and fk['child']=='planogram_product':
        dx,dy = tx,3910
        parent_via = [(65,sy),(65,dy)]
    elif sx != tx and sy != ty:
        parent_via = [(sx,dy)]
        child_via = [(tx,dy)]
        if fk['parent']=='category':
            child_via=[(tx+90,ty-200),(tx+90,dy)]
        if fk['child']=='password_reset_token':
            parent_via=[(sx+90,sy-200),(sx+90,dy)]
    chen_relation(p,fk,sql_ids[fk['parent']],sql_ids[fk['child']],dx,dy,parent_via,child_via)
specialization(p,sql_ids['user'],4950,2920,3500,[4650,4970,5290,5610])
shape(p,'MODEL NOTES\n'
      'USER ↔ STORE is M:N through USER_STORE; its composite key is (UserID, StoreID).\n'
      'PLANOGRAM ↔ PRODUCT is M:N through PLANOGRAM_PRODUCT; blocks keep their independent PlanogramProductID.\n'
      'PRODUCT is identified conceptually by (OrgID, SKU_Code); PLANOGRAM by (StoreID, Code). Their SQL surrogate IDs remain visible.\n'
      'Double rectangle / diamond = weak entity / identifying relationship. Dotted underline = partial business key. No database constraints were changed.',
      4470,3700,1200,330,'text',size=21)

# Relations are split into business and audit sheets; each real FK occurs exactly once.
audit_columns = {'CreatedBy','UpdatedBy','AssignedBy','ReviewedBy'}
for title, fks in [
    ('02 · SQL — BUSINESS RELATIONSHIPS', [f for f in foreign_keys if f['column'] not in audit_columns]),
    ('03 · SQL — ALL AUDIT & REVIEW RELATIONSHIPS', [f for f in foreign_keys if f['column'] in audit_columns]),
]:
    rows = math.ceil(len(fks)/3)
    p = page(title,
             'Verb-named relationship diamonds; underlined physical keys; 1 / N maximum cardinalities beside their diamonds.\n'
             'Single line = partial participation. Double line = total participation (child FK is NOT NULL).\n'
             'Reference entities link to complete definitions on sheet 01. Every FK is identified below its relationship, including audit/self-reference.', 4300, 320+rows*470)
    for i, fk in enumerate(fks):
        fk_triplet(p, fk, 80+(i%3)*1400, 420+(i//3)*470)

p = page('04 · MONGODB — ALL COLLECTION ATTRIBUTES',
         'All four @Document collections, with one oval for EVERY declared persisted field. _id is the document key; SessionID is not assumed unique.\n'
         'Double oval = list. Object-valued ovals link to the complete embedded definition on pages 05–06. Map values remain dynamic.\n'
         'Types are Java model types; Mongo nullability is not constrained by these classes. Layout, Context, snapshot and results are fully expanded on the following pages.', 2750, 2600)
docorder = ['PlanogramConfig','AnalysisSession','UserAnnotation','SystemAuditLog']
for i, name in enumerate(docorder):
    full_object(p, name, documents[name], 700+(i%2)*1350, 850+(i//2)*1250, 'mongo')

compliance_names = ['ComplianceResult','ProductResult','ExpectedBlockResult','ObservedBlockResult','BoundingBoxSnapshot','MatchedBlockResult']
base_names = [n for n in embedded if n not in compliance_names]
for title, names, cols, pitch_y in [
    ('05 · MONGODB — COMPLETE EMBEDDED OBJECTS', base_names, 3, 1100),
    ('06 · MONGODB — COMPLETE COMPLIANCE RESULT', compliance_names, 3, 1450),
]:
    p = page(title,
             'Each centre OVAL is an embedded/composite object, not an independent collection. Every child oval is one declared field.\n'
             'Names follow @Field, otherwise the Java field name. Lists use double ovals. Click an object-valued field to open its definition.\n'
             'All nested types are included, even internal static classes and product/block/bounding-box snapshots. No fields are grouped or omitted.', cols*1350+150, 300+math.ceil(len(names)/cols)*pitch_y)
    for i, name in enumerate(names):
        first_y=1050 if name in compliance_names else 800
        full_object(p, name, embedded[name], 700+(i%cols)*1350, first_y+(i//cols)*pitch_y, 'embedded')

# Wire all nested field ovals to their complete definitions and preserve a source-owned index.
for pg, attr, child, scope, field, multi in embedded_links:
    next(c for c in pg['root'] if c.get('id') == attr).set('link', 'data:page/id,'+coverage['mongo.'+child]['page_id'])

links = [
    ('PlanogramConfig','OrgID','organization','OrgID'),
    ('PlanogramConfig','PlanogramID','planogram','PlanogramID'),
    ('PlanogramConfig','CompetitorProducts[]','product','ProductID'),
    ('SessionContext','OrgID','organization','OrgID'),
    ('SessionContext','UserID','user','UserID'),
    ('SessionContext','StoreID','store','StoreID'),
    ('SessionContext','PlanogramID','planogram','PlanogramID'),
    ('UserAnnotation','SessionID','AnalysisSession','SessionID'),
    ('UserAnnotation','OrgID','organization','OrgID'),
    ('UserAnnotation','AnnotatedBy','user','UserID'),
    ('UserAnnotation','ReviewedBy','user','UserID'),
    ('UserAnnotation','UserSuggested_ProductID','product','ProductID'),
    ('SystemAuditLog','PerformedBy','user','UserID'),
    ('DetectedObject','ProductID','product','ProductID'),
    ('ViolationDetail','CausedBy_ObjectID','DetectedObject','ObjectID'),
    ('InspectionSnapshot','storeId','store','StoreID'),
    ('InspectionSnapshot','planogramId','planogram','PlanogramID'),
    ('InspectionSnapshot','competitorProductIds[]','product','ProductID'),
    ('ProductBlockSnapshot','planogramProductId','planogram_product','PlanogramProductID'),
    ('ProductBlockSnapshot','productId','product','ProductID'),
    ('ProductResult','productId','product','ProductID'),
    ('ExpectedBlockResult','planogramProductId','planogram_product','PlanogramProductID'),
    ('ExpectedBlockResult','productId','product','ProductID'),
    ('ExpectedBlockResult','matchedObservedBlockId','ObservedBlockResult','observedBlockId'),
    ('ObservedBlockResult','productId','product','ProductID'),
    ('ObservedBlockResult','objectIds[]','DetectedObject','ObjectID'),
    ('ObservedBlockResult','matchedExpectedBlockId','ExpectedBlockResult','expectedBlockId'),
    ('MatchedBlockResult','expectedBlockId','ExpectedBlockResult','expectedBlockId'),
    ('MatchedBlockResult','observedBlockId','ObservedBlockResult','observedBlockId'),
    ('MatchedBlockResult','productId','product','ProductID'),
]
p = page('07 · MONGODB — ALL ID REFERENCES',
         'Dashed lines / diamonds represent logical references, not enforced foreign keys. Cardinality and existence are not guaranteed by MongoDB.\n'
         'Snapshot IDs are captured historical values. ObjectID / expectedBlockId / observedBlockId references are local to an analysis result.\n'
         'Planogram–config is intended to be one configuration per planogram, but no Mongo unique index is declared; no uniqueness is invented here.', 4300, 300+math.ceil(len(links)/3)*430)
for i, (src, field, dst, key) in enumerate(links):
    x,y = 80+(i%3)*1400, 360+(i//3)*430
    sc = ('sql.' if src in tables else 'mongo.')+src
    dc = ('sql.' if dst in tables else 'mongo.')+dst
    a = ref(p, src, x, y, [], sc, src in embedded)
    b = ref(p, dst, x+940, y, [], dc, dst in embedded)
    d = shape(p, field, x+440, y-15, 290, 115, 'rhombus', size=15, logical_reference=f'{src}.{field}->{dst}.{key}')
    edge(p, a, d, dashed=True);edge(p, d, b, dashed=True)
    shape(p, f'{src}.{field}\n→ {dst}.{key}', x, y+125, 1230, 90, 'text', size=17)

# A separate composition sheet makes every embedded ownership edge explicit.
p = page('08 · MONGODB — EMBEDDED OWNERSHIP',
         'These are composite/multivalued ATTRIBUTES: a parent object owns an embedded value; no extra collection is created.\n'
         'Double field oval = list; single field oval = one embedded object when present. Full definitions are on pages 04–06.\n'
         'KPIRules / TargetMetrics / PreviousState / NewState are dynamic maps; source does not define a fixed list of their keys.', 4300, 300+math.ceil(len(embedded_links)/3)*430)
for i, (_,_,child,scope,field,multi) in enumerate(embedded_links):
    x,y = 80+(i%3)*1400, 360+(i//3)*430
    parent = scope.removeprefix('mongo.')
    a = ref(p, parent, x, y, [], scope, parent in embedded)
    f = shape(p, field, x+450, y, 270, 85, 'ellipse', multi=multi, composition=f'{scope}.{field}')
    b = ref(p, child, x+940, y, [], 'mongo.'+child, True)
    edge(p, a, f);edge(p, f, b)

p = page('09 · EER — USER ROLE SPECIALIZATION',
         'Complete USER attributes are retained. ISA is a conceptual specialization derived from the NOT NULL Role ENUM, not additional tables.\n'
         'Total and disjoint: every user has exactly one current role. The four subtypes inherit UserID and every USER attribute.\n'
         'The actual database stores all four roles in the same user table; organization membership and store access remain separate relationships.', 2900, 2200)
u = full_object(p, 'user', tables['user'], 1450, 800)
specialization(p,u,1450,1450,1780,[370,1070,1770,2470])
shape(p, 'Role values match UserRole.java and schema.sql. Subtypes do not introduce extra persisted attributes.\n'
      'SYSTEM_ADMIN may have OrgID = NULL. TRIAL/PREMIUM are organization subscription plans, not user subtypes.', 150, 2000, 2600, 100, 'text', size=18)

# Report-sized domain diagrams keep complete attributes and the same notation,
# providing readable figures without shrinking the entire poster into an A4 page.
domain_models = [
    ('10 · ORGANIZATION & STORE ACCESS',
     {'organization':(650,630),'user':(1950,900),'store':(850,1720),'user_store':(2170,1870)},
     [('organization','user'),('organization','store'),('user','user_store'),('store','user_store')],2800,2450),
    ('11 · PRODUCT CATALOG & REFERENCE MEDIA',
     {'brand':(650,550),'category':(1930,680),'product':(830,1450),'product_image':(650,2350),'product_image_embedding':(1950,2450)},
     [('brand','product'),('category','product'),('product','product_image'),('product_image','product_image_embedding')],2600,2950),
    ('12 · PLANOGRAM & PRODUCT BLOCKS',
     {'store':(650,720),'product':(1960,1000),'planogram':(740,1870),'planogram_product':(2100,2010)},
     [('store','planogram'),('planogram','planogram_product'),('product','planogram_product')],2750,2550),
]
for title,positions,pairs,width,height in domain_models:
    p=page(title,'Complete entity attributes · solid/dotted key underlines · verb-named relationships · 1 / N beside each diamond\n'
           'Single line = partial participation. Double line = total participation. No attributes are omitted in these domain figures.\n'
           'Cross-domain and audit relationships remain on the complete poster and constraint sheets.',width,height)
    ids={n:full_object(p,n,tables[n],*pos,poster=True) for n,pos in positions.items()}
    for fk in foreign_keys:
        if (fk['parent'],fk['child']) not in pairs or fk['column'] in audit_columns:
            continue
        sx,sy=positions[fk['parent']];tx,ty=positions[fk['child']]
        dx,dy=(sx+tx)/2,(sy+ty)/2
        pv,cv=(),()
        if abs(sx-tx)>400 and abs(sy-ty)>400:
            pv=[(sx,dy)];cv=[(tx+90,ty-200),(tx+90,dy)]
        chen_relation(p,fk,ids[fk['parent']],ids[fk['child']],dx,dy,pv,cv)


# Route after all obstacles are known, including attributes, diamonds and notes.
for pg in [pages[0],*pages[9:]]:
    route_page(pg)


def verify():
    """Compare the serialized diagram with the source model, not merely generator lists."""
    actual = {}
    actual_fk = Counter()
    for pg in pages:
        cells = list(pg['root']); ids = {c.get('id') for c in cells}
        assert len(ids) == len(cells)
        for c in cells:
            assert c.get('parent','0') in ids
            if c.get('edge') == '1':
                assert c.get('source') in ids and c.get('target') in ids
            if c.get('source_field'):
                actual.setdefault(c.get('source_scope'), set()).add(c.get('source_field'))
                assert 'shape=ellipse;' in c.get('style','')
            if c.get('source_fk'):
                actual_fk[c.get('source_fk')] += 1
            if c.get('vertex') == '1':
                g = c.find('mxGeometry')
                x,y,w,h = [float(g.get(k)) for k in ('x','y','width','height')]
                assert x >= 0 and y >= 0 and x+w <= pg['width'] and y+h <= pg['height'], (pg['title'],c.get('value'),'bounds')
            if c.get('definition')=='complete' and c.get('source_scope','').startswith('sql.'):
                name=c.get('source_scope')[4:]
                if name in weak_entities:
                    assert 'shape=ext;' in c.get('style','') and 'double=1;' in c.get('style','')
                    assert c.get('weak_owner')==weak_entities[name]['owner']
    expected = {'sql.'+n: {f['name'] for f in c['fields']} for n,c in tables.items()}
    expected.update({'mongo.'+n: {f['name'] for f in c['fields']} for n,c in {**documents,**embedded}.items()})
    assert expected == actual, {n: sorted(v-actual.get(n,set())) for n,v in expected.items() if v != actual.get(n,set())}
    assert actual_fk == Counter({f['name']:1 for f in foreign_keys})
    # Check Chen semantics as well as existence: correct 1/N labels, correct
    # mandatory/optional participation, and underlined primary-key attributes.
    for pg in pages:
        cells=list(pg['root'])
        for diamond in [c for c in cells if c.get('source_fk') or c.get('overview_fk')]:
            name=diamond.get('source_fk') or diamond.get('overview_fk')
            fk=next(f for f in foreign_keys if f['name']==name)
            identifying=any(rule['identifying_fk']==name for rule in weak_entities.values())
            assert (diamond.get('identifying_relationship')=='true')==identifying
            if identifying:
                assert 'double=1;' in diamond.get('style','')
            nullable=next(f['nullable'] for f in tables[fk['child']]['fields'] if f['name']==fk['column'])
            for side,total in [('parent',False),('child',not nullable)]:
                segments=[c for c in cells if c.get('edge')=='1' and c.get('target')==diamond.get('id') and c.get('participation_side')==side]
                assert len(segments)==(2 if total else 1),(name,side,'line count')
                assert all(c.get('participation')==('total' if total else 'partial') for c in segments)
                label='1' if side=='parent' else 'N'
                assert any(c.get('cardinality')==label and c.get('relation')==name and c.get('participation_side')==side for c in cells)
        for c in cells:
            scope=c.get('source_scope','')
            if scope.startswith('sql.') and c.get('source_field'):
                weak=weak_entities.get(scope[4:])
                expected_key=c.get('source_field') in tables[scope[4:]]['pk'] and not weak
                assert ('<u>' in c.get('value',''))==expected_key
                expected_partial=bool(weak and c.get('source_field') in weak['partial_key'])
                assert (c.get('partial_key')=='true')==expected_partial
                if expected_partial:
                    assert 'fontStyle=20;' in c.get('style','')
    # All classes reachable through object/list fields have an embedded definition.
    for n,c in {**documents,**embedded}.items():
        for f in c['fields']:
            typ = re.sub(r'^List<(.*)>$', r'\1', f['type'])
            assert typ in embedded or typ in {'String','Integer','Long','Double','Boolean','Instant','Date','LocalDate','Map<String, Object>'}, (n,typ)
    # No vertex overlap within any page (reference diagrams use repeated but explicit entities).
    for pg in pages:
        verts = [c for c in pg['root'] if c.get('vertex') == '1' and not c.get('style','').startswith('text;')]
        for i,a in enumerate(verts):
            ga = a.find('mxGeometry'); x,y,w,h = [float(ga.get(k)) for k in ('x','y','width','height')]
            for b in verts[i+1:]:
                gb = b.find('mxGeometry'); bx,by,bw,bh = [float(gb.get(k)) for k in ('x','y','width','height')]
                assert not(x<bx+bw and x+w>bx and y<by+bh and y+h>by), (pg['title'],a.get('value'),b.get('value'),'overlap')
    # Independently account for all Java private field declarations per source file,
    # including nested classes. Inherited SQL columns were checked above separately.
    per_file = Counter()
    for c in classes.values():
        per_file[c['source']] += len(c['fields'])
    for source, parsed_count in per_file.items():
        raw = re.sub(r'/\*.*?\*/|//[^\n]*', '', (ROOT/source).read_text(), flags=re.S)
        declared_count = len(re.findall(r'\bprivate\s+[\w<>, ?]+\s+\w+\s*(?:=[^;]+)?;', raw))
        assert parsed_count == declared_count, (source, parsed_count, declared_count)
    # Every attribute on the same entity side has exactly one shared origin.
    for pg in pages:
        cells=list(pg['root']);by_id={c.get('id'):c for c in cells}
        ports={}
        for c in cells:
            if c.get('edge')!='1' or not by_id[c.get('target')].get('source_field'):
                continue
            st=c.get('style','')
            px=re.search(r'exitX=([0-9.]+);',st);py=re.search(r'exitY=([0-9.]+);',st)
            assert px and py
            ports.setdefault((c.get('source'),px[1]),set()).add(py[1])
        assert all(len(points)==1 for points in ports.values()),pg['title']
    for pg in pages:
        verify_clear_edges(pg)
    return expected


expected = verify()
OUT.mkdir(parents=True, exist_ok=True)
ET.indent(mx, space='  ')
ET.ElementTree(mx).write(OUT/'retailvision-eerd.drawio', encoding='utf-8', xml_declaration=True)
(OUT/'retailvision-eerd-final.drawio').write_bytes((OUT/'retailvision-eerd.drawio').read_bytes())
manifest = dict(sql=tables, foreign_keys=foreign_keys, conceptual_weak_entities=weak_entities,
                java_classes={n:c for n,c in classes.items() if n in documents or n in embedded},
                coverage=coverage, foreign_key_coverage=fk_coverage,
                logical_references=links,
                chen_constraints={f['name']:dict(parent_cardinality='1',child_cardinality='N',
                    parent_participation='partial',
                    child_participation='partial' if next(c['nullable'] for c in tables[f['child']]['fields'] if c['name']==f['column']) else 'total')
                    for f in foreign_keys},
                counts=dict(sql_entities=len(tables), sql_attributes=sum(len(c['fields']) for c in tables.values()),
                            sql_foreign_keys=len(foreign_keys), mongo_collections=len(documents),
                            mongo_collection_attributes=sum(len(c['fields']) for c in documents.values()),
                            embedded_types=len(embedded), embedded_attributes=sum(len(c['fields']) for c in embedded.values()),
                            embedded_ownerships=len(embedded_links), pages=len(pages)))
(OUT/'retailvision-eerd-inventory.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+'\n')
lines = ['# EERD — kiểm kê và đối chiếu đầy đủ', '',
         'Đối chiếu schema.sql với toàn bộ JPA entity (gồm mapped superclass và EmbeddedId), rồi đối chiếu từng oval trong XML với thuộc tính nguồn.', '',
         'Kết quả: **PASS** — không thiếu bảng, collection, embedded type, thuộc tính hoặc khóa ngoại SQL.', '',
         '| Chỉ tiêu | Số lượng |', '| --- | --- |']
lines += [f'| {k} | {v} |' for k,v in manifest['counts'].items()]
lines += ['', '## Vị trí từng định nghĩa đầy đủ', '', '| Entity / object | Thuộc tính | Trang |', '| --- | ---: | --- |']
for scope, fields in expected.items():
    lines.append(f"| `{scope}` | {len(fields)} | {coverage[scope]['page']} |")
lines += ['', '## Danh sách đầy đủ thuộc tính', '']
for scope in expected:
    lines += [f'### {scope}', '', ', '.join('`'+f['name']+'`' for f in coverage[scope]['fields'])+'.', '']
lines += ['## Ký pháp Chen — cardinality và participation đã kiểm tra', '',
          'Bố cục: mỗi phía thuộc tính dùng đúng một điểm nối; các nhánh thuộc tính là đoạn thẳng. Đã kiểm tra toàn bộ 12 trang: không đoạn dây nào chạy dưới một shape không phải đầu nối của nó. Poster và ba hình báo cáo dùng đường quan hệ gấp khúc tránh vật cản.', '',
          'Nhãn `1` / `N` là bội số tối đa. Đường đơn là tham gia bộ phận; hai đường song song là tham gia toàn phần. Hai đường được tạo thành hai connector thực trong draw.io, không phải crow’s foot.', '',
          '| FK | Phía cha | Phía con | Đường nối phía cha | Đường nối phía con |',
          '| --- | --- | --- | --- | --- |']
for name,rule in manifest['chen_constraints'].items():
    lines.append(f"| `{name}` | 1 | N | Đơn | {'Đôi' if rule['child_participation']=='total' else 'Đơn'} |")
lines += ['## Ràng buộc và giới hạn nguồn', '',
          '- Cả schema chuẩn và schema.local.sql có cùng định nghĩa bảng; chỉ khác tên database.',
          '- Các bảng trong database/legacy là mô hình cũ, được database/README.md và SchemaContractTest xác nhận đã thay thế; không trộn với database hiện hành.',
          '- Tất cả 35 FK, kể cả audit và tự tham chiếu, được vẽ riêng theo tên cột và ghi đủ ON UPDATE / ON DELETE.',
          '- SQL ENUM có đầy đủ tập giá trị trong tooltip oval và inventory JSON. JSON cũng giữ column definition, mặc định, unique constraint và index.',
          '- Các object lồng nhau không phải collection mới. Mọi field object/list có liên kết đến trang định nghĩa và quan hệ sở hữu tại trang 08.',
          '- Map<String, Object> cho phép khóa động. Source không khai báo schema cố định cho mọi khóa nên không tự tạo thuộc tính con.',
          '- Mongo nullability/cardinality/uniqueness không được tự suy diễn từ tên ID. Snapshot tham chiếu dữ liệu lịch sử; không có FK xuyên database.',
          '- Sơ đồ phản ánh model lưu trữ trong source; chưa truy vấn database đang chạy. Metadata framework MongoDB như _class không phải field khai báo nghiệp vụ.',
          '', 'Tái tạo và kiểm tra: `python3 scripts/diagrams/build_eerd.py`.', '']
(OUT/'retailvision-eerd-coverage.md').write_text('\n'.join(lines))
print(json.dumps(manifest['counts'], indent=2))
print('PASS: source coverage, 35 FK relationships, participation, conceptual weak-entity notation, one attribute port per side and no edge hidden by a shape. Final draw.io exported.')
