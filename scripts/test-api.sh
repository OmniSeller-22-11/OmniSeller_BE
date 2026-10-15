#!/bin/bash
BASE=http://localhost:8080/api
GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m'
PASS=0
FAIL=0

check() {
  local desc="$1" expected="$2" actual="$3"
  if [ "$actual" = "$expected" ]; then
    echo -e "${GREEN}✅ $desc${NC}"
    ((PASS++))
  else
    echo -e "${RED}❌ $desc (expected $expected, got $actual)${NC}"
    ((FAIL++))
  fi
}

echo "═══ FLOW A: AUTH ═══"

# Register
RES=$(curl -s -w "\n%{http_code}" -X POST $BASE/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@omniseller.vn","password":"Test1234!","name":"Test User","workspaceName":"Test Shop"}')
CODE=$(echo "$RES" | tail -1)
BODY=$(echo "$RES" | sed '$d')
check "Register new user" "201" "$CODE"
TOKEN=$(echo "$BODY" | python3 -c "import sys,json; print(json.load(sys.stdin).get('data',{}).get('accessToken',''))" 2>/dev/null)

# Register duplicate
CODE=$(curl -s -o /dev/null -w "%{http_code}" -X POST $BASE/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@omniseller.vn","password":"Test1234!","name":"Test User","workspaceName":"Test Shop"}')
check "Register duplicate email" "409" "$CODE"

# Login
RES=$(curl -s -w "\n%{http_code}" -c /tmp/cookies.txt -X POST $BASE/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@omniseller.vn","password":"Test1234!"}')
CODE=$(echo "$RES" | tail -1)
BODY=$(echo "$RES" | sed '$d')
check "Login correct" "200" "$CODE"
TOKEN=$(echo "$BODY" | python3 -c "import sys,json; print(json.load(sys.stdin).get('data',{}).get('accessToken',''))" 2>/dev/null)
WID=$(echo "$BODY" | python3 -c "import sys,json; print(json.load(sys.stdin).get('data',{}).get('workspace',{}).get('id',''))" 2>/dev/null)

# Login wrong password
CODE=$(curl -s -o /dev/null -w "%{http_code}" -X POST $BASE/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@omniseller.vn","password":"WrongPass"}')
check "Login wrong password" "401" "$CODE"

# Refresh
CODE=$(curl -s -o /dev/null -w "%{http_code}" -b /tmp/cookies.txt -X POST $BASE/auth/refresh)
check "Refresh token" "200" "$CODE"

# Protected without token
CODE=$(curl -s -o /dev/null -w "%{http_code}" "$BASE/workspaces/$WID/members")
check "Members without auth" "401" "$CODE"

AUTH="Authorization: Bearer $TOKEN"

echo ""
echo "═══ FLOW A: BILLING + SHOP ═══"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "$AUTH" $BASE/plans)
check "Get plans" "200" "$CODE"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "$AUTH" "$BASE/workspaces/$WID/subscription")
check "Get subscription" "200" "$CODE"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "$AUTH" "$BASE/workspaces/$WID/shops")
check "Get shops" "200" "$CODE"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "$AUTH" "$BASE/workspaces/$WID/members")
check "Get members" "200" "$CODE"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "$AUTH" "$BASE/workspaces/$WID/audit-log")
check "Get audit log" "200" "$CODE"

echo ""
echo "═══ FLOW B: PRODUCTS ═══"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "$AUTH" "$BASE/workspaces/$WID/products?page=0&size=10")
check "Get products" "200" "$CODE"

# Create product
RES=$(curl -s -w "\n%{http_code}" -X POST "$BASE/workspaces/$WID/products" \
  -H "$AUTH" -H "Content-Type: application/json" \
  -d '{"name":"Test Product","sku":"TEST-001","price":100000,"stock":50}')
CODE=$(echo "$RES" | tail -1)
check "Create product" "200" "$CODE"
PID=$(echo "$RES" | sed '$d' | python3 -c "import sys,json; print(json.load(sys.stdin).get('data',{}).get('id',''))" 2>/dev/null)

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "$AUTH" "$BASE/workspaces/$WID/orders/report-summary")
check "Get report summary" "200" "$CODE"

echo ""
echo "═══ FLOW C: AI ═══"

# Ask AI (requires Ollama running)
RES=$(curl -s -w "\n%{http_code}" --max-time 35 -X POST "$BASE/workspaces/$WID/ai/ask" \
  -H "$AUTH" -H "Content-Type: application/json" \
  -d "{\"selectedText\":\"Giữ nhiệt triệt để 24h\",\"userQuestion\":\"Đoạn này đúng quy định chưa?\",\"contextLabel\":\"Test Product\"}")
CODE=$(echo "$RES" | tail -1)
check "Ask AI" "200" "$CODE"

CODE=$(curl -s -o /dev/null -w "%{http_code}" -H "$AUTH" "$BASE/workspaces/$WID/ai/reminders")
check "Get AI reminders" "200" "$CODE"

# Logout
CODE=$(curl -s -o /dev/null -w "%{http_code}" -b /tmp/cookies.txt -X DELETE "$BASE/auth/logout" -H "$AUTH")
check "Logout" "200" "$CODE"

echo ""
echo "═══ RESULTS ═══"
echo -e "${GREEN}Passed: $PASS${NC} | ${RED}Failed: $FAIL${NC}"
rm -f /tmp/cookies.txt
