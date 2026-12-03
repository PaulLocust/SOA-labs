# JMeter · проверка переключения реплик

План failover.jmx рассчитан на JMeter 5.6.3. Один поток выполняет 12 запросов
через HAProxy с интервалом примерно в секунду. План создаёт три квартиры,
проверяет HTTP 200 и ID самой дорогой квартиры. Затем удаляет свои записи.
В JTL сохраняется заголовок X-Node-ID.

Из корня проекта при открытом SSH-туннеле на порты 34811 и 34812:

    mkdir -p jmeter/results
    jmeter -n -t jmeter/failover.jmx -q jmeter/jmeter.properties -l jmeter/results/baseline.jtl
    python jmeter/analyze.py jmeter/results/baseline.jtl

В нормальном режиме анализатор ожидает ответы от обеих реплик.

Затем на helios выполните cd ~/soa-lab и sh deploy/stop.sh agency1.
Дождитесь в runtime/logs/haproxy.log сообщения о переходе agency1 в DOWN.
Повторите тест с ожиданием ответов только от agency2:

    jmeter -n -t jmeter/failover.jmx -q jmeter/jmeter.properties -Jnode=agency2 -l jmeter/results/failover.jtl
    python jmeter/analyze.py jmeter/results/failover.jtl --node agency2

Верните реплику командой sh deploy/start.sh agency1. После UP повторите
обычный тест с новым именем JTL. Для каждого прогона нужен новый файл.
При желании добавьте к JMeter -e -o jmeter/results/html, чтобы получить HTML-отчёт.

## Результат на helios

2 декабря 2026 года выполнены три прогона JMeter 5.6.3 через SSH-туннель.

| Состояние | agency1 | agency2 | Ошибок |
| --- | ---: | ---: | ---: |
| Обе реплики работают | 6 | 6 | 0 |
| agency1 остановлена | 0 | 12 | 0 |
| agency1 вернулась в балансировку | 6 | 6 | 0 |

Все 36 запросов вернули HTTP 200 и ID ожидаемой квартиры. HAProxy отметил
переходы agency1 в DOWN и обратно в UP. Все тестовые квартиры удалены.
