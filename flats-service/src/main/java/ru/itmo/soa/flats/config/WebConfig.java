package ru.itmo.soa.flats.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import ru.itmo.soa.flats.exception.ApiException;

/** XML-конвертер (JAXB) Spring MVC регистрирует сам, так как JAXB есть в classpath. */
@Configuration
@EnableWebMvc
@ComponentScan("ru.itmo.soa.flats")
public class WebConfig implements WebMvcConfigurer {

    @Bean
    @Primary
    public LocalValidatorFactoryBean validator() {
        return new LocalValidatorFactoryBean();
    }

    /**
     * Query-строку разбирает контейнер и падает на некорректной (не UTF-8, битый %-код) исключением
     * своего класса, которое иначе стало бы 500. Разбираем её заранее и отвечаем 400.
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                try {
                    request.getParameterMap();
                } catch (RuntimeException e) {
                    throw ApiException.badRequest("Query string is malformed or not UTF-8 encoded");
                }
                return true;
            }
        });
    }
}
