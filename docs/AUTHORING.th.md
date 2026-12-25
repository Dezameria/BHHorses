# เพิ่มม้าและอุปกรณ์

ไม่ต้องเขียนโค้ด `<id>` คือชื่อไฟล์ เช่น `ghost_horse` ตำแหน่งทั้งหมดอยู่ใต้ `src/main/resources/`

## ม้าใหม่

1. คัดลอก `data/bhhorses/bhhorses/horse/war_horse.json` เป็น `<id>.json` แล้วแก้ค่า
2. วาดสีตัวที่ `assets/bhhorses/textures/entity/horse/<ชื่อสี>.png` (เริ่มจากคัดลอกของเดิม) แล้วใส่ path ใน `look.texture`
3. เลือกแผงคอ หาง และขนข้อเท้าใน `look.parts`
4. icon ไข่: `assets/bhhorses/models/item/horse/<id>.json` และ `textures/item/horse/<id>.png`
5. ชื่อ: เพิ่ม `horse.bhhorses.<id>` ใน `lang/en_us.json` และ `lang/th_th.json`

| ช่อง | ความหมาย |
|---|---|
| `stats` | ช่วงที่สุ่ม `[ต่ำ, สูง]` ช่องที่ไม่ใส่จะได้ 30 ถึง 60 |
| `health`, `jump` | เลือด และความสูงที่กระโดดได้ (บล็อก) |
| `ground` | ความถนัด -1 ถึง 1 ของ `dirt` `sand` `stone` `snow` `mud` |
| `scale` | ขนาดตัว 0.25 ถึง 4 รวม hitbox ไม่ต้องใช้ Pehkui |
| `spawn` | `weight` ยิ่งมากยิ่งเจอบ่อย และ tag ของ biome ใส่ 0 ถ้าไม่ให้เกิดเอง |

biome ที่ไม่อยู่ใน tag `bhhorses:has_horses` จะไม่มีม้าเกิด ถ้าใช้ biome ใหม่ให้เพิ่มที่นั่นด้วย

## อุปกรณ์ใหม่

1. คัดลอก `data/bhhorses/bhhorses/gear/trail_saddle.json` เป็น `<id>.json`
2. model ที่ `assets/bhhorses/bhhorses/models/gear/<id>.geo.json` และ texture ที่ `textures/entity/gear/<id>.png`
3. icon: `models/item/gear/<id>.json` และ `textures/item/gear/<id>.png`
4. ชื่อ: `gear.bhhorses.<id>` ทั้งสองภาษา
5. สูตรคราฟต์: คัดลอกจาก `data/bhhorses/recipe/gear/`

`slot` มี `saddle` `blanket` `armor` `head` `neck` `shoes` ม้าต้องมีของในช่อง `saddle` จึงจะบังคับได้

| `effects` | ตัวอย่าง |
|---|---|
| stat | `{"type": "bhhorses:stats", "add": {"speed": 5, "nerve": -3}}` |
| ความถนัดพื้น | `{"type": "bhhorses:footing", "add": {"sand": 0.4}}` |
| เกราะ | `{"type": "bhhorses:armor", "points": 7}` |
| เล็งนิ่งขณะขี่ | `{"type": "bhhorses:steady_aim", "amount": 0.2}` |

ผลแบบใหม่ เช่น อักขระ: สร้าง class ที่ implement `GearEffect` แล้วลงทะเบียนข้างๆ `STATS_EFFECT` ใน `ModRegistry`

ถ้าม้าใช้ลำตัวคนละทรง ใส่ model เฉพาะทรงได้ใน `look.fits` โดยใช้ id ของลำตัวเป็นชื่อช่อง

## ปั้นใน Blockbench

- เปิดไฟล์ `.geo.json` เป็น Bedrock Entity แล้ว export เป็น Bedrock Geometry ทับไฟล์เดิม
- **ชิ้นที่สวมบนม้าขยับตามกระดูกที่ชื่อตรงกับลำตัว** เช่น กล่องใต้ `head` ขยับตามหัว ห้ามเปลี่ยนชื่อหรือตำแหน่ง pivot ของกระดูกเหล่านี้ กระดูกใหม่ให้ใส่ไว้ใต้กระดูกเดิม
- กระดูกที่ใช้ได้: `body` `chest` `croup` `withers` `shoulder_left/right` `haunch_left/right` `neck` `throat` `crest` `mane` `head` `forelock` `muzzle` `jaw` `ear_left/right` `tail` และขา `front_left_upper/lower/hoof` (เช่นเดียวกันกับ `front_right` `back_left` `back_right`)
- ถ้าอยากเห็นตัวม้าขณะปั้น ให้เปิด `models/horse/standard.geo.json` เทียบอีกแท็บ

## ท่าทาง

ท่าทั้งหมดอยู่ใน `assets/bhhorses/bhhorses/animations/horse.animation.json` เปิดคู่กับ `models/horse/standard.geo.json`

| ท่า | ใช้เมื่อ |
|---|---|
| `idle` `walk` `trot` `canter` `gallop` | ยืนและวิ่ง เล่นตามระยะที่เดินจริง ระยะต่อรอบอยู่ใน `core/Gait.java` |
| `air` | กลางกระโดด |
| `lie_down` `rest` `get_up` | นอนลง นอนค้าง ลุก |
| `rear` | ตกใจ ยกขาหน้า |
| `graze` | กินหญ้า |

ท่าสุดท้ายของ `lie_down` ต้องตรงกับท่าแรกของ `rest` และ `get_up` ใช้ keyframe ได้ทั้ง rotation และ position (scale ยังไม่รองรับ) ท่าใหม่ที่ม้าต้องหยุดทำ ให้เพิ่มใน `horse/Posture.java` ด้วย

## ดูผล

แก้ไฟล์ใน `data/` แล้วใช้ `/reload` แก้ใน `assets/` แล้วกด F3+T โดยรันคำสั่งนี้ก่อนทั้งสองแบบถ้าเปิดเกมจากโปรเจกต์:

```
./gradlew processResources
```

ดูโดยไม่เปิดเกม:

```
python tools/preview.py out.png walk 0 0.25 0.5 0.75 --view side
```

`./gradlew test` จะบอกถ้าไฟล์ที่ม้าหรืออุปกรณ์อ้างถึงหาย หรือลืมใส่ชื่อ

`python tools/build_assets.py` สร้างเฉพาะไฟล์ที่ยังไม่มี จะไม่ทับงานที่แก้เอง ยกเว้นใส่ `--force <ส่วนของชื่อไฟล์>`
