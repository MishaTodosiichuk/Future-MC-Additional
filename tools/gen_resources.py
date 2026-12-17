#!/usr/bin/env python3
"""
Генератор ресурсів мода Future MC Additional (Forge 1.12.2).

Бере офіційні текстури та моделі з Minecraft 26.4 і перетворює їх у формат 1.12:
  * текстури   minecraft:block/x  ->  futuremc_additional:blocks/x   (копіюються разом з .mcmeta)
  * моделі     кути поворотів, яких 1.12 не підтримує (67.5, 90, 0.0001), розкладаються
               на допустимі (0, ±22.5, ±45) + поворот на 90° у blockstate або в самій геометрії
  * blockstates  multipart "AND" -> об'єднані умови, "" -> "normal", зайві властивості відкидаються

Запуск:  python3 tools/gen_resources.py [шлях до assets/minecraft версії 26.4]
"""
import json
import struct
import zlib
import math
import os
import shutil
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MC = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser(
    '~/Library/Application Support/minecraft/versions/26.4/assets/minecraft')
OUT = os.path.join(ROOT, 'src/main/resources/assets/futuremc_additional')
NS = 'futuremc_additional'

CORALS = ['tube', 'brain', 'bubble', 'fire', 'horn']
CORAL_DYE = {'tube': 4, 'brain': 9, 'bubble': 5, 'fire': 1, 'horn': 11}
# кольори свічок у порядку ванільних барвників 1.12 (вовна: meta 0..15)
COLORS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan',
          'purple', 'blue', 'brown', 'green', 'red', 'black']
CANDLES = ['candle'] + [c + '_candle' for c in COLORS]
TREES = ['cherry', 'mangrove', 'pale_oak', 'poplar']
TREE_SAPLINGS = {'cherry': 'cherry_sapling', 'mangrove': 'mangrove_propagule', 'pale_oak': 'pale_oak_sapling',
                 'poplar': 'poplar_sapling'}
TREE_LEAVES = {'cherry': ['cherry_leaves'], 'mangrove': ['mangrove_leaves'], 'pale_oak': ['pale_oak_leaves'],
               'poplar': ['yellow_poplar_leaves', 'orange_poplar_leaves', 'red_poplar_leaves']}
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'bamboo'] + TREES
# дерево -> інгредієнт дошок та колоди (для рецептів 1.12)
PLANKS = {'oak': ('minecraft:planks', 0), 'spruce': ('minecraft:planks', 1), 'birch': ('minecraft:planks', 2),
          'jungle': ('minecraft:planks', 3), 'acacia': ('minecraft:planks', 4), 'dark_oak': ('minecraft:planks', 5),
          'bamboo': ('futuremc_additional:bamboo_planks', 0),
          **{t: ('futuremc_additional:%s_planks' % t, 0) for t in TREES}}
LOGS = {'oak': ('minecraft:log', 0), 'spruce': ('minecraft:log', 1), 'birch': ('minecraft:log', 2),
        'jungle': ('minecraft:log', 3), 'acacia': ('minecraft:log2', 0), 'dark_oak': ('minecraft:log2', 1),
        'bamboo': ('futuremc_additional:stripped_bamboo_block', 0),
        **{t: ('futuremc_additional:stripped_%s_log' % t, 0) for t in TREES}}
PARTICLE_SIGN = {w: (w + '_planks') for w in WOODS}
PARTICLE_HANGING = {w: ('stripped_%s_log' % w if w != 'bamboo' else 'stripped_bamboo_block') for w in WOODS}

ALLOWED_ANGLES = (0.0, 22.5, -22.5, 45.0, -45.0)
# батьківські моделі 26.4, які вже є у 1.12 з тими самими змінними текстур
BUILTIN_PARENTS = {
    'block/block': 'block/block', 'block/cube': 'block/cube', 'block/cube_all': 'block/cube_all',
    'block/cube_column': 'block/cube_column', 'block/thin_block': 'block/thin_block', 'block/cross': 'block/cross',
    'block/button': 'block/button', 'block/button_pressed': 'block/button_pressed',
    'block/button_inventory': 'block/button_inventory',
    'block/pressure_plate_up': 'block/pressure_plate_up', 'block/pressure_plate_down': 'block/pressure_plate_down',
    'item/generated': 'item/generated', 'item/handheld': 'item/handheld',
}


# --------------------------------------------------------------------------------------------
# утиліти
# --------------------------------------------------------------------------------------------
def load(rel):
    with open(os.path.join(MC, rel)) as f:
        return json.load(f)


def write(rel, obj):
    path = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


def strip_ns(ref):
    return ref.split(':', 1)[1] if ':' in ref else ref


def _png_chunks(data):
    pos = 8
    while pos < len(data):
        n = struct.unpack('>I', data[pos:pos + 4])[0]
        yield data[pos + 4:pos + 8], data[pos + 8:pos + 8 + n]
        pos += 12 + n


def _png_chunk(kind, body):
    return struct.pack('>I', len(body)) + kind + body + struct.pack('>I', zlib.crc32(kind + body) & 0xffffffff)


def fix_gray_trns(path):
    """
    Сіра 8-бітна PNG з прозорістю через tRNS: завантажувач 1.12 (ImageIO) ігнорує tRNS для сірих
    картинок, і прозоре стає чорним. Перезаписуємо як RGBA.
    """
    data = open(path, 'rb').read()
    chunks = list(_png_chunks(data))
    ihdr = dict(chunks)[b'IHDR']
    w, h, depth, ctype, _, _, interlace = struct.unpack('>IIBBBBB', ihdr)
    trns = dict(chunks).get(b'tRNS')
    if ctype != 0 or trns is None:
        return
    if depth != 8 or interlace:
        raise SystemExit('Не вмію перетворити ' + path)
    key = struct.unpack('>H', trns[:2])[0]
    raw = zlib.decompress(b''.join(b for k, b in chunks if k == b'IDAT'))
    prev = bytearray(w)
    out = bytearray()
    for y in range(h):
        f = raw[y * (w + 1)]
        line = bytearray(raw[y * (w + 1) + 1:(y + 1) * (w + 1)])
        for x in range(w):
            a = line[x - 1] if x else 0
            b = prev[x]
            c = prev[x - 1] if x else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + b) & 255
            elif f == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        prev = line
        out.append(0)
        for v in line:
            out += bytes((v, v, v, 0 if v == key else 255))
    png = b'\x89PNG\r\n\x1a\n' + _png_chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) \
        + _png_chunk(b'IDAT', zlib.compress(bytes(out), 9)) + _png_chunk(b'IEND', b'')
    open(path, 'wb').write(png)


def dark_cutout(path):
    """
    Листя 26.x має mipmap_strategy "dark_cutout". У 1.12 зі швидкою графікою листя суцільне, і видно колір
    прозорих пікселів (у палітрових PNG 26.4 він випадковий). Перезаписуємо як RGBA, де прозорі пікселі —
    затемнений середній колір листка (як ванільне швидке листя).
    """
    data = open(path, 'rb').read()
    chunks = list(_png_chunks(data))
    d = dict(chunks)
    w, h, depth, ctype, _, _, interlace = struct.unpack('>IIBBBBB', d[b'IHDR'])
    if interlace or depth > 8:
        raise SystemExit('Не вмію прочитати ' + path)
    bpp_bits = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype] * depth
    bpp = max(1, bpp_bits // 8)
    stride = (w * bpp_bits + 7) // 8
    raw = zlib.decompress(b''.join(b for k, b in chunks if k == b'IDAT'))
    pal, trns = d.get(b'PLTE', b''), d.get(b'tRNS', b'')
    prev = bytearray(stride)
    px = []
    for y in range(h):
        f = raw[y * (stride + 1)]
        line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0
            b = prev[x]
            c = prev[x - bpp] if x >= bpp else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + b) & 255
            elif f == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        prev = line
        row = []
        for x in range(w):
            if ctype == 3:
                bit = x * depth
                i = (line[bit // 8] >> (8 - depth - bit % 8)) & ((1 << depth) - 1)
                row.append(tuple(pal[i * 3:i * 3 + 3]) + ((trns[i] if i < len(trns) else 255),))
            elif ctype == 6:
                row.append(tuple(line[x * 4:x * 4 + 4]))
            elif ctype == 4:
                row.append((line[x * 2], line[x * 2], line[x * 2], line[x * 2 + 1]))
            else:
                raise SystemExit('Не вмію прочитати ' + path)
        px.append(row)
    solid = [p for r in px for p in r if p[3] > 0]
    dark = tuple(int(sum(p[i] for p in solid) / len(solid) * 0.45) for i in range(3)) if solid else (0, 0, 0)
    out = bytearray()
    for r in px:
        out.append(0)
        for p in r:
            out += bytes(dark + (0,) if p[3] == 0 else p)
    png = b'\x89PNG\r\n\x1a\n' + _png_chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) \
        + _png_chunk(b'IDAT', zlib.compress(bytes(out), 9)) + _png_chunk(b'IEND', b'')
    open(path, 'wb').write(png)


def _read_png_rgba(path):
    """Простий декодер PNG (8 біт, RGBA або сірий з альфою) -> (w, h, [рядки з (r,g,b,a)])."""
    data = open(path, 'rb').read()
    chunks = list(_png_chunks(data))
    w, h, depth, ctype, _, _, interlace = struct.unpack('>IIBBBBB', dict(chunks)[b'IHDR'])
    bpp = {6: 4, 4: 2}.get(ctype)
    if depth != 8 or interlace or bpp is None:
        raise SystemExit('Не вмію прочитати ' + path)
    raw = zlib.decompress(b''.join(b for k, b in chunks if k == b'IDAT'))
    stride = w * bpp
    prev = bytearray(stride)
    rows = []
    for y in range(h):
        f = raw[y * (stride + 1)]
        line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0
            b = prev[x]
            c = prev[x - bpp] if x >= bpp else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + b) & 255
            elif f == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        prev = line
        if bpp == 4:
            rows.append([tuple(line[i:i + 4]) for i in range(0, stride, 4)])
        else:
            rows.append([(line[i], line[i], line[i], line[i + 1]) for i in range(0, stride, 2)])
    return w, h, rows


def upscale_particle(path, size=16):
    """
    Крихітні текстури частинок 26.4 (3x3, 5x5) атлас 1.12 не вміє мipmap-ити — пелюстки рябіють і
    змінюють колір на відстані. Збільшуємо до 16x16 найближчим сусідом (без розмиття).
    """
    w, h, rows = _read_png_rgba(path)
    out = bytearray()
    for y in range(size):
        out.append(0)
        src = rows[y * h // size]
        for x in range(size):
            out += bytes(src[x * w // size])
    png = b'\x89PNG\r\n\x1a\n' + _png_chunk(b'IHDR', struct.pack('>IIBBBBB', size, size, 8, 6, 0, 0, 0)) \
        + _png_chunk(b'IDAT', zlib.compress(bytes(out), 9)) + _png_chunk(b'IEND', b'')
    open(path, 'wb').write(png)


def firefly_texture():
    """
    Світлячок: у 26.4 це один піксель 8x8, який 1.12 малює непомітно. Малюємо свою 16x16 крапку (менше — псує mipmap атласу):
    суцільний білий квадрат (розмір задає ParticleFirefly).
    """
    rows = []
    for y in range(16):
        row = bytearray([0])
        for x in range(16):
            px = (255, 255, 255, 255)  # суцільний білий квадрат, без ореолу
            row += bytes(px)
        rows.append(bytes(row))
    png = b'\x89PNG\r\n\x1a\n' + _png_chunk(b'IHDR', struct.pack('>IIBBBBB', 16, 16, 8, 6, 0, 0, 0)) \
        + _png_chunk(b'IDAT', zlib.compress(b''.join(rows), 9)) + _png_chunk(b'IEND', b'')
    dst = os.path.join(OUT, 'textures', 'particle', 'firefly.png')
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    open(dst, 'wb').write(png)


def tex(ref):
    """Копіює текстуру 26.4 і повертає посилання у форматі 1.12."""
    if ref.startswith('#'):
        return ref
    path = strip_ns(ref)
    kind, name = path.split('/', 1)
    folder = {'block': 'blocks', 'item': 'items'}.get(kind, kind)
    src = os.path.join(MC, 'textures', kind, name + '.png')
    dst = os.path.join(OUT, 'textures', folder, name + '.png')
    if not os.path.exists(src):
        raise SystemExit('Немає текстури у 26.4: ' + src)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copyfile(src, dst)
    fix_gray_trns(dst)
    if os.path.exists(src + '.mcmeta'):
        with open(src + '.mcmeta') as f:
            meta = json.load(f)
        if meta.get('texture', {}).get('mipmap_strategy') == 'dark_cutout':
            dark_cutout(dst)
        if 'animation' in meta:  # інші секції 26.4 (mipmap_strategy тощо) 1.12 не знає
            with open(dst + '.mcmeta', 'w') as f:
                json.dump({'animation': meta['animation']}, f, indent=2)
    return '%s:%s/%s' % (NS, folder, name)


def btex(name):
    return tex('minecraft:block/' + name)


# --------------------------------------------------------------------------------------------
# перетворення елементів моделі
# --------------------------------------------------------------------------------------------
FACE_ROT = {  # як змінюються сторони при повороті елемента навколо Y
    -90: {'north': 'east', 'east': 'south', 'south': 'west', 'west': 'north'},
    90: {'north': 'west', 'west': 'south', 'south': 'east', 'east': 'north'},
    180: {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'},
}


def rotate_element_y(el, q, origin):
    """Жорстко повертає елемент на q (±90/180) градусів навколо осі Y (конвенція кутів моделей)."""
    ox, oz = origin[0], origin[2]
    c, s = round(math.cos(math.radians(q))), round(math.sin(math.radians(q)))
    pts = []
    for p in (el['from'], el['to']):
        dx, dz = p[0] - ox, p[2] - oz
        pts.append((ox + dx * c + dz * s, oz - dx * s + dz * c))
    el['from'] = [round(min(pts[0][0], pts[1][0]), 5), el['from'][1], round(min(pts[0][1], pts[1][1]), 5)]
    el['to'] = [round(max(pts[0][0], pts[1][0]), 5), el['to'][1], round(max(pts[0][1], pts[1][1]), 5)]
    m = FACE_ROT[q]
    faces = {}
    for k, v in el['faces'].items():
        if k in ('up', 'down'):
            raise SystemExit('Не вмію повертати елемент з верхньою/нижньою гранню')
        v = dict(v)
        if 'cullface' in v and v['cullface'] in m:
            v['cullface'] = m[v['cullface']]
        faces[m[k]] = v
    el['faces'] = faces


def fix_element(el, extra_angle=0.0):
    el = json.loads(json.dumps(el))
    if el.get('shade_direction_override') == 'up':
        el['shade'] = False  # 26.x освітлює такі площини як верхню грань (повна яскравість); у 1.12 це shade: false
    for k in ('name', 'shade_direction_override', 'light_emission', '__comment'):
        el.pop(k, None)
    rot = el.get('rotation')
    angle = (rot['angle'] if rot else 0.0)
    if abs(angle) < 0.01:
        angle = 0.0
    if extra_angle:
        if rot is None:
            rot = {'origin': [8, 0, 8], 'axis': 'y', 'angle': 0}
        if rot['axis'] != 'y':
            raise SystemExit('Додатковий поворот підтримується лише навколо Y')
        angle += extra_angle
    if rot is not None:
        angle = ((angle + 180) % 360) - 180
        if not any(abs(angle - a) < 0.001 for a in ALLOWED_ANGLES):
            done = False
            for q in (-90, 90, 180):
                b = angle - q
                b = ((b + 180) % 360) - 180
                if rot['axis'] == 'y' and any(abs(b - a) < 0.001 for a in ALLOWED_ANGLES):
                    rotate_element_y(el, q if q != 180 else 180, rot['origin'])
                    angle = b
                    done = True
                    break
            if not done:
                raise SystemExit('Кут %s не підтримується у 1.12' % angle)
        if abs(angle) < 0.001:
            el.pop('rotation', None)
        else:
            rot = dict(rot)
            rot['angle'] = round(angle, 4)
            el['rotation'] = rot
    return el


# --------------------------------------------------------------------------------------------
# перенесення моделей
# --------------------------------------------------------------------------------------------
ported = {}


def port_block_model(name, out=None, extra_angle=0.0):
    """Переносить models/block/<name>.json з 26.4. Повертає посилання futuremc_additional:block/<out>."""
    out = out or name
    key = (name, out, extra_angle)
    if key in ported:
        return ported[key]
    m = load('models/block/%s.json' % name)
    res = {}
    parent = m.get('parent')
    if parent:
        p = strip_ns(parent)
        if p in BUILTIN_PARENTS:
            res['parent'] = BUILTIN_PARENTS[p]
        else:
            if extra_angle:
                raise SystemExit('extra_angle лише для моделей з власними елементами: ' + name)
            res['parent'] = port_block_model(p.split('/', 1)[1])
    for k in ('ambientocclusion', 'display'):
        if k in m:
            res[k] = m[k]
    if 'textures' in m:
        t = dict(m['textures'])
        # 1.12 не вміє "#x" на текстуру з тієї ж моделі ("upward reference") — підставляємо значення
        for k, v in list(t.items()):
            if v.startswith('#') and v[1:] in t and not t[v[1:]].startswith('#'):
                t[k] = t[v[1:]]
        res['textures'] = {k: tex(v) for k, v in t.items()}
    if 'elements' in m:
        res['elements'] = [fix_element(e, extra_angle) for e in m['elements']]
    write('models/block/%s.json' % out, res)
    ported[key] = '%s:block/%s' % (NS, out)
    return ported[key]


def flatten_block_model(name):
    """Повністю розгортає модель 26.4: текстури + елементи (для моделей з водою)."""
    m = load('models/block/%s.json' % name)
    textures = dict(m.get('textures', {}))
    elements = m.get('elements')
    extra = {k: m[k] for k in ('ambientocclusion', 'display') if k in m}
    parent = m.get('parent')
    while parent and (elements is None or strip_ns(parent) not in BUILTIN_PARENTS) \
            and strip_ns(parent) != 'block/block':
        pm = load('models/block/%s.json' % strip_ns(parent).split('/', 1)[1])
        for k, v in pm.get('textures', {}).items():
            textures.setdefault(k, v)
        if elements is None and 'elements' in pm:
            elements = pm['elements']
        parent = pm.get('parent')
    # розв'язуємо посилання #x усередині textures
    for _ in range(5):
        for k, v in list(textures.items()):
            if v.startswith('#') and v[1:] in textures:
                textures[k] = textures[v[1:]]
    return textures, [fix_element(e) for e in elements], extra


# висота поверхні джерела води у ванілі: 8/9 блоку
SURFACE_Y = round(16 * 8 / 9.0, 4)


def water_element(surface):
    top = SURFACE_Y if surface else 16
    faces = {}
    for d in ('down', 'up', 'north', 'south', 'west', 'east'):
        uv = [0, 0, 16, 16] if d in ('up', 'down') else [0, 16 - top, 16, 16]
        f = {'uv': uv, 'texture': '#water', 'tintindex': 0, 'cullface': d}
        if d == 'up' and surface:
            del f['cullface']  # поверхня видна, навіть коли зверху блок
        faces[d] = f
    return {'from': [0, 0, 0], 'to': [16, top, 16], 'shade': False, 'faces': faces}


def water_surface_underside():
    """
    Нижній бік поверхні води: ванільна вода (і Aqua Acrobatics) малює поверхню з обох боків,
    тож з-під води її видно. Грань "up" з моделі знизу не видно, тому додаємо площину,
    що дивиться вниз, на тій самій висоті.
    """
    return {'from': [0, SURFACE_Y, 0], 'to': [16, SURFACE_Y, 16], 'shade': False,
            'faces': {'down': {'uv': [0, 0, 16, 16], 'texture': '#water', 'tintindex': 0}}}


def splay(elements, origin_y, angle=22.5):
    """
    Нахиляє вертикальні площини рослини назовні віялом (вісь обертання — низ рослини на висоті origin_y).
    Вертикальну площину згори видно лише ребром; з нахилом морську траву видно і згори.
    """
    out = []
    for el in elements:
        el = json.loads(json.dumps(el))
        f, t = el['from'], el['to']
        if 'rotation' not in el and f[2] == t[2] and f[2] != 8:
            el['rotation'] = {'origin': [8, origin_y, f[2]], 'axis': 'x', 'angle': -angle if f[2] < 8 else angle}
        elif 'rotation' not in el and f[0] == t[0] and f[0] != 8:
            el['rotation'] = {'origin': [f[0], origin_y, 8], 'axis': 'z', 'angle': angle if f[0] < 8 else -angle}
        out.append(el)
    return out


def water_model(name, out, splay_y=None):
    """
    Модель рослини + вода навколо (1.12 не має waterlogging, тому малюємо воду самі).
    Створює дві моделі: <out> (вода на весь блок) і <out>_surface (верхній блок води, поверхня на 8/9).
    Повертає (посилання_повна, посилання_поверхня).
    """
    textures, elements, extra = flatten_block_model(name)
    if splay_y is not None:
        elements = splay(elements, splay_y)
    t = {k: tex(v) for k, v in textures.items() if not v.startswith('#')}
    t['water'] = 'futuremc_additional:blocks/water_still'  # див. client/WaterSprite.java
    if 'particle' not in t:
        t['particle'] = next(iter(v for k, v in t.items() if k != 'water'))
    for suffix, surface in (('', False), ('_surface', True)):
        write('models/block/%s%s.json' % (out, suffix), {
            'parent': 'block/block', 'ambientocclusion': False, 'textures': t,
            'elements': elements + [water_element(surface)] + ([water_surface_underside()] if surface else [])})
    return '%s:%s' % (NS, out), '%s:%s_surface' % (NS, out)


def water_variants(dry_ref, water_name26, water_out, base_key='', rotations=(None,)):
    """Варіанти blockstate для блоку з властивостями surface + waterlogged."""
    full, surf = water_model(water_name26, water_out)
    res = {}
    for wl in ('false', 'true'):
        for sf in ('false', 'true'):
            ref = dry_ref if wl == 'false' else (surf if sf == 'true' else full)
            props = dict(p.split('=') for p in base_key.split(',')) if base_key else {}
            props.update({'surface': sf, 'waterlogged': wl})
            key = ','.join('%s=%s' % (k, props[k]) for k in sorted(props))
            entries = [dict({'model': ref}, **({'y': y} if y else {})) for y in rotations]
            res[key] = entries if len(entries) > 1 else entries[0]
    return res


def item_from_26(name, out=None):
    """Модель предмета так, як її задає items/<name>.json у 26.4."""
    out = out or name
    ref = load('items/%s.json' % name)['model']['model']
    path = strip_ns(ref)
    if path.startswith('item/'):
        m = load('models/%s.json' % path)
        parent = strip_ns(m['parent'])
        if parent.startswith('block/') and parent not in BUILTIN_PARENTS:
            # предмет — це модель блоку з власним "display"
            res = {'parent': port_block_model(parent.split('/', 1)[1])}
            if 'display' in m:
                res['display'] = m['display']
            write('models/item/%s.json' % out, res)
            return
        res = {'parent': BUILTIN_PARENTS.get(parent, parent)}
        res['textures'] = {k: tex(v) for k, v in m['textures'].items()}
        write('models/item/%s.json' % out, res)
    else:
        write('models/item/%s.json' % out, {'parent': port_block_model(path.split('/', 1)[1])})


def item_parent(out, model):
    write('models/item/%s.json' % out, {'parent': '%s:block/%s' % (NS, model) if ':' not in model else model})


def item_generated(out, texture_ref):
    write('models/item/%s.json' % out, {'parent': 'item/generated', 'textures': {'layer0': texture_ref}})


def m(name):
    """Посилання на модель у blockstate 1.12."""
    return '%s:%s' % (NS, name)


def bs_ref(ref):
    """futuremc_additional:block/x -> futuremc_additional:x (формат blockstate 1.12)."""
    return ref.replace(NS + ':block/', NS + ':')


def blockstate(name, obj):
    write('blockstates/%s.json' % name, obj)


def port_variants(name26, out, keep_props, model_map=None):
    """Переносить blockstate з variants, відкидаючи властивості, яких немає у блоці 1.12."""
    d = load('blockstates/%s.json' % name26)
    res = {}
    for key, val in d['variants'].items():
        props = dict(p.split('=') for p in key.split(',')) if key else {}
        props = {k: v for k, v in props.items() if k in keep_props}
        nkey = ','.join('%s=%s' % (k, props[k]) for k in sorted(props)) or 'normal'
        if nkey in res:
            continue
        res[nkey] = convert_apply(val, model_map)
    blockstate(out, {'variants': res})


def convert_apply(val, model_map=None):
    if isinstance(val, list):
        return [convert_apply(v, model_map) for v in val]
    v = dict(val)
    mname = strip_ns(v['model']).split('/', 1)[1]
    if model_map and mname in model_map:
        v['model'] = model_map[mname]
    else:
        v['model'] = bs_ref(port_block_model(mname))
    return v


def load_out_blockstate(name):
    with open(os.path.join(OUT, 'blockstates', name + '.json')) as f:
        return json.load(f)


def port_multipart(name26, out):
    d = load('blockstates/%s.json' % name26)
    parts = []
    for part in d['multipart']:
        np_ = {'apply': convert_apply(part['apply'])}
        when = part.get('when')
        if when:
            if 'AND' in when:
                merged = {}
                for c in when['AND']:
                    merged.update(c)
                when = merged
            np_['when'] = when
        parts.append(np_)
    blockstate(out, {'multipart': parts})


# --------------------------------------------------------------------------------------------
# типові набори (сходи / напівблоки / мури) у форматі 1.12
# --------------------------------------------------------------------------------------------
def stairs_blockstate(name):
    v = {}
    for half in ('bottom', 'top'):
        for shape in ('straight', 'outer_right', 'outer_left', 'inner_right', 'inner_left'):
            model = name if shape == 'straight' else name.replace('_stairs', '') + (
                '_outer_stairs' if shape.startswith('outer') else '_inner_stairs')
            for facing, y in (('east', 0), ('west', 180), ('south', 90), ('north', 270)):
                ry = y
                if shape in ('outer_left', 'inner_left'):
                    ry = (y + 270) % 360 if half == 'bottom' else y
                elif half == 'top':
                    ry = (y + 90) % 360 if shape in ('outer_right', 'inner_right') else y
                e = {'model': m(model)}
                if half == 'top':
                    e['x'] = 180
                if ry:
                    e['y'] = ry
                if ry or half == 'top':
                    e['uvlock'] = True
                v['facing=%s,half=%s,shape=%s' % (facing, half, shape)] = e
    return {'variants': v}


def gen_stairs(name, top, side, bottom):
    t = {'bottom': bottom, 'top': top, 'side': side, 'particle': side}
    base = name.replace('_stairs', '')
    write('models/block/%s.json' % name, {'parent': 'block/stairs', 'textures': t})
    write('models/block/%s_inner_stairs.json' % base, {'parent': 'block/inner_stairs', 'textures': t})
    write('models/block/%s_outer_stairs.json' % base, {'parent': 'block/outer_stairs', 'textures': t})
    blockstate(name, stairs_blockstate(name))
    item_parent(name, name)


def gen_slab(name, top, side, bottom, double_model):
    t = {'bottom': bottom, 'top': top, 'side': side, 'particle': side}
    write('models/block/%s.json' % name, {'parent': 'block/half_slab', 'textures': t})
    write('models/block/%s_top.json' % name, {'parent': 'block/upper_slab', 'textures': t})
    blockstate(name, {'variants': {'half=bottom,variant=default': {'model': m(name)},
                                   'half=top,variant=default': {'model': m(name + '_top')}}})
    blockstate(name.replace('_slab', '_double_slab'), {'variants': {'variant=default': {'model': m(double_model)}}})
    item_parent(name, name)


def gen_wall(name, texture):
    for part in ('post', 'side', 'inventory'):
        write('models/block/%s_%s.json' % (name, part), {'parent': 'block/wall_' + part, 'textures': {'wall': texture}})
    parts = [{'when': {'up': 'true'}, 'apply': {'model': m(name + '_post')}}]
    for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        a = {'model': m(name + '_side'), 'uvlock': True}
        if y:
            a['y'] = y
        parts.append({'when': {d: 'true'}, 'apply': a})
    blockstate(name, {'multipart': parts})
    item_parent(name, name + '_inventory')


def simple_block(name, model_name26=None):
    ref = port_block_model(model_name26 or name, name)
    blockstate(name, {'variants': {'normal': {'model': bs_ref(ref)}}})
    item_parent(name, name)


def pillar_block(name, end, side):
    write('models/block/%s.json' % name, {'parent': 'block/cube_column', 'textures': {'end': end, 'side': side}})
    blockstate(name, {'variants': {'axis=y': {'model': m(name)},
                                   'axis=z': {'model': m(name), 'x': 90},
                                   'axis=x': {'model': m(name), 'x': 90, 'y': 90}}})
    item_parent(name, name)


# --------------------------------------------------------------------------------------------
# рецепти та мови
# --------------------------------------------------------------------------------------------
RECIPES = {}


def ing(item, data=None):
    if item.startswith('ore:'):
        return {'type': 'forge:ore_dict', 'ore': item[4:]}
    if isinstance(item, tuple):
        item, data = item
    d = {'item': item}
    if data is not None:
        d['data'] = data
    return d


def shaped(name, pattern, key, result, count=1, rdata=None):
    r = {'type': 'minecraft:crafting_shaped', 'pattern': pattern,
         'key': {k: (ing(*v) if isinstance(v, tuple) else ing(v)) for k, v in key.items()},
         'result': {'item': result, 'count': count}}
    if rdata is not None:
        r['result']['data'] = rdata
    RECIPES[name] = r


def shapeless(name, ingredients, result, count=1, rdata=None):
    RECIPES[name] = {'type': 'minecraft:crafting_shapeless',
                     'ingredients': [ing(*i) if isinstance(i, tuple) else ing(i) for i in ingredients],
                     'result': dict({'item': result, 'count': count}, **({'data': rdata} if rdata is not None else {}))}


EN, UK = {}, {}
COPPER_STAGES = ('', 'exposed_', 'weathered_', 'oxidized_')


def name(key, en, uk, item=False):
    k = ('item.%s.%s.name' if item else 'tile.%s.%s.name') % (NS, key)
    EN[k] = en
    UK[k] = uk


# ============================================================================================
def main():
    if not os.path.isdir(MC):
        raise SystemExit('Не знайдено ресурсів 26.4: ' + MC)
    # чистимо згенероване
    for d in ('blockstates', 'models', 'textures'):
        shutil.rmtree(os.path.join(OUT, d), ignore_errors=True)

    # ---------------- повні кам'яні блоки ----------------
    full = ['deepslate', 'cobbled_deepslate', 'polished_deepslate', 'deepslate_bricks', 'cracked_deepslate_bricks',
            'deepslate_tiles', 'cracked_deepslate_tiles', 'chiseled_deepslate', 'calcite', 'tuff', 'polished_tuff',
            'tuff_bricks', 'chiseled_tuff', 'chiseled_tuff_bricks', 'polished_calcite', 'polished_calcite_bricks',
            'moss_block', 'pale_moss_block', 'bamboo_planks', 'bamboo_mosaic', 'mud', 'packed_mud', 'mud_bricks',
            'resin_block', 'resin_bricks', 'chiseled_resin_bricks']
    for b in full:
        simple_block(b)
    pillar_block('calcite_pillar', btex('calcite_pillar_top'), btex('calcite_pillar_side'))
    pillar_block('bamboo_block', btex('bamboo_block_top'), btex('bamboo_block'))
    pillar_block('stripped_bamboo_block', btex('stripped_bamboo_block_top'), btex('stripped_bamboo_block'))

    # ---------------- сходи / напівблоки / мури ----------------
    # (назва набору, текстура, назва сходів, напівблоку, муру, модель подвійного напівблоку)
    sets = [
        ('cobbled_deepslate', 'cobbled_deepslate_stairs', 'cobbled_deepslate_slab', 'cobbled_deepslate_wall'),
        ('polished_deepslate', 'polished_deepslate_stairs', 'polished_deepslate_slab', 'polished_deepslate_wall'),
        ('deepslate_bricks', 'deepslate_bricks_stairs', 'deepslate_bricks_slab', 'deepslate_bricks_wall'),
        ('deepslate_tiles', 'deepslate_tiles_stairs', 'deepslate_tiles_slab', 'deepslate_tiles_wall'),
        ('tuff', 'tuff_stairs', 'tuff_slab', 'tuff_wall'),
        ('polished_tuff', 'polished_tuff_stairs', 'polished_tuff_slab', 'polished_tuff_wall'),
        ('tuff_bricks', 'tuff_bricks_stairs', 'tuff_bricks_slab', 'tuff_bricks_wall'),
        ('granite', 'granite_stairs', 'granite_slab', 'granite_wall'),
        ('polished_granite', 'polished_granite_stairs', 'polished_granite_slab', None),
        ('calcite', 'calcite_stairs', 'calcite_slab', 'calcite_wall'),
        ('polished_calcite', 'polished_calcite_stairs', 'polished_calcite_slab', 'polished_calcite_wall'),
        ('polished_calcite_bricks', 'polished_calcite_brick_stairs', 'polished_calcite_brick_slab',
         'polished_calcite_brick_wall'),
        ('bamboo_planks', 'bamboo_stairs', 'bamboo_slab', None),
        ('bamboo_mosaic', 'bamboo_mosaic_stairs', 'bamboo_mosaic_slab', None),
        ('mud_bricks', 'mud_brick_stairs', 'mud_brick_slab', 'mud_brick_wall'),
        ('resin_bricks', 'resin_brick_stairs', 'resin_brick_slab', 'resin_brick_wall'),
    ]
    for base, st, sl, wa in sets:
        t = btex(base)
        gen_stairs(st, t, t, t)
        if sl == 'polished_calcite_slab':
            side = btex('polished_calcite_slab_side')
            write('models/block/polished_calcite_slab_double.json',
                  {'parent': 'block/cube_column', 'textures': {'end': t, 'side': side}})
            gen_slab(sl, t, side, t, 'polished_calcite_slab_double')
        else:
            if base in ('granite', 'polished_granite'):
                write('models/block/%s.json' % base, {'parent': 'block/cube_all', 'textures': {'all': t}})
            gen_slab(sl, t, t, t, base)
        if wa:
            gen_wall(wa, t)

    # ---------------- мідь (4 стадії + вощені; вощені беруть моделі невощених) ----------------
    for w in ('', 'waxed_'):
        for st in COPPER_STAGES:
            p_, u = w + st, st
            simple_block(p_ + 'cut_copper', u + 'cut_copper')
            t = btex(u + 'cut_copper')
            gen_stairs(p_ + 'cut_copper_stairs', t, t, t)
            gen_slab(p_ + 'cut_copper_slab', t, t, t, p_ + 'cut_copper')
            simple_block(p_ + 'chiseled_copper', u + 'chiseled_copper')
            simple_block(p_ + 'copper_grate', u + 'copper_grate')
            port_variants(u + 'copper_bulb', p_ + 'copper_bulb', {'lit', 'powered'})
            item_parent(p_ + 'copper_bulb', u + 'copper_bulb')
            port_variants(p_ + 'copper_door', p_ + 'copper_door', {'facing', 'half', 'hinge', 'open'})
            item_from_26(p_ + 'copper_door')
            port_variants(p_ + 'copper_trapdoor', p_ + 'copper_trapdoor', {'facing', 'half', 'open'})
            item_from_26(p_ + 'copper_trapdoor')

    # ---------------- мідні дрібниці (1.21.9): ланцюги, ліхтарі, ґрати, громовідводи, факел ----------------
    for w in ('', 'waxed_'):
        for st in COPPER_STAGES:
            p_ = w + st
            port_variants(p_ + 'copper_chain', p_ + 'copper_chain', {'axis'})
            item_from_26(p_ + 'copper_chain')
            port_variants(p_ + 'copper_lantern', p_ + 'copper_lantern', {'hanging'})
            item_from_26(p_ + 'copper_lantern')
            port_multipart(p_ + 'copper_bars', p_ + 'copper_bars')
            item_from_26(p_ + 'copper_bars')
            port_variants(p_ + 'lightning_rod', p_ + 'lightning_rod', {'facing', 'powered'})
            item_from_26(p_ + 'lightning_rod')
    floor = bs_ref(port_block_model('copper_torch'))
    wall = bs_ref(port_block_model('copper_wall_torch'))
    tv = {'facing=up': {'model': floor}}
    for k, v in load('blockstates/copper_wall_torch.json')['variants'].items():
        tv[k] = dict({'model': wall}, **({'y': v['y']} if 'y' in v else {}))
    blockstate('copper_torch', {'variants': tv})
    item_from_26('copper_torch')
    tex('minecraft:particle/copper_fire_flame')  # див. client/ParticleCopperFlame.java
    upscale_particle(os.path.join(OUT, 'textures', 'particle', 'copper_fire_flame.png'))

    # ---------------- кафедра (модель 26.4 + книга рендериться окремо) ----------------
    lect = port_block_model('lectern')
    blockstate('lectern', {'variants': {
        'facing=%s,has_book=%s' % (f, hb): dict({'model': bs_ref(lect)}, **({'y': y} if y else {}))
        for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)) for hb in ('false', 'true')}})
    item_parent('lectern', 'lectern')
    tex('minecraft:entity/enchantment/enchanting_table_book')

    # ---------------- морські огірки / морська трава ----------------
    pickle_names = {1: 'sea_pickle', 2: 'two_sea_pickles', 3: 'three_sea_pickles', 4: 'four_sea_pickles'}
    dead_names = {1: 'dead_sea_pickle', 2: 'two_dead_sea_pickles', 3: 'three_dead_sea_pickles',
                  4: 'four_dead_sea_pickles'}
    pv = {}
    for n in range(1, 5):
        dry = bs_ref(port_block_model(dead_names[n]))
        pv.update(water_variants(dry, pickle_names[n], pickle_names[n] + '_water', 'pickles=%d' % n,
                                 rotations=(None, 90, 180, 270)))
    blockstate('sea_pickle', {'variants': pv})
    item_from_26('sea_pickle')

    full, surf = water_model('seagrass', 'seagrass_water')
    blockstate('seagrass', {'variants': {'surface=false': {'model': full}, 'surface=true': {'model': surf}}})
    item_from_26('seagrass')
    tv = {}
    for half, mname in (('lower', 'tall_seagrass_bottom'), ('upper', 'tall_seagrass_top')):
        full, surf = water_model(mname, mname + '_water')
        tv['half=%s,surface=false' % half] = {'model': full}
        tv['half=%s,surface=true' % half] = {'model': surf}
    blockstate('tall_seagrass', {'variants': tv})

    # ---------------- свічки (1-4 у блоці) і торти зі свічкою ----------------
    for c in CANDLES:
        port_variants(c, c, {'candles', 'lit'})
        item_from_26(c)
        port_variants(c + '_cake', c + '_cake', {'lit'})

    # ---------------- рослини 1.17-1.21 ----------------
    for p_ in ('short_dry_grass', 'tall_dry_grass', 'bush'):
        port_variants(p_, p_, set())
        item_from_26(p_)
    port_variants('pale_hanging_moss', 'pale_hanging_moss', {'tip'})
    item_from_26('pale_hanging_moss')
    dry = bs_ref(port_block_model('hanging_roots'))
    blockstate('hanging_roots', {'variants': water_variants(dry, 'hanging_roots', 'hanging_roots_water')})
    item_from_26('hanging_roots')
    for p_ in ('wildflowers', 'pink_petals', 'leaf_litter'):
        port_multipart(p_, p_)
        item_from_26(p_)
    # краплелисти: усе може стояти у воді; листок "у воді" — окремий блок з тим самим blockstate
    def water_port(name26, outs):
        d = load('blockstates/%s.json' % name26)
        res = {}
        for key, val in d['variants'].items():
            mname = strip_ns(val['model']).split('/', 1)[1]
            dry_ref = bs_ref(port_block_model(mname))
            res.update(water_variants(dry_ref, mname, mname + '_water', key, rotations=(val.get('y'),)))
        for o in outs:
            blockstate(o, {'variants': res})
    water_port('big_dripleaf', ('big_dripleaf', 'big_dripleaf_waterlogged'))
    water_port('big_dripleaf_stem', ('big_dripleaf_stem',))
    water_port('small_dripleaf', ('small_dripleaf',))
    item_from_26('big_dripleaf')
    item_from_26('small_dripleaf')
    # трутовик (26.x)
    port_variants('shelf_mushroom', 'shelf_mushroom', {'age', 'facing'})
    item_from_26('shelf_mushroom')
    # світлолишайник: грані з 26.4 + окремі частини води (waterlogged / surface)
    port_multipart('glow_lichen', 'glow_lichen')
    wt = {'water': 'futuremc_additional:blocks/water_still', 'particle': 'futuremc_additional:blocks/water_still'}
    write('models/block/water_only.json', {'parent': 'block/block', 'ambientocclusion': False, 'textures': wt,
                                           'elements': [water_element(False)]})
    write('models/block/water_only_surface.json', {'parent': 'block/block', 'ambientocclusion': False, 'textures': wt,
                                                   'elements': [water_element(True), water_surface_underside()]})
    for mf in ('glow_lichen', 'resin_clump'):
        if mf != 'glow_lichen':
            port_multipart(mf, mf)
        bs_ = load_out_blockstate(mf)
        bs_['multipart'].append({'when': {'waterlogged': 'true', 'surface': 'false'}, 'apply': {'model': m('water_only')}})
        bs_['multipart'].append({'when': {'waterlogged': 'true', 'surface': 'true'}, 'apply': {'model': m('water_only_surface')}})
        blockstate(mf, bs_)
        item_from_26(mf)
    item_from_26('resin_brick')
    # квіти 1.19-1.21
    for p_ in ('torchflower', 'cactus_flower', 'firefly_bush'):
        port_variants(p_, p_, set())
        item_from_26(p_)
    port_variants('torchflower_crop', 'torchflower_crop', {'age'})
    tfc = load_out_blockstate('torchflower_crop')
    tfc['variants']['age=2'] = tfc['variants']['age=1']
    blockstate('torchflower_crop', tfc)
    item_from_26('torchflower_seeds')
    firefly_texture()  # див. client/ParticleFirefly.java
    # печерні ліани: один блок, кінчик (tip) обчислюється, ягоди в метаданих
    cv = {}
    for tip, base in (('true', 'cave_vines'), ('false', 'cave_vines_plant')):
        for berries, suffix in (('false', ''), ('true', '_lit')):
            cv['berries=%s,tip=%s' % (berries, tip)] = {'model': bs_ref(port_block_model(base + suffix))}
    blockstate('cave_vines', {'variants': cv})
    item_from_26('glow_berries')
    # спорова квітка, вкорінена земля, очоцвіт, глечикова рослина
    for p_ in ('spore_blossom', 'rooted_dirt', 'open_eyeblossom', 'closed_eyeblossom', 'dried_kelp_block'):
        port_variants(p_, p_, set())
        item_from_26(p_)
    port_variants('pitcher_plant', 'pitcher_plant', {'half'})
    item_from_26('pitcher_plant')
    port_variants('pitcher_crop', 'pitcher_crop', {'age', 'half'})
    pc = load_out_blockstate('pitcher_crop')
    pc['variants'] = {k: v for k, v in pc['variants'].items() if 'age=4' not in k}  # у 1.12 стадій 0-3
    blockstate('pitcher_crop', pc)
    item_from_26('pitcher_pod')
    # ламінарія: завжди у воді; кінчик (tip) обчислюється
    kv = {}
    for tip, base in (('true', 'kelp'), ('false', 'kelp_plant')):
        full, surf = water_model(base, base + '_water')
        for sf, ref in (('false', full), ('true', surf)):
            kv['surface=%s,tip=%s' % (sf, tip)] = {'model': ref}
    blockstate('kelp', {'variants': kv})
    item_from_26('kelp')
    item_from_26('dried_kelp')
    # мапа кольорів сухого листя (у 1.12 її немає) — див. client/DryFoliageColor.java
    os.makedirs(os.path.join(OUT, 'textures', 'colormap'), exist_ok=True)
    shutil.copyfile(os.path.join(MC, 'textures', 'colormap', 'dry_foliage.png'),
                    os.path.join(OUT, 'textures', 'colormap', 'dry_foliage.png'))

    # ---------------- крапельний камінь ----------------
    simple_block('dripstone_block')
    dv = {}
    for th in ('tip_merge', 'tip', 'frustum', 'middle', 'base'):
        for d in ('up', 'down'):
            mname = 'pointed_dripstone_%s_%s' % (d, th)
            dry = bs_ref(port_block_model(mname))
            dv.update(water_variants(dry, mname, mname + '_water', 'thickness=%s,vertical_direction=%s' % (th, d)))
    blockstate('pointed_dripstone', {'variants': dv})
    item_from_26('pointed_dripstone')

    # ---------------- корали ----------------
    for c in CORALS:
        for d in ('', 'dead_'):
            simple_block('%s%s_coral_block' % (d, c))
            for kind in ('coral', 'coral_fan'):
                n = '%s%s_%s' % (d, c, kind)
                dry = bs_ref(port_block_model(n))
                blockstate(n, {'variants': water_variants(dry, n, n + '_water')})
                item_from_26(n)
            n = '%s%s_coral_wall_fan' % (d, c)
            dry = bs_ref(port_block_model(n))
            wv = {}
            for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
                wv.update(water_variants(dry, n, n + '_water', 'facing=' + f, rotations=(y,)))
            blockstate(n, {'variants': wv})

    # ---------------- азалія ----------------
    for b in ('azalea', 'flowering_azalea', 'azalea_leaves', 'flowering_azalea_leaves'):
        simple_block(b)

    # ---------------- мох ----------------
    for c in ('moss_carpet', 'pale_moss_carpet'):
        ref = port_block_model(c)
        blockstate(c, {'variants': {'normal': {'model': bs_ref(ref)}}})
        item_parent(c, c)

    # ---------------- таблички та висячі таблички ----------------
    # шаблони для поворотів k = 0, 1, 2, -1 (кут елементів = -22.5 * k)
    for k, suffix in ((0, '0'), (1, '1'), (2, '2'), (-1, 'm1')):
        port_block_model('template_sign_rot_0', 'template_sign_rot_' + suffix, extra_angle=-22.5 * k)
        port_block_model('template_hanging_sign_rot_0', 'template_hanging_sign_rot_' + suffix, extra_angle=-22.5 * k)
        port_block_model('template_attached_hanging_sign_rot_0', 'template_attached_hanging_sign_rot_' + suffix,
                         extra_angle=-22.5 * k)
    port_block_model('template_wall_sign')
    port_block_model('template_wall_hanging_sign')

    def rot_entry(prefix, r):
        q, k = divmod(r, 4)
        if k == 3:
            model, y = prefix + 'm1', (q + 1) * 90 % 360
        else:
            model, y = prefix + str(k), q * 90
        e = {'model': m(model)}
        if y:
            e['y'] = y
        return e

    for w in WOODS:
        st = {'all': btex(w + '_sign'), 'particle': btex(PARTICLE_SIGN[w])}
        ht = {'all': btex(w + '_hanging_sign'), 'particle': btex(PARTICLE_HANGING[w])}
        for s in ('0', '1', '2', 'm1'):
            write('models/block/%s_sign_rot_%s.json' % (w, s),
                  {'parent': '%s:block/template_sign_rot_%s' % (NS, s), 'textures': st})
            write('models/block/%s_hanging_sign_rot_%s.json' % (w, s),
                  {'parent': '%s:block/template_hanging_sign_rot_%s' % (NS, s), 'textures': ht})
            write('models/block/%s_hanging_sign_attached_rot_%s.json' % (w, s),
                  {'parent': '%s:block/template_attached_hanging_sign_rot_%s' % (NS, s), 'textures': ht})
        write('models/block/%s_wall_sign.json' % w, {'parent': NS + ':block/template_wall_sign', 'textures': st})
        write('models/block/%s_wall_hanging_sign.json' % w,
              {'parent': NS + ':block/template_wall_hanging_sign', 'textures': ht})
        blockstate(w + '_sign', {'variants': {'rotation=%d' % r: rot_entry(w + '_sign_rot_', r) for r in range(16)}})
        hv = {}
        for r in range(16):
            hv['attached=false,rotation=%d' % r] = rot_entry(w + '_hanging_sign_rot_', r)
            hv['attached=true,rotation=%d' % r] = rot_entry(w + '_hanging_sign_attached_rot_', r)
        blockstate(w + '_hanging_sign', {'variants': hv})
        for kind in ('wall_sign', 'wall_hanging_sign'):
            blockstate('%s_%s' % (w, kind), {'variants': {
                'facing=%s' % f: dict({'model': m('%s_%s' % (w, kind))}, **({'y': y} if y else {}))
                for f, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270))}})
        item_from_26(w + '_sign')
        item_from_26(w + '_hanging_sign')

    # ---------------- кнопки та натискні плити (крім дуба — він є у грі) ----------------
    btn = load_112_blockstate('wooden_button')
    plate = load_112_blockstate('wooden_pressure_plate')
    for w in WOODS:
        if w == 'oak':
            continue
        t = btex(w + '_planks')
        for part in ('', '_pressed', '_inventory'):
            write('models/block/%s_button%s.json' % (w, part), {'parent': 'block/button' + part,
                                                               'textures': {'texture': t}})
        write('models/block/%s_pressure_plate_up.json' % w, {'parent': 'block/pressure_plate_up',
                                                             'textures': {'texture': t}})
        write('models/block/%s_pressure_plate_down.json' % w, {'parent': 'block/pressure_plate_down',
                                                               'textures': {'texture': t}})
        blockstate(w + '_button', rename_models(btn, {'wooden_button': m(w + '_button'),
                                                      'wooden_button_pressed': m(w + '_button_pressed')}))
        blockstate(w + '_pressure_plate', rename_models(plate, {
            'wooden_pressure_plate_up': m(w + '_pressure_plate_up'),
            'wooden_pressure_plate_down': m(w + '_pressure_plate_down')}))
        item_parent(w + '_button', w + '_button_inventory')
        item_parent(w + '_pressure_plate', w + '_pressure_plate_up')

    # ---------------- полиці ----------------
    body = load('models/block/template_shelf_body.json')
    unp = load('models/block/template_shelf_unpowered.json')
    write('models/block/template_shelf.json', {
        'parent': 'block/block', 'display': body['display'], 'textures': {'particle': '#particle'},
        'elements': [fix_element(e) for e in body['elements'] + unp['elements']]})
    port_block_model('template_shelf_inventory')
    for w in WOODS:
        t = {'all': btex(w + '_shelf'), 'particle': btex(PARTICLE_HANGING[w])}
        write('models/block/%s_shelf.json' % w, {'parent': NS + ':block/template_shelf', 'textures': t})
        write('models/block/%s_shelf_inventory.json' % w, {'parent': NS + ':block/template_shelf_inventory',
                                                           'textures': t})
        blockstate(w + '_shelf', {'variants': {
            'facing=%s' % f: dict({'model': m(w + '_shelf')}, **({'y': y} if y else {}))
            for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
        item_parent(w + '_shelf', w + '_shelf_inventory')

    # ---------------- різьблена книжкова шафа ----------------
    port_multipart('chiseled_bookshelf', 'chiseled_bookshelf')
    item_from_26('chiseled_bookshelf')

    # ---------------- вишня, мангр, блідий дуб ----------------
    for w in TREES:
        for b in (w + '_log', w + '_wood', 'stripped_%s_log' % w, 'stripped_%s_wood' % w):
            port_variants(b, b, {'axis'})
            item_from_26(b)
        simple_block(w + '_planks')
        t = btex(w + '_planks')
        gen_stairs(w + '_stairs', t, t, t)
        gen_slab(w + '_slab', t, t, t, w + '_planks')
        port_multipart(w + '_fence', w + '_fence')
        item_from_26(w + '_fence')
        port_variants(w + '_fence_gate', w + '_fence_gate', {'facing', 'in_wall', 'open'})
        item_from_26(w + '_fence_gate')
        port_variants(w + '_door', w + '_door', {'facing', 'half', 'hinge', 'open'})
        item_from_26(w + '_door')
        port_variants(w + '_trapdoor', w + '_trapdoor', {'facing', 'half', 'open'})
        item_from_26(w + '_trapdoor')
        for lv in TREE_LEAVES[w]:
            port_variants(lv, lv, set())
            item_from_26(lv)
        port_variants(TREE_SAPLINGS[w], TREE_SAPLINGS[w], {'age', 'hanging'} if w == 'mangrove' else set())
        item_from_26(TREE_SAPLINGS[w])
    for b in ('mangrove_roots',):
        port_variants(b, b, set())
        item_from_26(b)
    port_variants('muddy_mangrove_roots', 'muddy_mangrove_roots', {'axis'})
    item_from_26('muddy_mangrove_roots')
    for setname, first, cnt in (('cherry', 0, 12), ('pale_oak', 0, 12), ('yellow_poplar', 1, 4), ('orange_poplar', 1, 4),
                                ('red_poplar', 1, 4), ('leaf', 0, 12)):  # див. client/ParticleLeaf.java
        for i in range(first, first + cnt):
            ref = tex('minecraft:particle/%s_%d' % (setname, i))
            upscale_particle(os.path.join(OUT, 'textures', 'particle', '%s_%d.png' % (setname, i)))
    tex('minecraft:particle/glow')  # див. client/ParticleGlow.java (віск/окис на міді)
    upscale_particle(os.path.join(OUT, 'textures', 'particle', 'glow.png'))

    # ---------------- бамбук ----------------
    port_multipart('bamboo_fence', 'bamboo_fence')
    item_from_26('bamboo_fence')
    port_variants('bamboo_fence_gate', 'bamboo_fence_gate', {'facing', 'in_wall', 'open'})
    item_from_26('bamboo_fence_gate')
    port_variants('bamboo_door', 'bamboo_door', {'facing', 'half', 'hinge', 'open'})
    item_from_26('bamboo_door')
    port_variants('bamboo_trapdoor', 'bamboo_trapdoor', {'facing', 'half', 'open'})
    item_from_26('bamboo_trapdoor')

    gen_amethyst()
    gen_froglights_pot()
    gen_snow_glow()
    gen_recipes()
    gen_lang()
    print('Готово: %d моделей, %d рецептів' % (
        sum(len(f) for _, _, f in os.walk(os.path.join(OUT, 'models'))), len(RECIPES)))


V112 = os.environ.get('V112_ASSETS')


def load_112_blockstate(name):
    """Ванільні blockstates 1.12 (кнопка / натискна плита) — потрібні лише як шаблон."""
    if name == 'wooden_button':
        v = {}
        for f, rot in (('up', {}), ('down', {'x': 180}), ('east', {'x': 90, 'y': 90}), ('west', {'x': 90, 'y': 270}),
                       ('south', {'x': 90, 'y': 180}), ('north', {'x': 90})):
            for p, model in (('false', 'wooden_button'), ('true', 'wooden_button_pressed')):
                v['facing=%s,powered=%s' % (f, p)] = dict({'model': model, 'uvlock': True}, **rot)
        return {'variants': v}
    if name == 'wooden_pressure_plate':
        return {'variants': {'powered=false': {'model': 'wooden_pressure_plate_up'},
                             'powered=true': {'model': 'wooden_pressure_plate_down'}}}
    raise KeyError(name)


def rename_models(bs, mapping):
    bs = json.loads(json.dumps(bs))
    for v in bs['variants'].values():
        v['model'] = mapping[v['model']]
    return bs


# --------------------------------------------------------------------------------------------
def gen_amethyst():
    """Аметист (1.17): блоки, бруньки, друза, тоноване скло, уламок, підзорна труба."""
    for b in ('amethyst_block', 'budding_amethyst', 'tinted_glass'):
        simple_block(b)
    for b in ('small_amethyst_bud', 'medium_amethyst_bud', 'large_amethyst_bud', 'amethyst_cluster'):
        port_variants(b, b, {'facing'})
        item_from_26(b)
        m = json.load(open(os.path.join(OUT, 'models', 'item', b + '.json')))
        if m.get('parent', '').endswith('amethyst_bud'):  # у 1.12 немає ванільної item/amethyst_bud — кладемо свою
            m['parent'] = NS + ':item/amethyst_bud'
            write('models/item/%s.json' % b, m)
    bud = load('models/item/amethyst_bud.json')
    bud['parent'] = 'item/generated'
    write('models/item/amethyst_bud.json', bud)
    item_from_26('amethyst_shard')
    item_generated('spyglass', tex('minecraft:item/spyglass'))
    hand = load('models/item/spyglass_in_hand.json')
    hand.pop('gui_light', None)
    hand['textures'] = {k: tex(v) if not v.startswith('#') else v for k, v in hand['textures'].items()}
    hand['textures'] = {k: (v if v.startswith('#') or ':' in v else tex('minecraft:' + v)) for k, v in hand['textures'].items()}
    hand['textures']['particle'] = hand['textures']['spyglass']  # 1.12 не розв'язує '#x' на текстуру тієї ж моделі без батька
    write('models/item/spyglass_in_hand.json', hand)
    os.makedirs(os.path.join(OUT, 'textures', 'misc'), exist_ok=True)
    shutil.copyfile(os.path.join(MC, 'textures', 'misc', 'spyglass_scope.png'),
                    os.path.join(OUT, 'textures', 'misc', 'spyglass_scope.png'))
    S = NS + ':'
    shaped('amethyst_block', ['##', '##'], {'#': S + 'amethyst_shard'}, S + 'amethyst_block')
    shaped('tinted_glass', [' A ', 'AGA', ' A '], {'A': S + 'amethyst_shard', 'G': 'ore:blockGlassColorless'},
           S + 'tinted_glass', 2)
    shaped('spyglass', ['A', 'C', 'C'], {'A': S + 'amethyst_shard', 'C': 'ore:ingotCopper'}, S + 'spyglass')
    for key, en, uk in (('amethyst_block', 'Block of Amethyst', 'Аметистовий блок'),
                        ('budding_amethyst', 'Budding Amethyst', 'Брунькуватий аметист'),
                        ('small_amethyst_bud', 'Small Amethyst Bud', 'Мала аметистова брунька'),
                        ('medium_amethyst_bud', 'Medium Amethyst Bud', 'Середня аметистова брунька'),
                        ('large_amethyst_bud', 'Large Amethyst Bud', 'Велика аметистова брунька'),
                        ('amethyst_cluster', 'Amethyst Cluster', 'Аметистова друза'),
                        ('tinted_glass', 'Tinted Glass', 'Тоноване скло')):
        name(key, en, uk)
    name('amethyst_shard', 'Amethyst Shard', 'Уламок аметисту', item=True)
    name('spyglass', 'Spyglass', 'Підзорна труба', item=True)


def gen_froglights_pot():
    """Жаб'ячі ліхтарі (1.19) і глиняний горщик (1.20, без черепків)."""
    S = NS + ':'
    for c, dye, en, uk in (('ochre', 'ore:dyeYellow', 'Ochre', 'Охряний'), ('verdant', 'ore:dyeLime', 'Verdant', 'Зеленавий'),
                           ('pearlescent', 'ore:dyePurple', 'Pearlescent', 'Перламутровий')):
        n = c + '_froglight'
        port_variants(n, n, {'axis'})
        item_from_26(n)
        # у 1.12 жаб немає: магмовий крем + блок світлокаменю + барвник
        shapeless(n, ['minecraft:magma_cream', 'minecraft:glowstone', dye], S + n)
        name(n, en + ' Froglight', uk + " жаб'ячий ліхтар")
    base = tex('minecraft:entity/decorated_pot/decorated_pot_base')
    side = tex('minecraft:entity/decorated_pot/decorated_pot_side')

    def faces(uvs, rot=0):
        return {f: dict({'uv': uv, 'texture': '#' + t}, **({'rotation': rot} if rot and f not in ('up', 'down') else {}))
                for f, (t, uv) in uvs.items()}
    sd = ('side', [1, 0, 15, 16])
    elements = [
        {'from': [1, 0, 1], 'to': [15, 16, 15], 'faces': faces({
            'north': sd, 'south': sd, 'east': sd, 'west': sd,
            'up': ('base', [0, 6.5, 7, 13.5]), 'down': ('base', [7, 6.5, 14, 13.5])})},
        {'from': [5, 16, 5], 'to': [11, 17, 11], 'faces': faces({
            'north': ('base', [3, 5.5, 6, 6]), 'east': ('base', [6, 5.5, 9, 6]),
            'south': ('base', [9, 5.5, 12, 6]), 'west': ('base', [0, 5.5, 3, 6])}, 180)},
        {'from': [4, 17, 4], 'to': [12, 20, 12], 'faces': faces({
            'north': ('base', [4, 4, 8, 5.5]), 'east': ('base', [8, 4, 12, 5.5]),
            'south': ('base', [12, 4, 16, 5.5]), 'west': ('base', [0, 4, 4, 5.5]),
            'up': ('base', [8, 0, 12, 4]), 'down': ('base', [4, 0, 8, 4])}, 180)}]
    write('models/block/decorated_pot.json', {'parent': 'block/block', 'textures': {'base': base, 'side': side, 'particle': base},
                                              'elements': elements})
    blockstate('decorated_pot', {'variants': {
        'facing=%s' % f: dict({'model': m('decorated_pot')}, **({'y': y} if y else {}))
        for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
    item_parent('decorated_pot', 'decorated_pot')
    # рецепт лише з цеглин (видно в JEI); цеглини з черепками в будь-якій комбінації — DecoratedPotRecipe у Java
    shaped('decorated_pot', [' B ', 'B B', ' B '], {'B': 'minecraft:brick'}, S + 'decorated_pot')
    name('decorated_pot', 'Decorated Pot', 'Глиняний горщик')
    for n, uk in SHERDS:
        item_generated(n + '_pottery_sherd', tex('minecraft:item/%s_pottery_sherd' % n))
        tex('minecraft:entity/decorated_pot/%s_pottery_pattern' % n)  # для граней горщика
        name(n + '_pottery_sherd', n.replace('_', ' ').title() + ' Pottery Sherd', 'Гончарний черепок «%s»' % uk, item=True)


SHERDS = [('angler', 'Рибалка'), ('archer', 'Лучник'), ('arms_up', 'Руки догори'), ('blade', 'Лезо'),
          ('brewer', 'Варильник'), ('burn', "Полум'я"), ('danger', 'Небезпека'), ('explorer', 'Дослідник'),
          ('flow', 'Плин'), ('friend', 'Друг'), ('guster', 'Порив'), ('heart', 'Серце'),
          ('heartbreak', 'Розбите серце'), ('howl', 'Виття'), ('miner', 'Шахтар'), ('mourner', 'Жалобник'),
          ('plenty', 'Достаток'), ('prize', 'Нагорода'), ('scrape', 'Шкребіння'), ('sheaf', 'Сніп'),
          ('shelter', 'Укриття'), ('skull', 'Череп'), ('snort', 'Нюхач')]


def gen_snow_glow():
    """Сніжна цегла (26.x), світляний чорнильний мішок і світляна рамка (1.17), малюнки висячих табличок для редактора."""
    S = NS + ':'
    simple_block('snow_bricks')
    t = btex('snow_bricks')
    gen_stairs('snow_brick_stairs', t, t, t)
    gen_slab('snow_brick_slab', t, t, t, 'snow_bricks')
    gen_wall('snow_brick_wall', t)
    shaped('snow_bricks', ['##', '##'], {'#': 'minecraft:snow'}, S + 'snow_bricks', 4)
    shaped('snow_brick_stairs', ['X  ', 'XX ', 'XXX'], {'X': S + 'snow_bricks'}, S + 'snow_brick_stairs', 4)
    shaped('snow_brick_slab', ['XXX'], {'X': S + 'snow_bricks'}, S + 'snow_brick_slab', 6)
    shaped('snow_brick_wall', ['XXX', 'XXX'], {'X': S + 'snow_bricks'}, S + 'snow_brick_wall', 6)
    for key, en, uk in (('snow_bricks', 'Snow Bricks', 'Снігова цегла'),
                        ('snow_brick_stairs', 'Snow Brick Stairs', 'Сходи зі снігової цегли'),
                        ('snow_brick_slab', 'Snow Brick Slab', 'Напівблок зі снігової цегли'),
                        ('snow_brick_wall', 'Snow Brick Wall', 'Мур зі снігової цегли')):
        name(key, en, uk)
    item_generated('glow_ink_sac', tex('minecraft:item/glow_ink_sac'))
    item_generated('glow_item_frame', tex('minecraft:item/glow_item_frame'))
    back = tex('minecraft:block/glow_item_frame')
    write('models/block/glow_item_frame.json', {'parent': 'block/item_frame', 'textures': {'back': back}})
    write('models/block/glow_item_frame_map.json', {'parent': 'block/item_frame_map', 'textures': {'back': back}})
    blockstate('glow_item_frame_entity', {'variants': {'normal': {'model': m('glow_item_frame')},
                                                       'map': {'model': m('glow_item_frame_map')}}})
    # у 1.12 світляних кальмарів немає: чорнильний мішок + світлокаменевий пил
    shapeless('glow_ink_sac', [('minecraft:dye', 0), 'minecraft:glowstone_dust'], S + 'glow_ink_sac')
    shapeless('glow_item_frame', ['minecraft:item_frame', S + 'glow_ink_sac'], S + 'glow_item_frame')
    name('glow_ink_sac', 'Glow Ink Sac', 'Світляний чорнильний мішок', item=True)
    name('glow_item_frame', 'Glow Item Frame', 'Світляна рамка', item=True)
    EN['entity.%s.glow_item_frame.name' % NS] = 'Glow Item Frame'
    UK['entity.%s.glow_item_frame.name' % NS] = 'Світляна рамка'
    EN['%s.hanging_sign.edit' % NS] = 'Edit Hanging Sign Message'
    UK['%s.hanging_sign.edit' % NS] = 'Редагування висячої таблички'
    os.makedirs(os.path.join(OUT, 'textures', 'gui', 'hanging_signs'), exist_ok=True)
    for w in ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'bamboo', 'cherry', 'mangrove', 'pale_oak', 'poplar'):
        shutil.copyfile(os.path.join(MC, 'textures', 'gui', 'hanging_signs', w + '.png'),
                        os.path.join(OUT, 'textures', 'gui', 'hanging_signs', w + '.png'))


def gen_recipes():
    S = 'futuremc_additional:'

    def stairs(base, out):
        shaped(out, ['X  ', 'XX ', 'XXX'], {'X': base}, S + out, 4)

    def slab(base, out):
        shaped(out, ['XXX'], {'X': base}, S + out, 6)

    def wall(base, out):
        shaped(out, ['XXX', 'XXX'], {'X': base}, S + out, 6)

    # --- граніт ---
    granite, pgranite = ('minecraft:stone', 1), ('minecraft:stone', 2)
    stairs(granite, 'granite_stairs')
    slab(granite, 'granite_slab')
    wall(granite, 'granite_wall')
    stairs(pgranite, 'polished_granite_stairs')
    slab(pgranite, 'polished_granite_slab')

    # --- кальцит ---
    stairs(S + 'calcite', 'calcite_stairs')
    slab(S + 'calcite', 'calcite_slab')
    wall(S + 'calcite', 'calcite_wall')
    shaped('polished_calcite', ['SS', 'SS'], {'S': S + 'calcite'}, S + 'polished_calcite', 4)
    stairs(S + 'polished_calcite', 'polished_calcite_stairs')
    slab(S + 'polished_calcite', 'polished_calcite_slab')
    wall(S + 'polished_calcite', 'polished_calcite_wall')
    shaped('polished_calcite_bricks', ['##', '##'], {'#': S + 'polished_calcite'}, S + 'polished_calcite_bricks', 4)
    stairs(S + 'polished_calcite_bricks', 'polished_calcite_brick_stairs')
    slab(S + 'polished_calcite_bricks', 'polished_calcite_brick_slab')
    wall(S + 'polished_calcite_bricks', 'polished_calcite_brick_wall')
    shaped('calcite_pillar', ['#', '#'], {'#': S + 'calcite'}, S + 'calcite_pillar', 2)

    # --- мох / морське ---
    shaped('moss_carpet', ['##'], {'#': S + 'moss_block'}, S + 'moss_carpet', 3)
    shaped('pale_moss_carpet', ['##'], {'#': S + 'pale_moss_block'}, S + 'pale_moss_carpet', 3)
    # у 1.12 немає печер/садів, де їх можна знайти, тому даємо простий крафт
    shapeless('moss_block', [('minecraft:dirt', 0), ('minecraft:vine', None)], S + 'moss_block')
    shapeless('pale_moss_block', [S + 'moss_block', ('minecraft:dye', 15)], S + 'pale_moss_block')
    shapeless('sea_pickle', [('minecraft:slime_ball', None), ('minecraft:dye', 10)], S + 'sea_pickle')

    # --- свічки: нитка + стільник (Future MC) або бджолиний віск (Forestry) ---
    shaped('candle', ['S', 'H'], {'S': ('minecraft:string', None), 'H': ('futuremc:honeycomb', None)}, S + 'candle')
    RECIPES['candle']['conditions'] = [{'type': 'minecraft:item_exists', 'item': 'futuremc:honeycomb'}]
    shaped('candle_from_beeswax', ['S', 'W'], {'S': ('minecraft:string', None), 'W': 'ore:itemBeeswax'}, S + 'candle')
    RECIPES['candle_from_beeswax']['conditions'] = [{'type': 'forge:mod_loaded', 'modid': 'forestry'}]
    for c in COLORS:
        ore = 'dye' + ''.join(w.capitalize() for w in c.split('_'))
        shapeless(c + '_candle', [S + 'candle', 'ore:' + ore], S + c + '_candle')

    # --- багно ---
    shaped('mud', ['DDD', 'DWD', 'DDD'], {'D': ('minecraft:dirt', 0), 'W': ('minecraft:water_bucket', None)}, S + 'mud', 8)
    shapeless('packed_mud', [S + 'mud', ('minecraft:wheat', None)], S + 'packed_mud')
    shaped('mud_bricks', ['##', '##'], {'#': S + 'packed_mud'}, S + 'mud_bricks', 4)
    stairs(S + 'mud_bricks', 'mud_brick_stairs')
    slab(S + 'mud_bricks', 'mud_brick_slab')
    wall(S + 'mud_bricks', 'mud_brick_wall')
    # --- мідь: лише з міді збірки (OreDictionary), власних злитків/блоку міді немає ---
    shaped('cut_copper', ['##', '##'], {'#': 'ore:blockCopper'}, S + 'cut_copper', 4)
    shaped('copper_grate', [' # ', '# #', ' # '], {'#': 'ore:blockCopper'}, S + 'copper_grate', 4)
    shaped('copper_door', ['##', '##', '##'], {'#': 'ore:ingotCopper'}, S + 'copper_door', 3)
    shaped('copper_trapdoor', ['##', '##'], {'#': 'ore:ingotCopper'}, S + 'copper_trapdoor', 1)
    shaped('copper_bulb', [' C ', 'CBC', ' R '], {'C': 'ore:blockCopper', 'B': 'minecraft:blaze_rod',
                                                   'R': 'ore:dustRedstone'}, S + 'copper_bulb', 4)
    for w in ('', 'waxed_'):
        for st in COPPER_STAGES:
            p_ = w + st
            stairs(S + p_ + 'cut_copper', p_ + 'cut_copper_stairs')
            slab(S + p_ + 'cut_copper', p_ + 'cut_copper_slab')
            shaped(p_ + 'chiseled_copper', ['#', '#'], {'#': S + p_ + 'cut_copper_slab'}, S + p_ + 'chiseled_copper')
            shaped(p_ + 'copper_grate_from_cut', ['##', '##'], {'#': S + p_ + 'cut_copper'}, S + p_ + 'copper_grate', 4)
    shaped('copper_chain', ['N', 'I', 'N'], {'N': 'ore:nuggetCopper', 'I': 'ore:ingotCopper'}, S + 'copper_chain')
    shaped('copper_torch', ['N', 'C', 'S'], {'N': 'ore:nuggetCopper', 'C': ('minecraft:coal', 32767), 'S': 'ore:stickWood'},
           S + 'copper_torch', 4)
    shaped('copper_lantern', ['NNN', 'NTN', 'NNN'], {'N': 'ore:nuggetCopper', 'T': S + 'copper_torch'}, S + 'copper_lantern')
    shaped('copper_bars', ['###', '###'], {'#': 'ore:ingotCopper'}, S + 'copper_bars', 16)
    shaped('lightning_rod', ['#', '#', '#'], {'#': 'ore:ingotCopper'}, S + 'lightning_rod')
    for st in COPPER_STAGES:
        for k in ('cut_copper', 'cut_copper_stairs', 'cut_copper_slab', 'chiseled_copper', 'copper_grate',
                  'copper_bulb', 'copper_door', 'copper_trapdoor', 'copper_chain', 'copper_lantern', 'copper_bars',
                  'lightning_rod'):
            # віск: стільник Future MC або соти/віск Forestry (OreDictionary, див. ModRecipes)
            shapeless('waxed_' + st + k, [S + st + k, 'ore:futuremcAdditionalWax'], S + 'waxed_' + st + k)

    # --- смола (у світі 1.12 рипучих сердець немає) ---
    shapeless('resin_clump', ['ore:slimeball', 'ore:dyeOrange'], S + 'resin_clump', 2)
    shaped('resin_block', ['RRR', 'RRR', 'RRR'], {'R': S + 'resin_clump'}, S + 'resin_block')
    shapeless('resin_clump_from_block', [S + 'resin_block'], S + 'resin_clump', 9)
    shaped('resin_bricks', ['##', '##'], {'#': S + 'resin_brick'}, S + 'resin_bricks')
    stairs(S + 'resin_bricks', 'resin_brick_stairs')
    slab(S + 'resin_bricks', 'resin_brick_slab')
    wall(S + 'resin_bricks', 'resin_brick_wall')
    shaped('chiseled_resin_bricks', ['#', '#'], {'#': S + 'resin_brick_slab'}, S + 'chiseled_resin_bricks')
    # --- рослини (у світі 1.12 їх немає; суху траву й опале листя дає піч, див. ModRecipes) ---
    shaped('tall_dry_grass', ['S', 'S'], {'S': S + 'short_dry_grass'}, S + 'tall_dry_grass')
    shapeless('bush', [('minecraft:tallgrass', 1), ('minecraft:tallgrass', 1), 'ore:treeLeaves'], S + 'bush')
    shapeless('wildflowers', [('minecraft:yellow_flower', 0), ('minecraft:red_flower', 8)], S + 'wildflowers', 2)
    shapeless('pink_petals', [('minecraft:red_flower', 7)], S + 'pink_petals', 4)
    shapeless('pink_dye_from_pink_petals', [S + 'pink_petals'], 'minecraft:dye', 1, rdata=9)
    shaped('pale_hanging_moss', ['C', 'C'], {'C': S + 'pale_moss_carpet'}, S + 'pale_hanging_moss', 2)
    shapeless('small_dripleaf', [('minecraft:waterlily', None), ('minecraft:tallgrass', 1)], S + 'small_dripleaf')
    shapeless('big_dripleaf', [S + 'small_dripleaf', ('minecraft:dye', 15)], S + 'big_dripleaf')
    shapeless('shelf_mushroom', [('minecraft:brown_mushroom', None), 'ore:logWood'], S + 'shelf_mushroom', 2)
    shapeless('rabbit_stew_from_shelf_mushroom', [('minecraft:baked_potato', None), ('minecraft:cooked_rabbit', None),
              ('minecraft:bowl', None), ('minecraft:carrot', None), S + 'shelf_mushroom'], 'minecraft:rabbit_stew')
    shapeless('hanging_roots', [('minecraft:dirt', 1), ('minecraft:string', None)], S + 'hanging_roots', 4)
    shapeless('glow_lichen', [('minecraft:vine', None), ('minecraft:glowstone_dust', None)], S + 'glow_lichen', 2)
    shapeless('glow_berries', [('futuremc:sweet_berries', None), ('minecraft:glowstone_dust', None)], S + 'glow_berries', 2)
    RECIPES['glow_berries']['conditions'] = [{'type': 'minecraft:item_exists', 'item': 'futuremc:sweet_berries'}]
    shapeless('spore_blossom', [S + 'moss_carpet', S + 'moss_carpet', S + 'pink_petals'], S + 'spore_blossom')
    shapeless('rooted_dirt', [('minecraft:dirt', 0), S + 'hanging_roots'], S + 'rooted_dirt')
    shapeless('closed_eyeblossom', [('minecraft:red_flower', 0), ('minecraft:spider_eye', None)], S + 'closed_eyeblossom')
    shapeless('orange_dye_from_open_eyeblossom', [S + 'open_eyeblossom'], 'minecraft:dye', 1, rdata=14)
    shapeless('gray_dye_from_closed_eyeblossom', [S + 'closed_eyeblossom'], 'minecraft:dye', 1, rdata=8)
    shaped('kelp', ['S', 'S', 'S'], {'S': S + 'seagrass'}, S + 'kelp')
    shaped('dried_kelp_block', ['KKK', 'KKK', 'KKK'], {'K': S + 'dried_kelp'}, S + 'dried_kelp_block')
    shapeless('dried_kelp', [S + 'dried_kelp_block'], S + 'dried_kelp', 9)
    shapeless('pitcher_pod', [('minecraft:beetroot_seeds', None), ('minecraft:cactus', None)], S + 'pitcher_pod')
    shapeless('cyan_dye_from_pitcher_plant', [S + 'pitcher_plant'], 'minecraft:dye', 2, rdata=6)
    shapeless('glow_berries_from_vine', [('minecraft:vine', None), ('minecraft:glowstone_dust', None), ('minecraft:apple', None)],
              S + 'glow_berries', 2)
    shapeless('torchflower_seeds', [('minecraft:wheat_seeds', None), ('minecraft:blaze_powder', None)], S + 'torchflower_seeds', 2)
    shapeless('orange_dye_from_torchflower', [S + 'torchflower'], 'minecraft:dye', 1, rdata=14)
    shapeless('pink_dye_from_cactus_flower', [S + 'cactus_flower'], 'minecraft:dye', 1, rdata=9)
    shapeless('firefly_bush', [S + 'bush', ('minecraft:glowstone_dust', None)], S + 'firefly_bush')

    # --- крапельний камінь (генерації у світі немає) ---
    shaped('dripstone_block', ['CT', 'TC'], {'C': ('minecraft:cobblestone', None), 'T': ('minecraft:hardened_clay', None)},
           S + 'dripstone_block', 4)
    shaped('dripstone_block_from_pointed', ['##', '##'], {'#': S + 'pointed_dripstone'}, S + 'dripstone_block')
    shapeless('pointed_dripstone', [S + 'dripstone_block'], S + 'pointed_dripstone', 4)

    # --- корали (у світі 1.12 їх немає — лише крафт) ---
    for c in CORALS:
        shaped(c + '_coral_block', [' S ', 'SDS', ' S '],
               {'S': ('minecraft:prismarine_shard', None), 'D': ('minecraft:dye', CORAL_DYE[c])},
               S + c + '_coral_block')
        shapeless(c + '_coral', [S + c + '_coral_block'], S + c + '_coral', 4)
        shaped(c + '_coral_fan', ['CC'], {'C': S + c + '_coral'}, S + c + '_coral_fan', 2)
    # --- азалія ---
    shapeless('azalea', [('minecraft:sapling', 0), S + 'moss_block'], S + 'azalea')
    shapeless('flowering_azalea', [S + 'azalea', ('minecraft:dye', 9)], S + 'flowering_azalea')

    # --- дерево ---
    for w in WOODS:
        pl = PLANKS[w]
        log = LOGS[w]
        if w != 'oak':  # дубова — через заміну ванільного рецепта minecraft:sign (див. ModEvents)
            shaped(w + '_sign', ['###', '###', ' X '], {'#': pl, 'X': 'ore:stickWood'}, S + w + '_sign', 3)
        shaped(w + '_hanging_sign', ['X X', '###', '###'], {'#': log, 'X': ('minecraft:iron_nugget', None)},
               S + w + '_hanging_sign', 6)
        shaped(w + '_shelf', ['###', '   ', '###'], {'#': log}, S + w + '_shelf', 6)
        if w != 'oak':
            shaped(w + '_button', ['#'], {'#': pl}, S + w + '_button')
            shaped(w + '_pressure_plate', ['##'], {'#': pl}, S + w + '_pressure_plate')
    shaped('chiseled_bookshelf', ['###', 'XXX', '###'], {'#': 'ore:plankWood', 'X': 'ore:slabWood'},
           S + 'chiseled_bookshelf')

    # --- вишня, мангр, блідий дуб ---
    for w in TREES:
        pl = S + w + '_planks'
        for b in (w + '_log', w + '_wood', 'stripped_%s_log' % w, 'stripped_%s_wood' % w):
            shapeless(w + '_planks_from_' + b, [S + b], pl, 4)
        shaped(w + '_wood', ['##', '##'], {'#': S + w + '_log'}, S + w + '_wood', 3)
        shaped('stripped_%s_wood' % w, ['##', '##'], {'#': S + 'stripped_%s_log' % w}, S + 'stripped_%s_wood' % w, 3)
        stairs(pl, w + '_stairs')
        slab(pl, w + '_slab')
        shaped(w + '_fence', ['W#W', 'W#W'], {'W': pl, '#': 'ore:stickWood'}, S + w + '_fence', 3)
        shaped(w + '_fence_gate', ['#W#', '#W#'], {'W': pl, '#': 'ore:stickWood'}, S + w + '_fence_gate')
        shaped(w + '_door', ['##', '##', '##'], {'#': pl}, S + w + '_door', 3)
        shaped(w + '_trapdoor', ['###', '###'], {'#': pl}, S + w + '_trapdoor', 2)
        shaped('sticks_from_%s_planks' % w, ['#', '#'], {'#': pl}, 'minecraft:stick', 4)
    # саджанців у світі 1.12 немає — вигадані рецепти з ванільних саджанців
    shapeless('cherry_sapling', [('minecraft:sapling', 0), S + 'pink_petals'], S + 'cherry_sapling')
    shapeless('mangrove_propagule', [('minecraft:sapling', 3), S + 'mud'], S + 'mangrove_propagule')
    shapeless('pale_oak_sapling', [('minecraft:sapling', 5), S + 'pale_moss_block'], S + 'pale_oak_sapling')
    shapeless('poplar_sapling', [('minecraft:sapling', 2), ('minecraft:dye', 11)], S + 'poplar_sapling')
    shapeless('muddy_mangrove_roots', [S + 'mud', S + 'mangrove_roots'], S + 'muddy_mangrove_roots')

    # --- бамбук (сам бамбук дає мод Future MC, береться через OreDictionary "bamboo") ---
    shaped('bamboo_block', ['###', '###', '###'], {'#': 'ore:bamboo'}, S + 'bamboo_block')
    shapeless('bamboo_planks', [S + 'bamboo_block'], S + 'bamboo_planks', 2)
    shapeless('bamboo_planks_from_stripped', [S + 'stripped_bamboo_block'], S + 'bamboo_planks', 2)
    stairs(S + 'bamboo_planks', 'bamboo_stairs')
    slab(S + 'bamboo_planks', 'bamboo_slab')
    shaped('bamboo_mosaic', ['#', '#'], {'#': S + 'bamboo_slab'}, S + 'bamboo_mosaic')
    stairs(S + 'bamboo_mosaic', 'bamboo_mosaic_stairs')
    slab(S + 'bamboo_mosaic', 'bamboo_mosaic_slab')
    shaped('bamboo_fence', ['W#W', 'W#W'], {'W': S + 'bamboo_planks', '#': 'ore:stickWood'}, S + 'bamboo_fence', 3)
    shaped('bamboo_fence_gate', ['#W#', '#W#'], {'W': S + 'bamboo_planks', '#': 'ore:stickWood'},
           S + 'bamboo_fence_gate')
    shaped('bamboo_door', ['##', '##', '##'], {'#': S + 'bamboo_planks'}, S + 'bamboo_door', 3)
    shaped('bamboo_trapdoor', ['###', '###'], {'#': S + 'bamboo_planks'}, S + 'bamboo_trapdoor', 2)
    shaped('sticks_from_bamboo_planks', ['#', '#'], {'#': S + 'bamboo_planks'}, 'minecraft:stick', 4)

    for n, r in RECIPES.items():
        if os.path.exists(os.path.join(OUT, 'recipes', n + '.json')):
            continue  # наявні рецепти не змінюємо
        write('recipes/%s.json' % n, r)
    # ItemSlab має підтипи, тому 1.12 вимагає "data" для напівблоків (і в результаті, і в інгредієнтах)
    rdir = os.path.join(OUT, 'recipes')
    for f in sorted(os.listdir(rdir)):
        path = os.path.join(rdir, f)
        with open(path) as fh:
            r = json.load(fh)
        if add_slab_data(r):
            with open(path, 'w') as fh:
                json.dump(r, fh, indent=2, ensure_ascii=False)


def add_slab_data(obj):
    changed = False
    if isinstance(obj, dict):
        it = obj.get('item')
        if isinstance(it, str) and it.startswith(NS + ':') and it.endswith('_slab') and 'data' not in obj:
            obj['data'] = 0
            changed = True
        for v in obj.values():
            changed |= add_slab_data(v)
    elif isinstance(obj, list):
        for v in obj:
            changed |= add_slab_data(v)
    return changed


# --------------------------------------------------------------------------------------------
WOOD_NAMES = {
    'oak': ('Oak', 'Дубова', 'Дубовий', 'Дубова'),
    'spruce': ('Spruce', 'Ялинова', 'Ялиновий', 'Ялинова'),
    'birch': ('Birch', 'Березова', 'Березовий', 'Березова'),
    'jungle': ('Jungle', 'Тропічна', 'Тропічний', 'Тропічна'),
    'acacia': ('Acacia', 'Акацієва', 'Акацієвий', 'Акацієва'),
    'dark_oak': ('Dark Oak', 'Темно-дубова', 'Темно-дубовий', 'Темно-дубова'),
    'bamboo': ('Bamboo', 'Бамбукова', 'Бамбуковий', 'Бамбукова'),
    'cherry': ('Cherry', 'Вишнева', 'Вишневий', 'Вишнева'),
    'mangrove': ('Mangrove', 'Мангрова', 'Мангровий', 'Мангрова'),
    'pale_oak': ('Pale Oak', 'Блідо-дубова', 'Блідо-дубовий', 'Блідо-дубова'),
    'poplar': ('Poplar', 'Тополева', 'Тополевий', 'Тополева'),
}


def gen_lang():
    head_en = {'itemGroup.futuremc_additional': 'Future MC Additional: Building Blocks',
               'itemGroup.futuremc_additional_copper': 'Future MC Additional: Copper',
               'itemGroup.futuremc_additional_nature': 'Future MC Additional: Natural Blocks',
               'itemGroup.futuremc_additional_functional': 'Future MC Additional: Functional & Items',
               'futuremc_additional.config.title': 'Future MC Additional'}
    head_uk = {'itemGroup.futuremc_additional': 'Future MC Additional: будівельні блоки',
               'itemGroup.futuremc_additional_copper': 'Future MC Additional: мідь',
               'itemGroup.futuremc_additional_nature': 'Future MC Additional: природні блоки',
               'itemGroup.futuremc_additional_functional': 'Future MC Additional: функціональні та предмети',
               'futuremc_additional.config.title': 'Future MC Additional'}
    rows = [
        ('lectern', 'Lectern', 'Кафедра'),
        ('deepslate', 'Deepslate', 'Глибокосланець'),
        ('cobbled_deepslate', 'Cobbled Deepslate', 'Бруківка з глибокосланцю'),
        ('polished_deepslate', 'Polished Deepslate', 'Полірований глибокосланець'),
        ('deepslate_bricks', 'Deepslate Bricks', 'Цегла з глибокосланцю'),
        ('cracked_deepslate_bricks', 'Cracked Deepslate Bricks', 'Потріскана цегла з глибокосланцю'),
        ('deepslate_tiles', 'Deepslate Tiles', 'Плитка з глибокосланцю'),
        ('cracked_deepslate_tiles', 'Cracked Deepslate Tiles', 'Потріскана плитка з глибокосланцю'),
        ('chiseled_deepslate', 'Chiseled Deepslate', 'Різьблений глибокосланець'),
        ('calcite', 'Calcite', 'Кальцит'),
        ('tuff', 'Tuff', 'Туф'),
        ('polished_tuff', 'Polished Tuff', 'Полірований туф'),
        ('tuff_bricks', 'Tuff Bricks', 'Туфова цегла'),
        ('chiseled_tuff', 'Chiseled Tuff', 'Різьблений туф'),
        ('chiseled_tuff_bricks', 'Chiseled Tuff Bricks', 'Різьблена туфова цегла'),
        ('cobbled_deepslate_stairs', 'Cobbled Deepslate Stairs', 'Сходи з бруківки з глибокосланцю'),
        ('cobbled_deepslate_slab', 'Cobbled Deepslate Slab', 'Напівблок з бруківки з глибокосланцю'),
        ('cobbled_deepslate_wall', 'Cobbled Deepslate Wall', 'Мур з бруківки з глибокосланцю'),
        ('polished_deepslate_stairs', 'Polished Deepslate Stairs', 'Сходи з полірованого глибокосланцю'),
        ('polished_deepslate_slab', 'Polished Deepslate Slab', 'Напівблок з полірованого глибокосланцю'),
        ('polished_deepslate_wall', 'Polished Deepslate Wall', 'Мур з полірованого глибокосланцю'),
        ('deepslate_bricks_stairs', 'Deepslate Brick Stairs', 'Сходи з цегли з глибокосланцю'),
        ('deepslate_bricks_slab', 'Deepslate Brick Slab', 'Напівблок з цегли з глибокосланцю'),
        ('deepslate_bricks_wall', 'Deepslate Brick Wall', 'Мур з цегли з глибокосланцю'),
        ('deepslate_tiles_stairs', 'Deepslate Tile Stairs', 'Сходи з плитки з глибокосланцю'),
        ('deepslate_tiles_slab', 'Deepslate Tile Slab', 'Напівблок з плитки з глибокосланцю'),
        ('deepslate_tiles_wall', 'Deepslate Tile Wall', 'Мур з плитки з глибокосланцю'),
        ('tuff_stairs', 'Tuff Stairs', 'Туфові сходи'),
        ('tuff_slab', 'Tuff Slab', 'Туфовий напівблок'),
        ('tuff_wall', 'Tuff Wall', 'Туфовий мур'),
        ('polished_tuff_stairs', 'Polished Tuff Stairs', 'Сходи з полірованого туфу'),
        ('polished_tuff_slab', 'Polished Tuff Slab', 'Напівблок з полірованого туфу'),
        ('polished_tuff_wall', 'Polished Tuff Wall', 'Мур з полірованого туфу'),
        ('tuff_bricks_stairs', 'Tuff Brick Stairs', 'Сходи з туфової цегли'),
        ('tuff_bricks_slab', 'Tuff Brick Slab', 'Напівблок з туфової цегли'),
        ('tuff_bricks_wall', 'Tuff Brick Wall', 'Мур з туфової цегли'),
        # граніт
        ('granite_stairs', 'Granite Stairs', 'Гранітні сходи'),
        ('granite_slab', 'Granite Slab', 'Гранітний напівблок'),
        ('granite_wall', 'Granite Wall', 'Гранітний мур'),
        ('polished_granite_stairs', 'Polished Granite Stairs', 'Сходи з полірованого граніту'),
        ('polished_granite_slab', 'Polished Granite Slab', 'Напівблок з полірованого граніту'),
        # кальцит
        ('calcite_stairs', 'Calcite Stairs', 'Кальцитові сходи'),
        ('calcite_slab', 'Calcite Slab', 'Кальцитовий напівблок'),
        ('calcite_wall', 'Calcite Wall', 'Кальцитовий мур'),
        ('calcite_pillar', 'Calcite Pillar', 'Кальцитова колона'),
        ('polished_calcite', 'Polished Calcite', 'Полірований кальцит'),
        ('polished_calcite_stairs', 'Polished Calcite Stairs', 'Сходи з полірованого кальциту'),
        ('polished_calcite_slab', 'Polished Calcite Slab', 'Напівблок з полірованого кальциту'),
        ('polished_calcite_wall', 'Polished Calcite Wall', 'Мур з полірованого кальциту'),
        ('polished_calcite_bricks', 'Polished Calcite Bricks', 'Цегла з полірованого кальциту'),
        ('polished_calcite_brick_stairs', 'Polished Calcite Brick Stairs', 'Сходи з цегли з полірованого кальциту'),
        ('polished_calcite_brick_slab', 'Polished Calcite Brick Slab', 'Напівблок з цегли з полірованого кальциту'),
        ('polished_calcite_brick_wall', 'Polished Calcite Brick Wall', 'Мур з цегли з полірованого кальциту'),
        # море
        ('sea_pickle', 'Sea Pickle', 'Морський огірок'),
        ('seagrass', 'Seagrass', 'Морська трава'),
        ('tall_seagrass', 'Tall Seagrass', 'Висока морська трава'),
        # мох
        ('moss_block', 'Moss Block', 'Мох'),
        ('moss_carpet', 'Moss Carpet', 'Моховий килимок'),
        ('pale_moss_block', 'Pale Moss Block', 'Блідий мох'),
        ('pale_moss_carpet', 'Pale Moss Carpet', 'Блідий моховий килимок'),
        # бамбук
        ('bamboo_block', 'Block of Bamboo', 'Блок бамбуку'),
        ('stripped_bamboo_block', 'Block of Stripped Bamboo', 'Блок обтесаного бамбуку'),
        ('bamboo_planks', 'Bamboo Planks', 'Бамбукові дошки'),
        ('bamboo_mosaic', 'Bamboo Mosaic', 'Бамбукова мозаїка'),
        ('bamboo_stairs', 'Bamboo Stairs', 'Бамбукові сходи'),
        ('bamboo_slab', 'Bamboo Slab', 'Бамбуковий напівблок'),
        ('bamboo_mosaic_stairs', 'Bamboo Mosaic Stairs', 'Сходи з бамбукової мозаїки'),
        ('bamboo_mosaic_slab', 'Bamboo Mosaic Slab', 'Напівблок з бамбукової мозаїки'),
        ('bamboo_fence', 'Bamboo Fence', 'Бамбуковий паркан'),
        ('bamboo_fence_gate', 'Bamboo Fence Gate', 'Бамбукова хвіртка'),
        ('bamboo_door', 'Bamboo Door', 'Бамбукові двері'),
        ('bamboo_trapdoor', 'Bamboo Trapdoor', 'Бамбуковий люк'),
        ('chiseled_bookshelf', 'Chiseled Bookshelf', 'Різьблена книжкова шафа'),
        ('azalea', 'Azalea', 'Азалія'),
        ('flowering_azalea', 'Flowering Azalea', 'Квітуча азалія'),
        ('azalea_leaves', 'Azalea Leaves', 'Листя азалії'),
        ('flowering_azalea_leaves', 'Flowering Azalea Leaves', 'Квітуче листя азалії'),
    ]
    coral_names = {'tube': ('Tube', 'трубчастого'), 'brain': ('Brain', 'мозкового'),
                   'bubble': ('Bubble', 'бульбашкового'), 'fire': ('Fire', 'вогняного'),
                   'horn': ('Horn', 'рогового')}
    coral_adj = {'tube': 'Трубчастий', 'brain': 'Мозковий', 'bubble': 'Бульбашковий', 'fire': 'Вогняний',
                 'horn': 'Роговий'}
    for c, (en, gen) in coral_names.items():
        adj = coral_adj[c]
        rows += [
            (c + '_coral_block', en + ' Coral Block', 'Блок %s коралу' % gen),
            ('dead_%s_coral_block' % c, 'Dead %s Coral Block' % en, 'Блок мертвого %s коралу' % gen),
            (c + '_coral', en + ' Coral', adj + ' корал'),
            ('dead_%s_coral' % c, 'Dead %s Coral' % en, 'Мертвий %s корал' % adj.lower()),
            (c + '_coral_fan', en + ' Coral Fan', 'Віяло %s коралу' % gen),
            ('dead_%s_coral_fan' % c, 'Dead %s Coral Fan' % en, 'Віяло мертвого %s коралу' % gen),
            (c + '_coral_wall_fan', en + ' Coral Fan', 'Віяло %s коралу' % gen),
            ('dead_%s_coral_wall_fan' % c, 'Dead %s Coral Fan' % en, 'Віяло мертвого %s коралу' % gen),
        ]
    for key, en, uk in rows:
        name(key, en, uk)
    color_names = {  # en, укр. (жін. рід), укр. (оруд. відмінок)
        'white': ('White', 'Біла', 'білою'), 'orange': ('Orange', 'Помаранчева', 'помаранчевою'),
        'magenta': ('Magenta', 'Пурпурова', 'пурпуровою'), 'light_blue': ('Light Blue', 'Блакитна', 'блакитною'),
        'yellow': ('Yellow', 'Жовта', 'жовтою'), 'lime': ('Lime', 'Лаймова', 'лаймовою'),
        'pink': ('Pink', 'Рожева', 'рожевою'), 'gray': ('Gray', 'Сіра', 'сірою'),
        'light_gray': ('Light Gray', 'Світло-сіра', 'світло-сірою'), 'cyan': ('Cyan', 'Бірюзова', 'бірюзовою'),
        'purple': ('Purple', 'Фіолетова', 'фіолетовою'), 'blue': ('Blue', 'Синя', 'синьою'),
        'brown': ('Brown', 'Коричнева', 'коричневою'), 'green': ('Green', 'Зелена', 'зеленою'),
        'red': ('Red', 'Червона', 'червоною'), 'black': ('Black', 'Чорна', 'чорною')}
    name('candle', 'Candle', 'Свічка')
    name('candle_cake', 'Cake with Candle', 'Торт зі свічкою')
    for c in COLORS:
        en, uk, uk_ins = color_names[c]
        name(c + '_candle', en + ' Candle', uk + ' свічка')
        name(c + '_candle_cake', 'Cake with %s Candle' % en, 'Торт з %s свічкою' % uk_ins)
    name('dripstone_block', 'Dripstone Block', 'Блок крапельного каменю')
    for key, en, uk in (
            ('mud', 'Mud', 'Багно'), ('packed_mud', 'Packed Mud', 'Утрамбоване багно'),
            ('mud_bricks', 'Mud Bricks', 'Цегла з багна'), ('mud_brick_stairs', 'Mud Brick Stairs', 'Сходи з цегли з багна'),
            ('mud_brick_slab', 'Mud Brick Slab', 'Напівблок з цегли з багна'),
            ('mud_brick_wall', 'Mud Brick Wall', 'Мур з цегли з багна'),
            ('resin_clump', 'Resin Clump', 'Грудка смоли'), ('resin_block', 'Block of Resin', 'Блок смоли'),
            ('resin_bricks', 'Resin Bricks', 'Цегла зі смоли'), ('resin_brick_stairs', 'Resin Brick Stairs', 'Сходи з цегли зі смоли'),
            ('resin_brick_slab', 'Resin Brick Slab', 'Напівблок з цегли зі смоли'),
            ('resin_brick_wall', 'Resin Brick Wall', 'Мур з цегли зі смоли'),
            ('chiseled_resin_bricks', 'Chiseled Resin Bricks', 'Різьблена цегла зі смоли'),
            ('short_dry_grass', 'Short Dry Grass', 'Низька суха трава'),
            ('tall_dry_grass', 'Tall Dry Grass', 'Висока суха трава'),
            ('bush', 'Bush', 'Кущ'), ('wildflowers', 'Wildflowers', 'Польові квіти'),
            ('pink_petals', 'Pink Petals', 'Рожеві пелюстки'),
            ('leaf_litter', 'Leaf Litter', 'Опале листя'),
            ('pale_hanging_moss', 'Pale Hanging Moss', 'Блідий висячий мох'),
            ('hanging_roots', 'Hanging Roots', 'Висяче коріння'),
            ('big_dripleaf', 'Big Dripleaf', 'Великий краплелист'),
            ('big_dripleaf_waterlogged', 'Big Dripleaf', 'Великий краплелист'),
            ('big_dripleaf_stem', 'Big Dripleaf Stem', 'Стебло великого краплелиста'),
            ('small_dripleaf', 'Small Dripleaf', 'Малий краплелист'),
            ('shelf_mushroom', 'Shelf Mushroom', 'Трутовик'),
            ('glow_lichen', 'Glow Lichen', 'Світлолишайник'),
            ('torchflower', 'Torchflower', 'Смолоскипник'),
            ('torchflower_crop', 'Torchflower Crop', 'Посів смолоскипника'),
            ('cactus_flower', 'Cactus Flower', 'Квітка кактуса'),
            ('firefly_bush', 'Firefly Bush', 'Кущ зі світлячками'),
            ('cave_vines', 'Cave Vines', 'Печерні ліани'),
            ('spore_blossom', 'Spore Blossom', 'Спорова квітка'),
            ('rooted_dirt', 'Rooted Dirt', 'Вкорінена земля'),
            ('open_eyeblossom', 'Open Eyeblossom', 'Розплющений очоцвіт'),
            ('closed_eyeblossom', 'Closed Eyeblossom', 'Заплющений очоцвіт'),
            ('kelp', 'Kelp', 'Ламінарія'),
            ('dried_kelp_block', 'Dried Kelp Block', 'Блок сушеної ламінарії'),
            ('pitcher_plant', 'Pitcher Plant', 'Глечикова рослина'),
            ('pitcher_crop', 'Pitcher Crop', 'Посів глечикової рослини')):
        name(key, en, uk)
    name('torchflower_seeds', 'Torchflower Seeds', 'Насіння смолоскипника', item=True)
    name('glow_berries', 'Glow Berries', 'Світлоягоди', item=True)
    name('dried_kelp', 'Dried Kelp', 'Сушена ламінарія', item=True)
    name('resin_brick', 'Resin Brick', 'Цеглина зі смоли', item=True)
    # мідь: прикметники в потрібному роді/відмінку
    en_st = {'': '', 'exposed_': 'Exposed ', 'weathered_': 'Weathered ', 'oxidized_': 'Oxidized '}
    uk_st = {'': ('', '', '', '', ''), 'exposed_': ('потьмяніла ', 'потьмянілі ', 'потьмянілий ', 'потьмянілої ', 'потьмянілі '),
             'weathered_': ('вивітрена ', 'вивітрені ', 'вивітрений ', 'вивітреної ', 'вивітрені '),
             'oxidized_': ('окиснена ', 'окиснені ', 'окиснений ', 'окисненої ', 'окиснені ')}
    uk_wx = ('вощена ', 'вощені ', 'вощений ', 'вощеної ', 'вощені ')
    # (ключ, англ., рід: 0 жін. 1 мн. 2 чол. 3 род.відм. жін., укр. шаблон)
    kinds = [('cut_copper', 'Cut Copper', 0, '{}різана мідь'), ('chiseled_copper', 'Chiseled Copper', 0, '{}різьблена мідь'),
             ('copper_grate', 'Copper Grate', 0, '{}мідна решітка'),
             ('copper_chain', 'Copper Chain', 2, '{}мідний ланцюг'), ('copper_lantern', 'Copper Lantern', 2, '{}мідний ліхтар'),
             ('copper_bars', 'Copper Bars', 1, '{}мідні ґрати'), ('lightning_rod', 'Lightning Rod', 2, '{}громовідвід'), ('copper_bulb', 'Copper Bulb', 0, '{}мідна лампа'),
             ('copper_door', 'Copper Door', 1, '{}мідні двері'), ('copper_trapdoor', 'Copper Trapdoor', 2, '{}мідний люк'),
             ('cut_copper_stairs', 'Cut Copper Stairs', 3, 'Сходи з {}різаної міді'),
             ('cut_copper_slab', 'Cut Copper Slab', 3, 'Напівблок з {}різаної міді')]
    for w in ('', 'waxed_'):
        for st in COPPER_STAGES:
            for k, en, g, ukt in kinds:
                adj = (uk_wx[g] if w else '') + uk_st[st][g]
                uk = ukt.format(adj)
                uk = uk[0].upper() + uk[1:]
                key = w + st + k
                name(key, ('Waxed ' if w else '') + en_st[st] + en, uk)
                if k == 'copper_door':
                    name(key, ('Waxed ' if w else '') + en_st[st] + en, uk, item=True)
    name('copper_torch', 'Copper Torch', 'Мідний факел')
    name('pitcher_pod', 'Pitcher Pod', 'Стручок глечикової рослини', item=True)
    name('pointed_dripstone', 'Pointed Dripstone', 'Загострений крапельний камінь')
    name('bamboo_door', 'Bamboo Door', 'Бамбукові двері', item=True)
    for w, (en, uk_f, uk_m, uk_pl) in WOOD_NAMES.items():
        name(w + '_sign', en + ' Sign', uk_f + ' табличка', item=True)
        name(w + '_sign', en + ' Sign', uk_f + ' табличка')
        name(w + '_wall_sign', en + ' Sign', uk_f + ' табличка')
        name(w + '_hanging_sign', en + ' Hanging Sign', uk_f + ' висяча табличка', item=True)
        name(w + '_hanging_sign', en + ' Hanging Sign', uk_f + ' висяча табличка')
        name(w + '_wall_hanging_sign', en + ' Hanging Sign', uk_f + ' висяча табличка')
        name(w + '_shelf', en + ' Shelf', uk_f + ' полиця')
        if w != 'oak':
            name(w + '_button', en + ' Button', uk_f + ' кнопка')
            name(w + '_pressure_plate', en + ' Pressure Plate', uk_f + ' натискна плита')
    tree_uk = {'cherry': ('вишневі', 'вишневий', 'вишнева', 'вишневої', 'Вишня'),
               'mangrove': ('мангрові', 'мангровий', 'мангрова', 'мангрової', 'Мангр'),
               'pale_oak': ('блідо-дубові', 'блідо-дубовий', 'блідо-дубова', 'блідо-дубової', 'Блідий дуб'),
               'poplar': ('тополеві', 'тополевий', 'тополева', 'тополевої', 'Тополя')}
    for w in TREES:
        en = WOOD_NAMES[w][0]
        pl, m_, f_, gen, _ = tree_uk[w]
        cap = lambda x: x[0].upper() + x[1:]
        for key, e, u in (
                (w + '_log', en + ' Log', cap(m_) + ' стовбур'),
                (w + '_wood', en + ' Wood', cap(f_) + ' деревина'),
                ('stripped_%s_log' % w, 'Stripped %s Log' % en, 'Обтесаний ' + m_ + ' стовбур'),
                ('stripped_%s_wood' % w, 'Stripped %s Wood' % en, 'Обтесана ' + f_ + ' деревина'),
                (w + '_planks', en + ' Planks', cap(pl) + ' дошки'),
                (w + '_stairs', en + ' Stairs', cap(pl) + ' сходи'),
                (w + '_slab', en + ' Slab', cap(m_) + ' напівблок'),
                (w + '_fence', en + ' Fence', cap(m_) + ' паркан'),
                (w + '_fence_gate', en + ' Fence Gate', cap(f_) + ' хвіртка'),
                (w + '_door', en + ' Door', cap(pl) + ' двері'),
                (w + '_trapdoor', en + ' Trapdoor', cap(m_) + ' люк'),
                ):
            name(key, e, u)
        name(w + '_door', en + ' Door', cap(pl) + ' двері', item=True)
    name('cherry_leaves', 'Cherry Leaves', 'Вишневе листя')
    name('pale_oak_leaves', 'Pale Oak Leaves', 'Блідо-дубове листя')
    name('yellow_poplar_leaves', 'Yellow Poplar Leaves', 'Жовте тополеве листя')
    name('orange_poplar_leaves', 'Orange Poplar Leaves', 'Помаранчеве тополеве листя')
    name('red_poplar_leaves', 'Red Poplar Leaves', 'Червоне тополеве листя')
    name('poplar_sapling', 'Poplar Sapling', 'Саджанець тополі')
    name('mangrove_leaves', 'Mangrove Leaves', 'Мангрове листя')
    name('cherry_sapling', 'Cherry Sapling', 'Саджанець вишні')
    name('pale_oak_sapling', 'Pale Oak Sapling', 'Саджанець блідого дуба')
    name('mangrove_propagule', 'Mangrove Propagule', 'Мангровий пропагул')
    name('mangrove_roots', 'Mangrove Roots', 'Мангрове коріння')
    name('muddy_mangrove_roots', 'Muddy Mangrove Roots', 'Мангрове коріння в багні')
    for lang, head, body in (('en_us', head_en, EN), ('uk_ua', head_uk, UK)):
        path = os.path.join(OUT, 'lang', lang + '.lang')
        with open(path, 'w') as f:
            for k, v in list(head.items()) + list(body.items()):
                f.write('%s=%s\n' % (k, v))


if __name__ == '__main__':
    main()
