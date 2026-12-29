# Epin untuk Android

## Membuat APK di GitHub
1. Buat repo baru, unggah seluruh isi ZIP ini ke akar repo.
   Pastikan `.github/workflows/apk.yml` ikut. Folder berawalan titik sering terlewat saat unggah
   lewat web; kalau hilang, buat lewat Add file > Create new file dan salin isinya.
2. Tab Actions > Build APK Epin (berjalan otomatis setelah unggah, atau klik Run workflow).
3. Unduh artifact `epin-apk`, ekstrak, pasang `app-debug.apk` (izinkan sumber tidak dikenal).

## Pertama kali dibuka
1. Izinkan mikrofon.
2. Catat kode aktivasi, lalu tambahkan sebagai perangkat baru di xiaozhi.me.
   Atur bahasa agen ke Indonesia.
3. Setelah jam tampil, klik tombol 1 dan bicara.

## Perintah suara (contoh)
"Buka game dino" · "Putar radio" · "Matikan radio" · "Nyalakan lampu" · "Volume 50"
· "Hubungkan E-Pin dengan kode 123456" · "Catat pengeluaran 25 ribu dari dompet tunai"

## Catatan
- Butuh Android 10+ dengan Android System WebView terbaru dan internet.
- E-Pin memakai data asli.
- APK debug ditandatangani kunci baru di setiap build. Untuk memasang versi baru, hapus yang lama dulu;
  aktivasi dan sambungan E-Pin perlu diulang.
