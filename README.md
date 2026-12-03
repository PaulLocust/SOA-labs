# СОА · Лабораторная работа №3

[Открыть приложение на helios](https://se.ifmo.ru/~s409517/soa-lab/)

Два Java-сервиса работают в WildFly на FreeBSD. Университетский веб-сервер
отдаёт статический интерфейс из ~/public_html/soa-lab. Запросы к /api и /agency
в этой папке передаёт PHP-прокси. Прокси обращается к локальным HTTPS-портам
и проверяет самоподписанный сертификат. Страница работает без SSH-туннеля.

| Каталог | Содержимое |
| --- | --- |
| services/flats | Spring MVC и EJB сервиса квартир |
| services/agency | JAX-RS и EJB агентства |
| frontend | HTML, CSS, JS и PHP-прокси |
| deploy | Конфигурация и запуск на FreeBSD |
| jmeter | План проверки балансировки и переключения |
| openapi | Спецификации предыдущих работ |

У каждого сервиса два модуля: web (WAR) и business (EJB JAR). POM сервиса
собирает их в EAR. Модуль web вызывает Remote-интерфейс через JNDI.
Stateless-компоненты FlatBean и AgencyBean содержат бизнес-логику,
а Singleton-компонент FlatRepository хранит общую коллекцию в памяти.
При перезапуске flats коллекция очищается.

При запуске flats регистрируется в Consul. Агентство запрашивает адрес
здорового экземпляра и обращается к нему по HTTPS. HAProxy распределяет
запросы между agency1 и agency2 и исключает узел после двух неудачных
проверок подряд. Реплики запускаются в отдельных процессах WildFly
с отдельными пулами EJB. Пул создаёт экземпляры по мере вызовов до
EJB_POOL_MAX (16 по умолчанию).

## Сборка и обновление

Сборка выполняется локально на Java 17+:

    .\mvnw.cmd clean package

В Linux или Git Bash используйте ./mvnw clean package. Команды для обновления
существующей установки на helios, из корня проекта:

    ssh -p 2222 s409517@helios.cs.ifmo.ru "mkdir -p ~/soa-lab/artifacts"
    scp -P 2222 -r deploy frontend scripts s409517@helios.cs.ifmo.ru:~/soa-lab/
    scp -P 2222 services/flats/target/flats-ear.ear services/agency/target/agency-ear.ear s409517@helios.cs.ifmo.ru:~/soa-lab/artifacts/
    ssh -p 2222 s409517@helios.cs.ifmo.ru

На helios:

    cd ~/soa-lab
    sh deploy/stop.sh
    sh deploy/setup.sh
    sh deploy/start.sh
    sh deploy/publish.sh
    sh deploy/status.sh

Первый старт занимает около 30 секунд. Для перезапуска только агентства
передайте agency1 или agency2 в stop.sh и start.sh. Журналы в runtime/logs/.
Файл .env в корне установки содержит порты и настройки. Пароль TLS создаётся
при настройке, файл закрыт правами 600.

Порты на localhost: flats 24811, HAProxy 24812, agency1 24821, agency2 24822,
Consul HTTP 24830. Consul также использует 24831–24833, WildFly 24835–24843
для служебных интерфейсов. HTTP для REST API отключён.

## Нативные зависимости

На текущем helios уже установлены Java 21, WildFly 41.0.1.Final, Consul 1.21.5
и HAProxy 3.2.28. Consul и HAProxy находятся в ~/soa-lab/runtime/bin.
Чтобы уложиться в квоту, установка использует дистрибутив WildFly из ЛР2.
Новые каталоги данных, JAR, логи и конфигурации находятся в ~/soa-lab/runtime.

При установке в другой учётной записи скопируйте deploy/.env.example в .env.
Укажите путь к WildFly 41.0.1.Final (WILDFLY_HOME), Consul для FreeBSD amd64
(CONSUL_BIN) и HAProxy с OpenSSL (HAPROXY_BIN). Если WildFly уже использован
другой лабораторной, задайте WILDFLY_CONFIG с чистым standalone.xml.
Подойдут официальный архив Consul и сборка HAProxy на FreeBSD командой
gmake -j2 TARGET=freebsd USE_OPENSSL=1. Исходники и архивы можно распаковать
во временном каталоге, чтобы не расходовать квоту дома.

## Проверки

Веб-интерфейс доступен по ссылке выше. Для прямой проверки API и JMeter откройте
туннель на своей машине:

    ssh -p 2222 -N -o ExitOnForwardFailure=yes -L 34811:127.0.0.1:24811 -L 34812:127.0.0.1:24812 s409517@helios.cs.ifmo.ru

После этого в Git Bash:

    bash scripts/smoke-test.sh

Для заполнения коллекции десятью тестовыми квартирами используйте bash scripts/seed.sh.
Инструкция JMeter и результаты находятся в [jmeter/README.md](jmeter/README.md).
