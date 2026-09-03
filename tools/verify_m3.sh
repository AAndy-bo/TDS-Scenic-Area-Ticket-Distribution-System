#!/usr/bin/env bash
# M3 订单-票码-结算闭环验收脚本 (T11~T18)
# 依赖: 后端已在 http://localhost:8080 运行
# 隔离: 全程使用独立测试渠道, 结束物理清理, 不污染种子数据.
set -u
B="http://localhost:8080"
MYSQL="/c/ProgrammingEnvironment/MySQL_Server 8.0/bin/mysql"
DB="ticket_distribution"
pass=0; fail=0
ck(){ if [ "$1" = "$2" ]; then echo "  [PASS] $3"; pass=$((pass+1)); else echo "  [FAIL] $3 (got='$1' expect='$2')"; fail=$((fail+1)); fi; }
code_of(){ echo "$1" | sed -n 's/.*"code":\([0-9]*\).*/\1/p'; }
id_of(){ sed -n 's/.*"data":\([0-9]*\).*/\1/p'; }
tok_of(){ sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }

# ---- 登录 admin/operator ----
ADMIN=$(curl -s -X POST "$B/api/auth/login" -H 'Content-Type: application/json' -d '{"username":"admin","password":"admin123"}' | tok_of)
OPER=$(curl -s -X POST "$B/api/auth/login" -H 'Content-Type: application/json' -d '{"username":"operator","password":"op123456"}' | tok_of)
AUTH_A="Authorization: Bearer $ADMIN"
AUTH_O="Authorization: Bearer $OPER"

# ===== 准备隔离数据: 测试景区/产品/渠道/价/库存计划 =====
UNIQ="M3_$$"
curl -s -X POST "$B/api/spot" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d "{\"spotName\":\"$UNIQ 景区\",\"province\":\"广东\",\"city\":\"广州\",\"status\":1}" >/dev/null
SPOT=$(curl -s "$B/api/spot/page?keyword=$UNIQ&page=1&size=10" -H "$AUTH_A" | grep -o '"id":[0-9]*' | head -1 | sed 's/[^0-9]//g')
echo "测试景区 id=$SPOT"
curl -s -X POST "$B/api/product" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d "{\"spotId\":$SPOT,\"productName\":\"$UNIQ 成人票\",\"productType\":1,\"facePrice\":100,\"validDays\":1,\"status\":0}" >/dev/null
PROD=$(curl -s "$B/api/product/page?keyword=$UNIQ&page=1&size=10" -H "$AUTH_A" | grep -o '"id":[0-9]*' | head -1 | sed 's/[^0-9]//g')
echo "测试产品 id=$PROD"
START=$(date +%Y-%m-%d); END=$(date -d "+30 days" +%Y-%m-%d)
curl -s -X POST "$B/api/stock/plan" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d "{\"productId\":$PROD,\"startDate\":\"$START\",\"endDate\":\"$END\",\"dailyQty\":20}" >/dev/null
curl -s -X PUT "$B/api/product/$PROD/status" -H "$AUTH_A" -d 'status=1' >/dev/null
# 测试渠道
PHONE="13912345678"
curl -s -X POST "$B/api/channel" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d "{\"channelName\":\"$UNIQ 渠道\",\"contactName\":\"测\",\"contactPhone\":\"$PHONE\",\"settleType\":1}" >/dev/null
CHID=$(curl -s "$B/api/channel/page?keyword=$UNIQ&page=1&size=10" -H "$AUTH_A" | grep -o '"id":[0-9]*' | head -1 | sed 's/[^0-9]//g')
echo "测试渠道 id=$CHID"
curl -s -X PUT "$B/api/channel/$CHID/audit" -H "$AUTH_A" -H 'Content-Type: application/json' -d '{"approved":true}' >/dev/null
CHTOK=$(curl -s -X POST "$B/api/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"ch$CHID\",\"password\":\"345678\"}" | tok_of)
echo "测试渠道账号 ch$CHID 登录 code=$([ -n "$CHTOK" ] && echo ok || echo FAIL)"
AUTH_C="Authorization: Bearer $CHTOK"
# 渠道价(覆盖今天~+60天, 单价 50 <= 票面价100)
PSTART=$(date +%Y-%m-%d); PEND=$(date -d "+60 days" +%Y-%m-%d)
curl -s -X POST "$B/api/price" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d "{\"productId\":$PROD,\"channelId\":$CHID,\"price\":50,\"startDate\":\"$PSTART\",\"endDate\":\"$PEND\",\"status\":1}" >/dev/null

TD_TOM=$(date -d "+1 day" +%Y-%m-%d)
TD_TODAY=$(date +%Y-%m-%d)
TD_FUT=$(date -d "+10 days" +%Y-%m-%d)
YD=$(date -d "-1 day" +%Y-%m-%d)

mk_order(){ # $1=travelDate $2=qty -> 返回 order id
  local raw; raw=$(curl -s -X POST "$B/api/order/create" -H "$AUTH_C" -H 'Content-Type: application/json' \
    -d "{\"items\":[{\"productId\":$PROD,\"travelDate\":\"$1\",\"quantity\":$2}]}")
  echo "  [debug create] $raw" >&2
  echo "$raw" | id_of
}
pay_order(){ curl -s -X POST "$B/api/order/$1/pay" -H "$AUTH_C"; }

echo; echo "==== T11 重复支付幂等(仅一条流水/一套票码) ===="
O11=$(mk_order "$TD_TOM" 2)
echo "  下单 id=$O11"
P1=$(pay_order "$O11"); C1=$(code_of "$P1")
echo "  首次支付 code=$C1"
P2=$(pay_order "$O11"); C2=$(code_of "$P2")
echo "  再次支付 code=$C2 (幂等期望200, 不报错)"
ck "$C1" "200" "T11 首次支付成功"
ck "$C2" "200" "T11 重复支付仍成功(幂等)"
# 票码数应=2 且支付流水仅1条
DET=$(curl -s "$B/api/order/$O11" -H "$AUTH_C")
TCNT=$(echo "$DET" | grep -o '"ticketCode"' | wc -l | tr -d ' ')
PCNT=$(echo "$DET" | grep -o '"bizType":1' | wc -l | tr -d ' ')
echo "  票码数=$TCNT 支付流水数=$PCNT"
ck "$TCNT" "2" "T11 票码恰2张"
ck "$PCNT" "1" "T11 支付流水仅1条(无重复扣减/出票)"

echo; echo "==== T12 核销未到游玩日期的票 -> 3103 ===="
O12=$(mk_order "$TD_FUT" 1)
CODE12=$(pay_order "$O12" | sed -n 's/.*"\([0-9]\{22\}\)".*/\1/p' | head -1)
echo "  票码=$CODE12"
V12=$(curl -s -X POST "$B/api/ticket/verify" -H "$AUTH_O" -H 'Content-Type: application/json' -d "{\"ticketCode\":\"$CODE12\"}")
echo "  核销 code=$(code_of "$V12")"
ck "$(code_of "$V12")" "3103" "T12 未到有效日核销被拒(3103)"

echo; echo "==== T13 重复核销同一票 -> 3102(返回原核销时间) ===="
O13=$(mk_order "$TD_TODAY" 1)
CODE13=$(pay_order "$O13" | sed -n 's/.*"\([0-9]\{22\}\)".*/\1/p' | head -1)
echo "  T13 票码=$CODE13 (长度=${#CODE13})"
V13a=$(curl -s -X POST "$B/api/ticket/verify" -H "$AUTH_O" -H 'Content-Type: application/json' -d "{\"ticketCode\":\"$CODE13\"}")
echo "  首次核销 code=$(code_of "$V13a")"
V13b=$(curl -s -X POST "$B/api/ticket/verify" -H "$AUTH_O" -H 'Content-Type: application/json' -d "{\"ticketCode\":\"$CODE13\"}")
echo "  重复核销 code=$(code_of "$V13b")"
ck "$(code_of "$V13a")" "200" "T13 首次核销成功"
ck "$(code_of "$V13b")" "3102" "T13 重复核销被拒(3102)"

echo; echo "==== T14 已核销票申请退款 -> 3006 ===="
O14=$(mk_order "$TD_TODAY" 1)
CODE14=$(pay_order "$O14" | sed -n 's/.*"\([0-9]\{22\}\)".*/\1/p' | head -1)
curl -s -X POST "$B/api/ticket/verify" -H "$AUTH_O" -H 'Content-Type: application/json' -d "{\"ticketCode\":\"$CODE14\"}" >/dev/null
R14=$(curl -s -X POST "$B/api/order/$O14/refund" -H "$AUTH_C" -H 'Content-Type: application/json' -d '{"reason":"想退"}')
echo "  已核销票退款 code=$(code_of "$R14")"
ck "$(code_of "$R14")" "3006" "T14 已核销票退款被拒(REFUND_NOT_ALLOWED)"

echo; echo "==== T15 退款审核通过 -> 票码作废+释放库存+退款明细 ===="
O15=$(mk_order "$TD_TOM" 2)
pay_order "$O15" >/dev/null
# 申请退款(未核销)
R15a=$(curl -s -X POST "$B/api/order/$O15/refund" -H "$AUTH_C" -H 'Content-Type: application/json' -d '{"reason":"申请"}')
echo "  申请退款 code=$(code_of "$R15a")"
R15b=$(curl -s -X PUT "$B/api/order/$O15/refund/audit" -H "$AUTH_O" -H 'Content-Type: application/json' -d '{"approved":true,"reason":"同意"}')
echo "  审核通过 code=$(code_of "$R15b")"
ck "$(code_of "$R15a")" "200" "T15 申请退款成功"
ck "$(code_of "$R15b")" "200" "T15 审核通过成功"
# 校验: 订单状态=6(已退款), 票码全作废, 退款流水(bizType=2)存在
# 注意: 从 "order" 对象内取 status, 避免被票码/明细的 status 干扰
DET15=$(curl -s "$B/api/order/$O15" -H "$AUTH_C")
ST15=$(echo "$DET15" | sed -n 's/.*"order":{[^}]*"status":\([0-9]*\).*/\1/p' | head -1)
VOID=$(echo "$DET15" | grep -o '"status":2' | wc -l | tr -d ' ')
REFLOW=$(echo "$DET15" | grep -o '"bizType":2' | wc -l | tr -d ' ')
echo "  订单状态=$ST15 作废票码数=$VOID 退款流水数=$REFLOW"
ck "$ST15" "6" "T15 订单状态=已退款(6)"
ck "$VOID" "2" "T15 2张票码全部作废"
ck "$REFLOW" "1" "T15 产生1条退款流水"

echo; echo "==== T16 结算任务同日重复执行 -> 幂等(仅1张) ===="
# 构造一张昨日支付的订单
O16=$(mk_order "$TD_TOM" 3)
pay_order "$O16" >/dev/null
"$MYSQL" -uroot -p123456 "$DB" -e "UPDATE distribution_order SET pay_time='${YD} 23:00:00', create_time='${YD} 23:00:00' WHERE id=$O16;" 2>/dev/null
S1=$(curl -s -X POST "$B/api/dev/settle" -H "$AUTH_A")
S2=$(curl -s -X POST "$B/api/dev/settle" -H "$AUTH_A")
echo "  两次触发结算 code=$(code_of "$S1")/$(code_of "$S2")"
BILLS=$(curl -s "$B/api/settle/bill/page?channelId=$CHID&page=1&size=10" -H "$AUTH_A" | sed -n 's/.*"total":\([0-9]*\).*/\1/p' | head -1)
echo "  测试渠道结算单总数=$BILLS"
ck "$BILLS" "1" "T16 重复执行后仍仅1张结算单(幂等)"

echo; echo "==== T18 回款超额 -> 拒绝(4002) ===="
# 必须在 T17 结清前执行: 对未结清结算单超额回款 -> SETTLE_OVERPAID(4002)
# (若单据已结清, 会先命中状态校验返回 4001, 验证不到超额分支)
BDET2=$(curl -s "$B/api/settle/bill/page?channelId=$CHID&page=1&size=10" -H "$AUTH_A")
BID2=$(echo "$BDET2" | grep -o '"id":[0-9]*' | head -1 | sed 's/[^0-9]//g')
PAYABLE2=$(echo "$BDET2" | grep -o '"payableAmount":[0-9.]*' | head -1 | sed 's/[^0-9.]//g')
BST_PRE=$(curl -s "$B/api/settle/bill/$BID2" -H "$AUTH_A" | sed -n 's/.*"status":\([0-9]*\).*/\1/p' | head -1)
echo "  T18 结算单 id=$BID2 应结=$PAYABLE2 回款前状态=$BST_PRE"
PAY2=$(curl -s -X POST "$B/api/settle/payment" -H "$AUTH_O" -H 'Content-Type: application/json' \
  -d "{\"billId\":$BID2,\"amount\":999999,\"payWay\":2,\"payNo\":\"BAD${UNIQ}\"}")
echo "  超额回款 code=$(code_of "$PAY2")"
ck "$(code_of "$PAY2")" "4002" "T18 回款超额被拒(SETTLE_OVERPAID)"

echo; echo "==== T17 回款累计=应结 -> 自动结清(3) ===="
BDET=$(curl -s "$B/api/settle/bill/page?channelId=$CHID&page=1&size=10" -H "$AUTH_A")
BID=$(echo "$BDET" | grep -o '"id":[0-9]*' | head -1 | sed 's/[^0-9]//g')
PAYABLE=$(echo "$BDET" | grep -o '"payableAmount":[0-9.]*' | head -1 | sed 's/[^0-9.]//g')
echo "  结算单 id=$BID 应结=$PAYABLE"
# 回款=应结
PY=$(curl -s -X POST "$B/api/settle/payment" -H "$AUTH_O" -H 'Content-Type: application/json' \
  -d "{\"billId\":$BID,\"amount\":$PAYABLE,\"payWay\":2,\"payNo\":\"PY${UNIQ}\"}")
echo "  回款(=应结) code=$(code_of "$PY")"
BST=$(curl -s "$B/api/settle/bill/$BID" -H "$AUTH_A" | sed -n 's/.*"status":\([0-9]*\).*/\1/p' | head -1)
echo "  回款后结算单状态=$BST"
ck "$(code_of "$PY")" "200" "T17 回款成功"
ck "$BST" "3" "T17 累计=应结 -> 状态已结清(3)"

echo; echo "==== 清理测试数据(物理) ===="
"$MYSQL" -uroot -p123456 "$DB" 2>/dev/null <<SQL
DELETE FROM ticket_code WHERE order_id IN (SELECT id FROM distribution_order WHERE channel_id=$CHID);
DELETE FROM payment_record WHERE channel_id=$CHID;
DELETE FROM order_item WHERE order_id IN (SELECT id FROM distribution_order WHERE channel_id=$CHID);
DELETE FROM distribution_order WHERE channel_id=$CHID;
DELETE FROM settlement_detail WHERE bill_id IN (SELECT id FROM settlement_bill WHERE channel_id=$CHID);
DELETE FROM settlement_bill WHERE channel_id=$CHID;
DELETE FROM product_channel_price WHERE product_id=$PROD;
DELETE FROM ticket_stock WHERE product_id=$PROD;
DELETE FROM stock_sync_log WHERE product_id=$PROD;
DELETE FROM ticket_product WHERE id=$PROD;
DELETE FROM scenic_spot WHERE id=$SPOT;
DELETE FROM sys_login_log WHERE username='ch$CHID';
DELETE FROM sys_user WHERE username='ch$CHID';
DELETE FROM channel WHERE id=$CHID;
SQL
echo "  清理完成"

echo; echo "=========================================="
echo "M3 验收结果: PASS=$pass  FAIL=$fail"
[ "$fail" = "0" ] && echo ">> 全部通过 ✅" || echo ">> 存在失败 ❌"
exit $fail
