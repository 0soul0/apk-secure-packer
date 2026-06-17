@echo off
cd /d "%~dp0"
chcp 65001 >nul
title Android Automated Packer v2.3

echo =======================================================
echo           Android Automated Packer v2.3
echo =======================================================

set "BASE_DIR=%~dp0"
set "ZIP_EXE=%BASE_DIR%build-tools\7-Zip\7z.exe"
set "APKSIGNER_PATH=%BASE_DIR%build-tools\33.0.1\apksigner.bat"

set "KEYSTORE_PATH=%BASE_DIR%keystore\dolphinviewer.jks"
set "KEY_ALIAS=live"
set "STORE_PASS=whoami"
set "KEY_PASS=whoami"

if exist temp rd /s /q temp
mkdir temp
if not exist output mkdir output

if not exist input\*.apk (
    echo [ERROR] No APK found in input folder!
    pause
    exit
)

for %%i in (input\*.apk) do (
    set "TARGET_APK=%%~nxi"
    set "TARGET_NAME=%%~ni"
)
echo [Step 1] Target APK detected: %TARGET_APK%

echo [Step 2] Compiling Java Core...
if exist bin rd /s /q bin
mkdir bin
javac -encoding UTF-8 -d bin src/PackerMainV2.java
if %errorlevel% neq 0 (
    echo [ERROR] Java compilation failed!
    pause
    exit
)

echo [Step 3] Extracting classes.dex from original APK...
"%ZIP_EXE%" e "input\%TARGET_APK%" -otemp classes.dex classes2.dex classes3.dex classes4.dex >nul

echo [Step 4] Packaging payload.zip...
cd temp
"%ZIP_EXE%" a payload.zip classes2.dex classes3.dex classes4.dex >nul
cd ..

echo [Step 5] Encrypting and Merging...
java -cp bin src.PackerMainV2
if %errorlevel% neq 0 (
    echo [ERROR] Encryption failed!
    pause
    exit
)

echo [Step 6] Repacking secured classes.dex into APK...
:: 1. 先把原 APK 複製到 temp 裡準備動手術
copy "input\%TARGET_APK%" "temp\app_working.apk" >nul

:: 2. 先把生成好的 classes_secured.dex 改名為標準的 classes.dex
rename "temp\classes_secured.dex" "classes.dex"

:: 3. 【核心修正】不使用 cd，直接從根目錄強行把 classes.dex 壓入並覆蓋 APK 內部檔案
::     -tzip 參數強制 7z 使用標準 ZIP 格式開啟 APK，徹底解決 [gzip] 誤判問題！
"%ZIP_EXE%" a -tzip "temp\app_working.apk" "temp\classes.dex" >nul

echo [Step 7] Signing APK with apksigner...
call "%APKSIGNER_PATH%" sign --ks "%KEYSTORE_PATH%" --ks-pass pass:%STORE_PASS% --ks-key-alias %KEY_ALIAS% --key-pass pass:%KEY_PASS% --out "output\%TARGET_NAME%_secured.apk" "temp\app_working.apk"

if %errorlevel% eq 0 (
    echo =======================================================
    echo [SUCCESS] Packing finished successfully!
    echo Output: output\%TARGET_NAME%_secured.apk
    echo =======================================================
) else (
    echo [ERROR] Apksigner failed! Check your keystore settings.
)

:: 額外保留臨時檔案改為不刪除，方便你萬一失敗可以檢查 temp
:: if exist temp rd /s /q temp
pause