#!/bin/bash
# Creates two Kibana alerting rules to demonstrate structured vs plain text alerting.
# Run after docker-compose up and ./gradlew run

KIBANA="http://localhost:5601"
HEADERS='-H "kbn-xsrf: true" -H "Content-Type: application/json"'

echo "Waiting for Kibana..."
until curl -s "$KIBANA/api/status" | grep -q '"overall":{"level":"available"'; do sleep 3; done
echo "Kibana is ready."

# ============================================================
# Create data views
# ============================================================
echo ""
echo "Creating data views..."

curl -s -X POST "$KIBANA/api/data_views/data_view" \
  -H "kbn-xsrf: true" -H "Content-Type: application/json" \
  -d '{
    "data_view": {
      "title": "app-structured-*",
      "name": "Structured Logs",
      "timeFieldName": "@timestamp"
    }
  }' > /dev/null 2>&1

curl -s -X POST "$KIBANA/api/data_views/data_view" \
  -H "kbn-xsrf: true" -H "Content-Type: application/json" \
  -d '{
    "data_view": {
      "title": "app-plain-*",
      "name": "Plain Text Logs",
      "timeFieldName": "@timestamp"
    }
  }' > /dev/null 2>&1

echo "Data views created: 'Structured Logs' and 'Plain Text Logs'"

# ============================================================
# STRUCTURED ALERT: Simple field-based query
# ============================================================
echo ""
echo "Creating STRUCTURED alert rule..."
echo "  Query: errorCode.keyword == PAYMENT_DECLINED"
echo "  This is a precise field match — no regex, no false positives."

curl -s -X POST "$KIBANA/api/alerting/rule" \
  -H "kbn-xsrf: true" -H "Content-Type: application/json" \
  -d '{
    "name": "[STRUCTURED] Payment Declined Alert",
    "rule_type_id": ".es-query",
    "consumer": "alerts",
    "schedule": { "interval": "1m" },
    "params": {
      "index": ["app-structured-*"],
      "timeField": "@timestamp",
      "esQuery": "{\"query\":{\"bool\":{\"must\":[{\"term\":{\"errorCode.keyword\":\"PAYMENT_DECLINED\"}}],\"filter\":[{\"range\":{\"@timestamp\":{\"gte\":\"now-5m\"}}}]}}}",
      "timeWindowSize": 5,
      "timeWindowUnit": "m",
      "threshold": [0],
      "thresholdComparator": ">",
      "size": 100,
      "searchType": "esQuery"
    },
    "actions": [],
    "tags": ["structured", "demo"]
  }' 2>&1 | python3 -c "
import sys, json
r = json.load(sys.stdin)
if 'id' in r:
    print(f\"  ✅ Created: {r['name']} (id: {r['id']})\")
else:
    print(f\"  ⚠️  {r.get('message', r)}\")
"

# ============================================================
# PLAIN TEXT ALERT: Must search inside the message string
# ============================================================
echo ""
echo "Creating PLAIN TEXT alert rule..."
echo "  Query: match_phrase on app_message containing 'errorCode=PAYMENT_DECLINED'"
echo "  This is a text search inside a blob — fragile, can false-positive."

curl -s -X POST "$KIBANA/api/alerting/rule" \
  -H "kbn-xsrf: true" -H "Content-Type: application/json" \
  -d '{
    "name": "[PLAIN TEXT] Payment Declined Alert",
    "rule_type_id": ".es-query",
    "consumer": "alerts",
    "schedule": { "interval": "1m" },
    "params": {
      "index": ["app-plain-*"],
      "timeField": "@timestamp",
      "esQuery": "{\"query\":{\"bool\":{\"must\":[{\"match_phrase\":{\"app_message\":\"errorCode=PAYMENT_DECLINED\"}}],\"filter\":[{\"range\":{\"@timestamp\":{\"gte\":\"now-5m\"}}}]}}}",
      "timeWindowSize": 5,
      "timeWindowUnit": "m",
      "threshold": [0],
      "thresholdComparator": ">",
      "size": 100,
      "searchType": "esQuery"
    },
    "actions": [],
    "tags": ["plain-text", "demo"]
  }' 2>&1 | python3 -c "
import sys, json
r = json.load(sys.stdin)
if 'id' in r:
    print(f\"  ✅ Created: {r['name']} (id: {r['id']})\")
else:
    print(f\"  ⚠️  {r.get('message', r)}\")
"

echo ""
echo "============================================================"
echo "Both alerts created. Open Kibana to compare:"
echo "  http://localhost:5601/app/management/insightsAndAlerting/triggersActions/rules"
echo ""
echo "KEY DIFFERENCE:"
echo "  STRUCTURED: { \"term\": { \"errorCode.keyword\": \"PAYMENT_DECLINED\" } }"
echo "    → Exact field match. Can also add: gateway=stripe, userId=USR-123"
echo "    → Each field is independently filterable"
echo ""
echo "  PLAIN TEXT:  { \"match_phrase\": { \"app_message\": \"errorCode=PAYMENT_DECLINED\" } }"
echo "    → Searching inside a string blob. Cannot filter by gateway"
echo "    → without a second match_phrase. Breaks if log format changes."
echo "============================================================"
