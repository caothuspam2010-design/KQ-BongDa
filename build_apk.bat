@echo off
chcp 65001 >nul
echo ========================================================
echo    BIEN DICH APK RELEASE KQ BONG DA PRO (v1.8.0 OTA)
echo ========================================================
call gradlew.bat testDebugUnitTest assembleRelease
if %ERRORLEVEL% EQU 0 (
    if exist "app\build\outputs\apk\release\app-release.apk" (
        copy /Y "app\build\outputs\apk\release\app-release.apk" "KQ_BongDa_v1.8.0.apk" >nul
        echo.
        echo ========================================================
        echo   BUILD THANH CONG! File APK da ky so nam tai:
        echo   %~dp0KQ_BongDa_v1.8.0.apk
        echo ========================================================
    ) else (
        echo [CANH BAO] Khong tim thay app-release.apk (kiem tra keystore.properties).
    )
) else (
    echo.
    echo [LOI] Khong the build APK. Vui long kiem tra lai.
)
pause
