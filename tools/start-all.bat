@echo off
REM =====================================================================
REM  TDS 景区门票分销系统 —— 一键启动脚本 (Windows / PowerShell)
REM ---------------------------------------------------------------------
REM  启动顺序:
REM    1) 校验 Ollama 已运行且模型已拉取
REM    2) 构建前端 (npm run build) —— 确保 dist 最新, Maven 才会拷贝成功
REM    3) 后台启动 AI 微服务   (http://127.0.0.1:8000)
REM    4) 后台启动 Spring 后端  (http://127.0.0.1:8080)
REM
REM  前置条件:
REM    - 已安装 Node.js / npm   (构建前端)
REM    - 已安装 Maven            (启动后端)
REM    - 已安装并初始化 Ollama, 且已拉取 nomic-embed-text 与 qwen2.5:7b-instruct
REM      (首次请先运行 tools\pull-ollama-models.bat)
REM    - Python venv 位于 td-ai-service\.venv (Windows)
REM
REM  日志:  logs\ai-service.log  /  logs\backend.log
REM  访问:  http://127.0.0.1:8080/
REM  停止:  运行 tools\stop-all.bat
REM =====================================================================
SETLOCAL ENABLEDELAYEDEXPANSION
CD /D "%~dp0\.."

REM 创建日志目录 (各服务日志重定向到 logs/)
IF NOT EXIST logs MKDIR logs

REM ---------- 1. 校验 Ollama ----------
ECHO [1/4] 检查 Ollama ...
where ollama >nul 2>nul
IF ERRORLEVEL 1 (
    ECHO [错误] 未找到 ollama 命令, 请先安装 Ollama 并加入 PATH。
    EXIT /B 1
)

REM 检查 Ollama 是否在监听 11434
powershell -Command "try { (Invoke-WebRequest -Uri http://127.0.0.1:11434 -UseBasicParsing -TimeoutSec 2).StatusCode } catch { exit 1 }" >nul 2>nul
IF ERRORLEVEL 1 (
    ECHO [信息] Ollama 未运行, 正在后台启动 ollama serve ...
    start "" ollama serve
    timeout /t 6 >nul
)

REM 检查所需模型
ollama list | findstr /C:"nomic-embed-text" >nul 2>nul
IF ERRORLEVEL 1 (
    ECHO [错误] 缺少模型 nomic-embed-text, 请先运行 tools\pull-ollama-models.bat 拉取模型。
    EXIT /B 1
)
ollama list | findstr /C:"qwen2.5:7b-instruct" >nul 2>nul
IF ERRORLEVEL 1 (
    ECHO [错误] 缺少模型 qwen2.5:7b-instruct, 请先运行 tools\pull-ollama-models.bat 拉取模型。
    EXIT /B 1
)

REM ---------- 2. 构建前端 ----------
ECHO [2/4] 构建前端 (npm --prefix td-frontend run build) ...
call npm --prefix td-frontend run build
IF ERRORLEVEL 1 (
    ECHO [错误] 前端构建失败, 请检查 npm / node_modules 是否就绪。
    EXIT /B 1
)

REM ---------- 3. 后台启动 AI 服务 ----------
ECHO [3/4] 后台启动 AI 微服务 (http://127.0.0.1:8000) ...
start "" cmd /c "cd /d td-ai-service && .venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000 > ..\logs\ai-service.log 2>&1"

REM ---------- 4. 后台启动后端 ----------
ECHO [4/4] 后台启动后端 (http://127.0.0.1:8080) ...
start "" cmd /c "cd /d td-backend && mvn spring-boot:run -DskipTests > ..\logs\backend.log 2>&1"

ECHO.
ECHO ============================================================
ECHO   TDS 已启动
ECHO   前端 + 后端:  http://127.0.0.1:8080/
ECHO   AI 服务:      http://127.0.0.1:8000  (仅供后端内部调用)
ECHO   日志目录:     logs\
ECHO     - 后端:     logs\backend.log
ECHO     - AI 服务:  logs\ai-service.log
ECHO   停止服务:     运行 tools\stop-all.bat
ECHO ============================================================
ENDLOCAL
