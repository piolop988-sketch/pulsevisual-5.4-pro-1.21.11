@echo off
chcp 65001 >nul
echo [Pulse Visual 3.0 Pro] Компиляция мода для Minecraft 1.21.11 (Fabric)...
where gradle >nul 2>nul
if %errorlevel% neq 0 (
    echo Gradle не найден. Установите JDK 21 и Gradle 9.2+, либо соберите проект через GitHub Actions (.github/workflows/build.yml).
    pause
    exit /b 1
)
call gradle build --no-daemon
if %errorlevel% equ 0 (
    echo.
    echo Готово! Ваш .jar находится в папке build\libs\
) else (
    echo.
    echo Ошибка сборки. Проверьте вывод выше.
)
pause
