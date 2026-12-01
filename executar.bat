@echo off
rem Compila e executa (Windows). Uso: executar.bat benchmark the --amostras 5 --janela
cd /d "%~dp0"
java Compile.java || exit /b 1
java -Xmx2g -cp "out;lib\jocl-2_0_4.jar" Main %*
