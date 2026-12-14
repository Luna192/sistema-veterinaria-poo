@echo off
setlocal
cd /d "%~dp0"
echo AVISO: el modo demostracion recrea la base de datos y reemplaza sus datos al iniciar.
call mvnw.cmd javafx:run -Dmodo=demo
if errorlevel 1 (
    echo.
    echo No se pudo iniciar la aplicacion. Revisa el mensaje anterior.
    echo Se necesita un JDK completo 17 o superior y conexion en el primer inicio.
    pause
)
endlocal
