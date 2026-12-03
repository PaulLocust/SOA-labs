#!/usr/bin/env bash
# Наполнение коллекции 10 тестовыми квартирами через POST /flats.
# Запускается на своём компьютере при открытом туннеле (как smoke-test.sh):
#   bash scripts/seed.sh
# Адрес первого сервиса можно переопределить: FLATS_URL=https://127.0.0.1:34811/api
# Каждый запуск добавляет квартиры заново (id новые), существующие не трогаются.
set -u

FLATS=${FLATS_URL:-https://127.0.0.1:34811/api}
FLATS=${FLATS%/}
BODY=$(mktemp)
trap 'rm -f "$BODY"' EXIT

if [ "$(curl -sk -m 10 -o /dev/null -w '%{http_code}' "$FLATS/flats")" = "000" ]; then
    echo "Сервис $FLATS недоступен - проверьте SSH-туннель на порт 34811" >&2
    exit 1
fi

CREATED=0
FAILED=0

# Кодирование UTF-8 побайтно. curl --data-urlencode не подходит: в Git Bash на Windows curl получает
# аргументы в кодировке cp1251, и кириллица уходит на сервер не в UTF-8.
urlencode() {
    local LC_ALL=C
    local s=$1 out= c hex i
    for ((i = 0; i < ${#s}; i++)); do
        c=${s:i:1}
        case $c in
            [a-zA-Z0-9.~_-]) out+=$c ;;
            *) printf -v hex '%%%02X' "'$c"; out+=$hex ;;
        esac
    done
    printf '%s' "$out"
}

# add название x y площадь цена балкон комнат отделка вид транспорт [дом год этажей квартир_на_этаже лифтов]
# Пустая строка - поле не передаётся (отделка, вид, этажность дома необязательны).
add() {
    local query="name=$(urlencode "$1")&coordinatesX=$2&coordinatesY=$3&area=$4&price=$5"
    query+="&balcony=$6&numberOfRooms=$7&transport=${10}"
    [ -n "$8" ] && query+="&furnish=$8"
    [ -n "$9" ] && query+="&view=$9"
    if [ $# -gt 10 ]; then
        query+="&houseName=$(urlencode "${11}")&houseYear=${12}"
        query+="&houseNumberOfFlatsOnFloor=${14}&houseNumberOfLifts=${15}"
        [ -n "${13}" ] && query+="&houseNumberOfFloors=${13}"
    fi
    local code
    code=$(curl -sk -m 30 -o "$BODY" -w '%{http_code}' -X POST "$FLATS/flats?$query")
    if [ "$code" = 201 ]; then
        CREATED=$((CREATED + 1))
        printf '  201  id %-4s %s\n' "$(sed -n 's:.*<id>\([0-9]*\)</id>.*:\1:p' "$BODY")" "$1"
    else
        FAILED=$((FAILED + 1))
        printf '  %s  %s: %s\n' "$code" "$1" "$(sed -n 's:.*<message>\([^<]*\)</message>.*:\1:p' "$BODY")"
    fi
}

echo "Добавление квартир в $FLATS"
add "Студия у метро"            12.5  -30    28   4500000  false 1 LITTLE   YARD     ENOUGH "ЖК Северный"            2019 25 8 3
add "Двушка на Васильевском"    30    45.2   54   9800000  true  2 NONE     NORMAL   ENOUGH "Дом на Среднем"         1965 5  4 1
add "Трёшка с видом на парк"    100.75 -120  78   14500000 true  3 DESIGNER GOOD     FEW    "ЖК Парковый"            2021 17 6 2
add "Пентхаус"                  607   0      210  65000000 true  5 DESIGNER GOOD     FEW    "Башня на набережной"    2023 40 2 4
add "Однушка без ремонта"       -50   -559.5 33   3900000  false 1 BAD      TERRIBLE NONE
add "Квартира в сталинке"       250   300    92   17000000 false 3 LITTLE   NORMAL   ENOUGH "Сталинка на Московском" 1954 "" 3 1
add "Евродвушка"                75    15     42   7200000  true  2 ""       YARD     ENOUGH "ЖК Северный"            2019 25 8 3
add "Лофт"                      410.3 -10    120  23000000 false 2 DESIGNER ""       FEW
add "Комната в коммуналке"      5     5      18   1900000  false 1 BAD      BAD      NONE   "Доходный дом"           1902 4  5 1
add "Семейная четырёхкомнатная" 180   -200   115  21000000 true  4 NONE     GOOD     ENOUGH "ЖК Парковый"            2021 17 6 2

echo "Добавлено: $CREATED, ошибок: $FAILED"
[ "$FAILED" -eq 0 ]
