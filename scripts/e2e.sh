#!/usr/bin/env bash
# End-to-end smoke test. Needs: docker compose up, all 3 services running, curl, python3.
set -u
APP=${APP_URL:-http://localhost:8080}
CARD=${CARD_URL:-http://localhost:8080}
PASS=0; FAIL=0

json() { python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('$1',''))"; }
check() { # name expected actual
  if [ "$2" = "$3" ]; then echo "PASS  $1"; PASS=$((PASS+1)); else echo "FAIL  $1 (expected '$2', got '$3')"; FAIL=$((FAIL+1)); fi
}
login() { curl -s -X POST $APP/api/auth/token -H 'Content-Type: application/json' -d "{\"username\":\"$1\",\"password\":\"$2\"}" | json accessToken; }
apply() { # token salary cards doc [existingScore]
  local score=${5:-null}
  curl -s -X POST $APP/api/applications -H "Authorization: Bearer $1" -H 'Content-Type: application/json' -d "{
   \"firstName\":\"John\",\"lastName\":\"Doe\",\"dateOfBirth\":\"1990-05-10\",\"email\":\"john@example.com\",
   \"phone\":\"+911234567890\",\"employmentType\":\"SALARIED\",\"employerName\":\"Acme\",
   \"annualSalary\":$2,\"existingCardsCount\":$3,\"existingCreditScore\":$score,
   \"documentType\":\"PASSPORT\",\"documentNumber\":\"$4\"}" | json applicationId
}
field() { curl -s -H "Authorization: Bearer $1" $APP/api/applications/$2 | json $3; }
code()  { curl -s -o /dev/null -w '%{http_code}' "$@"; }

C1=$(login customer1 "${CUSTOMER1_PASSWORD:-customer1-pass}")
C2=$(login customer2 "${CUSTOMER2_PASSWORD:-customer2-pass}")
check "customer1 login returns a token" "yes" "$([ -n "$C1" ] && echo yes || echo no)"
check "wrong password -> 401" "401" "$(code -X POST $APP/api/auth/token -H 'Content-Type: application/json' -d '{"username":"customer1","password":"nope"}')"
check "no token -> 401" "401" "$(code $APP/api/applications/x)"
check "invalid body -> 400" "400" "$(code -X POST $APP/api/applications -H "Authorization: Bearer $C1" -H 'Content-Type: application/json' -d '{}')"

R=$RANDOM$RANDOM
ID_PLAT=$(apply "$C1" 250000 0 "PLAT$R")
ID_VISA=$(apply "$C1" 100000 0 "VISA$R")
ID_LOW=$(apply "$C1" 30000 0 "LOW$R")
ID_GOLD=$(apply "$C1" 250000 2 "GOLD$R")
ID_GIVEN=$(apply "$C1" 30000 0 "GIVEN$R" 500)
check "duplicate active document -> 409" "409" "$(code -X POST $APP/api/applications -H "Authorization: Bearer $C1" -H 'Content-Type: application/json' -d "{\"firstName\":\"J\",\"lastName\":\"D\",\"dateOfBirth\":\"1990-05-10\",\"email\":\"a@b.com\",\"phone\":\"+911234567890\",\"employmentType\":\"SALARIED\",\"employerName\":\"A\",\"annualSalary\":1000,\"documentType\":\"PASSPORT\",\"documentNumber\":\"PLAT$R\"}")"
check "underage -> 422" "422" "$(code -X POST $APP/api/applications -H "Authorization: Bearer $C1" -H 'Content-Type: application/json' -d "{\"firstName\":\"J\",\"lastName\":\"D\",\"dateOfBirth\":\"$(date -d '10 years ago' +%F 2>/dev/null || echo 2020-01-01)\",\"email\":\"a@b.com\",\"phone\":\"+911234567890\",\"employmentType\":\"SALARIED\",\"employerName\":\"A\",\"annualSalary\":1000,\"documentType\":\"PASSPORT\",\"documentNumber\":\"KID$R\"}")"

echo "waiting for Kafka pipeline..."; sleep 6

check "250000, 0 cards -> APPROVED"  "APPROVED" "$(field "$C1" "$ID_PLAT" status)"
check "250000, 0 cards -> PLATINUM"  "PLATINUM" "$(field "$C1" "$ID_PLAT" cardType)"
check "250000, 0 cards -> score 500" "500"      "$(field "$C1" "$ID_PLAT" creditScore)"
check "100000 -> VISA"               "VISA"     "$(field "$C1" "$ID_VISA" cardType)"
check "100000 -> score 150"          "150"      "$(field "$C1" "$ID_VISA" creditScore)"
check "30000 -> docs required"       "ADDITIONAL_DOCUMENTS_REQUIRED" "$(field "$C1" "$ID_LOW" status)"
check "30000 -> score 50"            "50"       "$(field "$C1" "$ID_LOW" creditScore)"
check "2 cards -> GOLD"              "GOLD"     "$(field "$C1" "$ID_GOLD" cardType)"
check "2 cards -> score 300"         "300"      "$(field "$C1" "$ID_GOLD" creditScore)"
check "provided score 500 used as is" "PLATINUM" "$(field "$C1" "$ID_GIVEN" cardType)"

check "owner can read card"            "200" "$(code -H "Authorization: Bearer $C1" $CARD/api/cards/application/$ID_PLAT)"
check "other customer cannot read app" "404" "$(code -H "Authorization: Bearer $C2" $APP/api/applications/$ID_PLAT)"
check "other customer cannot read card" "404" "$(code -H "Authorization: Bearer $C2" $CARD/api/cards/application/$ID_PLAT)"
check "no card for low-score app"      "404" "$(code -H "Authorization: Bearer $C1" $CARD/api/cards/application/$ID_LOW)"

echo; echo "passed=$PASS failed=$FAIL"
echo "PIN change flow: start card-service with LOG_FIRST_PIN=true, copy cardNumber/firstTimePin from its console and call POST $CARD/api/cards/change-pin (see README)."
[ $FAIL -eq 0 ]
