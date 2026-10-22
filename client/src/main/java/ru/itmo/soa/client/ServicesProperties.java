package ru.itmo.soa.client;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param flatsOrigin  схема, хост и порт первого сервиса, например {@code https://localhost:24811}
 * @param agencyOrigin схема, хост и порт второго сервиса
 * @param truststore   PKCS12 с сертификатами обоих сервисов
 */
@ConfigurationProperties(prefix = "services")
public record ServicesProperties(String flatsOrigin, String agencyOrigin, String truststore,
                                 String truststorePassword) {
}
