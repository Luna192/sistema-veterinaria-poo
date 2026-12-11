@echo off
setlocal
cd /d "%~dp0"
call mvnw.cmd javafx:run
if errorlevel 1 (
    echo.
    echo No se pudo iniciar la aplicacion. Revisa el mensaje anterior.
    echo Se necesita un JDK completo 17 o superior y conexion en el primer inicio.
    pause
)
endlocal
