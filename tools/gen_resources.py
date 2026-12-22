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
import gzip
import json
import struct
import zlib
import math
import os
import re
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
# рослина в горщику (назва 26.4) -> англ., укр.
POTTED = {'cherry_sapling': ('Cherry Sapling', 'Саджанець вишні'), 'mangrove_propagule': ('Mangrove Propagule', 'Мангровий пропагул'),
          'pale_oak_sapling': ('Pale Oak Sapling', 'Саджанець блідого дуба'), 'poplar_sapling': ('Poplar Sapling', 'Саджанець тополі'),
          'azalea_bush': ('Azalea', 'Азалія'), 'flowering_azalea_bush': ('Flowering Azalea', 'Квітуча азалія'),
          'torchflower': ('Torchflower', 'Смолоскипник'), 'open_eyeblossom': ('Open Eyeblossom', 'Розплющений очоцвіт'),
          'closed_eyeblossom': ('Closed Eyeblossom', 'Заплющений очоцвіт')}
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'bamboo'] + TREES
NETHER = ['crimson', 'warped']  # лише висячі таблички й полиці: решту має Future MC
# дерево -> інгредієнт дошок та колоди (для рецептів 1.12)
PLANKS = {'oak': ('minecraft:planks', 0), 'spruce': ('minecraft:planks', 1), 'birch': ('minecraft:planks', 2),
          'jungle': ('minecraft:planks', 3), 'acacia': ('minecraft:planks', 4), 'dark_oak': ('minecraft:planks', 5),
          'bamboo': ('futuremc_additional:bamboo_planks', 0),
          **{t: ('futuremc_additional:%s_planks' % t, 0) for t in TREES}}
LOGS = {'oak': ('minecraft:log', 0), 'spruce': ('minecraft:log', 1), 'birch': ('minecraft:log', 2),
        'jungle': ('minecraft:log', 3), 'acacia': ('minecraft:log2', 0), 'dark_oak': ('minecraft:log2', 1),
        'bamboo': ('futuremc_additional:stripped_bamboo_block', 0),
        **{t: ('futuremc_additional:stripped_%s_log' % t, 0) for t in TREES},
        **{t: ('futuremc:stripped_%s_stem' % t, 0) for t in NETHER}}
PARTICLE_SIGN = {w: (w + '_planks') for w in WOODS}
PARTICLE_HANGING = {w: ('stripped_%s_log' % w if w != 'bamboo' else 'stripped_bamboo_block') for w in WOODS}
PARTICLE_HANGING.update({w: 'stripped_%s_stem' % w for w in NETHER})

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
    for d in ('blockstates', 'models', 'textures', 'loot_tables'):
        shutil.rmtree(os.path.join(OUT, d), ignore_errors=True)

    # ---------------- повні кам'яні блоки ----------------
    full = ['deepslate', 'cobbled_deepslate', 'polished_deepslate', 'deepslate_bricks', 'cracked_deepslate_bricks',
            'deepslate_tiles', 'cracked_deepslate_tiles', 'chiseled_deepslate', 'calcite', 'tuff', 'polished_tuff',
            'tuff_bricks', 'chiseled_tuff', 'chiseled_tuff_bricks', 'polished_calcite', 'polished_calcite_bricks',
            'moss_block', 'pale_moss_block', 'bamboo_planks', 'bamboo_mosaic', 'mud', 'packed_mud', 'mud_bricks',
            'resin_block', 'resin_bricks', 'chiseled_resin_bricks']
    for s_ in ('sulfur', 'cinnabar'):
        full += [s_, 'polished_' + s_, s_ + '_bricks', 'chiseled_' + s_]
    full.append('potent_sulfur')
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
    for s_ in ('sulfur', 'cinnabar'):
        for base, v in ((s_, s_), ('polished_' + s_, 'polished_' + s_), (s_ + '_bricks', s_ + '_brick')):
            sets.append((base, v + '_stairs', v + '_slab', v + '_wall'))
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
    for p_ in ('short_dry_grass', 'tall_dry_grass', 'bush', 'red_shrub'):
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
    for spike in ('pointed_dripstone', 'sulfur_spike'):
        dv = {}
        for th in ('tip_merge', 'tip', 'frustum', 'middle', 'base'):
            for d in ('up', 'down'):
                mname = '%s_%s_%s' % (spike, d, th)
                dry = bs_ref(port_block_model(mname))
                dv.update(water_variants(dry, mname, mname + '_water', 'thickness=%s,vertical_direction=%s' % (th, d)))
        blockstate(spike, {'variants': dv})
        item_from_26(spike)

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

    for w in WOODS + NETHER:
        nether = w in NETHER
        st = None if nether else {'all': btex(w + '_sign'), 'particle': btex(PARTICLE_SIGN[w])}
        ht = {'all': btex(w + '_hanging_sign'), 'particle': btex(PARTICLE_HANGING[w])}
        for s in ('0', '1', '2', 'm1'):
            if not nether:
                write('models/block/%s_sign_rot_%s.json' % (w, s),
                  {'parent': '%s:block/template_sign_rot_%s' % (NS, s), 'textures': st})
            write('models/block/%s_hanging_sign_rot_%s.json' % (w, s),
                  {'parent': '%s:block/template_hanging_sign_rot_%s' % (NS, s), 'textures': ht})
            write('models/block/%s_hanging_sign_attached_rot_%s.json' % (w, s),
                  {'parent': '%s:block/template_attached_hanging_sign_rot_%s' % (NS, s), 'textures': ht})
        if not nether:
            write('models/block/%s_wall_sign.json' % w, {'parent': NS + ':block/template_wall_sign', 'textures': st})
        write('models/block/%s_wall_hanging_sign.json' % w,
              {'parent': NS + ':block/template_wall_hanging_sign', 'textures': ht})
        if not nether:
            blockstate(w + '_sign', {'variants': {'rotation=%d' % r: rot_entry(w + '_sign_rot_', r) for r in range(16)}})
        hv = {}
        for r in range(16):
            hv['attached=false,rotation=%d' % r] = rot_entry(w + '_hanging_sign_rot_', r)
            hv['attached=true,rotation=%d' % r] = rot_entry(w + '_hanging_sign_attached_rot_', r)
        blockstate(w + '_hanging_sign', {'variants': hv})
        for kind in ('wall_hanging_sign',) if nether else ('wall_sign', 'wall_hanging_sign'):
            blockstate('%s_%s' % (w, kind), {'variants': {
                'facing=%s' % f: dict({'model': m('%s_%s' % (w, kind))}, **({'y': y} if y else {}))
                for f, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270))}})
        if not nether:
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
    for w in WOODS + NETHER:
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
    gen_archaeology()
    gen_ocean_ruins()
    gen_trail_ruins()
    gen_camps()
    gen_variations()
    gen_springs()
    gen_boats_pots()
    gen_recipes()
    gen_lang()
    gen_sounds()  # бере список блоків з en_us.lang, а субтитри дописує в мовні файли
    append_subtitles()
    print('Готово: %d моделей, %d рецептів' % (
        sum(len(f) for _, _, f in os.walk(os.path.join(OUT, 'models'))), len(RECIPES)))


# --------------------------------------------------------------------------------------------
# звуки 26.4
# --------------------------------------------------------------------------------------------
ASSETS = os.path.normpath(os.path.expanduser('~/Library/Application Support/minecraft/assets'))
SOUND_SET_DIR = os.path.join(os.path.dirname(os.path.dirname(MC)), 'data', 'minecraft', 'block_sound_set')
# набори 26.4, що вже є в 1.12 як SoundType: для них беремо ванільні (ті самі звуки, без копіювання файлів)
VANILLA_SETS = {'stone': 'STONE', 'wood': 'WOOD', 'grass': 'PLANT', 'glass': 'GLASS', 'snow': 'SNOW', 'wool': 'CLOTH',
                'slime_block': 'SLIME', 'metal': 'METAL', 'sand': 'SAND', 'gravel': 'GROUND', 'ladder': 'LADDER',
                'anvil': 'ANVIL'}
# звуки взаємодій, які мод програє сам (ModSounds.get)
EXTRA_SOUNDS = """
block.potent_sulfur.noxious_gas block.potent_sulfur.geyser_eruption block.potent_sulfur.geyser_eruption_active
block.potent_sulfur.geyser_continuous_eruption block.potent_sulfur.geyser_continuous_eruption_active
block.amethyst_block.chime block.dry_grass.ambient
item.brush.brushing.generic item.brush.brushing.sand item.brush.brushing.gravel
item.brush.brushing.sand.complete item.brush.brushing.gravel.complete
block.copper_bulb.turn_on block.copper_bulb.turn_off
block.copper_door.open block.copper_door.close block.copper_trapdoor.open block.copper_trapdoor.close
block.bamboo_wood_door.open block.bamboo_wood_door.close block.bamboo_wood_trapdoor.open block.bamboo_wood_trapdoor.close
block.bamboo_wood_fence_gate.open block.bamboo_wood_fence_gate.close
block.bamboo_wood_button.click_on block.bamboo_wood_button.click_off
block.bamboo_wood_pressure_plate.click_on block.bamboo_wood_pressure_plate.click_off
block.cherry_wood_door.open block.cherry_wood_door.close block.cherry_wood_trapdoor.open block.cherry_wood_trapdoor.close
block.cherry_wood_fence_gate.open block.cherry_wood_fence_gate.close
block.cherry_wood_button.click_on block.cherry_wood_button.click_off
block.cherry_wood_pressure_plate.click_on block.cherry_wood_pressure_plate.click_off
block.big_dripleaf.tilt_down block.big_dripleaf.tilt_up block.cave_vines.pick_berries
block.candle.extinguish block.candle.ambient
block.decorated_pot.insert block.decorated_pot.insert_fail block.decorated_pot.shatter
block.chiseled_bookshelf.insert block.chiseled_bookshelf.insert.enchanted
block.chiseled_bookshelf.pickup block.chiseled_bookshelf.pickup.enchanted
block.shelf.place_item block.shelf.take_item block.shelf.single_swap
block.pointed_dripstone.drip_water block.pointed_dripstone.drip_lava
item.book.page_turn item.book.put item.spyglass.use item.spyglass.stop_using
item.glow_ink_sac.use item.ink_sac.use item.dye.use
item.honeycomb.wax_on item.axe.wax_off item.axe.scrape item.axe.strip
block.sign.waxed_interact_fail block.hanging_sign.waxed_interact_fail
entity.glow_item_frame.add_item entity.glow_item_frame.remove_item entity.glow_item_frame.rotate_item
entity.glow_item_frame.break entity.glow_item_frame.place
block.firefly_bush.idle block.eyeblossom.open block.eyeblossom.close block.straw_bed.break_leave block.cake.add_candle block.creaking_heart.idle
""".split()

# набори звуків 26.4 для блоків, яких не покривають правила sound_set(): узято з байткоду net.minecraft.world.level.block.Blocks
# (javap -c: BlockSoundSets.X у властивостях блока, або набір базового блока для сходів/плит/стін)
SOUND_SETS_26 = {
    'potent_sulfur': 'potent_sulfur', 'sulfur_spike': 'sulfur_spike',
    **{p_ + s_ + v: s_ for s_ in ('sulfur', 'cinnabar') for p_, v in (
        [('', ''), ('polished_', ''), ('chiseled_', ''), ('', '_bricks')]
        + [(q, w + k) for q, w in (('', ''), ('polished_', ''), ('', '_brick')) for k in ('_stairs', '_slab', '_wall')])},
    'suspicious_sand': 'suspicious_sand', 'suspicious_gravel': 'suspicious_gravel',
    'amethyst_block': 'amethyst_block', 'budding_amethyst': 'amethyst_block',
    'small_amethyst_bud': 'small_amethyst_bud', 'medium_amethyst_bud': 'medium_amethyst_bud',
    'large_amethyst_bud': 'large_amethyst_bud', 'amethyst_cluster': 'amethyst_cluster', 'tinted_glass': 'glass',
    'ochre_froglight': 'froglight', 'verdant_froglight': 'froglight', 'pearlescent_froglight': 'froglight',
    'straw_bed': 'straw_bed', 'creaking_heart': 'creaking_heart', 'smooth_basalt': 'basalt', 'cracked_nether_bricks': 'nether_bricks', 'chiseled_nether_bricks': 'nether_bricks',
    'red_nether_brick_stairs': 'nether_bricks', 'red_nether_brick_slab': 'nether_bricks', 'chiseled_packed_ice': 'packed_ice',
    **{'packed_ice_brick' + k: 'packed_ice' for k in ('s', '_stairs', '_slab', '_wall')},
    'snow_bricks': 'snow', 'snow_brick_stairs': 'snow', 'snow_brick_slab': 'snow', 'snow_brick_wall': 'snow',
    'lectern': 'wood', 'deepslate': 'deepslate', 'cobbled_deepslate': 'deepslate',
    'polished_deepslate': 'polished_deepslate', 'deepslate_bricks': 'deepslate_bricks',
    'cracked_deepslate_bricks': 'deepslate_bricks', 'deepslate_tiles': 'deepslate_tiles',
    'cracked_deepslate_tiles': 'deepslate_tiles', 'chiseled_deepslate': 'deepslate_bricks', 'tuff': 'tuff',
    'polished_tuff': 'polished_tuff', 'tuff_bricks': 'tuff_bricks', 'chiseled_tuff': 'tuff',
    'chiseled_tuff_bricks': 'tuff_bricks', 'cobbled_deepslate_stairs': 'deepslate',
    'cobbled_deepslate_slab': 'deepslate', 'cobbled_deepslate_wall': 'deepslate',
    'polished_deepslate_stairs': 'polished_deepslate', 'polished_deepslate_slab': 'polished_deepslate',
    'polished_deepslate_wall': 'polished_deepslate', 'deepslate_bricks_stairs': 'deepslate_bricks',
    'deepslate_bricks_slab': 'deepslate_bricks', 'deepslate_bricks_wall': 'deepslate_bricks',
    'deepslate_tiles_stairs': 'deepslate_tiles', 'deepslate_tiles_slab': 'deepslate_tiles',
    'deepslate_tiles_wall': 'deepslate_tiles', 'tuff_stairs': 'tuff', 'tuff_slab': 'tuff', 'tuff_wall': 'tuff',
    'polished_tuff_stairs': 'polished_tuff', 'polished_tuff_slab': 'polished_tuff',
    'polished_tuff_wall': 'polished_tuff', 'tuff_bricks_stairs': 'tuff_bricks', 'tuff_bricks_slab': 'tuff_bricks',
    'tuff_bricks_wall': 'tuff_bricks', 'sea_pickle': 'slime_block', 'seagrass': 'wet_grass',
    'tall_seagrass': 'wet_grass', 'moss_block': 'moss', 'moss_carpet': 'moss_carpet', 'pale_moss_block': 'moss',
    'pale_moss_carpet': 'moss_carpet', 'chiseled_bookshelf': 'chiseled_bookshelf', 'azalea': 'azalea',
    'flowering_azalea': 'flowering_azalea', 'azalea_leaves': 'azalea_leaves',
    'flowering_azalea_leaves': 'azalea_leaves', 'tube_coral_block': 'coral_block', 'tube_coral': 'wet_grass',
    'tube_coral_fan': 'wet_grass', 'tube_coral_wall_fan': 'wet_grass', 'brain_coral_block': 'coral_block',
    'brain_coral': 'wet_grass', 'brain_coral_fan': 'wet_grass', 'brain_coral_wall_fan': 'wet_grass',
    'bubble_coral_block': 'coral_block', 'bubble_coral': 'wet_grass', 'bubble_coral_fan': 'wet_grass',
    'bubble_coral_wall_fan': 'wet_grass', 'fire_coral_block': 'coral_block', 'fire_coral': 'wet_grass',
    'fire_coral_fan': 'wet_grass', 'fire_coral_wall_fan': 'wet_grass', 'horn_coral_block': 'coral_block',
    'horn_coral': 'wet_grass', 'horn_coral_fan': 'wet_grass', 'horn_coral_wall_fan': 'wet_grass',
    'candle_cake': 'wool', 'dripstone_block': 'dripstone_block', 'mud': 'mud', 'packed_mud': 'packed_mud',
    'mud_bricks': 'mud_bricks', 'mud_brick_stairs': 'mud_bricks', 'mud_brick_slab': 'mud_bricks',
    'mud_brick_wall': 'mud_bricks', 'resin_clump': 'resin', 'resin_block': 'resin', 'resin_bricks': 'resin_bricks',
    'resin_brick_stairs': 'resin_bricks', 'resin_brick_slab': 'resin_bricks', 'resin_brick_wall': 'resin_bricks',
    'chiseled_resin_bricks': 'resin_bricks', 'short_dry_grass': 'grass', 'tall_dry_grass': 'grass', 'bush': 'grass', 'red_shrub': 'red_shrub',
    'wildflowers': 'pink_petals', 'pink_petals': 'pink_petals', 'leaf_litter': 'leaf_litter',
    'pale_hanging_moss': 'moss_carpet', 'hanging_roots': 'hanging_roots', 'big_dripleaf': 'big_dripleaf',
    'big_dripleaf_waterlogged': 'big_dripleaf', 'big_dripleaf_stem': 'big_dripleaf',
    'small_dripleaf': 'small_dripleaf', 'shelf_mushroom': 'shelf_mushroom', 'glow_lichen': 'glow_lichen',
    'torchflower': 'grass', 'torchflower_crop': 'crop', 'cactus_flower': 'cactus_flower',
    'firefly_bush': 'sweet_berry_bush', 'cave_vines': 'cave_vines', 'spore_blossom': 'spore_blossom',
    'rooted_dirt': 'rooted_dirt', 'open_eyeblossom': 'grass', 'closed_eyeblossom': 'grass', 'kelp': 'wet_grass',
    'dried_kelp_block': 'grass', 'pitcher_plant': 'crop', 'pitcher_crop': 'crop',
    'pointed_dripstone': 'pointed_dripstone', 'cherry_leaves': 'cherry_leaves', 'pale_oak_leaves': 'grass',
    'yellow_poplar_leaves': 'poplar_leaves', 'orange_poplar_leaves': 'poplar_leaves',
    'red_poplar_leaves': 'poplar_leaves', 'poplar_sapling': 'grass', 'mangrove_leaves': 'grass',
    'cherry_sapling': 'cherry_sapling', 'pale_oak_sapling': 'grass', 'mangrove_propagule': 'grass',
    'mangrove_roots': 'mangrove_roots', 'muddy_mangrove_roots': 'muddy_mangrove_roots',
}


SOUND_WOODS = sorted(WOODS, key=len, reverse=True)


def sound_set(name):
    """Набір звуків 26.4 (data/minecraft/block_sound_set) для блока мода."""
    n = name
    if n.startswith('waxed_'):
        n = n[6:]
    for st in ('exposed_', 'weathered_', 'oxidized_'):
        if n.startswith(st):
            n = n[len(st):]
    if n in SOUND_SETS_26:
        return SOUND_SETS_26[n]
    copper = {'copper_grate': 'copper_grate', 'copper_bulb': 'copper_bulb', 'copper_chain': 'chain',
              'copper_lantern': 'lantern', 'copper_torch': 'wood'}
    if n in copper:
        return copper[n]
    if 'copper' in n or n == 'lightning_rod':
        return 'copper'
    if n.endswith('hanging_sign'):  # у 26.4 — з WoodType.hangingSignSoundType()
        return {'cherry': 'cherry_wood_hanging_sign', 'bamboo': 'bamboo_wood_hanging_sign',
                'crimson': 'nether_wood_hanging_sign', 'warped': 'nether_wood_hanging_sign'}.get(n.split('_')[0], 'hanging_sign')
    if n.endswith('_shelf'):
        return 'shelf'
    if n.endswith(('_wool_stairs', '_wool_slab')):
        return 'wool'
    for w in SOUND_WOODS:  # таблички, кнопки, двері тощо: звук породи (BlockSetType / WoodType)
        if n.startswith(w + '_') or n.startswith('stripped_' + w + '_'):
            return {'cherry': 'cherry_wood', 'bamboo': 'bamboo_wood'}.get(w, 'wood')
    if n.endswith('_candle_cake'):
        return 'wool'
    if n.endswith('candle'):
        return 'candle'
    if n.startswith('dead_') and 'coral' in n:
        return 'stone'
    if n.startswith('polished_calcite') or n.startswith('calcite'):
        return 'calcite'
    return 'stone'


def _asset(key):
    h = ASSET_INDEX[key]['hash']
    return os.path.join(ASSETS, 'objects', h[:2], h)


ASSET_INDEX = {}
SUBTITLES_EN = {}
SUBTITLES_UK = {}


def check_sounds_json(data):
    """Ті самі перевірки, що й SoundListSerializer 1.12: одна хибна подія — і клієнт ігнорує ВЕСЬ sounds.json
    («Invalid sounds.json», жодного звуку мода). Сервер цього файлу не читає, тож димовий тест такого не помітить."""
    errors = []
    for event, entry in data.items():
        if not re.fullmatch(r'[a-z0-9_.\-/]+', event):
            errors.append('%s: недопустима назва події' % event)
        if not isinstance(entry.get('sounds'), list):
            errors.append('%s: немає списку sounds' % event)
            continue
        if 'subtitle' in entry and not isinstance(entry['subtitle'], str):
            errors.append('%s: subtitle не рядок' % event)
        for x in entry['sounds']:
            x = {'name': x} if isinstance(x, str) else x
            name = x.get('name')
            if not isinstance(name, str) or not name:
                errors.append('%s: звук без name' % event)
                continue
            for k in ('volume', 'pitch'):
                v = x.get(k, 1.0)
                if not isinstance(v, (int, float)) or isinstance(v, bool) or v <= 0:
                    errors.append('%s: %s=%r (має бути > 0)' % (event, k, v))
            w = x.get('weight', 1)
            if not isinstance(w, int) or isinstance(w, bool) or w <= 0:
                errors.append('%s: weight=%r (ціле > 0)' % (event, w))
            if not isinstance(x.get('stream', False), bool):
                errors.append('%s: stream не bool' % event)
            kind = x.get('type', 'file')
            if kind not in ('file', 'event'):
                errors.append('%s: type=%r' % (event, kind))
            elif kind == 'file':
                ns, _, path = name.rpartition(':')
                if ns == NS and not os.path.isfile(os.path.join(OUT, 'sounds', path + '.ogg')):
                    errors.append('%s: немає файлу sounds/%s.ogg' % (event, path))
    if errors:
        sys.exit('sounds.json не завантажиться в 1.12:\n  ' + '\n  '.join(errors))


def gen_sounds():
    global ASSET_INDEX
    shutil.rmtree(os.path.join(OUT, 'sounds'), ignore_errors=True)
    ASSET_INDEX = json.load(open(os.path.join(ASSETS, 'indexes', '36.json')))['objects']
    snd26 = json.load(open(_asset('minecraft/sounds.json')))
    idx112 = json.load(open(os.path.join(ASSETS, 'indexes', '1.12.json')))['objects']
    h = idx112['minecraft/sounds.json']['hash']
    snd112 = json.load(open(os.path.join(ASSETS, 'objects', h[:2], h)))
    blocks = [line.split('=')[0].split('.')[2] for line in EN_BLOCK_KEYS()]

    sets, block_sets, events = {}, {}, set()
    for b in blocks:
        st = sound_set(b)
        block_sets[b] = st
        if st in sets:
            continue
        if st in VANILLA_SETS:
            sets[st] = {'vanilla': VANILLA_SETS[st]}
            continue
        j = json.load(open(os.path.join(SOUND_SET_DIR, st + '.json')))
        entry = {'volume': j.get('volume', 1.0), 'pitch': j.get('pitch', 1.0)}
        for k in ('break', 'step', 'place', 'hit', 'fall'):
            if k + '_sound' not in j:
                entry[k] = 'empty'  # у 26.4 цього звуку в набору немає (тиша)
                continue
            e = j[k + '_sound'].split(':')[1]
            entry[k] = e
            events.add(e)
        sets[st] = entry
    events.update(EXTRA_SOUNDS)

    out, copied = {}, set()

    def sounds_of(e):
        res = []
        for x in snd26[e]['sounds']:
            if isinstance(x, dict) and x.get('type') == 'event':
                res += sounds_of(x['name'].split(':')[-1])
                continue
            x = {'name': x} if isinstance(x, str) else dict(x)
            path = x['name'].split(':')[-1]
            dst = os.path.join(OUT, 'sounds', path + '.ogg')
            if path not in copied:
                os.makedirs(os.path.dirname(dst), exist_ok=True)
                shutil.copyfile(_asset('minecraft/sounds/' + path + '.ogg'), dst)
                copied.add(path)
            y = {'name': NS + ':' + path}
            for k in ('volume', 'pitch', 'weight', 'stream'):  # інших полів 1.12 не знає
                if k in x:
                    y[k] = x[k]
            res.append(y)
        return res

    own = []
    for e in sorted(events):
        if e in snd112:
            continue  # така подія вже є в 1.12 — граємо ванільну
        own.append(e)
        entry = {'sounds': sounds_of(e)}
        if 'subtitle' in snd26[e]:
            entry['subtitle'] = snd26[e]['subtitle']
        out[e] = entry
    # тиша. Гучність 0 sounds.json 1.12 не приймає («Invalid volume» — і не читається весь файл), а подія без
    # звуків пише попередження на кожен крок, тож — нечутно тихий звук
    any_file = sorted(copied)[0]
    out['empty'] = {'sounds': [{'name': NS + ':' + any_file, 'volume': 0.0001}]}
    own.append('empty')
    check_sounds_json(out)
    with open(os.path.join(OUT, 'sounds.json'), 'w') as f:
        json.dump(out, f, indent=1, sort_keys=True)
    # для Java (ModSounds): власні події, набори й блоки
    with open(os.path.join(OUT, 'sound_sets.json'), 'w') as f:
        json.dump({'events': own, 'sets': sets, 'blocks': block_sets}, f, indent=1, sort_keys=True)

    # субтитри: переклади 26.4 для ключів, яких немає в 1.12
    lang112 = {}
    h = idx112['minecraft/lang/en_us.lang']['hash'] if 'minecraft/lang/en_us.lang' in idx112 else None
    if h:
        for line in open(os.path.join(ASSETS, 'objects', h[:2], h), encoding='utf-8'):
            if '=' in line:
                lang112[line.split('=', 1)[0]] = 1
    else:
        jar = os.path.expanduser('~/Library/Application Support/minecraft/versions/1.12.2/1.12.2.jar')
        import zipfile
        for line in zipfile.ZipFile(jar).read('assets/minecraft/lang/en_us.lang').decode('utf-8').splitlines():
            if '=' in line:
                lang112[line.split('=', 1)[0]] = 1
    en26 = json.load(open(os.path.join(MC, 'lang', 'en_us.json'), encoding='utf-8'))
    uk26 = json.load(open(_asset('minecraft/lang/uk_ua.json'), encoding='utf-8'))
    for e in out.values():
        k = e.get('subtitle')
        if k and k not in lang112:
            SUBTITLES_EN[k] = en26.get(k, k)
            SUBTITLES_UK[k] = uk26.get(k, SUBTITLES_EN[k])
    print('Звуки: %d подій, %d файлів, %d наборів' % (len(out), len(copied), len(sets)))


def append_subtitles():
    for lang, d in (('en_us', SUBTITLES_EN), ('uk_ua', SUBTITLES_UK)):
        with open(os.path.join(OUT, 'lang', lang + '.lang'), 'a', encoding='utf-8') as f:
            for k in sorted(d):
                f.write('%s=%s\n' % (k, d[k]))


def EN_BLOCK_KEYS():
    """Ключі назв блоків (tile.<ns>.<шлях>.name) з уже згенерованого en_us.lang."""
    return [l for l in open(os.path.join(OUT, 'lang', 'en_us.lang'), encoding='utf-8')
            if l.startswith('tile.' + NS + '.')]

# --------------------------------------------------------------------------------------------
# досягнення: вкладка мода. Механіки — критерій futuremc_additional:mechanic (advancement/MechanicTrigger)
# --------------------------------------------------------------------------------------------
# id: (батько, іконка, рамка, критерій, англ. назва, англ. опис, укр. назва, укр. опис)
ADVANCEMENTS = {
    'creaking_heart': ('root', 'creaking_heart', 'goal', ('item', NS + ':creaking_heart'),
                       'Heart of the Garden', 'Obtain a creaking heart', 'Серце саду', 'Здобудь серце скрипня'),
    'straw_bed': ('root', 'straw_bed', 'task', ('mechanic', 'straw_bed'),
                  'Just for One Night', 'Sleep in a straw bed', 'Лише на одну ніч', 'Переночуй на солом’яному ліжку'),
    'amethyst': ('root', 'amethyst_shard', 'task', ('item', NS + ':amethyst_shard'),
                 'Shiny!', 'Find an amethyst shard in a geode', 'Блищить!', 'Знайди уламок аметисту в жеоді'),
    'use_spyglass': ('amethyst', 'spyglass', 'task', ('mechanic', 'use_spyglass'),
                     'Is It a Bird?', 'Look through a spyglass', 'Це птах?', 'Подивися в підзорну трубу'),
    'wax_copper': ('root', 'waxed_cut_copper', 'task', ('mechanic', 'wax_copper'),
                   'Wax On', 'Apply honeycomb or beeswax to a copper block', 'Віск на', 'Навощи мідний блок сотами чи бджолиним воском'),
    'wax_off': ('wax_copper', 'cut_copper', 'task', ('mechanic', 'wax_off'),
                'Wax Off', 'Scrape the wax off a copper block with an axe', 'Віск геть', 'Зніми віск із мідного блока сокирою'),
    'scrape_copper': ('wax_copper', 'oxidized_cut_copper', 'task', ('mechanic', 'scrape_copper'),
                      'Like New', 'Scrape a stage of oxidation off copper with an axe', 'Як нова', 'Зніми сокирою стадію окиснення з міді'),
    'lightning_rod': ('wax_copper', 'lightning_rod', 'goal', ('mechanic', 'lightning_rod'),
                      'Lightning Catcher', 'Watch lightning strike a lightning rod', 'Ловець блискавок', 'Побач, як блискавка влучає в громовідвід'),
    'glow_sign': ('root', 'glow_ink_sac', 'task', ('mechanic', 'glow_sign'),
                  'Glow and Behold!', 'Make the text of a sign glow', 'Світись і сяй!', 'Зроби так, щоб текст на табличці світився'),
    'wax_sign': ('glow_sign', 'oak_sign', 'task', ('mechanic', 'wax_sign'),
                 'Sealed in Wax', 'Wax a sign so nobody can change it', 'Під воском', 'Навощи табличку, щоб ніхто її не змінив'),
    'lectern_book': ('glow_sign', 'lectern', 'task', ('mechanic', 'lectern_book'),
                     'Story Time', 'Place a written book on a lectern', 'Час читати', 'Поклади написану книгу на кафедру'),
    'sherd_pot': ('root', 'decorated_pot', 'goal', ('mechanic', 'sherd_pot'),
                  'Careful Restoration', 'Craft a decorated pot out of four pottery sherds', 'Дбайлива реставрація',
                  'Скрафти оздоблений горщик із чотирьох гончарних черепків'),
    'bonemeal_cactus': ('root', 'cactus_flower', 'task', ('mechanic', 'bonemeal_cactus'),
                        'Desert Bloom', 'Grow a cactus flower with bone meal', 'Пустельний цвіт', 'Вирости квітку кактуса кістковим борошном'),
    'bonemeal_mangrove': ('bonemeal_cactus', 'mangrove_propagule', 'task', ('mechanic', 'bonemeal_mangrove'),
                          'Hanging Garden', 'Grow a propagule under mangrove leaves with bone meal', 'Висячий сад',
                          'Вирости пропагул під мангровим листям кістковим борошном'),
    'bonemeal_seagrass': ('bonemeal_cactus', 'seagrass', 'task', ('mechanic', 'bonemeal_seagrass'),
                          'Underwater Gardener', 'Grow seagrass with bone meal', 'Підводний садівник', 'Вирости морську траву кістковим борошном'),
    'brush_sherd': ('root', 'brush', 'task', ('mechanic', 'brush_sherd'),
                    'Respecting the Remnants', 'Brush a Suspicious block to obtain a Pottery Sherd', 'Спадщина',
                    'Розчисти підозрілий блок, щоб отримати гончарний черепок'),
    'make_mud': ('root', 'mud', 'task', ('mechanic', 'make_mud'),
                 'Mud Pie', 'Turn dirt into mud with a water bottle', 'Брудна справа', 'Перетвори землю на багно пляшкою води'),
    'candle_cake': ('make_mud', 'candle', 'task', ('mechanic', 'candle_cake'),
                    'Happy Birthday!', 'Put a candle on a cake', 'З днем народження!', 'Постав свічку на торт'),
}
ADV_EN = {}
ADV_UK = {}


def gen_advancements():
    d = os.path.join(OUT, 'advancements')
    shutil.rmtree(d, ignore_errors=True)
    os.makedirs(d)
    key = 'advancements.' + NS + '.'
    ADV_EN[key + 'root.title'] = 'Future MC Additional'
    ADV_EN[key + 'root.description'] = 'Blocks and mechanics from newer Minecraft'
    ADV_UK[key + 'root.title'] = 'Future MC Additional'
    ADV_UK[key + 'root.description'] = 'Блоки й механіки з новіших версій Minecraft'
    root = {
        'display': {'icon': {'item': NS + ':amethyst_cluster'},
                    'title': {'translate': key + 'root.title'}, 'description': {'translate': key + 'root.description'},
                    'background': NS + ':textures/blocks/calcite.png', 'show_toast': False, 'announce_to_chat': False},
        'criteria': {'tick': {'trigger': 'minecraft:tick'}},
    }
    write('advancements/root.json', root)
    for aid, (parent, icon, frame, (kind, val), en_t, en_d, uk_t, uk_d) in ADVANCEMENTS.items():
        if kind == 'item':
            crit = {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'item': val}]}}
        else:
            crit = {'trigger': NS + ':mechanic', 'conditions': {'mechanic': val}}
        write('advancements/%s.json' % aid, {
            'parent': NS + ':' + parent,
            'display': {'icon': {'item': NS + ':' + icon}, 'frame': frame,
                        'title': {'translate': key + aid + '.title'}, 'description': {'translate': key + aid + '.description'}},
            'criteria': {aid: crit},
        })
        ADV_EN[key + aid + '.title'], ADV_EN[key + aid + '.description'] = en_t, en_d
        ADV_UK[key + aid + '.title'], ADV_UK[key + aid + '.description'] = uk_t, uk_d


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
                        ('snow_brick_slab', 'Snow Brick Slab', 'Плита зі снігової цегли'),
                        ('snow_brick_wall', 'Snow Brick Wall', 'Стіна зі снігової цегли')):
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
    for w in ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'bamboo', 'cherry', 'mangrove', 'pale_oak', 'poplar', 'crimson', 'warped'):
        shutil.copyfile(os.path.join(MC, 'textures', 'gui', 'hanging_signs', w + '.png'),
                        os.path.join(OUT, 'textures', 'gui', 'hanging_signs', w + '.png'))


# археологія 26.x: таблиці здобичі (у 1.12 — loot_tables), 26.4 -> 1.12 назви предметів
ARCH_ITEMS = {'minecraft:suspicious_stew': None, 'minecraft:sniffer_egg': None,  # у 1.12 немає; рагу Future MC додає world/StewLoot
              'minecraft:music_disc_relic': None, 'minecraft:dead_bush': 'minecraft:deadbush'}
DYES = {'white': 15, 'orange': 14, 'magenta': 13, 'light_blue': 12, 'yellow': 11, 'lime': 10, 'pink': 9, 'gray': 8,
        'light_gray': 7, 'cyan': 6, 'purple': 5, 'blue': 4, 'brown': 3, 'green': 2, 'red': 1, 'black': 0}


def arch_item(name):
    if name in ARCH_ITEMS:
        return ARCH_ITEMS[name]
    short = name.split(':')[1]
    if short.endswith('_smithing_template'):
        return None  # оздоблення броні в моді немає
    if short.endswith(('_pottery_sherd', '_candle', '_hanging_sign')):
        return NS + ':' + short
    return name


def gen_archaeology():
    """Щітка, підозрілий пісок і гравій (1.20) з чотирма стадіями розчищення, таблиці здобичі археології."""
    S = NS + ':'
    for b in ('suspicious_sand', 'suspicious_gravel'):
        variants = {}
        for i in range(4):
            write('models/block/%s_%d.json' % (b, i), {'parent': 'block/cube_all', 'textures': {'all': btex('%s_%d' % (b, i))}})
            variants['dusted=%d' % i] = {'model': m('%s_%d' % (b, i))}
        blockstate(b, {'variants': variants})
        item_parent(b, b + '_0')
    brush_tex = tex('minecraft:item/brush')
    for n in ('brush', 'brush_brushing_0', 'brush_brushing_1', 'brush_brushing_2'):
        mdl = load('models/item/%s.json' % n)
        mdl['parent'] = 'item/generated'
        mdl['textures'] = {'layer0': brush_tex}
        if n == 'brush':
            # 26.4 перемикає модель за фазою руху (use_cycle, період 10 тіків); у 1.12 — властивість предмета brushing
            mdl['overrides'] = [{'predicate': {S + 'brushing': (i + 1) * 0.25}, 'model': S + 'item/brush_brushing_%d' % i}
                                for i in range(3)]
        write('models/item/%s.json' % n, mdl)
    shaped('brush', ['X', '#', 'I'], {'X': 'minecraft:feather', '#': 'ore:ingotCopper', 'I': 'minecraft:stick'}, S + 'brush')
    for t in ('desert_pyramid', 'desert_well', 'ocean_ruin_cold', 'ocean_ruin_warm', 'trail_ruins_common', 'trail_ruins_rare'):
        src = json.load(open(os.path.join(MC, '..', '..', 'data', 'minecraft', 'loot_table', 'archaeology', t + '.json')))
        pools = []
        for i, pool in enumerate(src['pools']):
            entries = []
            for e in pool['entries']:
                item = arch_item(e['name'])
                if item:
                    entry = {'type': 'item', 'name': item, 'weight': e.get('weight', 1), 'entryName': item}
                    dye = re.match(r'minecraft:(\w+)_(dye|stained_glass_pane)$', item)
                    if dye:  # у 1.12 колір — у метаданих: у барвників від чорного, у скла від білого
                        pane = dye.group(2) != 'dye'
                        entry['name'] = 'minecraft:' + dye.group(2)
                        entry['functions'] = [{'function': 'set_data', 'data': 15 - DYES[dye.group(1)] if pane else DYES[dye.group(1)]}]
                    entries.append(entry)
            pools.append({'name': 'archaeology%d' % i, 'rolls': pool.get('rolls', 1), 'entries': entries})
        write('loot_tables/archaeology/%s.json' % t, {'pools': pools})
    name('brush', 'Brush', 'Щітка', item=True)
    name('suspicious_sand', 'Suspicious Sand', 'Підозрілий пісок')
    name('suspicious_gravel', 'Suspicious Gravel', 'Підозрілий гравій')


# ---- океанські руїни: структури 26.4 -> формат 1.12 ----
def nbt_read(path):
    d = gzip.open(path).read()
    pos = [0]

    def num(fmt):
        v = struct.unpack_from('>' + fmt, d, pos[0])[0]
        pos[0] += struct.calcsize('>' + fmt)
        return v

    def text():
        n = num('H')
        pos[0] += n
        return d[pos[0] - n:pos[0]].decode('utf-8')

    def value(t):
        if t <= 6:
            return num(' bhiqfd'[t])
        if t == 7:
            return [num('b') for _ in range(num('i'))]
        if t == 8:
            return text()
        if t == 9:
            e, n = num('b'), num('i')
            return [value(e) for _ in range(n)]
        if t == 10:
            r = {}
            while True:
                e = num('b')
                if e == 0:
                    return r
                k = text()
                r[k] = value(e)
        return [num('iq'[t - 11]) for _ in range(num('i'))]
    num('b')
    text()
    return value(10)


def nbt_write(path, root):
    """dict -> compound, int -> int, str -> string, list -> list (порожній — список compound)."""
    def tag(v):
        return 3 if isinstance(v, int) else 8 if isinstance(v, str) else 9 if isinstance(v, list) else 10

    def text(s):
        b = s.encode('utf-8')
        return struct.pack('>H', len(b)) + b

    def body(v):
        t = tag(v)
        if t == 3:
            return struct.pack('>i', v)
        if t == 8:
            return text(v)
        if t == 9:
            return struct.pack('>bi', tag(v[0]) if v else 10, len(v)) + b''.join(body(x) for x in v)
        return b''.join(struct.pack('>b', tag(x)) + text(k) + body(x) for k, x in v.items()) + b'\0'
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:  # mtime=0: однаковий файл за кожного запуску
        f.write(gzip.compress(b'\x0a' + text('') + body(root), mtime=0))


RUIN_BLOCKS = {  # 26.4 -> (1.12, властивості)
    'bricks': ('brick_block', {}), 'cobblestone': ('cobblestone', {}), 'mossy_cobblestone': ('mossy_cobblestone', {}),
    'gravel': ('gravel', {}), 'magma_block': ('magma', {}), 'obsidian': ('obsidian', {}), 'sea_lantern': ('sea_lantern', {}),
    'prismarine': ('prismarine', {'variant': 'prismarine'}), 'sand': ('sand', {'variant': 'sand'}),
    'stone_bricks': ('stonebrick', {'variant': 'stonebrick'}), 'mossy_stone_bricks': ('stonebrick', {'variant': 'mossy_stonebrick'}),
    'cracked_stone_bricks': ('stonebrick', {'variant': 'cracked_stonebrick'}),
    'chiseled_stone_bricks': ('stonebrick', {'variant': 'chiseled_stonebrick'}),
    'dark_oak_planks': ('planks', {'variant': 'dark_oak'}), 'spruce_planks': ('planks', {'variant': 'spruce'}),
    'polished_granite': ('stone', {'variant': 'smooth_granite'}), 'polished_diorite': ('stone', {'variant': 'smooth_diorite'}),
    'sandstone': ('sandstone', {'type': 'sandstone'}), 'chiseled_sandstone': ('sandstone', {'type': 'chiseled_sandstone'}),
    'cut_sandstone': ('sandstone', {'type': 'smooth_sandstone'}),
    'light_blue_terracotta': ('stained_hardened_clay', {'color': 'light_blue'}),
    'stone_brick_stairs': ('stone_brick_stairs', None), 'sandstone_stairs': ('sandstone_stairs', None),
    'purple_glazed_terracotta': ('purple_glazed_terracotta', None), 'structure_block': ('structure_block', None),
}


def gen_ocean_ruins():
    """structures/underwater_ruin/*.nbt і таблиці здобичі скринь. Повітря пропускаємо, як і 26.x (навколо лишається вода)."""
    data = os.path.join(MC, '..', '..', 'data', 'minecraft')
    src = os.path.join(data, 'structure', 'underwater_ruin')
    shutil.rmtree(os.path.join(OUT, 'structures'), ignore_errors=True)
    for f in sorted(os.listdir(src)):
        s = nbt_read(os.path.join(src, f))
        palette, index, blocks = [], {}, []
        for b in s['blocks']:
            old = s['palette'][b['state']]
            block = old['id'].split(':')[1]
            if block == 'air':
                continue
            entry = {'pos': b['pos']}
            if block == 'structure_block':
                if b['nbt']['metadata'] != 'chest':
                    continue  # drowned: утоплеників у 1.12 немає
                entry['nbt'] = {'id': 'minecraft:structure_block', 'mode': 'DATA', 'metadata': 'chest'}
            new, props = RUIN_BLOCKS[block]
            if props is None:
                props = {k: v for k, v in old['properties'].items() if k != 'waterlogged'}
            key = (new, tuple(sorted(props.items())))
            if key not in index:
                index[key] = len(palette)
                p = {'Name': 'minecraft:' + new}
                if props:
                    p['Properties'] = props
                palette.append(p)
            entry['state'] = index[key]
            blocks.append(entry)
        nbt_write(os.path.join(OUT, 'structures', 'underwater_ruin', f),
                  {'DataVersion': 1343, 'size': s['size'], 'palette': palette, 'blocks': blocks, 'entities': []})
    for t in ('underwater_ruin_small', 'underwater_ruin_big'):
        pools = []
        for i, pool in enumerate(json.load(open(os.path.join(data, 'loot_table', 'chests', t + '.json')))['pools']):
            entries = []
            for e in pool['entries']:
                item = e.get('name')
                if item is None or item.endswith(('_nautilus_armor', '_spear', '_treasure_map')):
                    continue  # цих предметів у 1.12 немає
                out = {'type': 'item', 'name': item, 'weight': e.get('weight', 1), 'entryName': item}
                mod = e.get('modifier')
                if mod and mod['type'] == 'minecraft:set_count':
                    out['functions'] = [{'function': 'set_count', 'count': {k: mod['count'][k] for k in ('min', 'max')}}]
                elif mod and mod['type'] == 'minecraft:enchant_randomly':
                    out['functions'] = [{'function': 'enchant_randomly'}]
                elif mod:
                    raise SystemExit('Невідома функція здобичі: %s' % mod['type'])
                entries.append(out)
            if entries:
                r = pool['rolls']
                pools.append({'name': 'ruin%d' % i, 'rolls': r if isinstance(r, int) else {'min': r['min'], 'max': r['max']}, 'entries': entries})
        write('loot_tables/chests/%s.json' % t, {'pools': pools})


# ---- руїни стежок ----
def trail_block(name, props):
    """Блок частини руїн 26.4 -> елемент палітри 1.12 (Alt — запасний, якщо блок Future MC вимкнено)."""
    colors = {'light_gray': 'silver'}
    props = {k: v for k, v in props.items() if k != 'waterlogged'}

    def entry(n, p=None, alt=None):
        e = {'Name': n if ':' in n else 'minecraft:' + n}
        if p:
            e['Properties'] = p
        if alt:
            e['Alt'] = entry(alt, {k: v for k, v in (p or {}).items() if k == 'facing' and alt == 'furnace'})
        return e
    if name.endswith('_glazed_terracotta'):
        c = name[:-len('_glazed_terracotta')]
        return entry(colors.get(c, c) + '_glazed_terracotta', props)
    if name.endswith('_terracotta'):
        c = name[:-len('_terracotta')]
        return entry('stained_hardened_clay', {'color': colors.get(c, c)})
    if name in ('mud_bricks', 'packed_mud', 'mud', 'mud_brick_stairs'):
        return entry(NS + ':' + name, props)
    if name == 'mud_brick_slab':
        return entry(NS + ':' + name, {'half': props['type']})
    if name == 'mud_brick_wall':
        return entry(NS + ':' + name)
    if name == 'brick_slab':
        return entry('stone_slab', {'variant': 'brick', 'half': props['type']})
    if name == 'smooth_stone_slab':
        return entry('double_stone_slab', {'variant': 'stone'})
    simple = {'air': ('air', None), 'ladder': ('ladder', props), 'crafting_table': ('crafting_table', None), 'cauldron': ('cauldron', None),
              'iron_bars': ('iron_bars', None), 'coal_block': ('coal_block', None), 'furnace': ('furnace', {'facing': props.get('facing')}),
              'damaged_anvil': ('anvil', {'facing': props.get('facing'), 'damage': '2'}), 'coarse_dirt': ('dirt', {'variant': 'coarse_dirt'}),
              'dirt': ('dirt', {'variant': 'dirt'}), 'stone': ('stone', {'variant': 'stone'}), 'brick_stairs': ('brick_stairs', props),
              'brown_stained_glass': ('stained_glass', {'color': 'brown'})}
    if name in simple:
        return entry(*simple[name])
    future = {'brick_wall': 'cobblestone_wall', 'loom': 'crafting_table', 'campfire': 'cobblestone', 'blast_furnace': 'furnace',
              'grindstone': 'iron_bars', 'composter': 'cauldron', 'smithing_table': 'crafting_table', 'cartography_table': 'crafting_table'}
    if name in future:
        p = {k: v for k, v in props.items() if k in ('facing', 'lit')}
        return entry('futuremc:' + name, p, future[name])
    new, p = RUIN_BLOCKS[name]
    return entry(new, p)


def gen_boats_pots():
    for w in TREES:
        for kind in ('boat', 'chest_boat'):
            tex('minecraft:entity/%s/%s' % (kind, w))
            item_from_26('%s_%s' % (w, kind))
    for p_ in POTTED:
        port_variants('potted_' + p_, 'potted_' + p_, set())


def gen_springs():
    """structures/spring: сірчані джерела 26.4 у форматі 1.12."""
    src = os.path.join(MC, '..', '..', 'data', 'minecraft', 'structure', 'spring')
    names = {'air': ('air', {}), 'stone': ('stone', {'variant': 'stone'}), 'granite': ('stone', {'variant': 'granite'}),
             'magma_block': ('magma', {}), 'water': ('water', {'level': '0'}), 'tuff': (NS + ':tuff', {}),
             'sulfur': (NS + ':sulfur', {}), 'cinnabar': (NS + ':cinnabar', {})}
    for f in sorted(os.listdir(src)):
        s = nbt_read(os.path.join(src, f))
        palette = []
        for old in s['palette']:
            block, props = old['id'].split(':')[1], old.get('properties', {})
            if block == 'sulfur_spike':
                new, p = NS + ':sulfur_spike', {k: props[k] for k in ('vertical_direction', 'waterlogged')}
            elif block == 'potent_sulfur':
                new, p = NS + ':potent_sulfur', props
            else:
                new, p = names[block]
            e = {'Name': new if ':' in new else 'minecraft:' + new}
            if p:
                e['Properties'] = p
            palette.append(e)
        # спершу опора, тоді шпичаки (від землі вгору): так жоден не стоїть у повітрі ані миті
        spike = lambda b: palette[b['state']]['Name'].endswith('sulfur_spike')
        blocks = sorted(({'pos': b['pos'], 'state': b['state']} for b in s['blocks']), key=lambda b: (spike(b), b['pos'][1]))
        nbt_write(os.path.join(OUT, 'structures', 'spring', f), {'DataVersion': 1343, 'author': '', 'size': s['size'],
                                                                 'palette': palette, 'blocks': blocks, 'entities': []})


def gen_trail_ruins():
    """structures/trail_ruins: частини з блоками 1.12 і з'єднувачами (joints) окремо; pools.json — набори частин."""
    data = os.path.join(MC, '..', '..', 'data', 'minecraft')
    out = os.path.join(OUT, 'structures', 'trail_ruins')
    base = os.path.join(data, 'worldgen', 'template_pool', 'trail_ruins')
    pools = {}
    for root, _, files in os.walk(base):
        for f in files:
            key = os.path.relpath(os.path.join(root, f), base)[:-5].replace(os.sep, '/')
            pools[key] = [e['element']['location'].split('trail_ruins/')[1] for e in json.load(open(os.path.join(root, f)))['elements']]
    write('structures/trail_ruins/pools.json', {k: pools[k] for k in sorted(pools)})
    short = lambda s: s.split(':')[1].replace('trail_ruins/', '', 1)
    for piece in sorted({p for l in pools.values() for p in l}):
        s = nbt_read(os.path.join(data, 'structure', 'trail_ruins', piece + '.nbt'))
        palette, index, blocks, joints = [], {}, [], []
        for b in s['blocks']:
            old = s['palette'][b['state']]
            block, props = old['id'].split(':')[1], old.get('properties', {})
            if block == 'jigsaw':
                j = b['nbt']
                front, top = props['orientation'].split('_')
                joints.append({'pos': b['pos'], 'front': front, 'top': top, 'name': short(j['name']), 'target': short(j['target']), 'pool': short(j['pool'])})
                final = re.match(r'(?:minecraft:)?(\w+)(?:\[(.*)\])?$', j['final_state'])
                block, props = final.group(1), dict(x.split('=') for x in final.group(2).split(',')) if final.group(2) else {}
            e = trail_block(block, props)
            key = json.dumps(e, sort_keys=True)
            if key not in index:
                index[key] = len(palette)
                palette.append(e)
            blocks.append({'pos': b['pos'], 'state': index[key]})
        nbt_write(os.path.join(out, piece + '.nbt'), {'size': s['size'], 'palette': palette, 'blocks': blocks, 'joints': joints})


CAMP_LOOT = {'cobweb': 'web', 'white_cushion': 'carpet', 'straw_bed': NS + ':straw_bed', 'white_candle': NS + ':white_candle',
             'lead': 'lead', 'spyglass': NS + ':spyglass'}
# предмети 26.4, яких у 1.12 немає й нічим замінити
CAMP_LOOT_SKIP = re.compile(r'bundle|copper_|iron_spear|\w+_map$')


def camp_block(name, props):
    """Блок табору 26.4 -> елемент палітри 1.12; None — пропустити."""
    props = {k: v for k, v in props.items() if k != 'waterlogged'}
    e = lambda n, p=None: dict({'Name': n if ':' in n else 'minecraft:' + n}, **({'Properties': p} if p else {}))
    if name == 'oxidized_copper_golem_statue':
        return None
    if name in ('barrel', 'campfire'):
        if name == 'barrel':
            facing = props['facing']
            alt = e('chest', {'facing': facing if facing not in ('up', 'down') else 'north'})
            return dict(e('futuremc:barrel', {'facing': facing, 'open': 'false'}), Alt=alt)
        return dict(e('futuremc:campfire', {'facing': props['facing'], 'lit': 'false', 'signal': 'false'}), Alt=e('cobblestone'))
    if name.endswith('_poplar_leaves'):
        return e(NS + ':' + name, {'decayable': str(props['persistent'] == 'false').lower(), 'check_decay': 'false'})
    if name in ('poplar_fence', 'seagrass', 'oxidized_copper_lantern', 'poplar_log', 'poplar_sapling', 'leaf_litter', 'white_wool_stairs'):
        keep = {'oxidized_copper_lantern': ('hanging',), 'poplar_log': ('axis',), 'leaf_litter': ('facing', 'segment_amount'),
                'white_wool_stairs': ('facing', 'half')}.get(name, ())
        return e(NS + ':' + name, {k: props[k] for k in keep})
    old = {'dirt_path': 'grass_path', 'grass_block': 'grass', 'cobweb': 'web', 'cobblestone_wall': 'cobblestone_wall',
           'oak_fence': 'fence', 'crafting_table': 'crafting_table', 'air': 'air'}
    if name in old:
        return e(old[name])
    table = {'dirt': ('dirt', {'variant': 'dirt'}), 'stone': ('stone', {'variant': 'stone'}), 'oak_planks': ('planks', {'variant': 'oak'}),
             'chest': ('chest', {'facing': props.get('facing')}), 'oxidized_copper_chest': ('chest', {'facing': props.get('facing')}),
             'straw_bed': (NS + ':straw_bed', {'facing': props.get('facing'), 'part': props.get('part'), 'occupied': 'false'}),
             'mossy_cobblestone_wall': ('cobblestone_wall', {'variant': 'mossy_cobblestone'}), 'hay_block': ('hay_block', {'axis': 'y'}),
             'pumpkin': ('pumpkin', None), 'water_cauldron': ('cauldron', {'level': props.get('level')}),
             'farmland': ('farmland', {'moisture': props.get('moisture')}), 'water': ('water', {'level': '0'}),
             'gravel': ('gravel', None), 'cobblestone': ('cobblestone', None), 'mossy_cobblestone': ('mossy_cobblestone', None)}
    if name in ('carrots', 'potatoes', 'wheat'):
        return e(name, {'age': props['age']})
    return e(*table[name])


def gen_camps():
    """structures/abandoned_camp: намети й вогнища плямистого лісу. Loot — таблиця скрині чи бочки, trees — місця тополь."""
    data = os.path.join(MC, '..', '..', 'data', 'minecraft')
    pool = lambda k: [e['element']['location'].split('abandoned_camp/')[1] for e in
                      json.load(open(os.path.join(data, 'worldgen', 'template_pool', 'abandoned_camp', k, 'dappled_forest.json')))['elements']]
    index = {'tents': pool('tent'), 'camps': pool('camp')}
    write('structures/abandoned_camp/index.json', index)
    last = re.compile(r'carpet|bed$|leaf_litter|sapling|carrots|potatoes|wheat|seagrass|lantern')  # спершу опора
    for piece in index['tents'] + index['camps']:
        s = nbt_read(os.path.join(data, 'structure', 'abandoned_camp', piece + '.nbt'))
        palette, known, blocks, trees, joint = [], {}, [], [], None

        def add(pos, e, loot=None):
            key = json.dumps(e, sort_keys=True)
            if key not in known:
                known[key] = len(palette)
                palette.append(e)
            blocks.append(dict({'pos': pos, 'state': known[key]}, **({'Loot': loot} if loot else {})))
        for b in s['blocks']:
            old = s['palette'][b['state']]
            block, props = old['id'].split(':')[1], old.get('properties', {})
            nbt = b.get('nbt', {})
            if block == 'jigsaw':
                block, props = nbt['final_state'].split(':')[1], {}
                if 'trees/' in nbt['pool']:
                    trees.append({'pos': b['pos'], 'color': nbt['pool'].split('/')[-1].replace('_poplar', '')})
                else:
                    joint = b['pos']
            e = camp_block(block, props)
            if e:
                add(b['pos'], e, nbt.get('LootTable', '').split('/')[-1])
        for c in s['entities']:  # подушки 26.4 — килими того самого кольору на тому самому місці
            if c['nbt']['id'] == 'minecraft:cushion':
                x, y, z = c['blockPos']
                color = c['nbt']['color']
                add([x, y + 1, z], {'Name': 'minecraft:carpet', 'Properties': {'color': 'silver' if color == 'light_gray' else color}})
        blocks.sort(key=lambda b: (bool(last.search(palette[b['state']]['Name'])), b['pos'][1]))
        if [joint[0], joint[2]] != ([0, 3] if piece.startswith('tent') else [9, 4]):
            raise SystemExit('Табір: незвичний з’єднувач у ' + piece)
        nbt_write(os.path.join(OUT, 'structures', 'abandoned_camp', piece + '.nbt'),
                  {'size': s['size'], 'palette': palette, 'blocks': blocks, 'trees': trees, 'ground': joint[1]})
    for t in ('barrels/abandoned_camp_barrel', 'chests/abandoned_camp_common_chest', 'chests/abandoned_camp_secret_chest'):
        pools = []
        for i, pool in enumerate(json.load(open(os.path.join(data, 'loot_table', t + '.json')))['pools']):
            entries = []
            for n, e in enumerate(pool['entries']):
                item = e['name'].split(':')[1]
                if CAMP_LOOT_SKIP.match(item):
                    continue
                item = CAMP_LOOT.get(item, item)
                item = item if ':' in item else 'minecraft:' + item
                out = {'type': 'item', 'name': item, 'weight': e.get('weight', 1), 'entryName': '%s_%d' % (item, n), 'functions': []}
                for m_ in e['modifier'] if isinstance(e['modifier'], list) else [e['modifier']]:
                    if m_['type'] == 'minecraft:set_count':
                        c = m_['count']
                        if c != 1:
                            out['functions'].append({'function': 'set_count', 'count': c if isinstance(c, int) else {'min': c['min'], 'max': c['max']}})
                    elif m_['type'] == 'minecraft:set_potion':
                        out['functions'].append({'function': 'set_nbt', 'tag': '{Potion:"%s"}' % m_['id']})
                    else:
                        raise SystemExit('Табір: невідома функція здобичі ' + m_['type'])
                if not out['functions']:
                    del out['functions']
                entries.append(out)
            if entries:
                r = pool['rolls']
                pools.append({'name': 'camp%d' % i, 'rolls': r if isinstance(r, int) else {'min': r['min'], 'max': r['max']}, 'entries': entries})
        write('loot_tables/chests/%s.json' % t.split('/')[1], {'pools': pools})


# назва -> (вид, текстури 1.12 або 26.4: верх, бік, низ, інгредієнт). Блоки 26.4, яких немає ні в 1.12, ні у Future MC
_B = 'minecraft:blocks/'
VARIATIONS = [
    ('stone', 'stairs', _B + 'stone', ('minecraft:stone', 0)),
    ('diorite', 'stairs', _B + 'stone_diorite', ('minecraft:stone', 3)),
    ('polished_diorite', 'stairs', _B + 'stone_diorite_smooth', ('minecraft:stone', 4)),
    ('andesite', 'stairs', _B + 'stone_andesite', ('minecraft:stone', 5)),
    ('polished_andesite', 'stairs', _B + 'stone_andesite_smooth', ('minecraft:stone', 6)),
    ('mossy_cobblestone', 'stairs', _B + 'cobblestone_mossy', ('minecraft:mossy_cobblestone', None)),
    ('mossy_stone_brick', 'stairs', _B + 'stonebrick_mossy', ('minecraft:stonebrick', 1)),
    ('prismarine', 'stairs', _B + 'prismarine_rough', ('minecraft:prismarine', 0)),
    ('prismarine_brick', 'stairs', _B + 'prismarine_bricks', ('minecraft:prismarine', 1)),
    ('dark_prismarine', 'stairs', _B + 'prismarine_dark', ('minecraft:prismarine', 2)),
    ('end_stone_brick', 'stairs slab', _B + 'end_bricks', ('minecraft:end_bricks', None)),
    ('red_nether_brick', 'stairs slab', _B + 'red_nether_brick', ('minecraft:red_nether_brick', None)),
    ('smooth_quartz', 'stairs slab', _B + 'quartz_block_bottom', ('futuremc:smooth_quartz', 0)),
    ('smooth_sandstone', 'stairs', _B + 'sandstone_top', ('futuremc:smooth_sandstone', 0)),
    ('smooth_red_sandstone', 'stairs', _B + 'red_sandstone_top', ('futuremc:smooth_red_sandstone', 0)),
    ('cut_sandstone', 'slab', (_B + 'sandstone_top', _B + 'sandstone_smooth'), ('minecraft:sandstone', 2)),
    ('cut_red_sandstone', 'slab', (_B + 'red_sandstone_top', _B + 'red_sandstone_smooth'), ('minecraft:red_sandstone', 2)),
]


def gen_variations():
    """Сходи, плити й стіни, яких бракує 1.12 і Future MC, та солом'яне ліжко. Назви — з мовних файлів 26.4."""
    S = NS + ':'
    global ASSET_INDEX
    ASSET_INDEX = json.load(open(os.path.join(ASSETS, 'indexes', '36.json')))['objects']
    en26 = json.load(open(os.path.join(MC, 'lang', 'en_us.json'), encoding='utf-8'))
    uk26 = json.load(open(_asset('minecraft/lang/uk_ua.json'), encoding='utf-8'))
    named = lambda n, item=False: name(n, en26['block.minecraft.' + n], uk26['block.minecraft.' + n], item)

    def variant(base, kinds, texture, source):
        top, side = texture if isinstance(texture, tuple) else (texture, texture)
        for kind in kinds.split():
            n = '%s_%s' % (base, kind)
            if kind == 'stairs':
                gen_stairs(n, top, side, top)
                shaped(n, ['X  ', 'XX ', 'XXX'], {'X': source}, S + n, 4)
            elif kind == 'slab':
                write('models/block/%s_double.json' % n, {'parent': 'block/cube_column', 'textures': {'end': top, 'side': side}})
                gen_slab(n, top, side, top, n + '_double')
                shaped(n, ['XXX'], {'X': source}, S + n, 6)
            else:
                gen_wall(n, side)
                shaped(n, ['XXX', 'XXX'], {'X': source}, S + n, 6)
            if source[0].startswith('futuremc:'):
                RECIPES[n]['conditions'] = [{'type': 'minecraft:item_exists', 'item': source[0]}]
            named(n)

    for v in VARIATIONS:
        variant(*v)
    for i, c in enumerate(COLORS):
        old = 'silver' if c == 'light_gray' else c
        variant(c + '_wool', 'stairs slab', _B + 'wool_colored_' + old, ('minecraft:wool', i))
        variant(c + '_concrete', 'stairs slab', _B + 'concrete_' + old, ('minecraft:concrete', i))
        dye = 'ore:dye' + ''.join(w.capitalize() for w in c.split('_'))
        for kind in ('stairs', 'slab'):  # перефарбувати, як у 26.4
            RECIPES['dye_%s_wool_%s' % (c, kind)] = {
                'type': 'minecraft:crafting_shapeless', 'group': NS + ':wool_' + kind,
                'ingredients': [ing(dye), [{'item': '%s%s_wool_%s' % (S, o, kind)} for o in COLORS if o != c]],
                'result': {'item': '%s%s_wool_%s' % (S, c, kind), 'count': 1}}
    for n in ('cracked_nether_bricks', 'chiseled_nether_bricks', 'quartz_bricks', 'smooth_basalt', 'packed_ice_bricks', 'chiseled_packed_ice'):
        write('models/block/%s.json' % n, {'parent': 'block/cube_all', 'textures': {'all': btex(n)}})
        blockstate(n, {'variants': {'normal': {'model': m(n)}}})
        item_parent(n, n)
        named(n)
    variant('packed_ice_brick', 'stairs slab wall', btex('packed_ice_bricks'), (S + 'packed_ice_bricks', None))
    shaped('packed_ice_bricks', ['##', '##'], {'#': 'minecraft:packed_ice'}, S + 'packed_ice_bricks', 4)
    shaped('chiseled_packed_ice', ['#', '#'], {'#': S + 'packed_ice_brick_slab'}, S + 'chiseled_packed_ice')
    shaped('quartz_bricks', ['##', '##'], {'#': ('minecraft:quartz_block', 0)}, S + 'quartz_bricks', 4)
    shaped('chiseled_nether_bricks', ['#', '#'], {'#': ('minecraft:stone_slab', 6)}, S + 'chiseled_nether_bricks')

    # --- солом'яне ліжко ---
    port_block_model('straw_bed_head')
    port_block_model('straw_bed_foot')
    blockstate('straw_bed', {'variants': {
        'facing=%s,part=%s' % (f, p): dict({'model': m('straw_bed_' + p)}, **({'y': y} if y else {}))
        for f, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270)) for p in ('head', 'foot')}})
    # предмет 26.4 складено з двох моделей, повернутих на 180°; тут — одна модель, зсунута на блок до -z,
    # бо елементи 1.12 не можуть виходити за 32
    head, foot = load('models/block/straw_bed_head.json'), load('models/block/straw_bed_foot.json')
    elements = []
    for part, dz in ((head, 0), (foot, 16)):
        for e in part['elements']:
            e = fix_element(e)
            if 'rotation' in e:
                raise SystemExit('Солом’яне ліжко: повернутий елемент')
            a, b = e['from'], e['to']
            e['from'], e['to'] = [16 - b[0], a[1], dz - b[2]], [16 - a[0], b[1], dz - a[2]]
            faces = {}
            for k, f in e['faces'].items():
                f = {x: y for x, y in f.items() if x != 'cullface'}
                if k in ('up', 'down'):
                    f['rotation'] = (f.get('rotation', 0) + 180) % 360
                    if not f['rotation']:
                        del f['rotation']
                faces[FACE_ROT[180].get(k, k)] = f
            e['faces'] = faces
            elements.append(e)
    display = {}
    for k, d in foot['display'].items():
        if k == 'on_shelf':
            continue
        rx, ry, rz = (math.radians(v) for v in d.get('rotation', (0, 0, 0)))
        scale = d.get('scale', (1, 1, 1))
        x, y, z = 0.0, 0.0, 16.0 * scale[2]  # повертаємо зсув на блок: спершу масштаб, потім поворот Z, Y, X
        x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
        x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
        y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
        t = d.get('translation', (0, 0, 0))
        display[k] = dict(d, translation=[round(t[0] + x, 3), round(t[1] + y, 3), round(t[2] + z, 3)])
    write('models/item/straw_bed.json', {'textures': {k: tex(v) for k, v in foot['textures'].items()}, 'elements': elements, 'display': display})
    shaped('straw_bed', ['XXX'], {'X': 'minecraft:hay_block'}, S + 'straw_bed', 4)
    named('straw_bed')
    named('straw_bed', item=True)

    # --- серце скрипуна (без властивості natural: вона впливає лише на скрипуна, якого тут немає) ---
    port_variants('creaking_heart', 'creaking_heart', {'axis', 'creaking_heart_state'})
    item_parent('creaking_heart', 'creaking_heart')
    shaped('creaking_heart', [' L ', ' R ', ' L '], {'L': S + 'pale_oak_log', 'R': S + 'resin_block'}, S + 'creaking_heart')
    named('creaking_heart')


def gen_recipes():
    S = 'futuremc_additional:'

    def stairs(base, out):
        shaped(out, ['X  ', 'XX ', 'XXX'], {'X': base}, S + out, 4)

    def slab(base, out):
        shaped(out, ['XXX'], {'X': base}, S + out, 6)

    def wall(base, out):
        shaped(out, ['XXX', 'XXX'], {'X': base}, S + out, 6)

    # --- сірка й кіновар: і в старих світах, де сірчаних печер ще немає ---
    shaped('sulfur', ['SDS', 'S S'], {'S': ('minecraft:stone', 0), 'D': 'ore:dyeYellow'}, S + 'sulfur', 4)
    shaped('cinnabar', ['SDS', 'S S'], {'S': ('minecraft:stone', 0), 'D': 'ore:dustRedstone'}, S + 'cinnabar', 4)
    for s_ in ('sulfur', 'cinnabar'):
        shaped('polished_' + s_, ['##', '##'], {'#': S + s_}, S + 'polished_' + s_, 4)
        shaped(s_ + '_bricks', ['##', '##'], {'#': S + 'polished_' + s_}, S + s_ + '_bricks', 4)
        shaped('chiseled_' + s_, ['#', '#'], {'#': S + s_ + '_slab'}, S + 'chiseled_' + s_)
        for base, v in ((s_, s_), ('polished_' + s_, 'polished_' + s_), (s_ + '_bricks', s_ + '_brick')):
            stairs(S + base, v + '_stairs')
            slab(S + base, v + '_slab')
            wall(S + base, v + '_wall')
    shapeless('potent_sulfur', [S + 'sulfur'] * 9, S + 'potent_sulfur')
    shaped('sulfur_from_spikes', ['##', '##'], {'#': S + 'sulfur_spike'}, S + 'sulfur')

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
    shapeless('red_shrub', [S + 'bush', ('minecraft:dye', 1)], S + 'red_shrub')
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
    for w in NETHER:
        shaped(w + '_hanging_sign', ['X X', '###', '###'], {'#': LOGS[w], 'X': ('minecraft:iron_nugget', None)}, S + w + '_hanging_sign', 6)
        shaped(w + '_shelf', ['###', '   ', '###'], {'#': LOGS[w]}, S + w + '_shelf', 6)
        for k in ('_hanging_sign', '_shelf'):
            RECIPES[w + k]['conditions'] = [{'type': 'minecraft:item_exists', 'item': LOGS[w][0]}]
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
        shaped(w + '_boat', ['# #', '###'], {'#': pl}, S + w + '_boat')
        shapeless(w + '_chest_boat', ['ore:chestWood', S + w + '_boat'], S + w + '_chest_boat')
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
    'spruce': ('Spruce', 'Смерекова', 'Смерековий', 'Смерекова'),
    'birch': ('Birch', 'Березова', 'Березовий', 'Березова'),
    'jungle': ('Jungle', 'Тропічна', 'Тропічний', 'Тропічна'),
    'acacia': ('Acacia', 'Акацієва', 'Акацієвий', 'Акацієва'),
    'dark_oak': ('Dark Oak', 'Темно-дубова', 'Темно-дубовий', 'Темно-дубова'),
    'bamboo': ('Bamboo', 'Бамбукова', 'Бамбуковий', 'Бамбукова'),
    'cherry': ('Cherry', 'Вишнева', 'Вишневий', 'Вишнева'),
    'mangrove': ('Mangrove', 'Мангрова', 'Мангровий', 'Мангрова'),
    'pale_oak': ('Pale Oak', 'Блідо-дубова', 'Блідо-дубовий', 'Блідо-дубова'),
    'poplar': ('Poplar', 'Тополева', 'Тополевий', 'Тополева'),
    'crimson': ('Crimson', 'Багряна', 'Багряний', 'Багряна'),
    'warped': ('Warped', 'Химерна', 'Химерний', 'Химерна'),
}


# HEI/JEI: сторінки «Інформація» (compat/HeiPlugin) — механіки, яких не видно з рецептів (англ., укр.)
HEI_LANG = {
    'creaking_heart': (
        'Between two pale oak logs along its axis it sleeps by day and wakes up at night. While awake it now and then covers the connected pale oak logs with resin clumps. '
        'Grows inside some pale oaks in pale gardens. Drops resin clumps; with Silk Touch, itself.',
        'Між двома колодами блідого дуба вздовж своєї осі вдень дрімає, а вночі прокидається. Коли не спить, зрідка вкриває з’єднані з ним колоди блідого дуба грудками смоли. '
        'Трапляється всередині деяких блідих дубів у блідих садах. Ламається на грудки смоли, з шовковим дотиком — на саме серце.'),
    'straw_bed': (
        'A bed for one night: it falls apart as soon as you get up and does not set your spawn point. In the Nether and the End it simply breaks, without exploding.',
        'Ліжко на одну ніч: щойно встанеш, воно розсипається, а точку відродження не змінює. У Незері й Енді просто ламається, без вибуху.'),
    'sulfur': (
        'Found in sulfur caves, where the stone is banded with sulfur and cinnabar. A sulfur spring with a geyser on the surface means that such caves are below.',
        'Трапляється в сірчаних печерах, де камінь поділено на смуги сірки й кіновару. Сірчане джерело з гейзером на поверхні видає, що такі печери просто під ним.'),
    'potent_sulfur': (
        'Under a water source it gives off gas that causes nausea just above the water. With a magma block directly below it becomes a geyser that erupts from time to time, '
        'with a lava source it erupts constantly. The more water above it (up to 4 blocks), the higher it throws, and there is no fall damage inside the jet.',
        'Під джерелом води пускає газ, від якого паморочиться в голові просто над водою. Якщо під нею блок магми, це гейзер, що час від часу вивергається, '
        'а над джерелом лави — безперервно. Що більше води над нею (до 4 блоків), то вище підкидає, а падіння всередині струменя не шкодить.'),
    'chest_boat': (
        'Seats one and holds 27 stacks. Sneak and right-click to open the chest; if the seat is taken, a plain right-click opens it. '
        'Hoppers can insert and extract items.',
        'Одне місце і 27 слотів. Скриню відкриває присісти + ПКМ, а коли місце зайняте — звичайний ПКМ. '
        'Лійки можуть класти й забирати предмети.'),
    'cactus_flower': (
        'Use bone meal on a cactus: a cactus flower grows on top of the column.',
        'Кісткове борошно на кактус: на верхівці стовпа виростає квітка кактуса.'),
    'mangrove_propagule': (
        'Use bone meal on mangrove leaves with air below: a hanging propagule grows under them.',
        'Кісткове борошно на мангрове листя з повітрям знизу: під ним виростає висячий пропагул.'),
    'seagrass': (
        'Use bone meal on a solid block under water: seagrass grows around it, and some of it becomes tall.',
        'Кісткове борошно на твердий блок під водою: навколо виростає морська трава, частина — висока.'),
    'mud': (
        'Use a water bottle on dirt or coarse dirt to turn it into mud. The bottle becomes empty.',
        'Пляшка води на землю чи грубу землю перетворює її на багно. Пляшка спорожніє.'),
    'rooted_dirt': (
        'Use a hoe on rooted dirt: it becomes dirt and drops hanging roots.',
        'Мотика по вкоріненій землі: вона стає землею, а з неї випадає висяче коріння.'),
    'stripping': (
        'Right-click with an axe to strip the bark.',
        'ПКМ сокирою знімає кору.'),
    'sign': (
        'Empty hand: edit the side you are facing. Dye: color the text. Glow ink sac: glowing text. Ink sac: removes the glow first. '
        'Honeycomb or beeswax: wax the sign, after which it cannot be edited or dyed. Dye, glow and wax also work on the front of vanilla and Future MC signs.',
        'Порожня рука: редагувати бік, на який дивишся. Барвник: колір тексту. Світляний чорнильний мішок: текст світиться. '
        'Чорнильний мішок: спершу гасить світіння. Соти чи бджолиний віск: навощити табличку — її вже не змінити й не пофарбувати. '
        'Барвник, світіння й віск працюють і з лицьовим боком ванільних табличок і табличок Future MC.'),
    'glow_ink_sac': (
        'Use on a sign to make its text glow. Crafted from an ink sac and glowstone dust, because 1.12 has no glow squid.',
        'ПКМ по табличці — текст світиться. Крафтиться з чорнильного мішка й світлопилу, бо в 1.12 немає світляних кальмарів.'),
    'copper': (
        'Made from the pack\'s copper. Copper slowly oxidizes in four stages. Honeycomb or beeswax waxes it and stops oxidation. '
        'An axe scrapes off the wax or one stage of oxidation.',
        'Робиться з міді збірки. Мідь поволі окиснюється в чотири стадії. Соти чи бджолиний віск вощать її й зупиняють окиснення. '
        'Сокира знімає віск або одну стадію окиснення.'),
    'lightning_rod': (
        'Lightning that strikes within 128 blocks hits the nearest rod with open sky above it instead. The rod gives a redstone signal when struck.',
        'Блискавка, що вдарила в радіусі 128 блоків, натомість б\'є в найближчий громовідвід із відкритим небом над ним. Після удару він дає сигнал редстоуну.'),
    'candle': (
        'Up to four candles of the same color fit in one block. Light them with flint and steel or a fire charge; right-click with an empty hand to put them out. '
        'Place a candle on an uneaten cake to make a candle cake.',
        'В одному блоці вміщується до чотирьох свічок одного кольору. Запалити — кресалом чи вогняним зарядом, загасити — ПКМ порожньою рукою. '
        'Свічка на цілий торт робить торт зі свічкою.'),
    'lectern': (
        'Place a written book on it. Right-click to read, sneak and right-click with an empty hand to take it. '
        'A comparator reads how far the book is open; turning a page gives a short redstone pulse, also into the block below.',
        'Поклади написану книгу. ПКМ — читати, присісти + ПКМ порожньою рукою — забрати. '
        'Компаратор показує, наскільки далеко відкрита книга; перегортання сторінки дає короткий імпульс редстоуну, зокрема в блок під кафедрою.'),
    'chiseled_bookshelf': (
        'Holds six books, one per slot: click the slot on the front. Hoppers and pipes can insert and extract books. '
        'A comparator outputs the number of the last slot used.',
        'Вміщує шість книг, по одній у слот: клік по слоту на лицьовому боці. Лійки й труби можуть класти й забирати книги. '
        'Компаратор видає номер останнього зміненого слота.'),
    'shelf': (
        'Holds three stacks. Right-click a slot to swap it with the item in your hand. Hoppers and pipes can insert and extract items.',
        'Вміщує три стоси. ПКМ по слоту міняє його з предметом у руці. Лійки й труби можуть класти й забирати предмети.'),
    'decorated_pot': (
        'Craft from four bricks or pottery sherds in a diamond shape. Right-click with an item to store up to a stack of it. '
        'Broken with a tool it shatters into its bricks and sherds; broken by hand or with Silk Touch it drops whole.',
        'Крафт: чотири цеглини або гончарні черепки ромбом. ПКМ з предметом кладе його всередину (до одного стосу). '
        'Розбитий інструментом розсипається на цеглини й черепки; рукою або з шовковим дотиком випадає цілим.'),
    'pottery_sherd': (
        'Found in chests of dungeons, desert and jungle temples, mineshafts, strongholds, igloos, woodland mansions and village blacksmiths.',
        'Трапляються в скринях підземель, пустельних і тропічних храмів, шахт, фортець, іглу, особняків і сільських ковалів.'),
    'amethyst': (
        'Found in amethyst geodes underground. Budding amethyst slowly grows buds on its free faces: small, medium, large, then a cluster. '
        'Budding amethyst cannot be picked up, even with Silk Touch.',
        'Трапляються в аметистових жеодах під землею. Брунькуватий аметист поволі вирощує на вільних гранях бруньки: малу, середню, велику, потім друзу. '
        'Брунькуватий аметист не добувається навіть із шовковим дотиком.'),
    'glow_berries': (
        'Right-click cave vines with berries to pick them. Planting glow berries under a block grows new cave vines.',
        'ПКМ по печерних лозах з ягодами — зібрати їх. Світлі ягоди, посаджені під блок, дають нову лозу.'),
    'eyeblossom': (
        'Opens at night and closes during the day.',
        'Розкривається вночі й закривається вдень.'),
    'big_dripleaf': (
        'Tilts down shortly after something stands on it, dropping it, then rises again. A redstone signal keeps it level.',
        'Невдовзі після того, як на нього стали, нахиляється й скидає вниз, а потім підіймається. Сигнал редстоуну тримає його рівно.'),
    'brush': (
        'Hold right-click on suspicious sand or gravel to brush it: after ten strokes the hidden item falls out and the block '
        'turns into plain sand or gravel. Brushing other blocks does nothing.',
        'Затисни ПКМ на підозрілому піску чи гравії, щоб розчистити його: після десяти помахів схований предмет випадає, '
        'а блок стає звичайним піском чи гравієм. Інші блоки щітка не змінює.'),
    'suspicious': (
        'Only a brush gets the item out: any tool, even Silk Touch, breaks the block and loses it. Without support below it crumbles. '
        'Suspicious sand is found under desert wells and in the walls of the shaft down to a desert pyramid\'s treasure room. '
        'Ocean ruins hold suspicious gravel (stone ruins) or suspicious sand (sandstone ruins). Trail ruins are buried under taigas and jungles: look for the top of a tower or odd gravel in the ground.',
        'Дістати предмет можна лише щіткою: будь-який інструмент, навіть із шовковим дотиком, ламає блок разом зі знахідкою. '
        'Без опори знизу блок розсипається. Підозрілий пісок трапляється під пустельними криницями й у стінах шахти до скарбниці '
        'пустельної піраміди. В океанських руїнах лежить підозрілий гравій (у кам\'яних) або пісок (у руїнах з пісковику). Руїни стежок засипані під тайгою і джунглями: шукайте верхівку вежі або гравій посеред землі.'),
    'glow_item_frame': (
        'Like an item frame, but the frame and the item in it always glow.',
        'Як рамка для предметів, але сама рамка й предмет у ній завжди світяться.'),
}

# підказки The One Probe і назви здобичі в Just Enough Resources (довші за ~20 знаків вилазять за рамку)
COMPAT_LANG = {
    'top.oxidation': ('Oxidation:', 'Стадія:'),
    'top.unaffected': ('none', 'неокиснена'),
    'top.exposed': ('exposed', 'потьмяніла'),
    'top.weathered': ('weathered', 'вивітрена'),
    'top.oxidized': ('oxidized', 'окиснена'),
    'top.waxed': ('Waxed', 'Навощено'),
    'top.page': ('Page:', 'Сторінка:'),
    'top.heart': ('State:', 'Стан:'),
    'top.heart.uprooted': ('uprooted: needs a pale oak log on both ends', 'вирване: потрібні колоди блідого дуба з обох кінців'),
    'top.heart.dormant': ('dormant, wakes up at night', 'дрімає, прокинеться вночі'),
    'top.heart.awake': ('awake, grows resin on the logs', 'не спить, вкриває колоди смолою'),
    'jer.archaeology.desert_pyramid': ('Sand: Desert Pyramid', 'Пісок: піраміда'),
    'jer.archaeology.desert_well': ('Sand: Desert Well', 'Пісок: криниця'),
    'jer.archaeology.ocean_ruin_cold': ('Gravel: Ocean Ruins', 'Гравій: руїни'),
    'jer.archaeology.ocean_ruin_warm': ('Sand: Ocean Ruins', 'Пісок: руїни'),
    'jer.chests.abandoned_camp_barrel': ('Camp Barrel', 'Табір: бочка'),
    'jer.chests.abandoned_camp_common_chest': ('Camp Chest', 'Табір: скриня'),
    'jer.chests.abandoned_camp_secret_chest': ('Camp: Buried', 'Табір: схованка'),
    'jer.archaeology.trail_ruins_common': ('Gravel: Trail Ruins', 'Гравій: стежки'),
    'jer.archaeology.trail_ruins_rare': ('Gravel: Trail, Rare', 'Гравій: стежки, рідк.'),
    'jer.chests.underwater_ruin_small': ('Small Ocean Ruins', 'Малі руїни в океані'),
    'jer.chests.underwater_ruin_big': ('Large Ocean Ruins', 'Великі руїни в океані'),
}

# екран налаштувань у грі: назва й підказка кожного параметра ModConfig (англ. назва, англ. підказка, укр., укр.)
CONFIG_LANG = {
    'abandonedCamps': (
        'Abandoned camps',
        'Abandoned camps with tents, chests and barrels in dappled forests, as in 26.x. New chunks only.',
        'Покинуті табори',
        'Покинуті табори з наметами, скринями й бочками в плямистих лісах, як у 26.x. Лише нові чанки.'),
    'signTextDistance': (
        'Sign text distance',
        'Sign text is drawn only within this many blocks. 0: as in vanilla, up to 64 blocks. Lower it if many signs drop FPS.',
        'Відстань тексту табличок',
        'Текст табличок малюється лише ближче за стільки блоків. 0 — як у ванілі, до 64 блоків. Зменште, якщо багато табличок знижує FPS.'),
    'abandonedCampsSpacing': (
        'Abandoned camps: spacing, chunks',
        'Average distance between abandoned camps inside a dappled forest, in chunks (26.x: 37). Lower means more camps. New chunks only.',
        'Покинуті табори: відстань, чанків',
        'Середня відстань між покинутими таборами в межах плямистого лісу, у чанках (у 26.x — 37). Менше число — більше таборів. Лише нові чанки.'),
    'cherryGrovesShare': (
        'Cherry groves: share, %',
        'How much of the extreme hills the cherry groves cover, in percent. New chunks only.',
        'Вишневі гаї: частка, %',
        'Яку частину гір займають вишневі гаї, у відсотках. Лише нові чанки.'),
    'sulfurCavesShare': (
        'Sulfur caves share',
        'Percent of the world with sulfur caves. New chunks only.',
        'Частка сірчаних печер',
        'Відсоток площі світу із сірчаними печерами. Лише нові чанки.'),
    'sulfurCaves': (
        'Sulfur caves',
        'Sulfur caves: bands of sulfur and cinnabar underground, gas pools, sulfur spikes and springs with geysers on the surface. New chunks only.',
        'Сірчані печери',
        'Сірчані печери: смуги сірки й кіновару під землею, озерця з газом, шпичаки, а на поверхні — джерела з гейзерами. Лише нові чанки.'),
    'dappledForest': (
        'Dappled forest biome',
        'Poplar groves are a biome of their own, the dappled forest: orange grass and red shrubs. If off, they are just groves in plains. New chunks only.',
        'Біом «Плямистий ліс»',
        'Тополині гаї — окремий біом, плямистий ліс: помаранчева трава й червоні кущі. Якщо вимкнути, це просто гаї на рівнинах. Лише нові чанки.'),
    'poplarGrovesShare': (
        'Poplar groves: share, %',
        'How much of the plains the poplar groves cover, in percent. New chunks only.',
        'Тополині гаї: частка, %',
        'Яку частину рівнин займають тополині гаї, у відсотках. Лише нові чанки.'),
    'paleGardensShare': (
        'Pale gardens: share, %',
        'How much of the roofed forests the pale gardens cover, in percent. New chunks only.',
        'Бліді сади: частка, %',
        'Яку частину темних лісів займають бліді сади, у відсотках. Лише нові чанки.'),
    'lushCavesShare': (
        'Lush caves: share, %',
        'How much of the overworld underground the lush caves cover, in percent. New chunks only.',
        'Пишні печери: частка, %',
        'Яку частину підземелля звичайного світу займають пишні печери, у відсотках. Лише нові чанки.'),
    'lushCaves': (
        'Lush caves',
        'Lush caves: moss, azaleas, cave vines with glow berries, spore blossoms, clay pools with dripleaf. New chunks only.',
        'Пишні печери',
        'Пишні печери: мох, азалії, печерні ліани зі світлоягодами, спорові квітки, глиняні калюжі з краплелистом. Лише нові чанки.'),
    'trailRuinsSpacing': (
        'Trail ruins: spacing, chunks',
        'Average distance between trail ruins in chunks (26.x: 34). Lower means more ruins. New chunks only.',
        'Руїни стежок: відстань, чанків',
        'Середня відстань між руїнами стежок у чанках (у 26.x — 34). Менше число — більше руїн. Лише нові чанки.'),
    'trailRuins': (
        'Trail ruins',
        'Trail ruins with suspicious gravel under taigas, jungles and old birch forests, as in 26.x. New chunks only.',
        'Руїни стежок',
        'Руїни стежок із підозрілим гравієм під тайгою, джунглями й старими березовими лісами, як у 26.x. Лише нові чанки.'),
    'oceanRuinsSpacing': (
        'Ocean ruins: spacing, chunks',
        'Average distance between ocean ruins in chunks (26.x: 20). Lower means more ruins. New chunks only.',
        'Океанські руїни: відстань, чанків',
        'Середня відстань між океанськими руїнами в чанках (у 26.x — 20). Менше число — більше руїн. Лише нові чанки.'),
    'oceanPlantsDensity': (
        'Ocean plants: density, %',
        'Amount of kelp and seagrass in percent of the 26.x amount. New chunks only.',
        'Рослини в океанах: густота, %',
        'Кількість ламінарії й морської трави, у відсотках від кількості в 26.x. Лише нові чанки.'),
    'coralReefsShare': (
        'Warm oceans: share, %',
        'How much of the oceans is warm (coral reefs, sandstone ruins instead of stone ones), in percent. New chunks only.',
        'Теплі океани: частка, %',
        "Яка частина океанів тепла (коралові рифи, руїни з пісковику замість кам'яних), у відсотках. Лише нові чанки."),
    'grovesShare': (
        'Groves: share of the biome, %',
        'How much of the swamps the mangrove groves cover, in percent. New chunks only.',
        'Гаї: частка біому, %',
        'Яку частину боліт займають мангрові гаї, у відсотках. Лише нові чанки.'),
    'poplarGroves': (
        'Poplar groves',
        'Sparse poplar groves with leaf litter and fallen trees in plains, like the dappled forest of 26.x. New chunks only.',
        'Тополині гаї',
        'Рідкі тополині гаї з опалим листям і поваленими деревами на рівнинах, як плямистий ліс у 26.x. Лише нові чанки.'),
    'paleGardens': (
        'Pale gardens',
        'Pale gardens (pale oaks, pale moss, eyeblossoms) in roofed forests. New chunks only.',
        'Бліді сади',
        'Бліді сади (бліді дуби, блідий мох, очоцвіти) в темних лісах. Лише нові чанки.'),
    'oceanRuins': (
        'Ocean ruins',
        'Ocean ruins with chests, suspicious gravel (stone ruins) and suspicious sand (sandstone ruins), as in 26.x. Off: gravel lies in patches on the ocean floor. New chunks only.',
        'Океанські руїни',
        "Океанські руїни зі скринями, підозрілим гравієм (кам'яні) і підозрілим піском (з пісковику), як у 26.x. Вимкнено: гравій лежить купками на дні. Лише нові чанки."),
    'oceanPlants': (
        'Kelp and seagrass in oceans',
        'Kelp and seagrass in oceans. New chunks only.',
        'Рослини в океанах',
        'Ламінарія й морська трава в океанах. Лише нові чанки.'),
    'coralReefs': (
        'Coral reefs',
        'Coral reefs and sea pickles in some parts of oceans, away from snowy biomes (1.12 has no warm ocean biome). New chunks only.',
        'Коралові рифи',
        'Коралові рифи й морські огірки на окремих ділянках океанів, подалі від снігових біомів (теплого океану в 1.12 немає). Лише нові чанки.'),
    'cherryGroves': (
        'Cherry groves',
        'Cherry groves in extreme hills. New chunks only.',
        'Вишневі гаї',
        'Вишневі гаї в горах. Лише нові чанки.'),
    'mangroves': (
        'Mangroves in swamps',
        'Mangrove thickets in swamps. New chunks only.',
        'Мангри на болотах',
        'Мангрові зарості на болотах. Лише нові чанки.'),
    'deepslate': (
        'Deepslate layer',
        'Deepslate instead of stone at the bottom of the overworld (below y 16) with patches of tuff. Ores are not affected. New chunks only.',
        'Шар глибокосланцю',
        'Глибокосланець замість каменю внизу звичайного світу (нижче y 16) з покладами туфу. Руд це не зачіпає. Лише нові чанки.'),
    'archaeology': (
        'Suspicious sand and gravel in the world',
        'Suspicious sand in desert pyramids (in the walls of the shaft down to the treasure room) and under desert wells; suspicious blocks in ocean ruins. New chunks only.',
        'Підозрілі пісок і гравій у світі',
        'Підозрілий пісок у пустельних пірамідах (у стінах шахти до скарбниці) і під пустельними криницями; підозрілі блоки в океанських руїнах. Лише нові чанки.'),
    'blockSounds': (
        'Block sounds from 26.4',
        'Minecraft 26.4 sounds for breaking, placing and walking on this mod\'s blocks, and for its doors, trapdoors and glow item frames. Off: plain 1.12 sounds, and no amethyst chime. Needs a restart.',
        'Звуки блоків з 26.4',
        'Звуки Minecraft 26.4 для ламання, встановлення й кроків по блоках мода, а також його дверей, люків і рамок, що світяться. Вимкнено: звичайні звуки 1.12 і без дзвону аметисту. Потрібен перезапуск.'),
    'amethystChime': (
        'Amethyst chime',
        'Chime when walking on amethyst blocks, as in 26.x.',
        'Дзвін аметисту',
        'Дзвін під час ходьби по аметистових блоках, як у 26.x.'),
    'ambientSounds': (
        'Ambient block sounds',
        'Candle crackle, firefly bush at night, wind in dry grass, dripstone drips.',
        'Фонові звуки блоків',
        'Потріскування свічок, кущ світлячків уночі, вітер у сухій траві, краплі з крапельника.'),
    'exclusiveWoodRecipes': (
        'Exclusive wood recipes',
        'Vanilla sign, button, pressure plate and trapdoor recipes step aside for this mod\'s recipes of a single wood. Planks from other mods work as in vanilla.',
        'Окремі рецепти для порід',
        'Ванільні рецепти таблички, кнопки, натискної плити й люка поступаються рецептам цього мода для дошок однієї породи. Дошки інших модів працюють як у ванілі.'),
    'futureMcStonecutter': (
        'Future MC stonecutter recipes',
        'Add deepslate, tuff, calcite and granite recipes to the Future MC stonecutter.',
        'Рецепти каменеріза Future MC',
        'Додати рецепти глибокосланцю, туфу, кальциту та граніту в каменеріз Future MC.'),
    'extraOreDictionary': (
        'Extra OreDictionary entries',
        'Cobbled deepslate counts as cobblestone, azalea leaves as treeLeaves.',
        'Додаткові записи OreDictionary',
        'Бруківка з глибокосланцю рахується як кругляк, листя азалії — як treeLeaves.'),
    'fallingLeaves': (
        'Falling leaves',
        'Vanilla trees and mangrove drop falling leaf particles, as in 26.x. Client only.',
        'Падаюче листя',
        'З ванільних дерев і мангра падає листя, як у 26.x. Лише на клієнті.'),
    'recheckOrphanLeaves': (
        'Recheck orphan leaves',
        'Mod leaves occasionally check for a nearby log and decay without one. Only for old worlds; adds server load.',
        'Перевіряти листя без колод',
        'Листя мода зрідка перевіряє, чи є поруч колода, і опадає без неї. Лише для старих світів; навантажує сервер.'),
    'amethystGeodeChance': (
        'Amethyst geode rarity',
        'On average one geode per this many chunks. 0 disables geodes. New chunks only.',
        'Рідкість аметистових жеод',
        'У середньому одна жеода на стільки чанків. 0 — вимкнути. Лише нові чанки.'),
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
    head_en.update({'entity.%s.boat.name' % NS: 'Boat', 'entity.%s.chest_boat.name' % NS: 'Boat with Chest'})
    head_uk.update({'entity.%s.boat.name' % NS: 'Човен', 'entity.%s.chest_boat.name' % NS: 'Човен зі скринею'})
    gen_advancements()
    head_en.update(ADV_EN)
    head_uk.update(ADV_UK)
    for key, (en, uk) in HEI_LANG.items():
        head_en[NS + '.jei.' + key] = en
        head_uk[NS + '.jei.' + key] = uk
    for key, (en, uk) in COMPAT_LANG.items():
        head_en['futuremc_additional.' + key] = en
        head_uk['futuremc_additional.' + key] = uk
    for key, (en, en_tip, uk, uk_tip) in CONFIG_LANG.items():
        head_en['futuremc_additional.config.' + key] = en
        head_en['futuremc_additional.config.' + key + '.tooltip'] = en_tip
        head_uk['futuremc_additional.config.' + key] = uk
        head_uk['futuremc_additional.config.' + key + '.tooltip'] = uk_tip
    rows = [
        ('lectern', 'Lectern', 'Кафедра'),
        ('deepslate', 'Deepslate', 'Глибокосланець'),
        ('cobbled_deepslate', 'Cobbled Deepslate', 'Бруківка з глибокосланцю'),
        ('polished_deepslate', 'Polished Deepslate', 'Полірований глибокосланець'),
        ('deepslate_bricks', 'Deepslate Bricks', 'Цегла з глибокосланцю'),
        ('cracked_deepslate_bricks', 'Cracked Deepslate Bricks', 'Тріснута цегла з глибокосланцю'),
        ('deepslate_tiles', 'Deepslate Tiles', 'Плитка з глибокосланцю'),
        ('cracked_deepslate_tiles', 'Cracked Deepslate Tiles', 'Тріснута плитка з глибокосланцю'),
        ('chiseled_deepslate', 'Chiseled Deepslate', 'Точений глибокосланець'),
        ('calcite', 'Calcite', 'Кальцит'),
        ('tuff', 'Tuff', 'Туф'),
        ('polished_tuff', 'Polished Tuff', 'Полірований туф'),
        ('tuff_bricks', 'Tuff Bricks', 'Туфова цегла'),
        ('chiseled_tuff', 'Chiseled Tuff', 'Точений туф'),
        ('chiseled_tuff_bricks', 'Chiseled Tuff Bricks', 'Точена туфова цегла'),
        ('cobbled_deepslate_stairs', 'Cobbled Deepslate Stairs', 'Сходи з бруківки з глибокосланцю'),
        ('cobbled_deepslate_slab', 'Cobbled Deepslate Slab', 'Плита з бруківки з глибокосланцю'),
        ('cobbled_deepslate_wall', 'Cobbled Deepslate Wall', 'Стіна з бруківки з глибокосланцю'),
        ('polished_deepslate_stairs', 'Polished Deepslate Stairs', 'Сходи з полірованого глибокосланцю'),
        ('polished_deepslate_slab', 'Polished Deepslate Slab', 'Плита з полірованого глибокосланцю'),
        ('polished_deepslate_wall', 'Polished Deepslate Wall', 'Стіна з полірованого глибокосланцю'),
        ('deepslate_bricks_stairs', 'Deepslate Brick Stairs', 'Сходи з цегли з глибокосланцю'),
        ('deepslate_bricks_slab', 'Deepslate Brick Slab', 'Плита з цегли з глибокосланцю'),
        ('deepslate_bricks_wall', 'Deepslate Brick Wall', 'Стіна з цегли з глибокосланцю'),
        ('deepslate_tiles_stairs', 'Deepslate Tile Stairs', 'Сходи з плитки з глибокосланцю'),
        ('deepslate_tiles_slab', 'Deepslate Tile Slab', 'Плита з плитки з глибокосланцю'),
        ('deepslate_tiles_wall', 'Deepslate Tile Wall', 'Стіна з плитки з глибокосланцю'),
        ('tuff_stairs', 'Tuff Stairs', 'Туфові сходи'),
        ('tuff_slab', 'Tuff Slab', 'Туфова плита'),
        ('tuff_wall', 'Tuff Wall', 'Туфова стіна'),
        ('polished_tuff_stairs', 'Polished Tuff Stairs', 'Сходи з полірованого туфу'),
        ('polished_tuff_slab', 'Polished Tuff Slab', 'Плита з полірованого туфу'),
        ('polished_tuff_wall', 'Polished Tuff Wall', 'Стіна з полірованого туфу'),
        ('tuff_bricks_stairs', 'Tuff Brick Stairs', 'Сходи з туфової цегли'),
        ('tuff_bricks_slab', 'Tuff Brick Slab', 'Плита з туфової цегли'),
        ('tuff_bricks_wall', 'Tuff Brick Wall', 'Стіна з туфової цегли'),
        # граніт
        ('granite_stairs', 'Granite Stairs', 'Гранітні сходи'),
        ('granite_slab', 'Granite Slab', 'Гранітна плита'),
        ('granite_wall', 'Granite Wall', 'Гранітна стіна'),
        ('polished_granite_stairs', 'Polished Granite Stairs', 'Сходи з полірованого граніту'),
        ('polished_granite_slab', 'Polished Granite Slab', 'Плита з полірованого граніту'),
        # кальцит
        ('calcite_stairs', 'Calcite Stairs', 'Кальцитові сходи'),
        ('calcite_slab', 'Calcite Slab', 'Кальцитова плита'),
        ('calcite_wall', 'Calcite Wall', 'Кальцитова стіна'),
        ('calcite_pillar', 'Calcite Pillar', 'Кальцитова колона'),
        ('polished_calcite', 'Polished Calcite', 'Полірований кальцит'),
        ('polished_calcite_stairs', 'Polished Calcite Stairs', 'Сходи з полірованого кальциту'),
        ('polished_calcite_slab', 'Polished Calcite Slab', 'Плита з полірованого кальциту'),
        ('polished_calcite_wall', 'Polished Calcite Wall', 'Стіна з полірованого кальциту'),
        ('polished_calcite_bricks', 'Polished Calcite Bricks', 'Цегла з полірованого кальциту'),
        ('polished_calcite_brick_stairs', 'Polished Calcite Brick Stairs', 'Сходи з цегли з полірованого кальциту'),
        ('polished_calcite_brick_slab', 'Polished Calcite Brick Slab', 'Плита з цегли з полірованого кальциту'),
        ('polished_calcite_brick_wall', 'Polished Calcite Brick Wall', 'Стіна з цегли з полірованого кальциту'),
        # море
        ('sea_pickle', 'Sea Pickle', 'Морський огірок'),
        ('seagrass', 'Seagrass', 'Морська трава'),
        ('tall_seagrass', 'Tall Seagrass', 'Висока морська трава'),
        # мох
        ('moss_block', 'Moss Block', 'Мох'),
        ('moss_carpet', 'Moss Carpet', 'Моховий килим'),
        ('pale_moss_block', 'Pale Moss Block', 'Блідий мох'),
        ('pale_moss_carpet', 'Pale Moss Carpet', 'Блідий моховий килим'),
        # бамбук
        ('bamboo_block', 'Block of Bamboo', 'Блок бамбуку'),
        ('stripped_bamboo_block', 'Block of Stripped Bamboo', 'Блок обтесаного бамбуку'),
        ('bamboo_planks', 'Bamboo Planks', 'Бамбукові дошки'),
        ('bamboo_mosaic', 'Bamboo Mosaic', 'Бамбукова мозаїка'),
        ('bamboo_stairs', 'Bamboo Stairs', 'Бамбукові сходи'),
        ('bamboo_slab', 'Bamboo Slab', 'Бамбукова плита'),
        ('bamboo_mosaic_stairs', 'Bamboo Mosaic Stairs', 'Сходи з бамбукової мозаїки'),
        ('bamboo_mosaic_slab', 'Bamboo Mosaic Slab', 'Плита з бамбукової мозаїки'),
        ('bamboo_fence', 'Bamboo Fence', 'Бамбуковий паркан'),
        ('bamboo_fence_gate', 'Bamboo Fence Gate', 'Бамбукова хвіртка'),
        ('bamboo_door', 'Bamboo Door', 'Бамбукові двері'),
        ('bamboo_trapdoor', 'Bamboo Trapdoor', 'Бамбуковий люк'),
        ('chiseled_bookshelf', 'Chiseled Bookshelf', 'Точена книжкова полиця'),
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
            ('mud_brick_slab', 'Mud Brick Slab', 'Плита з цегли з багна'),
            ('mud_brick_wall', 'Mud Brick Wall', 'Стіна з цегли з багна'),
            ('resin_clump', 'Resin Clump', 'Грудка смоли'), ('resin_block', 'Block of Resin', 'Блок смоли'),
            ('resin_bricks', 'Resin Bricks', 'Цегла зі смоли'), ('resin_brick_stairs', 'Resin Brick Stairs', 'Сходи з цегли зі смоли'),
            ('resin_brick_slab', 'Resin Brick Slab', 'Плита з цегли зі смоли'),
            ('resin_brick_wall', 'Resin Brick Wall', 'Стіна з цегли зі смоли'),
            ('chiseled_resin_bricks', 'Chiseled Resin Bricks', 'Точена цегла зі смоли'),
            ('short_dry_grass', 'Short Dry Grass', 'Низька суха трава'),
            ('tall_dry_grass', 'Tall Dry Grass', 'Висока суха трава'),
            ('bush', 'Bush', 'Кущ'), ('red_shrub', 'Red Shrub', 'Червоний кущ'), ('wildflowers', 'Wildflowers', 'Польові квіти'),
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
    kinds = [('cut_copper', 'Cut Copper', 0, '{}тесана мідь'), ('chiseled_copper', 'Chiseled Copper', 0, '{}точена мідь'),
             ('copper_grate', 'Copper Grate', 0, '{}мідна решітка'),
             ('copper_chain', 'Copper Chain', 2, '{}мідний ланцюг'), ('copper_lantern', 'Copper Lantern', 2, '{}мідний ліхтар'),
             ('copper_bars', 'Copper Bars', 1, '{}мідні ґрати'), ('lightning_rod', 'Lightning Rod', 2, '{}громовідвід'), ('copper_bulb', 'Copper Bulb', 0, '{}мідна лампа'),
             ('copper_door', 'Copper Door', 1, '{}мідні двері'), ('copper_trapdoor', 'Copper Trapdoor', 2, '{}мідний люк'),
             ('cut_copper_stairs', 'Cut Copper Stairs', 3, 'Сходи з {}тесаної міді'),
             ('cut_copper_slab', 'Cut Copper Slab', 3, 'Плита з {}тесаної міді')]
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
    for s_, en, adj, noun, gen in (('sulfur', 'Sulfur', 'Сірчан', 'сірка', 'сірки'), ('cinnabar', 'Cinnabar', 'Кіноварн', 'кіновар', 'кіновару')):
        low, of = adj[0].lower() + adj[1:], 'із ' if s_ == 'sulfur' else 'з '
        male = s_ == 'cinnabar'
        name(s_, en, noun.capitalize())
        name('polished_' + s_, 'Polished ' + en, ('Полірований ' if male else 'Полірована ') + noun)
        name('chiseled_' + s_, 'Chiseled ' + en, ('Точений ' if male else 'Точена ') + noun)
        name(s_ + '_bricks', en + ' Bricks', adj + 'а цегла')
        for v, e2, a, b, c in (('stairs', 'Stairs', 'і сходи', 'Сходи ', 'Сходи '), ('slab', 'Slab', 'а плита', 'Плита ', 'Плита '),
                               ('wall', 'Wall', 'а стіна', 'Стіна ', 'Стіна ')):
            name('%s_%s' % (s_, v), '%s %s' % (en, e2), adj + a)
            name('polished_%s_%s' % (s_, v), 'Polished %s %s' % (en, e2), b + ('з полірованого ' if male else 'з полірованої ') + gen)
            name('%s_brick_%s' % (s_, v), '%s Brick %s' % (en, e2), c + of + low + 'ої цегли')
    name('potent_sulfur', 'Potent Sulfur', 'Концентрована сірка')
    name('sulfur_spike', 'Sulfur Spike', 'Сірчаний шпичак')
    name('pointed_dripstone', 'Pointed Dripstone', 'Загострений крапельний камінь')
    name('bamboo_door', 'Bamboo Door', 'Бамбукові двері', item=True)
    for w, (en, uk_f, uk_m, uk_pl) in WOOD_NAMES.items():
        if w not in NETHER:
            name(w + '_sign', en + ' Sign', uk_f + ' табличка', item=True)
            name(w + '_sign', en + ' Sign', uk_f + ' табличка')
            name(w + '_wall_sign', en + ' Sign', uk_f + ' табличка')
        name(w + '_hanging_sign', en + ' Hanging Sign', uk_f + ' висяча табличка', item=True)
        name(w + '_hanging_sign', en + ' Hanging Sign', uk_f + ' висяча табличка')
        name(w + '_wall_hanging_sign', en + ' Hanging Sign', uk_f + ' висяча табличка')
        name(w + '_shelf', en + ' Shelf', uk_f + ' полиця')
        if w != 'oak' and w not in NETHER:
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
                (w + '_log', en + ' Log', cap(f_) + ' колода'),
                (w + '_wood', en + ' Wood', cap(f_) + ' деревина'),
                ('stripped_%s_log' % w, 'Stripped %s Log' % en, 'Обтесана ' + f_ + ' колода'),
                ('stripped_%s_wood' % w, 'Stripped %s Wood' % en, 'Обтесана ' + f_ + ' деревина'),
                (w + '_planks', en + ' Planks', cap(pl) + ' дошки'),
                (w + '_stairs', en + ' Stairs', cap(pl) + ' сходи'),
                (w + '_slab', en + ' Slab', cap(f_) + ' плита'),
                (w + '_fence', en + ' Fence', cap(m_) + ' паркан'),
                (w + '_fence_gate', en + ' Fence Gate', cap(f_) + ' хвіртка'),
                (w + '_door', en + ' Door', cap(pl) + ' двері'),
                (w + '_trapdoor', en + ' Trapdoor', cap(m_) + ' люк'),
                ):
            name(key, e, u)
        name(w + '_door', en + ' Door', cap(pl) + ' двері', item=True)
        name(w + '_boat', en + ' Boat', cap(m_) + ' човен', item=True)
        name(w + '_chest_boat', en + ' Boat with Chest', cap(m_) + ' човен зі скринею', item=True)
    for p_, (en, uk) in POTTED.items():
        name('potted_' + p_, 'Potted ' + en, uk + (' в' if uk[-1] in 'аеиіоуяюєї' else ' у') + ' горщику')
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
