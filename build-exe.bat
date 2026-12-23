@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo [1/5] Mencari JDK...
set "JAVA_BIN="
where jpackage >nul 2>&1
if not errorlevel 1 (
  for /f "tokens=*" %%i in ('where jpackage') do set "JAVA_BIN=%%~dpi" & goto :found_jdk
)
for /d %%D in ("C:\Program Files\Java\jdk*") do (
  if exist "%%D\bin\jpackage.exe" (
    set "JAVA_BIN=%%D\bin\"
    goto :found_jdk
  )
)
if defined JAVA_HOME (
  if exist "%JAVA_HOME%\bin\jpackage.exe" (
    set "JAVA_BIN=%JAVA_HOME%\bin\"
    goto :found_jdk
  )
)

echo [!] jpackage tidak ditemukan. Pastikan JDK 17+ terpasang.
pause
exit /b 1

:found_jdk
echo Ditemukan: %JAVA_BIN%

set "FX_LIB=%~dp0javafx-sdk-24\lib"
if not exist "%FX_LIB%\javafx.web.jar" (
  echo [!] JavaFX SDK tidak ditemukan di javafx-sdk-24\lib
  echo     Jalankan download dulu atau taruh folder javafx-sdk-24 di samping build-exe.bat
  pause
  exit /b 1
)
echo JavaFX SDK: %FX_LIB%

echo [2/5] Kompilasi kode...
if not exist build\classes mkdir build\classes
if not exist build\input mkdir build\input

set "FX_CP=%FX_LIB%\javafx.base.jar;%FX_LIB%\javafx.controls.jar;%FX_LIB%\javafx.graphics.jar;%FX_LIB%\javafx.web.jar;%FX_LIB%\jdk.jsobject.jar"

"%JAVA_BIN%javac.exe" -encoding UTF-8 --module-path "%FX_LIB%" --add-modules javafx.web -d build\classes src\caribahasa\*.java
if errorlevel 1 goto :fail

echo [3/5] Membuat JAR...
"%JAVA_BIN%jar.exe" --create --file build\input\caribahasa.jar --main-class caribahasa.App -C build\classes .
if errorlevel 1 goto :fail

set "FX_BIN=%~dp0javafx-sdk-24\bin"

echo [4/5] Menyalin JavaFX JARs dan DLLs...
copy /y "%FX_LIB%\javafx.base.jar" build\input\ >nul
copy /y "%FX_LIB%\javafx.controls.jar" build\input\ >nul
copy /y "%FX_LIB%\javafx.graphics.jar" build\input\ >nul
copy /y "%FX_LIB%\javafx.web.jar" build\input\ >nul
copy /y "%FX_LIB%\javafx.media.jar" build\input\ >nul
copy /y "%FX_LIB%\javafx.fxml.jar" build\input\ >nul
copy /y "%FX_LIB%\jdk.jsobject.jar" build\input\ >nul
copy /y "%FX_BIN%\*.dll" build\input\ >nul

echo [5/5] Memaketkan EXE dengan jpackage...
if exist dist rmdir /s /q dist
"%JAVA_BIN%jpackage.exe" --type app-image --dest dist --name CariBahasa --input build\input --main-jar caribahasa.jar --main-class caribahasa.App --java-options "--module-path app --add-modules javafx.web" --java-options "--add-exports javafx.web/com.sun.webkit=ALL-UNNAMED"
if errorlevel 1 goto :fail

xcopy /e /i /y public dist\CariBahasa\public >nul
xcopy /e /i /y data dist\CariBahasa\data >nul

echo.
echo ========================================================
echo  Berhasil! App dibuat di: dist\CariBahasa\CariBahasa.exe
echo  Sekarang langsung buka sebagai window desktop!
echo ========================================================
pause
exit /b 0

:fail
echo.
echo [!] Gagal membuat package.
pause
exit /b 1
