#!/usr/bin/env bash
# M4 验证脚本: 报表看板与销售统计(规格书 4.4 / 6.3.7 / 7.3.2 / 7.3.8)
# 覆盖: 六接口可用性 / 角色过滤 / 粒度聚合 / 数值与 DB 交叉校验 / CSV 导出 / 空值参数
set -u
B="http://localhost:8080"
DB="ticket_distribution"
MYSQL="/c/ProgrammingEnvironment/MySQL_Server 8.0/bin/mysql"
PASS=0; FAIL=0
ck() { if [ "$1" = "$2" ]; then echo "  [PASS] $3"; PASS=$((PASS+1)); else echo "  [FAIL] $3 (期望=$2 实际=$1)"; FAIL=$((FAIL+1)); fi; }
ckne() { if [ "$1" != "$2" ]; then echo "  [PASS] $3"; PASS=$((PASS+1)); else echo "  [FAIL] $3 (不应等于 $2)"; FAIL=$((FAIL+1)); fi; }
ckn() { # 数值容差比较: ckn 实际 期望 容差 说明
  awk -v a="$1" -v b="$2" -v t="$3" 'BEGIN{d=a-b; if(d<0)d=-d; exit (d<=t)?0:1}'
  if [ $? -eq 0 ]; then echo "  [PASS] $4 ($1 ≈ $2)"; PASS=$((PASS+1)); else echo "  [FAIL] $4 (期望≈$2 实际=$1)"; FAIL=$((FAIL+1)); fi; }

tok(){ curl -s -X POST "$B/api/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$1\",\"password\":\"$2\"}" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }
code_of(){ echo "$1" | sed -n 's/.*"code":\([0-9]*\).*/\1/p'; }
fld(){ echo "$1" | sed -n "s/.*\"$2\":\([0-9.]*\).*/\1/p" | head -1; }

echo "############ M4 报表看板验证 ############"
A_TOK=$(tok admin admin123); O_TOK=$(tok operator op123456)
A="Authorization: Bearer $A_TOK"; O="Authorization: Bearer $O_TOK"
if [ ${#A_TOK} -gt 50 ]; then echo "  [PASS] ADMIN 登录"; PASS=$((PASS+1)); else echo "  [FAIL] ADMIN 登录"; FAIL=$((FAIL+1)); fi
if [ ${#O_TOK} -gt 50 ]; then echo "  [PASS] OPERATOR 登录"; PASS=$((PASS+1)); else echo "  [FAIL] OPERATOR 登录"; FAIL=$((FAIL+1)); fi

echo; echo "==== T1 看板接口 /dashboard ===="
D=$(curl -s "$B/api/report/dashboard" -H "$A")
ck "$(code_of "$D")" "200" "T1 看板返回 200"
TS=$(fld "$D" todaySales); MS=$(fld "$D" monthSales); VR=$(fld "$D" verifyRate)
echo "  今日销售额=$TS 本月销售额=$MS 核销率=$VR"
ckne "$TS" "" "T1 今日销售额非空"
ckne "$MS" "" "T1 本月销售额非空"

echo; echo "==== T2 看板数值与 DB 交叉校验 ===="
DBT=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT IFNULL(ROUND(SUM(total_amount),2),0) FROM distribution_order WHERE status>=1 AND DATE(pay_time)=CURDATE();" 2>/dev/null | tr -d ' ')
DBM=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT IFNULL(ROUND(SUM(total_amount),2),0) FROM distribution_order WHERE status>=1 AND pay_time >= DATE_FORMAT(CURDATE(),'%Y-%m-01');" 2>/dev/null | tr -d ' ')
DBV=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT IFNULL(ROUND(SUM(tc.status=1)/NULLIF(SUM(tc.status IN (0,1)),0),4),0) FROM ticket_code tc JOIN distribution_order o ON o.id=tc.order_id WHERE o.deleted=0 AND o.status>=1;" 2>/dev/null | tr -d ' ')
echo "  DB: 今日=$DBT 本月=$DBM 核销率=$DBV"
ckn "$TS" "$DBT" "0.05" "T2 今日销售额与 DB 一致"
ckn "$MS" "$DBM" "0.05" "T2 本月销售额与 DB 一致"
ckn "$VR" "$DBV" "0.001" "T2 核销率与 DB 一致(作废票不计分母)"

echo; echo "==== T3 看板待办事项结构 ===="
PA=$(fld "$D" pendingAuditChannel); PR=$(fld "$D" pendingRefund); PS=$(fld "$D" pendingSettleConfirm)
echo "  待审核渠道=$PA 待审退款=$PR 待确认结算=$PS"
DBPA=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT COUNT(*) FROM channel WHERE deleted=0 AND status=0;" 2>/dev/null | tr -d ' ')
DBPR=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT COUNT(*) FROM distribution_order WHERE deleted=0 AND status=5;" 2>/dev/null | tr -d ' ')
ck "$PA" "$DBPA" "T3 待审核渠道数与 DB 一致"
ck "$PR" "$DBPR" "T3 待审退款数与 DB 一致"

echo; echo "==== T4 销售趋势 三种粒度 ===="
SD=$(date -d "-29 days" +%Y-%m-%d); ED=$(date +%Y-%m-%d)
R=$(curl -s "$B/api/report/sales-trend?startDate=$SD&endDate=$ED&granularity=day" -H "$A")
N=$(echo "$R" | grep -o '"period"' | wc -l | tr -d ' ')
ck "$(code_of "$R")" "200" "T4 day 粒度返回 200"
ck "$N" "30" "T4 day 粒度 30 个数据点"
R=$(curl -s "$B/api/report/sales-trend?startDate=$SD&endDate=$ED&granularity=week" -H "$A")
NW=$(echo "$R" | grep -o '"period"' | wc -l | tr -d ' ')
ck "$(code_of "$R")" "200" "T4 week 粒度返回 200"
if [ "$NW" -gt 0 ] && [ "$NW" -lt 30 ]; then echo "  [PASS] T4 week 粒度聚合生效(30日->${NW}周)"; PASS=$((PASS+1)); else echo "  [FAIL] T4 week 聚合异常(点数=$NW)"; FAIL=$((FAIL+1)); fi
R=$(curl -s "$B/api/report/sales-trend?startDate=$SD&endDate=$ED&granularity=month" -H "$A")
NM=$(echo "$R" | grep -o '"period"' | wc -l | tr -d ' ')
if [ "$NM" -gt 0 ] && [ "$NM" -le "$NW" ]; then echo "  [PASS] T4 month 粒度聚合生效(${NM}月)"; PASS=$((PASS+1)); else echo "  [FAIL] T4 month 聚合异常(点数=$NM)"; FAIL=$((FAIL+1)); fi

echo; echo "==== T5 趋势总额与 DB 交叉校验 ===="
SUMAPI=$(echo "$R" | grep -o '"amount":[0-9.]*' | sed 's/[^0-9.]//g' | awk '{s+=$1} END {printf "%.2f", s}')
SUMDB=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT IFNULL(ROUND(SUM(total_amount),2),0) FROM distribution_order WHERE deleted=0 AND status>=1 AND DATE(pay_time) BETWEEN '$SD' AND '$ED';" 2>/dev/null | tr -d ' ')
echo "  API月汇总=$SUMAPI DB区间总额=$SUMDB"
ckn "$SUMAPI" "$SUMDB" "0.5" "T5 趋势总额与 DB 一致"

echo; echo "==== T6 产品排行 ===="
R=$(curl -s "$B/api/report/product-rank?startDate=$SD&endDate=$ED&top=5&channelId=" -H "$A")
N=$(echo "$R" | grep -o '"productName"' | wc -l | tr -d ' ')
ck "$(code_of "$R")" "200" "T6 产品排行返回 200"
ck "$N" "5" "T6 返回 TOP5"
# 校验降序
DESC=$(echo "$R" | grep -o '"amount":[0-9.]*' | sed 's/[^0-9.]//g' | awk 'NR>1{if($1>p+0.01){bad=1}} {p=$1} END{print bad?"no":"yes"}')
ck "$DESC" "yes" "T6 按销售额降序排列"
ck "$(curl -s "$B/api/report/product-rank?startDate=$SD&endDate=$ED&top=3&channelId=" -H "$A" | grep -o '"productName"' | wc -l | tr -d ' ')" "3" "T6 top 参数生效"

echo; echo "==== T7 渠道占比 ===="
R=$(curl -s "$B/api/report/channel-share?startDate=$SD&endDate=$ED" -H "$A")
N=$(echo "$R" | grep -o '"channelName"' | wc -l | tr -d ' ')
ck "$(code_of "$R")" "200" "T7 渠道占比返回 200"
ck "$N" "7" "T7 返回 7 个在营渠道"
RATIO=$(echo "$R" | grep -o '"ratio":[0-9.]*' | sed 's/[^0-9.]//g' | awk '{s+=$1} END {printf "%.4f", s}')
ckn "$RATIO" "1" "0.002" "T7 占比之和≈1"

echo; echo "==== T8 核销率趋势 ===="
R=$(curl -s "$B/api/report/verify-rate?startDate=$SD&endDate=$ED" -H "$A")
N=$(echo "$R" | grep -o '"period"' | wc -l | tr -d ' ')
ck "$(code_of "$R")" "200" "T8 核销率返回 200"
if [ "$N" -gt 0 ]; then echo "  [PASS] T8 核销率有 $N 个数据点"; PASS=$((PASS+1)); else echo "  [FAIL] T8 无数据点"; FAIL=$((FAIL+1)); fi
# 校验 rate = verified/(verified+unused)
BAD=$(echo "$R" | grep -o '{"period":"[^}]*}' | awk -F'[":,}]+' '{v=0;u=0;r=0; for(i=1;i<=NF;i++){if($i=="verified")v=$(i+1); if($i=="unused")u=$(i+1); if($i=="rate")r=$(i+1)}; d=v+u; if(d>0){x=v/d; if(x-r>0.001||r-x>0.001) print "bad"} }' | wc -l | tr -d ' ')
ck "$BAD" "0" "T8 rate = 已核销/(已核销+未使用)"

echo; echo "==== T9 CSV 导出 ===="
CSV=$(curl -s "$B/api/report/export/sales?startDate=$SD&endDate=$ED" -H "$A" --output - | head -c 2000)
LINES=$(echo "$CSV" | wc -l)
ck "$(echo "$CSV" | grep -c '订单号')" "1" "T9 CSV 含中文表头"
if [ "$LINES" -gt 1 ]; then echo "  [PASS] T9 CSV 有数据行($LINES 行)"; PASS=$((PASS+1)); else echo "  [FAIL] T9 CSV 无数据"; FAIL=$((FAIL+1)); fi
# BOM 检查
BOM=$(curl -s "$B/api/report/export/sales?startDate=$SD&endDate=$ED" -H "$A" | head -c 3 | od -An -tx1 | tr -d ' \n')
ck "$BOM" "efbbbf" "T9 CSV 带 UTF-8 BOM(Excel 不乱码)"
HDR=$(curl -s -D - -o /dev/null "$B/api/report/export/sales?startDate=$SD&endDate=$ED" -H "$A" | grep -i 'content-disposition' | head -1)
echo "  $HDR" | grep -q 'attachment' && { echo "  [PASS] T9 响应头含 attachment"; PASS=$((PASS+1)); } || { echo "  [FAIL] T9 缺少 attachment 头"; FAIL=$((FAIL+1)); }

echo; echo "==== T10 角色权限: CHANNEL 受限 ===="
# 初始化账号: channel01/ch123456 -> 渠道1(云途国际旅行社)
CHID=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT channel_id FROM sys_user WHERE username='channel01' AND deleted=0;" 2>/dev/null | tr -d ' ')
[ -z "$CHID" ] && CHID=1
C_TOK=$(tok "channel01" "ch123456")
if [ ${#C_TOK} -gt 50 ]; then echo "  [PASS] T10 渠道账号登录成功(ch$CHID)"; PASS=$((PASS+1)); else echo "  [FAIL] T10 渠道账号登录失败"; FAIL=$((FAIL+1)); fi
C="Authorization: Bearer $C_TOK"
RC=$(curl -s "$B/api/report/dashboard" -H "$C")
ck "$(code_of "$RC")" "200" "T10 CHANNEL 可访问看板"
# CHANNEL 看板只统计本渠道
CTS=$(fld "$RC" todaySales)
DBCT=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT IFNULL(ROUND(SUM(total_amount),2),0) FROM distribution_order WHERE deleted=0 AND status>=1 AND channel_id=$CHID AND DATE(pay_time)=CURDATE();" 2>/dev/null | tr -d ' ')
echo "  渠道看板今日=$CTS / 渠道DB今日=$DBCT / 全平台今日=$TS"
ckn "$CTS" "$DBCT" "0.05" "T10 CHANNEL 看板仅含本渠道数据"
if [ "$CTS" != "$TS" ]; then echo "  [PASS] T10 CHANNEL 看板已过滤(≠全平台)"; PASS=$((PASS+1)); else echo "  [WARN] T10 渠道数据恰等于全平台(单点渠道场景, 非缺陷)"; fi
ck "$(code_of "$(curl -s "$B/api/report/sales-trend" -H "$C")")" "1004" "T10 CHANNEL 访问趋势被拒(1004)"
ck "$(code_of "$(curl -s "$B/api/report/channel-share" -H "$C")")" "1004" "T10 CHANNEL 访问渠道占比被拒(1004)"
ck "$(curl -s -o /dev/null -w '%{http_code}' "$B/api/report/export/sales" -H "$C")" "403" "T10 CHANNEL 导出被拒(HTTP 403)"

echo; echo "==== T11 OPERATOR 可访问全部报表 ===="
ck "$(code_of "$(curl -s "$B/api/report/sales-trend" -H "$O")")" "200" "T11 OPERATOR 趋势 200"
ck "$(code_of "$(curl -s "$B/api/report/product-rank?top=5" -H "$O")")" "200" "T11 OPERATOR 排行 200"
ck "$(code_of "$(curl -s "$B/api/report/channel-share" -H "$O")")" "200" "T11 OPERATOR 占比 200"
ck "$(code_of "$(curl -s "$B/api/report/verify-rate" -H "$O")")" "200" "T11 OPERATOR 核销率 200"

echo; echo "==== T12 空值/异常参数不报错(前端默认传空串) ===="
ck "$(code_of "$(curl -s "$B/api/report/sales-trend?startDate=&endDate=&granularity=&channelId=&productId=" -H "$A")")" "200" "T12 趋势 全空参数 200"
ck "$(code_of "$(curl -s "$B/api/report/product-rank?startDate=&endDate=&top=&channelId=" -H "$A")")" "200" "T12 排行 全空参数 200"
ck "$(code_of "$(curl -s "$B/api/report/channel-share?startDate=&endDate=" -H "$A")")" "200" "T12 占比 全空参数 200"
ck "$(code_of "$(curl -s "$B/api/report/verify-rate?startDate=&endDate=&channelId=" -H "$A")")" "200" "T12 核销率 全空参数 200"
ck "$(code_of "$(curl -s "$B/api/report/sales-trend?granularity=xxx" -H "$A")")" "200" "T12 非法粒度回落为 day(不报错)"

echo; echo "==== T13 过滤参数生效 ===="
R1=$(curl -s "$B/api/report/sales-trend?startDate=$SD&endDate=$ED&granularity=day&channelId=$CHID" -H "$A")
S1=$(echo "$R1" | grep -o '"amount":[0-9.]*' | sed 's/[^0-9.]//g' | awk '{s+=$1} END {printf "%.2f", s}')
R2=$(curl -s "$B/api/report/sales-trend?startDate=$SD&endDate=$ED&granularity=day" -H "$A")
S2=$(echo "$R2" | grep -o '"amount":[0-9.]*' | sed 's/[^0-9.]//g' | awk '{s+=$1} END {printf "%.2f", s}')
echo "  渠道$CHID 区间总额=$S1 / 全平台=$S2"
DBCH=$("$MYSQL" -uroot -p123456 "$DB" -N -e "SELECT IFNULL(ROUND(SUM(total_amount),2),0) FROM distribution_order WHERE deleted=0 AND status>=1 AND channel_id=$CHID AND DATE(pay_time) BETWEEN '$SD' AND '$ED';" 2>/dev/null | tr -d ' ')
ckn "$S1" "$DBCH" "0.5" "T13 channelId 过滤结果与 DB 一致"
ckne "$S1" "$S2" "T13 channelId 过滤生效(≠全平台)"

echo; echo "==== T14 性能: 90 天聚合 P95 (规格书 10.1 要求 ≤2s) ===="
D90=$(date -d "-89 days" +%Y-%m-%d)
TOT=0; MAX=0
for i in 1 2 3 4 5; do
  S=$(date +%s%N)
  curl -s -o /dev/null "$B/api/report/sales-trend?startDate=$D90&endDate=$ED&granularity=day" -H "$A"
  E=$(date +%s%N)
  MS=$(( (E-S)/1000000 ))
  TOT=$((TOT+MS)); [ "$MS" -gt "$MAX" ] && MAX=$MS
done
AVG=$((TOT/5))
echo "  90天聚合 5 次: 平均=${AVG}ms 最大=${MAX}ms"
if [ "$MAX" -le 2000 ]; then echo "  [PASS] T14 90 天聚合最大耗时 ${MAX}ms ≤ 2000ms"; PASS=$((PASS+1)); else echo "  [FAIL] T14 耗时 ${MAX}ms 超标"; FAIL=$((FAIL+1)); fi

echo
echo "############ 汇总: PASS=$PASS FAIL=$FAIL ############"
[ "$FAIL" -eq 0 ] && echo "M4 后端验收 ALL PASS" || echo "M4 后端存在失败项"
exit $FAIL
