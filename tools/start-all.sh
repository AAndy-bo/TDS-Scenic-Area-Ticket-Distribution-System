#!/usr/bin/env bash
# =====================================================================
#  TDS 景区门票分销系统 —— 一键启动脚本 (Linux / macOS)
# ---------------------------------------------------------------------
#  启动顺序与 Windows 版一致:
#    1) 校验 Ollama 已运行且模型已拉取
#    2) 构建前端 (npm run build)
#    3) 后台启动 AI 微服务   (http://127.0.0.1:8000)
#    4) 后台启动 Spring 后端  (http://127.0.0.1:8080)
#
#  前置条件: Node.js/npm, Maven, Ollama(含 nomic-embed-text / qwen2.5:7b-instruct),
#           td-ai-service/.venv (Python venv)
#  日志:  logs/ai-service.log  /  logs/backend.log
#  访问:  http://127.0.0.1:8080/
#  停止:  运行 tools/stop-all.sh
# =====================================================================
set -e
cd "$(dirname "$0")/.."
mkdir -p logs

# ---------- 1. 校验 Ollama ----------
echo "[1/4] 检查 Ollama ..."
if ! command -v ollama >/dev/null 2>&1; then
  echo "[错误] 未找到 ollama, 请先安装 Ollama。"; exit 1
fi
if ! pgrep -f "ollama serve" >/dev/null 2>&1; then
  if ! curl -s -o /dev/null -m 2 http://127.0.0.1:11434; then
    echo "[信息] 启动 ollama serve ..."
    nohup ollama serve > logs/ollama.log 2>&1 &
    sleep 5
  fi
fi
if ! ollama list 2>/dev/null | grep -q "nomic-embed-text"; then
  echo "[错误] 缺少模型 nomic-embed-text, 请先运行 ollama pull nomic-embed-text。"; exit 1
fi
if ! ollama list 2>/dev/null | grep -q "qwen2.5:7b-instruct"; then
  echo "[错误] 缺少模型 qwen2.5:7b-instruct, 请先运行 ollama pull qwen2.5:7b-instruct。"; exit 1
fi

# ---------- 2. 构建前端 ----------
echo "[2/4] 构建前端 (npm run build) ..."
npm --prefix td-frontend run build

# ---------- 3. 后台启动 AI 服务 ----------
echo "[3/4] 后台启动 AI 微服务 (http://127.0.0.1:8000) ..."
cd td-ai-service
# shellcheck disable=SC1091
source .venv/bin/activate 2>/dev/null || true
nohup python -m uvicorn app.main:app --host 127.0.0.1 --port 8000 > ../logs/ai-service.log 2>&1 &
cd ..

# ---------- 4. 后台启动后端 ----------
echo "[4/4] 后台启动后端 (http://127.0.0.1:8080) ..."
cd td-backend
nohup mvn spring-boot:run -DskipTests > ../logs/backend.log 2>&1 &
cd ..

echo ""
echo "============================================"
echo "  TDS 已启动"
echo "  访问:     http://127.0.0.1:8080/"
echo "  日志:     logs/"
echo "  停止:     tools/stop-all.sh"
echo "============================================"
