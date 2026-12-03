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

@Configuration
@EnableWebMvc
@ComponentScan("ru.itmo.soa.flats")
public class WebConfig implements WebMvcConfigurer {

    @Bean
    @org.springframework.context.annotation.Profile("!test")
    public ru.itmo.soa.flats.contract.FlatBusiness business() throws javax.naming.NamingException {
        return javax.naming.InitialContext.doLookup(
                "java:global/flats-ear/flats-ejb/FlatBean!ru.itmo.soa.flats.contract.FlatBusiness");
    }

    @Bean
    @Primary
    public LocalValidatorFactoryBean validator() {
        return new LocalValidatorFactoryBean();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(
                new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(
                            HttpServletRequest request,
                            HttpServletResponse response,
                            Object handler) {
                        try {
                            request.getParameterMap();
                        } catch (RuntimeException e) {
                            throw ApiException.badRequest(
                                    "Query string is malformed or not UTF-8 encoded");
                        }
                        return true;
                    }
                });
    }
}
