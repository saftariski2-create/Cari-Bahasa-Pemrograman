@echo off
chcp 65001 >nul
title CariBahasa - Server Java
cd /d "%~dp0"

echo.
echo  ============================================
echo   CariBahasa - Mesin Pencari Bahasa (Java)
echo  ============================================
echo.

java -version >nul 2>&1
if errorlevel 1 (
  echo  [!] Java belum terpasang / tidak ada di PATH.
  echo      Unduh JDK di https://www.oracle.com/java/technologies/downloads/
  pause
  exit /b 1
)

if not exist out mkdir out

set "FX_LIB=%~dp0javafx-sdk-24\lib"
if not exist "%FX_LIB%\javafx.web.jar" (
  echo  [!] JavaFX SDK tidak ditemukan di javafx-sdk-24\lib
  pause
  exit /b 1
)

echo  [1/2] Menyusun kode Java...
javac -encoding UTF-8 --module-path "%FX_LIB%" --add-modules javafx.web -d out src\caribahasa\*.java
if errorlevel 1 (
  echo.
  echo  [!] Gagal menyusun. Periksa pesan error di atas.
  pause
  exit /b 1
)

echo  [2/2] Menjalankan aplikasi desktop...
echo.
java --module-path "%FX_LIB%" --add-modules javafx.web --add-exports javafx.web/com.sun.webkit=ALL-UNNAMED --enable-native-access=javafx.graphics,javafx.web -cp out caribahasa.App
pause
