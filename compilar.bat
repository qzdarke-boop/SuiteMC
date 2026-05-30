@echo off
title PSDK - Compilador
color 0A

echo ============================================
echo           PSDK - Compilando...
echo ============================================
echo.

set "JAVA_HOME=D:\tools\jdk-21.0.11+10"
set "MVN=D:\tools\apache-maven-3.9.9\bin\mvn.cmd"

cd /d "D:\Downloads\psdk"

call "%MVN%" clean package -DskipTests

echo.
if %ERRORLEVEL% == 0 (
    echo ============================================
    echo        BUILD SUCESSO!
    echo        JAR: target\psdk-1.0.0.jar
    echo ============================================
) else (
    color 0C
    echo ============================================
    echo        ERRO NA COMPILACAO!
    echo        Verifique os erros acima.
    echo ============================================
)

echo.
pause
