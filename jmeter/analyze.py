import argparse
import csv
from collections import Counter

parser = argparse.ArgumentParser(description="Проверка результатов JMeter")
parser.add_argument("jtl")
parser.add_argument("--node", choices=["both", "agency2"], default="both")
args = parser.parse_args()

with open(args.jtl, encoding="utf-8-sig", newline="") as stream:
    samples = list(csv.DictReader(stream))
probes = [row for row in samples if row["label"] == "probe"]
nodes = Counter(row["node"] for row in probes)
errors = [row for row in samples if row["success"] != "true"]
expected = {"agency1", "agency2"} if args.node == "both" else {"agency2"}
print(f"Проверки через HAProxy: {len(probes)}, по репликам: {dict(nodes)}, ошибок: {len(errors)}")
if len(probes) != 12 or len(samples) != 19 or errors or set(nodes) != expected:
    raise SystemExit("FAIL: неполный прогон, ошибка запроса или неверная реплика")
print("PASS")
