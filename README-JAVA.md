# CariBahasa — Versi Java

Mesin pencari bahasa pemrograman dengan cuaca, berita, saham, dan notifikasi salah ketik.
Versi ini **backend-nya murni Java** (tanpa framework, tanpa dependensi, cukup JDK).

## Cara menjalankan

### Windows
1. Pastikan **JDK 17 atau lebih baru** terpasang — cek dengan `java -version`.
2. Ekstrak folder ini, lalu **klik dua kali `run.bat`**.
3. Buka browser ke **http://localhost:3001**

### Linux / macOS
```bash
chmod +x run.sh
./run.sh
```

### Manual
```bash
javac -encoding UTF-8 -d out src/caribahasa/*.java
java -cp out caribahasa.Server 3001
```
Ganti `3001` dengan port lain bila bentrok.

## Isi folder

| Folder / file | Isi |
|---|---|
| `src/caribahasa/` | Kode sumber Java (10 kelas) |
| `data/languages.json` | Dataset 51 bahasa pemrograman |
| `public/` | Antarmuka web (HTML + CSS + JS) |
| `out/` | Hasil kompilasi (dibuat otomatis) |
| `run.bat` / `run.sh` | Penjalan sekali klik |

## Kelas Java

| Kelas | Tugas |
|---|---|
| `Server.java` | Server HTTP (`com.sun.net.httpserver`) + routing API |
| `Languages.java` | Pencarian, skoring, dan deteksi typo |
| `Fuzzy.java` | Levenshtein–Damerau + bobot keyboard |
| `Weather.java` | Cuaca Open-Meteo |
| `News.java` | Berita Google News RSS + dev.to |
| `Stocks.java` | Saham Google Finance + Nasdaq |
| `Wiki.java` | Ringkasan Wikipedia |
| `Http.java` | HTTP client dengan timeout |
| `Cache.java` | Cache memori ber-TTL |
| `Json.java` | Parser & penulis JSON |

## Endpoint API

| Endpoint | Keterangan |
|---|---|
| `GET /api/health` | Status server |
| `GET /api/search?q=...` | Pencarian utama (kosong = semua 51 bahasa) |
| `GET /api/suggest?q=...` | Saran pelengkap otomatis |
| `GET /api/trending` | Bahasa terpopuler |
| `GET /api/language/:id` | Detail satu bahasa |
| `GET /api/weather?q=Jakarta` | Cuaca |
| `GET /api/news?q=teknologi` | Berita |
| `GET /api/stock?q=BBCA` | Saham |
| `GET /api/spellcheck?q=...` | Pengecekan ejaan |

Catatan: halaman depan butuh koneksi internet untuk cuaca/berita/saham.
Pencarian bahasa tetap berjalan offline karena datanya lokal.
