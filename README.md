# Epin untuk Android

## Membuat APK di GitHub
1. Buat repo baru, unggah seluruh isi ZIP ini ke akar repo.
   Pastikan `.github/workflows/apk.yml` ikut. Folder berawalan titik sering terlewat saat unggah
   lewat web; kalau hilang, buat lewat Add file > Create new file dan salin isinya.
2. Tab Actions > Build APK Epin (berjalan otomatis setelah unggah, atau klik Run workflow).
3. Unduh artifact `epin-apk`, ekstrak, pasang `app-debug.apk` (izinkan sumber tidak dikenal).

## Kendali HP
Aplikasi ini hanya memberi perintah suara. Yang mengendalikan HP adalah aplikasi E-Pin (Pengaturan > Kendali HP),
lewat Apps Script. Hubungkan aplikasi ini ke akun E-Pin di Pengaturan > Lainnya.

## Pertama kali dibuka
1. Izinkan mikrofon.
2. Catat kode aktivasi, lalu tambahkan sebagai perangkat baru di xiaozhi.me.
   Atur bahasa agen ke Indonesia.
3. Setelah karakter tampil, ketuk **Bicara**. Agar cukup dipanggil namanya: Pengaturan > Suara & panggilan > Panggil nama.

## Perintah suara (contoh)
"Buka game dino" · "Putar radio" · "Matikan radio" · "Nyalakan lampu" · "Volume 50"
· "Hubungkan E-Pin dengan kode 123456" · "Catat pengeluaran 25 ribu dari dompet tunai"

## Catatan
- Butuh Android 10+ dengan Android System WebView terbaru dan internet.
- E-Pin memakai data asli.
- APK debug ditandatangani kunci baru di setiap build. Untuk memasang versi baru, hapus yang lama dulu;
  aktivasi dan sambungan E-Pin perlu diulang.

## Kamera

Ucapkan misalnya "Epin, lihat ini apa?" atau "bacakan tulisan ini". Aplikasi memotret (kamera belakang, atau depan jika diminta),
mengirim foto ke layanan penglihatan Xiaozhi, lalu membacakan jawabannya. Foto tidak disimpan di HP.
Kamera hanya bekerja saat aplikasi terbuka di layar; izinnya diminta saat pertama kali dipakai.
