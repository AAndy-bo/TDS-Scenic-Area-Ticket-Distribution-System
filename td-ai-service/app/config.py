"""TDS AI 微服务配置(环境变量可覆盖)"""
import os

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# Ollama
OLLAMA_BASE_URL = os.getenv("OLLAMA_BASE_URL", "http://localhost:11434")
LLM_MODEL = os.getenv("TDS_LLM_MODEL", "qwen2.5:7b-instruct")
EMBED_MODEL = os.getenv("TDS_EMBED_MODEL", "nomic-embed-text")

# MySQL 只读账号(NL2SQL 用)
MYSQL_HOST = os.getenv("TDS_MYSQL_HOST", "localhost")
MYSQL_PORT = int(os.getenv("TDS_MYSQL_PORT", "3306"))
MYSQL_USER = os.getenv("TDS_MYSQL_USER", "tds_ro")
MYSQL_PASSWORD = os.getenv("TDS_MYSQL_PASSWORD", "tds_ro_2026")
MYSQL_DB = "ticket_distribution"

# 服务间鉴权
INTERNAL_TOKEN = os.getenv("TDS_INTERNAL_TOKEN", "tds-internal-dev-token")

# NL2SQL
SQL_TIMEOUT_MS = int(os.getenv("TDS_SQL_TIMEOUT_MS", "5000"))
MAX_ROWS = int(os.getenv("TDS_MAX_ROWS", "200"))

# RAG
RAG_TOP_K = int(os.getenv("TDS_RAG_TOP_K", "4"))
RAG_SCORE_THRESHOLD = float(os.getenv("TDS_RAG_SCORE_THRESHOLD", "0.4"))
RAG_CHUNK_SIZE = int(os.getenv("TDS_RAG_CHUNK_SIZE", "500"))
RAG_CHUNK_OVERLAP = int(os.getenv("TDS_RAG_CHUNK_OVERLAP", "50"))

# 向量库持久化目录(ChromaDB PersistentClient)
CHROMA_DIR = os.getenv("TDS_CHROMA_DIR", os.path.join(BASE_DIR, "data", "chroma"))
CHROMA_COLLECTION = os.getenv("TDS_CHROMA_COLLECTION", "ticket_policy")

# 文档上传根目录(与 td-backend 的 tds.upload.dir 指向同一处)
UPLOAD_DIR = os.getenv("TDS_UPLOAD_DIR", os.path.join(os.path.dirname(BASE_DIR), "td-backend", "uploads"))
ALLOWED_EXT = {".pdf", ".docx", ".txt"}

# 景区名(客服话术用, 留空则按"本景区"兜底)
SPOT_NAME = os.getenv("TDS_SPOT_NAME", "")

# LLM 生成参数
LLM_TEMPERATURE = float(os.getenv("TDS_LLM_TEMPERATURE", "0.3"))
RAG_ANSWER_MAX_CHARS = int(os.getenv("TDS_RAG_ANSWER_MAX_CHARS", "600"))
