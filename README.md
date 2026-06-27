# 🔥 Calorie Lens - Android Overlay App

แอป Android overlay ที่ทำงานเหมือน FB Chat Head สำหรับคำนวณแคลลอรีจากข้อความบนหน้าจอ

## ✨ ฟีเจอร์

- **Floating Bubble** — ปุ่มลอยกดได้ ลากได้ ทับแอปอื่น
- **Selection Mode** — ลากคลุมข้อความบนหน้าจอเพื่อเลือก
- **AI Analysis** — ใช้ Claude API วิเคราะห์อาหารจากข้อความ
- **Nutrition Card** — แสดง Calories / Protein / Carbs / Fat / Sugar
- **Dark UI** — ธีมสีเข้มสวยงาม

## 🔧 วิธีติดตั้ง

### Prerequisites
- Android Studio Hedgehog (2023.1.1) หรือใหม่กว่า
- Android SDK 26+
- Claude API Key จาก [console.anthropic.com](https://console.anthropic.com)

### Build & Run

1. เปิดโปรเจกต์ใน Android Studio
2. Sync Gradle
3. Build & Install บนอุปกรณ์ (ต้องใช้อุปกรณ์จริง ไม่แนะนำ Emulator สำหรับ Overlay)

## 📱 วิธีใช้งาน

### ตั้งค่าครั้งแรก

1. **ใส่ Claude API Key** ในหน้าแรก แล้วกด "บันทึก"

2. **อนุญาต Overlay Permission**
   - กดปุ่ม "อนุญาต Overlay"
   - เปิด Toggle ให้กับ Calorie Lens

3. **เปิด Accessibility Service**
   - กดปุ่ม "เปิดใช้ Accessibility Service"
   - ค้นหา "Calorie Lens Overlay" แล้วเปิดใช้งาน
   - ⚠️ จำเป็นสำหรับการอ่านข้อความบนหน้าจอ

4. **กดปุ่ม "เปิดใช้งาน Overlay"**

### ใช้งานคำนวณแคล

1. ไปที่แอปที่มีเมนูอาหาร (Grab, foodpanda, Line Man, เว็บรีวิวอาหาร ฯลฯ)
2. กดปุ่ม 🍽️ ที่ลอยอยู่บนหน้าจอ
3. ลากคลุมข้อความชื่ออาหารหรือรายการเมนู
4. รอผลการคำนวณแคลลอรี
5. กด ✕ เพื่อปิดผลลัพธ์

## 🏗️ โครงสร้างโปรเจกต์

```
app/src/main/java/com/calorieoverlay/
├── MainActivity.kt              — หน้าตั้งค่า & เปิด/ปิด overlay
├── SettingsActivity.kt          — Required by AccessibilityService config
├── OverlayService.kt            — Foreground service จัดการ overlay ทั้งหมด
├── CalorieAccessibilityService.kt — อ่านข้อความจากหน้าจอ
├── SelectionView.kt             — Custom view สำหรับลากเลือกพื้นที่
└── ClaudeApiClient.kt           — เชื่อมต่อ Claude API
```

## 🔐 Permissions ที่ต้องการ

| Permission | เหตุผล |
|------------|--------|
| `SYSTEM_ALERT_WINDOW` | แสดง overlay ทับแอปอื่น |
| `BIND_ACCESSIBILITY_SERVICE` | อ่านข้อความบนหน้าจอ |
| `INTERNET` | เรียก Claude API |
| `FOREGROUND_SERVICE` | รัน overlay service ต่อเนื่อง |

## ⚠️ หมายเหตุ

- ต้องใช้ Claude API Key (ดู [pricing](https://www.anthropic.com/pricing))
- แคลลอรีที่แสดงเป็น **ค่าโดยประมาณ** อาจแตกต่างตามขนาดเสิร์ฟ
- Accessibility Service จำเป็นสำหรับการอ่านข้อความ — ข้อมูลไม่ถูกส่งไปที่ไหนนอกจาก Claude API

## 🛠️ Tech Stack

- Kotlin
- Android WindowManager API (Overlay)
- Android Accessibility Service API
- OkHttp (HTTP Client)
- Claude API (claude-sonnet-4-6)
- Material Design 3
