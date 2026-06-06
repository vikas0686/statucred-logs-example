# Structured Logging vs Plain Text Logging — A Hands-On Demo

This project demonstrates **why structured logging is superior** to plain text logging for observability, debugging, and alerting. It uses a real ELK stack (Elasticsearch, Logstash, Kibana, Filebeat) so you can see the difference firsthand.

---

## Table of Contents

- [The Problem](#the-problem)
- [What Is Structured Logging?](#what-is-structured-logging)
- [Why a Logging Wrapper?](#why-a-logging-wrapper)
- [Project Structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Setup & Run](#setup--run)
- [Where to See Logs](#where-to-see-logs)
- [Where to See Alerts](#where-to-see-alerts)
- [The Same Event — Two Ways](#the-same-event--two-ways)
- [Why Structured Logging Wins](#why-structured-logging-wins)
- [Kibana Queries — The Real Difference](#kibana-queries--the-real-difference)
- [Alerting — The Real Difference](#alerting--the-real-difference)
- [Cleanup](#cleanup)

---

## The Problem

Every application produces logs. The question is: **can you actually use them when something goes wrong?**

Consider a payment failure. Your on-call engineer gets paged at 3 AM. They need to answer:
- Which user was affected?
- Which payment gateway failed?
- What was the error code?
- How many times has this happened in the last hour?

With **plain text logs**, the answer is buried inside a string. You need regex, Grok patterns, or manual eyeballing.

With **structured logs**, every piece of data is a searchable field. You type `errorCode: "PAYMENT_DECLINED"` in Kibana and get your answer instantly.

---

## What Is Structured Logging?

**Plain text logging** — everything is one string:
```
2026-03-17 17:19:09 [main] ERROR PlainLoggingExample - Payment processing failed for userId=USR-123, orderId=ORD-456, errorCode=PAYMENT_DECLINED, gateway=stripe, amount=299.99
```

**Structured logging** — every piece of data is a separate, queryable field:
```json
{
  "app_message": "Payment processing failed",
  "app_level": "ERROR",
  "userId": "USR-123",
  "orderId": "ORD-456",
  "errorCode": "PAYMENT_DECLINED",
  "gateway": "stripe",
  "amount": "299.99"
}
```

Both contain the same information. The difference is what you can **do** with it.

---

## Why a Logging Wrapper?

This project includes a `StructuredLogger` wrapper built on top of SLF4J 2.x's `LoggingEventBuilder`. You might ask: why not just use SLF4J directly?

### The Consistency Problem

Without a wrapper, every developer logs differently:

```java
// Developer A — key=value in the message
log.error("Payment failed for userId=123, errorCode=PAYMENT_DECLINED");

// Developer B — different format, different key names
log.error("payment failure | user: 123 | error: PAYMENT_DECLINED");

// Developer C — forgets context entirely
log.error("Payment failed");

// Developer D — uses MDC but forgets to clean up
MDC.put("userId", "123");
log.error("Payment failed");
// forgot MDC.remove() → userId leaks into every subsequent log line
```

None of these produce consistent, queryable structured data. Your Kibana dashboards and alerts break because there's no standard.

### The Wrapper Solution

The `StructuredLogger` enforces a single pattern across the entire team:

```java
log.error("Payment failed")
   .data("userId", "USR-123")
   .data("errorCode", "PAYMENT_DECLINED")
   .data("gateway", "stripe")
   .log();
```

Every developer uses the same fluent API. Every key-value pair ends up as a structured field. No variation, no drift.

### What the Wrapper Does Internally

It uses SLF4J 2.x's `LoggingEventBuilder` with `addKeyValue()`:

```java
public LogEntry data(String key, Object value) {
    builder.addKeyValue(key, value);  // scoped to this single log event
    return this;
}

public void log() {
    builder.log(message);  // no cleanup needed, no thread-safety issues
}
```

This is better than the older MDC approach because:

| Aspect | MDC (old way) | LoggingEventBuilder (this wrapper) |
|---|---|---|
| Scope | Thread-local — leaks if you forget cleanup | Scoped to single log event — can't leak |
| Thread safety | Must manually `put()` and `remove()` in try/finally | Automatic — no cleanup code needed |
| API | Imperative — easy to forget or misuse | Fluent — hard to use wrong |
| Code review | Reviewer must check for MDC cleanup | Nothing to check — it's safe by design |

### What You Can Enforce via the Wrapper

In a real codebase, you can extend the wrapper to:
- **Require certain fields** — e.g. every ERROR log must have `errorCode`
- **Validate values** — e.g. `userId` must match a pattern
- **Add common fields automatically** — e.g. `service`, `environment`, `traceId`
- **Ban raw SLF4J usage** — via a linting rule that flags direct `log.info()` calls

The wrapper becomes your team's logging contract. New developers can't accidentally produce unstructured logs — the API simply doesn't allow it.

---

## Project Structure

```
statucred-logs-example/
├── build.gradle                    # Java 17, SLF4J 2.x, Log4j2, Jackson
├── docker-compose.yml              # ELK stack (ES, Logstash, Kibana, Filebeat)
├── setup-alerts.sh                 # Creates both alert rules in Kibana
│
├── elk/
│   ├── filebeat/filebeat.yml       # Ships both log files to Logstash
│   ├── logstash/logstash.conf      # Routes structured → one index, plain → another
│   └── kibana/kibana.yml           # Kibana config with alerting enabled
│
├── logs/                           # Generated at runtime
│   ├── app-structured.log          # JSON — one object per line
│   └── app-plain.log               # Plain text — one string per line
│
└── src/main/java/com/example/logging/
    ├── Main.java                   # Entry point — runs both examples
    ├── wrapper/
    │   └── StructuredLogger.java   # Fluent API: .info("msg").data("k","v").log()
    ├── structured/
    │   └── StructuredLoggingExample.java
    └── plain/
        └── PlainLoggingExample.java
```

---

## Prerequisites

- **Java 17+**
- **Gradle 8+** (or use the included wrapper `./gradlew`)
- **Docker & Docker Compose**

---

## Setup & Run

### Step 1: Create the `.env` file

```bash
cp .env.example .env
```

Then edit `.env` and set a 32-character encryption key (or leave the default for local dev):

```
KIBANA_ENCRYPTION_KEY=a7f3k9m2p8x4r1v6w0n5c3y8b6t4e2h9
```

> **Note:** The `.env` file is gitignored. Never commit secrets to the repo.

### Step 2: Start the ELK stack

```bash
docker-compose up -d
```

Wait ~30 seconds for Elasticsearch to become healthy. You can check:

```bash
docker-compose ps
```

All 4 containers should show `Up` (elasticsearch should show `healthy`).

### Step 3: Run the Java app

```bash
./gradlew run
```

This generates two log files:
- `logs/app-structured.log` — JSON format
- `logs/app-plain.log` — plain text format

Filebeat automatically picks up both files and ships them to Elasticsearch via Logstash.

### Step 4: Create alert rules and data views in Kibana

```bash
./setup-alerts.sh
```

This creates:
- Two **data views** in Kibana (one per log type)
- Two **alert rules** (one querying structured fields, one searching plain text)

### Step 5: Explore

Run the app multiple times to generate more log data:

```bash
./gradlew run
```

Each run appends new log lines. Filebeat ships them automatically — no restart needed.

---

## Where to See Logs

### Structured Logs (JSON with discrete fields)

**Kibana Discover:**
1. Open [http://localhost:5601/app/discover](http://localhost:5601/app/discover)
2. Select data view: **Structured Logs** (top-left dropdown)
3. Set time range to **Last 1 hour** (top-right)
4. You'll see fields like `userId`, `errorCode`, `gateway`, `orderId` as separate columns

**Elasticsearch directly:**
```bash
curl -s 'http://localhost:9200/app-structured-*/_search?pretty&size=5'
```

### Plain Text Logs (single message string)

**Kibana Discover:**
1. Open [http://localhost:5601/app/discover](http://localhost:5601/app/discover)
2. Select data view: **Plain Text Logs**
3. Set time range to **Last 1 hour**
4. You'll see only `app_message` — one big string with everything mashed together

**Elasticsearch directly:**
```bash
curl -s 'http://localhost:9200/app-plain-*/_search?pretty&size=5'
```

---

## Where to See Alerts

**Kibana Rules page (both alerts):**

[http://localhost:5601/app/management/insightsAndAlerting/triggersActions/rules](http://localhost:5601/app/management/insightsAndAlerting/triggersActions/rules)

You'll see two rules:
- `[STRUCTURED] Payment Declined Alert` — status should be **Active** (firing)
- `[PLAIN TEXT] Payment Declined Alert` — status should be **Active** (firing)

Click into each rule to see:
- The ES query it uses
- Execution history
- Matched documents

---

## The Same Event — Two Ways

Both loggers record the exact same payment failure. Here's what lands in Elasticsearch:

### Structured Log Document

```json
{
  "app_message": "Payment processing failed",
  "app_level": "ERROR",
  "app_logger": "com.example.logging.structured.StructuredLoggingExample",
  "userId": "USR-123",
  "orderId": "ORD-456",
  "errorCode": "PAYMENT_DECLINED",
  "gateway": "stripe",
  "amount": "299.99",
  "@timestamp": "2026-03-17T11:49:46.590Z"
}
```

Every field is **independently indexed and queryable**.

### Plain Text Log Document

```json
{
  "app_message": "2026-03-17 17:19:09.770 [main] ERROR PlainLoggingExample - Payment processing failed for userId=USR-123, orderId=ORD-456, errorCode=PAYMENT_DECLINED, gateway=stripe, amount=299.99",
  "@timestamp": "2026-03-17T11:49:46.590Z"
}
```

Everything is **one opaque string**. The data is there, but Elasticsearch can't distinguish `userId` from `orderId` from `gateway` — it's all just text inside `app_message`.

---

## Why Structured Logging Wins

### 1. Searching & Filtering

| Task | Structured | Plain Text |
|---|---|---|
| Find all errors for user USR-123 | `userId: "USR-123"` ✅ | `app_message: *USR-123*` (full-text, slow) ⚠️ |
| Find payment declines on Stripe | `errorCode: "PAYMENT_DECLINED" AND gateway: "stripe"` ✅ | `app_message: *PAYMENT_DECLINED* AND app_message: *stripe*` (can false-positive) ❌ |
| Find orders over $200 | Not possible without numeric type, but field exists ⚠️ | Completely impossible ❌ |

### 2. Aggregations & Dashboards

With structured logs you can build Kibana dashboards that:
- Count errors **grouped by errorCode** → pie chart
- Count failures **grouped by gateway** → bar chart
- Track login failures **per userId** → table

With plain text? None of this works without writing Grok/Dissect parsers in Logstash — which are fragile and break when log format changes.

### 3. Alerting

This is where the difference is most impactful. See the next section.

### 4. Debugging at 3 AM

When you're on-call and something breaks:

**Structured:** Type `errorCode: "PAYMENT_DECLINED" AND gateway: "stripe"` → instant results with all context fields visible as columns.

**Plain text:** Type `*PAYMENT_DECLINED*` → get a wall of text → manually read each line → hope the format is consistent → miss the one that matters.

### 5. Log Format Changes

**Structured:** Add a new `.data("region", "us-east-1")` call → it automatically becomes a new indexed field in ES. Zero config changes.

**Plain text:** Change `errorCode=X` to `error_code: X` in the log message → every Grok pattern, every regex alert, every dashboard breaks silently.

---

## Kibana Queries — The Real Difference

Open [Kibana Discover](http://localhost:5601/app/discover) and try these:

### On Structured Logs data view

These work because each key is a real ES field:

```
errorCode: "PAYMENT_DECLINED"
```
```
userId: "USR-123" AND app_level: "ERROR"
```
```
gateway: "stripe"
```
```
errorCode: "AUTH_FAILED" AND ipAddress: "192.168.1.42"
```

### On Plain Text Logs data view

You only have `app_message` to work with:

```
app_message: *PAYMENT_DECLINED*
```

That's it. You can't filter by `gateway` independently. You can't combine `errorCode` AND `userId` as separate field queries. It's all substring matching inside one blob.

---

## Alerting — The Real Difference

Both alerts are visible at:
[http://localhost:5601/app/management/insightsAndAlerting/triggersActions/rules](http://localhost:5601/app/management/insightsAndAlerting/triggersActions/rules)

### Structured Alert

**Query:**
```json
{
  "query": {
    "bool": {
      "must": [
        { "term": { "errorCode.keyword": "PAYMENT_DECLINED" } }
      ]
    }
  }
}
```

- Exact field match — no false positives
- Want to also alert only for Stripe? Add `{ "term": { "gateway.keyword": "stripe" } }`
- Want to alert for a specific user? Add `{ "term": { "userId.keyword": "USR-123" } }`
- Each field is independently combinable

### Plain Text Alert

**Query:**
```json
{
  "query": {
    "bool": {
      "must": [
        { "match_phrase": { "app_message": "errorCode=PAYMENT_DECLINED" } }
      ]
    }
  }
}
```

- Searching inside a string blob
- If someone changes the log from `errorCode=PAYMENT_DECLINED` to `error_code: PAYMENT_DECLINED`, this alert **silently stops working**
- Can't filter by `gateway` without adding another `match_phrase`
- Can false-positive if another log message happens to contain the text "errorCode=PAYMENT_DECLINED" in a different context

### The Bottom Line

| Aspect | Structured Alert | Plain Text Alert |
|---|---|---|
| Query type | Exact field match (`term`) | Substring search (`match_phrase`) |
| False positives | None — field must equal exact value | Possible — any message containing the text matches |
| Composability | Combine any fields freely | Each new condition = another fragile `match_phrase` |
| Maintenance | Add new fields in code, they auto-index | Change log format → alert breaks silently |
| On-call confidence | High — you know exactly what matched | Low — did it match the right thing? |

---

## How It Works Under the Hood

```
Java App
  ├── StructuredLogger → LoggingEventBuilder.addKeyValue() → Log4j2 → JsonTemplateLayout → logs/app-structured.log (JSON)
  └── SLF4J Logger     → Log4j2 → PatternLayout                                         → logs/app-plain.log (text)
         │
    Filebeat (watches both files, tags each with log_type)
         │
    Logstash
      ├── log_type=structured → parse JSON, promote fields to top level → app-structured-* index
      └── log_type=plain      → keep raw message as-is                  → app-plain-* index
         │
    Elasticsearch (two separate indices)
         │
    Kibana
      ├── Structured Logs data view → fields: userId, errorCode, gateway, orderId, amount...
      └── Plain Text Logs data view → fields: app_message (one string)
```

---

## Cleanup

```bash
# Stop ELK stack and remove volumes
docker-compose down -v

# Remove generated logs
rm -rf logs/
```
---
## Lessons Learned

The biggest challenge wasn't generating structured logs.

The challenge was enforcing consistency across teams.

Without a common logging contract, dashboards, alerts and operational tooling become fragile.

---

## Key Takeaway

> **Structured logging doesn't cost more to write. It costs the same number of lines of code. But it gives you searchable, filterable, alertable data for free — while plain text gives you a string you have to parse every time you need it.**

```java
// Plain text — data is buried
log.error("Payment failed for userId=USR-123, errorCode=PAYMENT_DECLINED, gateway=stripe");

// Structured — same effort, infinitely more useful
log.error("Payment failed")
   .data("userId", "USR-123")
   .data("errorCode", "PAYMENT_DECLINED")
   .data("gateway", "stripe")
   .log();
```

Both lines take the same time to write. Only one of them lets you build dashboards, alerts, and queries without regex.
