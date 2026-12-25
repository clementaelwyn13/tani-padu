# Tani Padu

Aplikasi Android yang mempertemukan kelompok tani (Gapoktan) dengan UMKM pangan di Kabupaten Tangerang. Petani memasang hasil panen, pembeli mengajukan minat, lalu barang diantar oleh Mitra Logistik. Setiap tawaran dibandingkan dengan harga acuan hari itu.

Proyek kelompok untuk mata kuliah IF570 Lab Mobile Application Programming, Universitas Multimedia Nusantara.

## Fitur

- **Penjual:** pasang panen dengan foto, terima atau tolak tawaran, dan pantau penjualan.
- **Pembeli:** cari komoditas di Pasar, ajukan minat, lihat ongkir, dan lacak pesanan.
- **Mitra Logistik:** daftar pengiriman, urutan rute, dan foto bukti antar.
- **Admin:** verifikasi akun, penanganan kendala, dan analitik harga.
- Harga harian dari PIHPS Bank Indonesia, Panel Harga Badan Pangan Nasional, dan Info Pangan Jakarta.
- Prediksi harga 7 dan 30 hari dengan metode Holt atau regresi linear, dipilih dari galat yang lebih kecil.
- Data tetap bisa dibuka saat offline. Perubahan masuk antrean dan dikirim setelah koneksi kembali.

## Teknologi

Kotlin, Jetpack Compose, Material 3, Navigation Compose, Room, DataStore, WorkManager, Ktor, Coil, CameraX, osmdroid, dan Supabase (Auth, Postgrest, Storage, Realtime).

## Menjalankan aplikasi

1. Buka folder ini di Android Studio dan tunggu sinkronisasi Gradle.
2. Pilih perangkat atau emulator Android 8.1 (API 27) ke atas.
3. Tekan Run.

Tanpa pengaturan tambahan, aplikasi berjalan dengan data contoh yang disimpan di perangkat. Akun contoh:

| Peran | Email |
|---|---|
| Penjual | hendra@example.com |
| Pembeli | ratna@example.com |
| Mitra Logistik | anto@example.com |

Kata sandinya `demo12345`. Akun ini hanya berlaku untuk data contoh di perangkat.

## Memakai Supabase

1. Buat project Supabase, lalu jalankan `schema.sql`, `schema-uas.sql`, dan `schema-ulasan.sql` dari folder `supabase` secara berurutan di SQL Editor.
2. Isi `local.properties` dengan nilai dari project tersebut. File ini tidak ikut ke Git.

```properties
SUPABASE_URL=
SUPABASE_KEY=
MAPS_API_KEY=
```

`MAPS_API_KEY` boleh kosong. Peta akan memakai OpenStreetMap.

## Pengerjaan

Dikerjakan oleh tim berisi 4 orang. Bagian saya: login, pendaftaran, profil, dan seluruh bagian Penjual.
