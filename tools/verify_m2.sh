#!/usr/bin/env bash
# M2 基础数据 + 库存中心验收脚本 (T05~T10)
# 依赖: 后端已在 http://localhost:8080 运行 (M2 jar)
# 说明: 自动建测试景区/产品/渠道商, 跑完 T05~T10 后物理清理测试数据, 避免污染库.
set -u
B="http://localhost:8080"
MYSQL="/c/ProgrammingEnvironment/MySQL_Server 8.0/bin/mysql"
pass=0; fail=0
ck(){ if [ "$1" = "$2" ]; then echo "  [PASS] $3"; pass=$((pass+1)); else echo "  [FAIL] $3 (got='$1' expect='$2')"; fail=$((fail+1)); fi; }
code_of(){ echo "$1" | sed -n 's/.*"code":\([0-9]*\).*/\1/p'; }
tok_of(){  echo "$1" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }
# 从 page 响应的 data.list 第一个对象取 id
list_id(){ echo "$1" | sed -n 's/.*"list":\[ *{"id":\([0-9]*\).*/\1/p'; }
face_of(){ echo "$1" | sed -n 's/.*"facePrice":\([0-9.]*\).*/\1/p'; }

login(){ curl -s -X POST "$B/api/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$1\",\"password\":\"$2\"}"; }
admin_resp=$(login admin admin123); ADMIN=$(tok_of "$admin_resp")
echo "admin login code=$(code_of "$admin_resp") token.len=${#ADMIN}"
[ -n "$ADMIN" ] || { echo "ADMIN 登录失败, 终止"; exit 1; }
AUTH="Authorization: Bearer $ADMIN"

UNIQ="$$"
SPOT="M2SPOT_$UNIQ"; PROD="M2PROD_$UNIQ"; CH="M2CH_$UNIQ"
CH_PHONE="13912345678"; CH_PWD="${CH_PHONE: -6}"   # 手机号后6位 = 初始密码
TDATE=$(date +%Y-%m-%d -d "+10 days")
TDATE2=$(date +%Y-%m-%d -d "+11 days")
TDATE3=$(date +%Y-%m-%d -d "+12 days")

# ---------- 准备: 景区 + 渠道商(待审核) ----------
echo; echo "==== 准备: 建景区 / 渠道商(待审核) ===="
sresp=$(curl -s -X POST "$B/api/spot" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"spotName\":\"$SPOT\",\"province\":\"测试省\",\"city\":\"测试市\",\"status\":0}")
echo "  建景区 code=$(code_of "$sresp")"
SPOT_ID=$(list_id "$(curl -s "$B/api/spot/page?keyword=$SPOT" -H "$AUTH")")
echo "  SPOT_ID=$SPOT_ID"

cresp=$(curl -s -X POST "$B/api/channel" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"channelName\":\"$CH\",\"contactName\":\"测试联系人\",\"contactPhone\":\"$CH_PHONE\",\"licenseNo\":\"LIC$UNIQ\",\"settleType\":1}")
echo "  建渠道商 code=$(code_of "$cresp")"
CH_ID=$(list_id "$(curl -s "$B/api/channel/page?keyword=$CH" -H "$AUTH")")
echo "  CH_ID=$CH_ID"

# ================= T05 审核建立账号可登录 =================
echo; echo "==== T05 审核通过建立渠道商账号, 用 ch$CH_ID / $CH_PWD 登录 ===="
ar=$(curl -s -X PUT "$B/api/channel/$CH_ID/audit" -H "$AUTH" -H 'Content-Type: application/json' -d '{"approved":true}')
echo "  audit code=$(code_of "$ar")"
ck "$(code_of "$ar")" "200" "T05 审核通过(code=200)"
# 审核后渠道商状态应为 1(正常)
ch_st=$(curl -s "$B/api/channel/$CH_ID" -H "$AUTH" | sed -n 's/.*"status":\([0-9]*\).*/\1/p')
ck "$ch_st" "1" "T05 审核后渠道商状态=1(正常)"
# 用自动建立的账号登录
ch_login=$(login "ch$CH_ID" "$CH_PWD")
ch_code=$(code_of "$ch_login"); ch_tok=$(tok_of "$ch_login")
echo "  ch$CH_ID 登录 code=$ch_code token.len=${#ch_tok}"
ck "$ch_code" "200" "T05 自动建号 ch$CH_ID 可登录(code=200)"
ck "$([ -n "$ch_tok" ] && echo 0 || echo 1)" "0" "T05 登录返回 token"

# ================= T06 无库存计划上架被拒, 有30天计划后上架成功 =================
echo; echo "==== T06 产品上架需≥30天库存计划 ===="
presp=$(curl -s -X POST "$B/api/product" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"spotId\":$SPOT_ID,\"productName\":\"$PROD\",\"productType\":1,\"facePrice\":100,\"validDays\":1,\"status\":0}")
echo "  建产品 code=$(code_of "$presp")"
PROD_ID=$(list_id "$(curl -s "$B/api/product/page?keyword=$PROD" -H "$AUTH")")
echo "  PROD_ID=$PROD_ID"
# 无计划直接上架 -> 期望失败
up1=$(curl -s -X PUT "$B/api/product/$PROD_ID/status" -H "$AUTH" -d 'status=1')
echo "  无计划上架 code=$(code_of "$up1")"
ck "$([ "$(code_of "$up1")" != "200" ] && echo 1 || echo 0)" "1" "T06 无库存计划上架被拒(code!=200)"
# 生成30天计划(今天~今天+29, 每日10张)
START=$(date +%Y-%m-%d); END=$(date +%Y-%m-%d -d "+29 days")
pl=$(curl -s -X POST "$B/api/stock/plan" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"productId\":$PROD_ID,\"startDate\":\"$START\",\"endDate\":\"$END\",\"dailyQty\":10}")
echo "  生成计划 code=$(code_of "$pl")"
# 再次上架 -> 期望成功
up2=$(curl -s -X PUT "$B/api/product/$PROD_ID/status" -H "$AUTH" -d 'status=1')
echo "  有计划上架 code=$(code_of "$up2")"
ck "$(code_of "$up2")" "200" "T06 有30天计划后上架成功(code=200)"

# ================= T07 超价拒绝 =================
echo; echo "==== T07 渠道分销价不得超过票面价(100) ===="
hi=$(curl -s -X POST "$B/api/price" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"productId\":$PROD_ID,\"channelId\":$CH_ID,\"price\":999,\"startDate\":\"$START\",\"endDate\":\"$END\",\"status\":1}")
echo "  超价(999>100) code=$(code_of "$hi")"
ck "$([ "$(code_of "$hi")" != "200" ] && echo 1 || echo 0)" "1" "T07 超价被拒(code!=200)"
okp=$(curl -s -X POST "$B/api/price" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"productId\":$PROD_ID,\"channelId\":$CH_ID,\"price\":90,\"startDate\":\"$START\",\"endDate\":\"$END\",\"status\":1}")
echo "  合规价(90<=100) code=$(code_of "$okp")"
ck "$(code_of "$okp")" "200" "T07 合规价保存成功(code=200)"

# ================= T08 20并发抢10张, 无超卖 =================
echo; echo "==== T08 20并发预约10张(每日库存10), 期望恰好10成功且无超卖 ===="
# 并发发送 20 个预约请求, 统计返回 code=200 的个数(避免临时文件跨会话不可见问题)
ok=$( ( for i in $(seq 1 20); do
  curl -s -X POST "$B/api/stock/reserve" -H "$AUTH" -H 'Content-Type: application/json' \
    -d "{\"productId\":$PROD_ID,\"travelDate\":\"$TDATE\",\"qty\":1,\"bizNo\":\"T08_$i\"}" \
    | grep -q '"code":200' && echo OK || echo FAIL &
done; wait ) | grep -c OK )
echo "  20并发成功数=$ok"
ck "$ok" "10" "T08 恰好10个预约成功(其余因库存不足失败)"
# 校验该日库存: total=10, locked=10, 可售=0
cal=$(curl -s "$B/api/stock/calendar?productId=$PROD_ID&month=${TDATE:0:7}" -H "$AUTH")
seg=$(echo "$cal" | grep -o "\"travelDate\":\"$TDATE\"[^\}]*}")
tot=$(echo "$seg" | sed -n 's/.*"totalQty":\([0-9]*\).*/\1/p')
lck=$(echo "$seg" | sed -n 's/.*"lockedQty":\([0-9]*\).*/\1/p')
echo "  $TDATE total=$tot locked=$lck"
ck "$lck" "10" "T08 锁定量=10(无超卖)"
ck "$tot" "10" "T08 计划总量=10"

# ================= T09 取消释放留痕 =================
echo; echo "==== T09 取消(释放)锁定库存并写变更流水 ===="
rv=$(curl -s -X POST "$B/api/stock/reserve" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"productId\":$PROD_ID,\"travelDate\":\"$TDATE2\",\"qty\":2,\"bizNo\":\"T09_lock\"}")
echo "  T09 锁2张 code=$(code_of "$rv")"
rl=$(curl -s -X POST "$B/api/stock/release" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"productId\":$PROD_ID,\"travelDate\":\"$TDATE2\",\"qty\":2,\"bizNo\":\"T09_release\"}")
echo "  T09 释放2张 code=$(code_of "$rl")"
ck "$(code_of "$rl")" "200" "T09 释放成功(code=200)"
# 校验释放后该日 locked 回到 0
cal2=$(curl -s "$B/api/stock/calendar?productId=$PROD_ID&month=${TDATE2:0:7}" -H "$AUTH")
seg2=$(echo "$cal2" | grep -o "\"travelDate\":\"$TDATE2\"[^\}]*}")
lck2=$(echo "$seg2" | sed -n 's/.*"lockedQty":\([0-9]*\).*/\1/p')
echo "  $TDATE2 locked=$lck2"
ck "$lck2" "0" "T09 释放后锁定量=0"
# 变更流水存在 type=3(取消释放)
log3=$(curl -s "$B/api/stock/log/page?productId=$PROD_ID&travelDate=$TDATE2&type=3&page=1&size=10" -H "$AUTH")
logtot=$(echo "$log3" | sed -n 's/.*"total":\([0-9]*\).*/\1/p')
echo "  T09 type=3 流水条数=$logtot"
ck "$([ "${logtot:-0}" -ge 1 ] && echo 1 || echo 0)" "1" "T09 取消释放变更流水已留痕(total>=1)"

# ================= T10 超时30min自动取消并释放 =================
echo; echo "==== T10 超时30min订单自动取消并释放库存(手动触发 DevController) ===="
# 先锁定3张(模拟订单已占用)
rv3=$(curl -s -X POST "$B/api/stock/reserve" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"productId\":$PROD_ID,\"travelDate\":\"$TDATE3\",\"qty\":3,\"bizNo\":\"T10_lock\"}")
echo "  T10 锁3张 code=$(code_of "$rv3")"
# 直接落库一张 status=0 且 create_time 早于30分钟的订单 + 明细
ONO="TEST_T10_$UNIQ"
"$MYSQL" -uroot -p123456 ticket_distribution 2>/dev/null <<SQL
INSERT INTO distribution_order(order_no, channel_id, total_amount, status, remark) VALUES ('$ONO', $CH_ID, 300, 0, 'M2_T10_TEST');
SET @oid = LAST_INSERT_ID();
INSERT INTO order_item(order_id, product_id, product_name, travel_date, quantity, unit_price, subtotal)
  VALUES (@oid, $PROD_ID, '$PROD', '$TDATE3', 3, 100, 300);
UPDATE distribution_order SET create_time = NOW() - INTERVAL 31 MINUTE WHERE order_no = '$ONO';
SQL
echo "  落库订单 $ONO 完成"
# 手动触发超时任务
to=$(curl -s -X POST "$B/api/dev/order-timeout" -H "$AUTH")
echo "  dev/order-timeout code=$(code_of "$to")"
# 校验订单状态=4(已取消)
ost=$(curl -s "$B/api/stock/calendar?productId=$PROD_ID&month=${TDATE3:0:7}" -H "$AUTH" >/dev/null; \
  "$MYSQL" -uroot -p123456 ticket_distribution -N -e "SELECT status FROM distribution_order WHERE order_no='$ONO';" 2>/dev/null | tr -d ' ')
echo "  订单 $ONO 状态=$ost"
ck "$ost" "4" "T10 超时订单状态=4(已取消)"
# 校验库存已释放(locked 回到 0)
cal3=$(curl -s "$B/api/stock/calendar?productId=$PROD_ID&month=${TDATE3:0:7}" -H "$AUTH")
seg3=$(echo "$cal3" | grep -o "\"travelDate\":\"$TDATE3\"[^\}]*}")
lck3=$(echo "$seg3" | sed -n 's/.*"lockedQty":\([0-9]*\).*/\1/p')
echo "  $TDATE3 locked=$lck3"
ck "$lck3" "0" "T10 超时释放后锁定量=0"
# 校验变更流水 type=3(取消释放)已产生
log3b=$(curl -s "$B/api/stock/log/page?productId=$PROD_ID&travelDate=$TDATE3&type=3&page=1&size=10" -H "$AUTH")
logtot3=$(echo "$log3b" | sed -n 's/.*"total":\([0-9]*\).*/\1/p')
echo "  T10 type=3 流水条数=$logtot3"
ck "$([ "${logtot3:-0}" -ge 1 ] && echo 1 || echo 0)" "1" "T10 超时释放变更流水已留痕(total>=1)"

# ================= 清理 =================
echo; echo "==== 清理测试数据 ===="
curl -s -X PUT "$B/api/product/$PROD_ID/status" -H "$AUTH" -d 'status=0' >/dev/null   # 先下架, 否则删景区被拦
curl -s -X DELETE "$B/api/product/$PROD_ID" -H "$AUTH" >/dev/null
curl -s -X DELETE "$B/api/spot/$SPOT_ID" -H "$AUTH" >/dev/null
"$MYSQL" -uroot -p123456 ticket_distribution 2>/dev/null <<SQL
DELETE FROM order_item WHERE order_id = (SELECT id FROM distribution_order WHERE order_no='$ONO');
DELETE FROM distribution_order WHERE order_no='$ONO';
DELETE FROM stock_sync_log WHERE product_id=$PROD_ID;
DELETE FROM ticket_stock WHERE product_id=$PROD_ID;
DELETE FROM sys_login_log WHERE username='ch$CH_ID';
DELETE FROM sys_user WHERE username='ch$CH_ID';
DELETE FROM channel WHERE id=$CH_ID;
SQL
echo "  清理完成(测试产品/景区/渠道商/订单/渠道账号已移除)"

echo; echo "=========================================="
echo "M2 验收结果: PASS=$pass  FAIL=$fail"
[ "$fail" = "0" ] && echo ">> 全部通过 ✅" || echo ">> 存在失败 ❌"
exit $fail
