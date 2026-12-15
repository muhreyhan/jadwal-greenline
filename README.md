# Jadwal Greenline (Offline-First Android App & Widget)

Aplikasi Android ringan (*offline-first*, tanpa backend server) untuk memantau jadwal keberangkatan KRL Commuter Line **Green Line** dari **Stasiun Serpong (`SRP`)** dan **Stasiun Jurangmangu (`JMG`)** ke arah **Tanah Abang** dan **Rangkasbitung / Parung Panjang / Tigaraksa**, dilengkapi **Home Screen Widget (Jetpack Glance)** dan mekanisme pembaruan otomatis via **GitHub Actions + Raw JSON**.

## Struktur Proyek

```text
.
├── .github/workflows/update_jadwal.yml   # GitHub Actions mingguan untuk update JSON
├── data/jadwal_serpong.json              # Data jadwal KRL (hasil scraper)
├── scraper.py                            # Scraper Python jadwal KRL Stasiun Serpong
├── requirements.txt                      # Dependensi Python
└── android/                              # Proyek Android (Kotlin, Compose, Glance, WorkManager)
    └── app/src/main/assets/jadwal_serpong.json
```

## Cara Mengganti URL GitHub Raw

Ada dua cara untuk mengarahkan aplikasi ke repository GitHub Anda:

1. **Lewat `BuildConfig` (permanen di APK)**  
   Buka [android/app/build.gradle.kts](android/app/build.gradle.kts) dan ubah `SCHEDULE_REMOTE_URL` pada blok `defaultConfig`:
   ```kotlin
   buildConfigField(
       "String",
       "SCHEDULE_REMOTE_URL",
       "\"https://raw.githubusercontent.com/<username>/<repo>/main/data/jadwal_serpong.json\""
   )
   ```
2. **Lewat Pengaturan di Dalam Aplikasi (tanpa rebuild)**  
   Buka aplikasi → ketuk ikon **Pengaturan (⚙)** di pojok kanan atas → masukkan URL Raw GitHub `data/jadwal_serpong.json` → **Simpan** → ketuk **Update dari GitHub**.

## Cara Mengaktifkan GitHub Actions

1. Push seluruh repository ini ke GitHub.
2. Buka tab **Settings → Actions → General** di repository GitHub Anda, lalu pada bagian **Workflow permissions** pilih **Read and write permissions** (agar workflow bisa melakukan `git commit` dan `git push`).
3. Buka tab **Actions → Update Jadwal KRL Serpong**:
   - Workflow sudah aktif untuk berjalan otomatis setiap minggu (`cron: "0 17 * * 0"`, Senin 00:00 WIB).
   - Anda juga dapat menjalankannya kapan saja secara manual lewat tombol **Run workflow** (`workflow_dispatch`).

## Menjalankan Scraper Secara Lokal

```bash
pip install -r requirements.txt
python3 scraper.py --output data/jadwal_serpong.json
python3 scraper.py --validate-only --output data/jadwal_serpong.json
```

Jika `data/jadwal_serpong.json` diperbarui secara lokal, salin juga ke `android/app/src/main/assets/jadwal_serpong.json` sebelum membangun APK baru.

## Build Aplikasi Android

Buka folder `android/` di **Android Studio** atau jalankan lewat terminal:

```bash
cd android
./gradlew assembleDebug
```
