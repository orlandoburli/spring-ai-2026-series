"""Writes the alert rules. Edit here, then run: python3 ops/scripts/alerts.py"""
import json
import pathlib

OUT = pathlib.Path(__file__).resolve().parents[1] / "grafana" / "provisioning" / "alerting"


def rule(uid, title, expr, above, waiting, summary):
    return {"uid": uid, "title": title, "condition": "C", "for": waiting, "noDataState": "OK",
            "annotations": {"summary": summary}, "data": [
                {"refId": "A", "datasourceUid": "prometheus", "relativeTimeRange": {"from": 900, "to": 0},
                 "model": {"refId": "A", "expr": expr, "instant": True}},
                {"refId": "C", "datasourceUid": "__expr__",
                 "model": {"refId": "C", "type": "threshold", "expression": "A",
                           "conditions": [{"evaluator": {"type": "gt", "params": [above]}}]}}]}


RULES = [
    rule("budget-80", "Daily budget above 80%",
         "sum(procurement_budget_spent) / sum(procurement_budget_daily)", 0.8, "0s",
         "More than 80% of DAILY_BUDGET_USD is spent."),
    rule("degraded-10", "More than 10% of answers degraded",
         'sum(increase(procurement_questions_total{degraded="true"}[15m])) '
         "/ sum(increase(procurement_questions_total[15m]))", 0.1, "15m",
         "A helper stage keeps failing. See the provider dashboard."),
    rule("provider-errors-5", "Provider 429 or 5xx above 5%",
         "sum(rate(gen_ai_client_operation_milliseconds_count"
         '{error=~"RateLimitException|InternalServerException"}[10m])) '
         "/ sum(rate(gen_ai_client_operation_milliseconds_count[10m]))", 0.05, "10m",
         "The provider is rate limiting or failing."),
    rule("ingest-stale", "Ingestion has not succeeded for two runs",
         "time() - max by (task) (last_over_time(procurement_ingest_last_success[30d]))", 172800, "0s",
         "The jobs run daily: the last success is more than two days old."),
]

group = {"orgId": 1, "name": "procurement", "folder": "Procurement assistant", "interval": "1m",
         "rules": RULES}
# JSON is valid YAML, which is what Grafana reads here.
(OUT / "procurement.yaml").write_text(json.dumps({"apiVersion": 1, "groups": [group]}, indent=2) + "\n")
