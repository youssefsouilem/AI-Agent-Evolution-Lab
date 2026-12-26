package com.aiagentlab.benchmark.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** M4 -> M1 : transmet le jeton Keycloak de l'utilisateur (M1 est protégé comme M4). */
@Component
public class AuthorizationForwarder implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        if (template.headers().containsKey("Authorization")) {
            return;
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            String header = attrs.getRequest().getHeader("Authorization");
            if (header != null && !header.isBlank()) {
                template.header("Authorization", header);
            }
        }
    }
}
