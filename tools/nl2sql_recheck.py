"""M5 最终复验：重跑 20 条 NL2SQL 评测题，统计通过率。

判定：后端 /api/ai/query 返回 valid==true 且 rowCount>0 视为通过。
"""
import json
import urllib.request
import urllib.error

BASE = "http://localhost:8080"
EVAL = r"C:\Data\003\tms\tds\docs\ai_eval\nl2sql_eval.json"


def post(url, payload, token=None, headers_extra=None):
    data = json.dumps(payload).encode("utf-8")
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    if headers_extra:
        headers.update(headers_extra)
    req = urllib.request.Request(url, data=data, headers=headers, method="POST")
    with urllib.request.urlopen(req, timeout=90) as r:
        return json.loads(r.read().decode("utf-8"))


def main():
    # 登录 admin
    login = post(BASE + "/api/auth/login",
                 {"username": "admin", "password": "admin123"})
    token = login.get("data", {}).get("token")
    if not token:
        print("LOGIN FAIL:", login)
        return
    with open(EVAL, encoding="utf-8") as f:
        cases = json.load(f)
    qs = [c["q"] if isinstance(c, dict) else c for c in cases]
    total = len(qs)
    passed = 0
    fails = []
    for i, q in enumerate(qs, 1):
        try:
            resp = post(BASE + "/api/ai/query", {"question": q}, token=token)
            d = resp.get("data", resp)
            valid = d.get("valid") is True
            rows = d.get("rows") or []
            ok = valid and len(rows) > 0
        except Exception as e:  # noqa
            ok = False
            d = {"errorMsg": str(e)}
        if ok:
            passed += 1
        else:
            fails.append((i, q, d.get("sql", ""), d.get("errorMsg", "")))
    print(f"NL2SQL 重跑: {passed}/{total} 通过")
    if fails:
        print("--- 未通过 ---")
        for i, q, sql, err in fails:
            print(f"#{i} {q}\n   sql={sql}\n   err={err}")


if __name__ == "__main__":
    main()
