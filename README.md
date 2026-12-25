# BH Horses

mod ม้าสำหรับ NeoForge 1.21.1 ม้าแต่ละตัวมี stat ความเหนื่อย พื้นที่ถนัด และอุปกรณ์ของตัวเอง ใช้ได้โดยไม่ต้องลง mod อื่น ถ้ามี [Iron's Artifice](https://modrinth.com/mod/irons-artifice) จะยิงปืนบนหลังม้าได้แม่นตามม้าและอาน

## เอกสาร

- [เพิ่มม้าและอุปกรณ์](docs/AUTHORING.th.md)
- [โครงสร้าง ปุ่ม และสถานะ](docs/PLAN.th.md)
- [แผนขี่ไปยิงไป](docs/MOUNTED_SHOOTING.th.md)
- [รายการเปลี่ยนแปลง](CHANGELOG.md)

## พัฒนา

ต้องใช้ Java 21

| คำสั่ง | ทำอะไร |
|---|---|
| `./gradlew runClient` | เปิดเกม มี Iron's Artifice ให้ลองเลย |
| `./gradlew build` | สร้าง jar ใน `build/libs/` และรัน unit test |
| `./gradlew runGameTestServer` | ทดสอบในเกมโดยมี mod นี้ตัวเดียว |
| `./gradlew runGameTestServer -Pwith_mods` | ทดสอบในเกมโดยมี Iron's Artifice ด้วย |

อยากลองคู่กับ mod อื่น ให้วาง jar ใน `dev-mods/`
