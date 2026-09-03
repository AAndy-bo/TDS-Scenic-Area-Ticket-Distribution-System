#!/usr/bin/env bash
# M1 权限框架验收脚本 (T01~T04)
# 依赖: 后端已在 http://localhost:8080 运行
# 说明: T02 锁定测试使用唯一用户名, 结束后物理清理(绕过逻辑删除), 避免污染库.
set -u
B="http://localhost:8080"
MYSQL="/c/ProgrammingEnvironment/MySQL_Server 8.0/bin/mysql"
pass=0; fail=0
ck(){ if [ "$1" = "$2" ]; then echo "  [PASS] $3"; pass=$((pass+1)); else echo "  [FAIL] $3 (got='$1' expect='$2')"; fail=$((fail+1)); fi; }
code_of(){ echo "$1" | sed -n 's/.*"code":\([0-9]*\).*/\1/p'; }
tok_of(){  echo "$1" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }

echo "==== T01 登录返回 token (admin/operator/channel01/channel02) ===="
login(){ curl -s -X POST "$B/api/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$1\",\"password\":\"$2\"}"; }
for u in "admin:admin123" "operator:op123456" "channel01:ch123456" "channel02:ch123456"; do
  name=${u%%:*}; pw=${u##*:}
  resp=$(login "$name" "$pw")
  c=$(code_of "$resp"); tk=$(tok_of "$resp")
  if [ -n "$tk" ]; then echo "  $name -> code=$c token.len=${#tk}"; ck "$c" "200" "T01 $name 登录200并返回token"; eval "${name}_TOKEN='$tk'";
  else echo "  $name -> code=$c (NO TOKEN)"; ck "$c" "200" "T01 $name 登录200(无token)"; fi
done

echo; echo "==== T01b /me 角色与渠道绑定 ===="
for name in admin operator channel01 channel02; do
  tk=$(eval echo "\$${name}_TOKEN")
  resp=$(curl -s "$B/api/auth/me" -H "Authorization: Bearer $tk")
  role=$(echo "$resp" | sed -n 's/.*"roleCode":"\([^"]*\)".*/\1/p')
  ch=$(echo "$resp" | sed -n 's/.*"channelId":\([0-9]*\).*/\1/p')
  echo "  $name -> role=$role channelId=$ch"
done

echo; echo "==== T03 CHANNEL 越权写操作 (产品新增 POST /api/product, 期望 403) ===="
# 注: M2 起产品读接口(/api/product/list 等)对渠道开放(选品需要), 故越权用例改为测写操作
c403=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$B/api/product" \
  -H "Authorization: Bearer $channel01_TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"越权尝试产品","spotId":1,"facePrice":100,"status":0}')
bdy=$(curl -s -X POST "$B/api/product" -H "Authorization: Bearer $channel01_TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"越权尝试产品","spotId":1,"facePrice":100,"status":0}')
bcode=$(code_of "$bdy")
echo "  channel01 POST /api/product -> HTTP=$c403 body.code=$bcode"
ck "$c403" "403" "T03 channel01 写产品 HTTP=403"
ck "$bcode" "1004" "T03 channel01 body.code=1004(FORBIDDEN)"
c200=$(curl -s -o /dev/null -w "%{http_code}" "$B/api/product/list" -H "Authorization: Bearer $channel01_TOKEN")
ck "$c200" "200" "T03 channel01 读产品 HTTP=200 (M2 起开放, 选品需要)"
h200=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$B/api/product" \
  -H "Authorization: Bearer $admin_TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"控制组产品","spotId":1,"facePrice":100,"status":0}')
ck "$h200" "200" "T03 admin 写产品 HTTP=200 (对照组)"

echo; echo "==== T04 渠道数据隔离 (order 按 channel_id 强制过滤) ===="
o1=$(curl -s "$B/api/order/page?page=1&size=10" -H "Authorization: Bearer $channel01_TOKEN")
o2=$(curl -s "$B/api/order/page?page=1&size=10" -H "Authorization: Bearer $channel02_TOKEN")
t1=$(echo "$o1" | sed -n 's/.*"total":\([0-9]*\).*/\1/p')
t2=$(echo "$o2" | sed -n 's/.*"total":\([0-9]*\).*/\1/p')
echo "  channel01 order total=$t1 ; channel02 order total=$t2"
ck "$t1" "3" "T04 channel01 可见 3 单(1/2/5, channel_id=1)"
ck "$t2" "2" "T04 channel02 可见 2 单(3/4, channel_id=2)"
ch1=$(echo "$o1" | grep -o '"channelId":[0-9]*' | sort -u | tr '\n' ' ')
ch2=$(echo "$o2" | grep -o '"channelId":[0-9]*' | sort -u | tr '\n' ' ')
echo "  channel01 返回的订单 channelId 集合=[$ch1] ; channel02=[$ch2]"
ck "$ch1" '"channelId":1 ' "T04 channel01 仅见 channel_id=1"
ck "$ch2" '"channelId":2 ' "T04 channel02 仅见 channel_id=2"

echo; echo "==== T02 登录锁定 (连续失败>=5 次锁定) ===="
LT="locktest_$$"   # 唯一用户名, 避免与历史测试残留冲突
crt=$(curl -s -X POST "$B/api/user" -H "Authorization: Bearer $admin_TOKEN" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$LT\",\"realName\":\"锁测用户\",\"roleCode\":\"CHANNEL\",\"channelId\":1,\"password\":\"lock123456\"}")
echo "  创建 $LT -> code=$(code_of "$crt")"
ck "$(code_of "$crt")" "200" "T02 创建测试用户"
for i in 1 2 3 4 5; do
  r=$(curl -s -X POST "$B/api/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$LT\",\"password\":\"WRONG_PW\"}")
  c=$(code_of "$r"); echo "  第 $i 次错误密码 -> code=$c"
  if [ "$i" = "5" ]; then ck "$c" "1002" "T02 第5次失败返回 ACCOUNT_LOCKED(1002)"; else ck "$c" "1001" "T02 第$i次失败返回 PASSWORD_ERROR(1001)"; fi
done
r=$(curl -s -X POST "$B/api/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$LT\",\"password\":\"lock123456\"}")
echo "  锁定后正确密码 -> code=$(code_of "$r")"; ck "$(code_of "$r")" "1002" "T02 锁定后即使密码正确也 1002"

echo; echo "==== T02 cleanup 物理清理测试用户 $LT ===="
uid=$(curl -s "$B/api/user/page?keyword=$LT" -H "Authorization: Bearer $admin_TOKEN" \
  | sed -n "s/.*\"id\"[[:space:]]*:[[:space:]]*\([0-9]*\)[[:space:]]*,[[:space:]]*\"username\"[[:space:]]*:[[:space:]]*\"$LT\".*/\1/p")
if [ -n "$uid" ]; then
  del=$(curl -s -X DELETE "$B/api/user/$uid" -H "Authorization: Bearer $admin_TOKEN")
  echo "  delete $LT(id=$uid) -> code=$(code_of "$del")"
fi
# 逻辑删除会留物理行 + 登录日志, 这里直接物理清理, 保持库干净
"$MYSQL" -uroot -p123456 ticket_distribution -e "DELETE FROM sys_login_log WHERE username='$LT'; DELETE FROM sys_user WHERE username='$LT';" 2>/dev/null \
  && echo "  mysql 物理清理 $LT 日志与用户行 OK" || echo "  [WARN] mysql 物理清理失败(不影响验收)"

echo; echo "=========================================="
echo "M1 验收结果: PASS=$pass  FAIL=$fail"
[ "$fail" = "0" ] && echo ">> 全部通过 ✅" || echo ">> 存在失败 ❌"
exit $fail
