#!/usr/bin/env bash
# Проверка всех эндпоинтов обоих сервисов и клиента через curl.
# Запускается на своём компьютере после проброса портов:
#   ssh -p 2222 -N -L 24811:localhost:24811 -L 24812:localhost:24812 -L 24813:localhost:24813 s409517@helios.cs.ifmo.ru
#   bash scripts/smoke-test.sh
# Адреса можно переопределить: FLATS_URL, AGENCY_URL, CLIENT_URL.
set -u
# bash 5.2+: иначе '&' в ${var/шаблон/замена} подставляет найденный текст, а он есть в query-строках
shopt -u patsub_replacement 2>/dev/null

FLATS=${FLATS_URL:-https://localhost:24811/api}
AGENCY=${AGENCY_URL:-https://localhost:24812/agency}
CLIENT=${CLIENT_URL:-https://localhost:24813}
FLATS=${FLATS%/} AGENCY=${AGENCY%/} CLIENT=${CLIENT%/}

TMP=$(mktemp -d)
BODY=$TMP/body
HEADERS=$TMP/headers
trap 'rm -rf "$TMP"' EXIT

FLATS_OK=0
REMOVED_ID=
PASSED=0
FAILED=0
SKIPPED=0
CREATED_IDS=()

if [ -t 1 ]; then GREEN=$'\e[32m'; RED=$'\e[31m'; YELLOW=$'\e[33m'; BOLD=$'\e[1m'; RESET=$'\e[0m'
else GREEN=; RED=; YELLOW=; BOLD=; RESET=; fi

section() { printf '\n%s%s%s\n' "$BOLD" "$1" "$RESET"; }

# Значение первого XML-элемента из последнего ответа: xml_value id
xml_value() { sed -n "s:.*<$1>\([^<]*\)</$1>.*:\1:p" "$BODY" | head -1; }

# check "описание" ожидаемый_код МЕТОД URL [доп. аргументы curl]
check() {
    local name=$1 expected=$2 method=$3 url=$4
    shift 4
    local code
    code=$(curl -sk -m 30 -o "$BODY" -D "$HEADERS" -w '%{http_code}' -X "$method" "$@" "$url")
    if [ "$code" = "$expected" ]; then
        PASSED=$((PASSED + 1))
        printf '  %sPASS%s %s  %s\n' "$GREEN" "$RESET" "$code" "$name"
        return 0
    fi
    FAILED=$((FAILED + 1))
    local details
    details=$(xml_value message)
    [ -z "$details" ] && details=$(head -c 150 "$BODY" | tr -d '\r\n')
    printf '  %sFAIL%s %s  %s (ожидался %s) %s\n' "$RED" "$RESET" "$code" "$name" "$expected" "$details"
    return 1
}

# expect "описание" условие... - дополнительная проверка содержимого ответа
expect() {
    local name=$1
    shift
    if "$@"; then
        PASSED=$((PASSED + 1))
        printf '  %sPASS%s %s\n' "$GREEN" "$RESET" "$name"
    else
        FAILED=$((FAILED + 1))
        printf '  %sFAIL%s %s\n' "$RED" "$RESET" "$name"
    fi
}

skip() {
    SKIPPED=$((SKIPPED + 1))
    printf '  %sSKIP%s %s\n' "$YELLOW" "$RESET" "$1"
}

reachable() { # url
    [ "$(curl -sk -m 10 -o /dev/null -w '%{http_code}' "$1")" != "000" ]
}

# Создаёт квартиру и запоминает её id для удаления в конце
create_flat() { # name price balcony transport
    check "POST /flats ($1)" 201 POST \
        "$FLATS/flats?name=$1&coordinatesX=10.5&coordinatesY=-20&area=50&price=$2&balcony=$3&numberOfRooms=2&transport=$4&houseName=SmokeHouse&houseYear=2000&houseNumberOfFlatsOnFloor=4&houseNumberOfLifts=1" \
        && CREATED_IDS+=("$(xml_value id)")
}

TAG=smoke$(date +%s)
VALID="name=$TAG&coordinatesX=1&coordinatesY=2&area=40&price=500&balcony=true&numberOfRooms=1&transport=FEW"

# ---------------------------------------------------------------------------
section "Сервис 1: $FLATS"
if ! reachable "$FLATS/flats"; then
    printf '  %sсервис недоступен - проверьте проброс порта%s\n' "$RED" "$RESET"
    FAILED=$((FAILED + 1))
else
    FLATS_OK=1
    check "GET /flats (коллекция до теста)" 200 GET "$FLATS/flats"
    INITIAL_TOTAL=$(xml_value totalElements)

    create_flat "${TAG}-a" 1000 true FEW
    expect "POST: заголовок Location" grep -qi '^Location: .*/flats/[0-9]' "$HEADERS"
    create_flat "${TAG}-b" 3000 true NONE
    create_flat "${TAG}-c" 2000 false ENOUGH
    ID_A=${CREATED_IDS[0]:-0}
    ID_B=${CREATED_IDS[1]:-0}
    ID_C=${CREATED_IDS[2]:-0}

    check "POST: нет обязательных параметров" 400 POST "$FLATS/flats?name=$TAG"
    check "POST: неверный тип (area=abc)" 400 POST "$FLATS/flats?${VALID/area=40/area=abc}"
    check "POST: неверное значение enum" 400 POST "$FLATS/flats?${VALID/transport=FEW/transport=CAR}"
    check "POST: неполный набор параметров дома" 400 POST "$FLATS/flats?$VALID&houseName=H"
    check "POST: area > 982" 422 POST "$FLATS/flats?${VALID/area=40/area=983}"
    check "POST: coordinatesX > 607, coordinatesY <= -560" 422 POST \
        "$FLATS/flats?${VALID/coordinatesX=1&coordinatesY=2/coordinatesX=608&coordinatesY=-560}"
    check "POST: пустое name" 422 POST "$FLATS/flats?${VALID/name=$TAG/name=%20}"
    check "POST: Accept: application/json" 406 POST "$FLATS/flats?$VALID" -H 'Accept: application/json'

    check "GET /flats/{id}" 200 GET "$FLATS/flats/$ID_A"
    expect "GET /flats/{id}: вернулась нужная квартира" grep -q "<name>${TAG}-a</name>" "$BODY"
    check "GET /flats/{id}: id не число" 400 GET "$FLATS/flats/abc"
    check "GET /flats/{id}: id < 1" 422 GET "$FLATS/flats/0"
    check "GET /flats/{id}: не найдена" 404 GET "$FLATS/flats/999999999"
    check "GET /flats/{id}: Accept: application/json" 406 GET "$FLATS/flats/$ID_A" -H 'Accept: application/json'

    check "PUT /flats/{id}" 201 PUT "$FLATS/flats/$ID_A?${VALID/name=$TAG/name=${TAG}-a}&furnish=DESIGNER&view=GOOD"
    expect "PUT: поля заменены, дом удалён" bash -c "grep -q '<furnish>DESIGNER</furnish>' '$BODY' && ! grep -q '<house>' '$BODY'"
    check "PUT: нет обязательных параметров" 400 PUT "$FLATS/flats/$ID_A?name=x"
    check "PUT: нарушены ограничения" 422 PUT "$FLATS/flats/$ID_A?${VALID/price=500/price=0}"
    check "PUT: не найдена" 404 PUT "$FLATS/flats/999999999?$VALID"

    check "PATCH /flats/{id}" 200 PATCH "$FLATS/flats/$ID_A?price=1500"
    expect "PATCH: изменилась только цена" bash -c "grep -q '<price>1500</price>' '$BODY' && grep -q '<furnish>DESIGNER</furnish>' '$BODY'"
    check "PATCH: без параметров" 400 PATCH "$FLATS/flats/$ID_A"
    check "PATCH: нарушены ограничения" 422 PATCH "$FLATS/flats/$ID_A?area=0"
    check "PATCH: не найдена" 404 PATCH "$FLATS/flats/999999999?price=1"

    check "GET /flats: фильтр, сортировка, страница" 200 GET \
        "$FLATS/flats?name=${TAG}-b&balcony=true&priceMin=1&priceMax=10000&sort=price,desc&sort=id,asc&pageNumber=0&pageSize=5"
    expect "GET /flats: фильтр нашёл одну квартиру" test "$(xml_value totalElements)" = 1
    check "GET /flats: все фильтры сразу" 200 GET \
        "$FLATS/flats?id=$ID_B&coordinatesX=10.5&coordinatesY=-20&creationDateFrom=2000-01-01T00:00:00Z&areaMin=1&areaMax=982&numberOfRoomsMin=1&numberOfRoomsMax=10&transport=NONE&houseName=SmokeHouse&houseYearMin=1&houseYearMax=3000&houseNumberOfFlatsOnFloor=4&houseNumberOfLifts=1"
    expect "GET /flats: по всем фильтрам найдена одна квартира" test "$(xml_value totalElements)" = 1
    check "GET /flats: areaMin > areaMax" 422 GET "$FLATS/flats?areaMin=100&areaMax=10"
    check "GET /flats: pageSize = 0" 422 GET "$FLATS/flats?pageSize=0"
    check "GET /flats: неизвестное поле сортировки" 400 GET "$FLATS/flats?sort=color,asc"
    check "GET /flats: неверная дата" 400 GET "$FLATS/flats?creationDateFrom=yesterday"
    check "GET /flats: Accept: application/json" 406 GET "$FLATS/flats" -H 'Accept: application/json'

    check "GET /flats/average-number-of-rooms" 200 GET "$FLATS/flats/average-number-of-rooms"
    expect "average-number-of-rooms: есть значение" test -n "$(xml_value average)"

    HOUSE="houseName=A&houseYear=1990&houseNumberOfFlatsOnFloor=1&houseNumberOfLifts=1"
    check "GET /flats/count-by-house-greater-than" 200 GET "$FLATS/flats/count-by-house-greater-than?$HOUSE"
    expect "count-by-house-greater-than: есть значение" test -n "$(xml_value count)"
    check "count-by-house-greater-than: нет параметров" 400 GET "$FLATS/flats/count-by-house-greater-than?houseName=A"
    check "count-by-house-greater-than: houseYear = 0" 422 GET \
        "$FLATS/flats/count-by-house-greater-than?${HOUSE/houseYear=1990/houseYear=0}"
fi

# ---------------------------------------------------------------------------
section "Сервис 2: $AGENCY"
if ! reachable "$AGENCY/find-with-balcony/true/true"; then
    printf '  %sсервис недоступен - проверьте проброс порта%s\n' "$RED" "$RESET"
    FAILED=$((FAILED + 1))
else
    check "GET /find-with-balcony/true/true" 200 GET "$AGENCY/find-with-balcony/true/true"
    check "GET /find-with-balcony/false/true" 200 GET "$AGENCY/find-with-balcony/false/true"
    check "GET /find-with-balcony/true/false" 200 GET "$AGENCY/find-with-balcony/true/false"
    check "find-with-balcony: не boolean" 400 GET "$AGENCY/find-with-balcony/not-a-bool/true"
    check "find-with-balcony: Accept: application/json" 406 GET "$AGENCY/find-with-balcony/true/true" \
        -H 'Accept: application/json'

    if [ "${#CREATED_IDS[@]}" -eq 3 ]; then
        check "GET /get-most-expensive/{id1}/{id2}/{id3}" 200 GET "$AGENCY/get-most-expensive/$ID_A/$ID_B/$ID_C"
        expect "get-most-expensive: выбрана самая дорогая (id $ID_B)" grep -q "<id>$ID_B</id>" "$BODY"
    else
        skip "GET /get-most-expensive: нет трёх тестовых квартир"
    fi
    check "get-most-expensive: одинаковые id" 422 GET "$AGENCY/get-most-expensive/1/1/2"
    check "get-most-expensive: id < 1" 422 GET "$AGENCY/get-most-expensive/0/1/2"
    check "get-most-expensive: id не число" 400 GET "$AGENCY/get-most-expensive/1/x/2"
    check "get-most-expensive: квартира не найдена" 404 GET "$AGENCY/get-most-expensive/999999997/999999998/999999999"
    check "get-most-expensive: Accept: application/json" 406 GET "$AGENCY/get-most-expensive/1/2/3" \
        -H 'Accept: application/json'
fi

# ---------------------------------------------------------------------------
section "Клиент: $CLIENT"
if ! reachable "$CLIENT/"; then
    printf '  %sклиент недоступен - проверьте проброс порта%s\n' "$RED" "$RESET"
    FAILED=$((FAILED + 1))
else
    check "GET / (страница клиента)" 200 GET "$CLIENT/"
    check "прокси -> сервис 1: GET /api/flats" 200 GET "$CLIENT/api/flats?pageSize=1"
    check "прокси -> сервис 1: ошибка проходит как есть" 422 GET "$CLIENT/api/flats/0"
    check "прокси -> сервис 2: GET /agency/find-with-balcony" 200 GET "$CLIENT/agency/find-with-balcony/true/true"
fi

# ---------------------------------------------------------------------------
section "HTTP без шифрования отклоняется"
for url in "${FLATS/https:/http:}/flats" "${AGENCY/https:/http:}/find-with-balcony/true/true" "${CLIENT/https:/http:}/"; do
    code=$(curl -s -m 10 -o /dev/null -w '%{http_code}' "$url")
    expect "$url -> $code" test "${code:0:1}" != 2 -a "${code:0:1}" != 3
done

# ---------------------------------------------------------------------------
if [ "$FLATS_OK" = 1 ]; then
    # удаление проверяется последним: by-transport убирает тестовую квартиру без балкона, нужную агентству
    section "Удаление (заодно убирает тестовые квартиры)"
    check "DELETE /flats/by-transport: неверный transport" 400 DELETE "$FLATS/flats/by-transport/CAR"
    if [ "${INITIAL_TOTAL:-1}" = 0 ]; then
        check "DELETE /flats/by-transport/ENOUGH" 200 DELETE "$FLATS/flats/by-transport/ENOUGH"
        expect "by-transport: удалена 1 квартира" test "$(xml_value deletedCount)" = 1
        REMOVED_ID=$ID_C
    else
        skip "DELETE /flats/by-transport/{transport}: в коллекции есть чужие квартиры, не удаляю"
    fi
    for id in "${CREATED_IDS[@]}"; do
        [ "$id" = "$REMOVED_ID" ] && continue
        check "DELETE /flats/$id" 204 DELETE "$FLATS/flats/$id"
    done
    check "DELETE /flats/{id}: уже удалена" 404 DELETE "$FLATS/flats/${CREATED_IDS[0]:-999999999}"
    check "DELETE /flats/{id}: id < 1" 422 DELETE "$FLATS/flats/0"
fi

printf '\n%sИтог:%s %s%d прошло%s, %s%d не прошло%s, %d пропущено\n' "$BOLD" "$RESET" \
    "$GREEN" "$PASSED" "$RESET" "$RED" "$FAILED" "$RESET" "$SKIPPED"
[ "$FAILED" -eq 0 ]
