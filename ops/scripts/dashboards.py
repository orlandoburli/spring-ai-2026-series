"""Writes the dashboard JSON. Edit here, then run: python3 ops/scripts/dashboards.py"""
import json
import pathlib

OUT = pathlib.Path(__file__).resolve().parents[1] / "grafana" / "dashboards"
PROM = {"type": "prometheus", "uid": "prometheus"}
DB = {"type": "grafana-postgresql-datasource", "uid": "procurement-db"}


def query(expr, legend="", ref="A"):
    return {"datasource": PROM, "expr": expr, "legendFormat": legend or "__auto", "refId": ref}


def panel(kind, title, targets, x, y, w, h, unit="short", stacked=False, **extra):
    custom = {"fillOpacity": 30, "stacking": {"mode": "normal" if stacked else "none"}}
    defaults = {"unit": unit, **extra.pop("defaults", {})}
    if kind == "timeseries":
        defaults["custom"] = custom
    return {"type": kind, "title": title, "datasource": targets[0]["datasource"], "targets": targets,
            "gridPos": {"x": x, "y": y, "w": w, "h": h},
            "fieldConfig": {"defaults": defaults, "overrides": []}, **extra}


def dashboard(uid, title, panels):
    for number, each in enumerate(panels, 1):
        each["id"] = number
    body = {"uid": uid, "title": title, "tags": ["procurement"], "schemaVersion": 41, "editable": False,
            "time": {"from": "now-30m", "to": "now"}, "refresh": "10s", "panels": panels}
    (OUT / f"{uid}.json").write_text(json.dumps(body, indent=2) + "\n")


QUESTIONS = 'sum(increase(procurement_questions_total[$__range]))'
HTTP = 'http_server_requests_milliseconds'
ASK = '{uri=~"/answer.*|/chat"}'

dashboard("procurement-overview", "Procurement: overview", [
    panel("stat", "Questions per minute",
          [query("sum(rate(procurement_questions_total[5m])) * 60")], 0, 0, 6, 4,
          defaults={"decimals": 1}),
    panel("stat", "Error rate",
          [query(f'sum(rate({HTTP}_count{{uri=~"/answer.*|/chat",status=~"5.."}}[$__range])) / '
                 f'sum(rate({HTTP}_count{ASK}[$__range])) or vector(0)')], 6, 0, 6, 4, "percentunit"),
    panel("stat", "p95 latency",
          [query(f"histogram_quantile(0.95, sum by (le) (rate({HTTP}_bucket{ASK}[$__range])))")],
          12, 0, 6, 4, "ms"),
    panel("stat", "Degraded answers",
          [query('(sum(increase(procurement_questions_total{degraded="true"}[$__range])) or vector(0))'
                 f" / {QUESTIONS}")], 18, 0, 6, 4, "percentunit"),
    panel("timeseries", "p95 latency by model call",
          [query("histogram_quantile(0.95, sum by (le, spring_ai_advisor_name) "
                 '(rate(spring_ai_advisor_milliseconds_bucket{spring_ai_advisor_name=~"model-call-.*"}[5m])))',
                 "{{spring_ai_advisor_name}}")], 0, 4, 24, 10, "ms", stacked=True),
    panel("timeseries", "Answers rejected by the checks",
          [query("sum by (reason) (increase(procurement_answer_rejected_total[5m]))", "{{reason}}")],
          0, 14, 12, 7),
    panel("stat", "Judge scores on sampled answers, since the app started",
          [query("sum(procurement_answer_faithfulness_sum) / sum(procurement_answer_faithfulness_count)",
                 "faithfulness"),
           query("sum(procurement_answer_relevance_sum) / sum(procurement_answer_relevance_count)",
                 "relevance", "B"),
           query("sum(procurement_answer_judged_total)", "answers judged", "C")],
          12, 14, 12, 7, defaults={"decimals": 1}),
])

PERCENTILES = """SELECT $__timeGroup(at, '1m') AS time,
  percentile_cont(0.5) WITHIN GROUP (ORDER BY list_cost_usd)::float AS "p50",
  percentile_cont(0.95) WITHIN GROUP (ORDER BY list_cost_usd)::float AS "p95"
FROM question_cost WHERE $__timeFilter(at) GROUP BY 1 ORDER BY 1"""
TOP = """SELECT at AS "time", session_id AS "session", list_cost_usd AS "list cost USD",
  cost_usd AS "charged USD", latency_ms / 1000.0 AS "latency", degraded, trace_id AS "trace"
FROM question_cost WHERE $__timeFilter(at) ORDER BY list_cost_usd DESC LIMIT 10"""
HOPS = """SELECT at AS "time", session_id AS "session",
  list_cost_usd - watcher_list_cost_usd AS "assistant USD", watcher_list_cost_usd AS "watcher USD",
  list_cost_usd AS "total USD", trace_id AS "trace"
FROM question_cost WHERE $__timeFilter(at) AND watcher_list_cost_usd > 0 ORDER BY at DESC LIMIT 10"""
TRACE = ('/explore?left=%7B%22datasource%22:%22tempo%22,%22queries%22:%5B%7B%22refId%22:%22A%22,'
         '%22queryType%22:%22traceql%22,%22query%22:%22${__value.raw}%22%7D%5D%7D')

dashboard("procurement-cost", "Procurement: cost", [
    panel("gauge", "Charged to the balance today, against the daily budget",
          [query("sum(procurement_budget_spent) / sum(procurement_budget_daily)")], 0, 0, 8, 8,
          "percentunit", defaults={"min": 0, "max": 1, "thresholds": {"mode": "absolute", "steps": [
              {"color": "green", "value": None}, {"color": "orange", "value": 0.8},
              {"color": "red", "value": 1}]}}),
    panel("timeseries", "Spend by stage, at list price",
          [query("sum by (stage) (increase(procurement_cost_list_total[1m]))", "{{stage}}")],
          8, 0, 16, 8, "currencyUSD", stacked=True),
    panel("timeseries", "Cost per question, at list price",
          [{"datasource": DB, "rawSql": PERCENTILES, "format": "time_series", "refId": "A"}], 0, 8, 12, 8,
          "currencyUSD"),
    panel("timeseries", "Spend by model, at list price",
          [query("sum by (model) (increase(procurement_cost_list_total[1m]))", "{{model}}")],
          12, 8, 12, 8, "currencyUSD", stacked=True),
    panel("timeseries", "Charged to the balance, by stage",
          [query('sum by (stage) (increase(procurement_cost_total{billing_source="balance"}[1m]))',
                 "{{stage}}")], 0, 16, 16, 6, "currencyUSD", stacked=True,
          description="Empty while the subscription covers the calls."),
    panel("stat", "Calls with no cost in the response",
          [query("sum(increase(procurement_cost_missing_total[$__range])) or vector(0)")], 16, 16, 8, 6),
    panel("table", "Most expensive questions",
          [{"datasource": DB, "rawSql": TOP, "format": "table", "refId": "A"}], 0, 22, 24, 10,
          defaults={"links": []}),
    panel("timeseries", "Spend by service, at list price",
          [query('sum(increase(procurement_cost_list_total{stage!="watcher"}[1m]))', "assistant"),
           query("sum(increase(watcher_cost_list_total[1m]))", "watcher", "B")],
          0, 32, 12, 8, "currencyUSD", stacked=True),
    panel("table", "Questions the watcher helped with: cost per hop",
          [{"datasource": DB, "rawSql": HOPS, "format": "table", "refId": "A"}], 12, 32, 12, 8),
])
table = json.loads((OUT / "procurement-cost.json").read_text())
for each in [panel for panel in table["panels"] if panel["type"] == "table"]:
    each["fieldConfig"]["overrides"] = [
        {"matcher": {"id": "byName", "options": "trace"}, "properties": [
            {"id": "links", "value": [{"title": "Open the trace", "url": TRACE}]}]},
        {"matcher": {"id": "byRegexp", "options": ".*USD"}, "properties": [
            {"id": "unit", "value": "currencyUSD"}, {"id": "decimals", "value": 5}]},
        {"matcher": {"id": "byName", "options": "latency"}, "properties": [
            {"id": "unit", "value": "s"}, {"id": "decimals", "value": 1}]},
    ]
(OUT / "procurement-cost.json").write_text(json.dumps(table, indent=2) + "\n")

GEN = "gen_ai_client_operation_milliseconds"
dashboard("procurement-provider", "Procurement: model provider", [
    panel("timeseries", "p95 latency by model",
          [query(f"histogram_quantile(0.95, sum by (le, gen_ai_request_model) (rate({GEN}_bucket[1m])))",
                 "{{gen_ai_request_model}}")], 0, 0, 12, 7, "ms"),
    panel("timeseries", "Failed calls per minute",
          [query(f'sum by (error) (rate({GEN}_count{{error!="none"}}[1m])) * 60', "{{error}}")],
          12, 0, 12, 7),
    panel("timeseries", "Retries by reason",
          [query("sum by (reason) (increase(procurement_model_retries_total[1m]))", "{{reason}}")],
          0, 7, 12, 7),
    panel("timeseries", "Calls waiting for the concurrency limit",
          [query("max(procurement_model_calls_waiting)", "waiting")], 12, 7, 12, 7),
    panel("timeseries", "Degraded answers by stage",
          [query("sum by (stage) (increase(procurement_degraded_total[1m]))", "{{stage}}")],
          0, 14, 24, 7),
])

dashboard("procurement-trace", "Procurement: one trace", [
    panel("traces", "One question",
          [{"datasource": {"type": "tempo", "uid": "tempo"}, "queryType": "traceql", "query": "$trace",
            "refId": "A"}], 0, 0, 24, 136),
])
trace = json.loads((OUT / "procurement-trace.json").read_text())
trace["templating"] = {"list": [{"type": "textbox", "name": "trace", "label": "Trace id"}]}
trace["time"] = {"from": "now-6h", "to": "now"}
(OUT / "procurement-trace.json").write_text(json.dumps(trace, indent=2) + "\n")
