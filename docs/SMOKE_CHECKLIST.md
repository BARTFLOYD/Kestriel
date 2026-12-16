# Kestriel v1.0.0 — Tablet Smoke Checklist

ใช้กับ APK จาก CI run ที่เขียวล่าสุด (artifact `Kestriel-apk`).

**วิธีติดตั้ง**
1. เปิด https://github.com/BARTFLOYD/Kestriel/actions
2. เลือก run ที่ **Success** บน `main`
3. ดาวน์โหลด artifact → แตกไฟล์ → ติดตั้ง `Kestriel-debug.apk`
4. อนุญาต “ติดตั้งจากแหล่งที่ไม่รู้จัก” ถ้ายังไม่เคย

ทำทีละข้อ แล้วติ๊ก / รายงานกลับมาในแชท (ผ่าน / ล้ม / หมายเหตุ)

---

## 1. เปิดแอปครั้งแรก
- [ ] เปิดแอปได้ ไม่ crash ตอน cold start
- [ ] เห็น 4 แท็บหลัก + More
- [ ] Theme เปลี่ยนได้ (System / Light / Dark)

## 2. Library
- [ ] Import ไฟล์เดี่ยว (วิดีโอหรือเสียง) สำเร็จ
- [ ] SAF scan โฟลเดอร์ (recursive) ได้รายการ
- [ ] Search กล่องค้นหา กรองชื่อได้
- [ ] Filter Favorites ทำงาน
- [ ] Sort (ชื่อ / วันที่เพิ่ม) สลับได้
- [ ] Fav / Unfav ไอคอนเปลี่ยนและคงอยู่หลังปิดแอป
- [ ] แตะรายการ → เล่นใน Player ได้

## 3. Player
- [ ] Play / Pause / Seek slider
- [ ] ±10 วินาที
- [ ] ความเร็วเล่น (speed)
- [ ] Mute
- [ ] Repeat / Shuffle
- [ ] Aspect ratio cycle
- [ ] PiP เข้า/ออกได้
- [ ] ปิดแอปแล้วเปิดใหม่ → ตำแหน่งเล่นยังจำได้ (resume)

## 4. Downloads
- [ ] ใส่ URL ที่ถูกต้อง → ยืนยันก่อน enqueue
- [ ] URL ที่ไม่ปลอดภัย (เช่น private IP) ถูกปฏิเสธ
- [ ] Pause / Resume / Cancel คิวได้
- [ ] ดาวน์โหลดเสร็จ → ไป Library
- [ ] เปลี่ยน destination เป็น Vault (ตอน unlock อยู่) → ไฟล์ถูก seal

## 5. Vault
- [ ] สร้าง vault ครั้งแรก (ตั้งรหัส)
- [ ] Unlock ด้วยรหัสถูกต้อง
- [ ] Unlock ผิดรหัส → ถูกปฏิเสธ
- [ ] Seal รายการจาก Library เข้า vault ได้
- [ ] เล่นไฟล์ใน vault ได้ (หลัง unlock)
- [ ] Lock → ไฟล์ใน vault เล่นไม่ได้ / รายการยังเห็นแต่เข้าไม่ได้
- [ ] ลบรายการใน vault ได้

## 6. Playlists
- [ ] สร้าง playlist ใหม่
- [ ] เพิ่ม / ลบ รายการ
- [ ] Multi-select + bulk remove
- [ ] Reorder (ปุ่มหรือ gesture ที่มี)

## 7. Browser
- [ ] เปิดหน้า https ได้
- [ ] หน้า http ถูกบล็อก / ไม่โหลด
- [ ] Bookmark เพิ่ม/ลบได้
- [ ] History เห็นรายการ
- [ ] Clear history / bookmarks จาก Settings

## 8. ระบบทั่วไป
- [ ] หมุนหน้าจอ / เปลี่ยน orientation ไม่ crash
- [ ] กลับมาจาก background ไม่ค้าง
- [ ] Notification ของ download / playback แสดงเมื่อทำงาน background
- [ ] ปิดแอปจาก recent apps แล้วเปิดใหม่ ยังปกติ

---

## ผลลัพธ์ที่ต้องการก่อน tag

- ทุกข้อหลัก (1–7) ผ่าน หรือมีหมายเหตุที่ยอมรับได้สำหรับ v1
- ไม่มี crash ที่ reproduce ได้ง่าย
- Vault lock/unlock + play ทำงานชัดเจน

เมื่อผ่านแล้ว แจ้งในแชท → จะ tag `v1.0.0` ให้
