# GeoPass — Location-Locked Password

Ek 6-character random password jo app me **dikhta nahi** hai — sirf copy hota hai.
Password dekhna ho to usi jagah jana padega jo pehle fix ki gayi hai:
fix ki gayi location ke radius (default **5 m**) ke andar hone par hi password khulta hai.

## Kaise kaam karta hai
1. **🎲 New Password Banao** — 6 character ka random password (letters + digits), screen par sirf `••••••` dikhta hai
2. **📋 Copy Karo** — bina dekhe clipboard me copy (Android 13+ ke copy-popup me bhi nahi dikhta — sensitive flag laga hai)
3. **📍 Ye Jagah Fix Karo** — jis jagah khade ho wahi unlock-location ban jati hai
4. **👁 Password Dekho** — radius ke andar ho to 30 second ke liye dikhega, jagah se bahar nikalte hi turant chhup jayega
5. Radius 5 / 10 / 25 / 50 m me se chun sakte ho (default 5 m). Screenshot/screen-record app me band hai (FLAG_SECURE).

## Sach baat (GPS limit)
Phone ke GPS ki accuracy aam taur par ±5–10 m hoti hai — isliye 5 m wala circle kabhi-kabhi
sahi jagah khade hone par bhi "bahar" bata sakta hai. App screen par live doori + GPS accuracy
dono dikhata hai; dikkat ho to radius 10 m kar lena.

## Download
APK: repo ke root me `GeoPass.apk` — direct link neeche README ke GitHub page par.
