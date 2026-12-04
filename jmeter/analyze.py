import argparse
import csv
from collections import Counter

parser = argparse.ArgumentParser(description="Проверка результатов JMeter")
parser.add_argument("jtl")
parser.add_argument("--node", choices=["both", "agency2"], default="both")
parser.add_argument("--timeline", action="store_true", help="Нагрузочный прогон по интервалам 5 с")
args = parser.parse_args()

with open(args.jtl, encoding="utf-8-sig", newline="") as stream:
    samples = list(csv.DictReader(stream))
probes = [row for row in samples if row["label"] == "probe"]
if args.timeline:
    if not probes:
        raise SystemExit("FAIL: JMeter не выполнил запросы через HAProxy")

    probes.sort(key=lambda row: int(row["timeStamp"]))
    start = int(probes[0]["timeStamp"])
    windows = {}
    for row in probes:
        window = (int(row["timeStamp"]) - start) // 5000
        windows.setdefault(window, []).append(row)

    print("Секунды  Запросы  agency1  agency2  Ошибки")
    for window in range(max(windows) + 1):
        requests = windows.get(window, [])
        successful = Counter(row["node"] for row in requests if row["success"] == "true")
        errors = len(requests) - sum(successful.values())
        print(f"{window * 5:2}–{(window + 1) * 5:<2} {len(requests):>8} "
              f"{successful['agency1']:>8} {successful['agency2']:>8} {errors:>7}")

    successful = Counter(row["node"] for row in probes if row["success"] == "true")
    failed = Counter(row["responseCode"] for row in probes if row["success"] != "true")
    print(f"Всего: {len(probes)}, успешные по репликам: {dict(successful)}, ошибки: {dict(failed)}")
    if any(row["success"] != "true" for row in samples if row["label"] != "probe"):
        raise SystemExit("FAIL: ошибка при подготовке или удалении тестовых данных")
    raise SystemExit()

nodes = Counter(row["node"] for row in probes)
errors = [row for row in samples if row["success"] != "true"]
expected = {"agency1", "agency2"} if args.node == "both" else {"agency2"}
print(f"Проверки через HAProxy: {len(probes)}, по репликам: {dict(nodes)}, ошибок: {len(errors)}")
if len(probes) != 12 or len(samples) != 19 or errors or set(nodes) != expected:
    raise SystemExit("FAIL: неполный прогон, ошибка запроса или неверная реплика")
print("PASS")
