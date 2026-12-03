# Mikhmon Multi-User

Modifikasi Mikhmon v3 (MikroTik Hotspot Monitor) dengan:

- Halaman login dengan role **Admin** dan **User**.
- User hanya melihat router yang ditautkan kepadanya (boleh lebih dari satu).
- Admin mengelola user dan router (Tambah, Edit, Hapus) dari halaman **Users**.
- **Masa berlaku user**: Admin dapat mengatur tanggal kedaluwarsa akun untuk role User (kosongkan jika berlaku selamanya). Jika masa berlaku habis, user tetap bisa login namun hanya melihat peringatan untuk menghubungi Admin dan tidak dapat mengakses router.
- Ganti password oleh masing-masing user.
- Unggah logo dan editor template hanya sesuai hak akses (termasuk template voucher **QR-Code**).
- Tampilan mode **gelap, terang, dan otomatis**, dengan logo HotspotNOC dan latar jaringan.
- Status **Online/Offline** router di setiap kartu (dicek secara asinkron agar halaman daftar router tetap cepat).
- Log aktivitas web (`Log Web`) untuk memantau login dan perubahan data.

## Optimasi Performa

- `session_write_close()` pada endpoint AJAX (`aload.php`, `traffic.php`, `hotspotactive.php`) agar polling dashboard berjalan paralel tanpa saling mengunci session PHP.
- Pengecekan status router asinkron via `settings/router_status.php` dengan dukungan custom port.
- Tuning timeout/retry koneksi RouterOS API (`timeout 2s`, `attempts 2`, `delay 1s`) serta cache query laporan penjualan (`lib/mkcache.php`).
- Kompresi gzip ditangani langsung oleh Nginx (`nginx.conf`) dengan cache aset statis (`css`, `js`, `svg`, font, gambar).

## Instalasi (Docker)

```bash
docker compose up -d
```

Lalu buka `http://<ip-server>:8080`.

Pastikan `include/config.php` dan `include/users.json` tersedia di server. File data sensitif (`include/config.php`, `include/users.json`, `include/weblog.json`) **tidak disertakan** di repo karena berisi data rahasia. Buat `include/config.php` dari instalasi Mikhmon v3 yang sudah ada, dan `include/users.json` akan dibuat otomatis saat admin pertama kali login.

## Catatan keamanan

- Password user disimpan dalam bentuk hash (`password_hash`).
- `users.json` dan `config.php` diblokir dari akses web (lihat `nginx.conf`).
- Ganti password admin default setelah instalasi.

## Lisensi

Mikhmon dibuat oleh Laksamadi Guko (laksa19) dan dilisensikan di bawah GNU GPL v2.
