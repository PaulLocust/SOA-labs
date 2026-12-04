# JMeter · проверка переключения реплик

План `failover.jmx` рассчитан на JMeter 5.6.3. Открытая группа потоков
планирует в среднем 400 запросов в секунду через HAProxy в течение 60 секунд,
около 24 000 запросов за прогон. Затем она даёт начатым запросам до 12 секунд
на завершение. План создаёт три квартиры, проверяет HTTP 200 и ID самой
дорогой квартиры, затем удаляет свои записи. Имя ответившей реплики из
`X-Node-ID` сохраняется в колонке `node` файла JTL.

Из корня проекта при открытом SSH-туннеле на порты 34811 и 34812:

    jmeter -t jmeter/failover.jmx -q jmeter/jmeter.properties

В GUI откройте **Summary Report** и укажите в **Filename** новый файл JTL
перед каждым прогоном. Запустите весь план кнопкой **Start**. Строка `probe`
показывает статистику запросов через HAProxy.

1. Выполните первый прогон, когда обе реплики запущены со штатным `-Xmx192m`.
2. Для второго прогона перезапустите только `agency1` на helios:

   ```sh
   cd ~/soa-lab
   unset _JAVA_OPTIONS
   sh deploy/stop.sh agency1
   WILDFLY_JAVA_OPTS='-Xms48m -Xmx96m -XX:MaxMetaspaceSize=176m -XX:CompressedClassSpaceSize=32m -XX:ReservedCodeCacheSize=48m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError' \
     sh deploy/start.sh agency1
   ```

3. Дождитесь перехода `agency1` в `UP` в `runtime/logs/haproxy.log`
   и повторите тест. Сверьте распределение ответов каждые пять секунд:

   ```sh
   python jmeter/analyze.py jmeter/results/baseline.jtl --timeline
   python jmeter/analyze.py jmeter/results/failover.jtl --timeline
   ```

При OOM журнал `runtime/logs/agency1.log` покажет причину выхода JVM. Журнал
HAProxy должен показать `agency1 is DOWN`, а следующие интервалы JTL — ответы
от `agency2`. После прогона верните штатный лимит командами
`sh deploy/stop.sh agency1` и `sh deploy/start.sh agency1`.

## Ранее выполненная проверка на 12 запросах

2 декабря 2026 года выполнены три прогона JMeter 5.6.3 через SSH-туннель.

| Состояние | agency1 | agency2 | Ошибок |
| --- | ---: | ---: | ---: |
| Обе реплики работают | 6 | 6 | 0 |
| agency1 остановлена | 0 | 12 | 0 |
| agency1 вернулась в балансировку | 6 | 6 | 0 |

Все 36 запросов вернули HTTP 200 и ID ожидаемой квартиры. HAProxy отметил
переходы agency1 в DOWN и обратно в UP. Все тестовые квартиры удалены.
