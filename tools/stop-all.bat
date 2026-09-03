@echo off
REM =====================================================================
REM  TDS 景区门票分销系统 —— 停止脚本 (Windows)
REM  按监听端口杀进程: 8080(后端) / 8000(AI 微服务) / 11434(Ollama)
REM =====================================================================
SETLOCAL
ECHO 停止 TDS 服务 (端口 8080 / 8000 / 11434) ...
FOR %%P IN (8080 8000 11434) DO (
    FOR /F "tokens=5" %%A IN ('netstat -ano 2^>nul ^| findstr :%%P ^| findstr LISTENING') DO (
        ECHO   杀死 PID %%A (端口 %%P)
        TASKKILL /PID %%A /F >nul 2>nul
    )
)
ECHO 完成。
ENDLOCAL
