package com.example.apigateway.filter;

import com.example.apigateway.util.RouterValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
@Component
public class AuthenticationFilter extends AbstractGatewayFilterFactory<AuthenticationFilter.Config> {
    private static final Logger log = LoggerFactory.getLogger(AuthenticationFilter.class);

    @Autowired
    private RouterValidator routerValidator;

    @Autowired
    private WebClient.Builder webClientBuilder;

    public AuthenticationFilter() {
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();
            log.info("**************************************************************************");
            log.info("Request URI: {}", request.getURI());
            if (routerValidator.isSecured.test(request)) {
                log.info("Endpoint is secured.");
                if (!request.getHeaders().containsKey(HttpHeaders.AUTHORIZATION)) {
                    log.error("Missing Authorization header");
                    return onError(exchange, "Missing Authorization header", HttpStatus.UNAUTHORIZED);
                }
                String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
                if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                    log.error("Invalid Authorization header");
                    return onError(exchange, "Invalid Authorization header", HttpStatus.UNAUTHORIZED);
                }
                String token = authHeader.substring(7);
                log.info("Token: {}", token);
                return webClientBuilder.build()
                        .get()
                        .uri("http://localhost:8081/api/hotelReservationSystem/auth/validate", uriBuilder -> uriBuilder.queryParam("token", token).build())
                        .retrieve()
                        .bodyToMono(String.class)
                        // AuthenticationFilter.java daxilindəki flatMap bloku
                        .flatMap(validationResponse -> {
                            log.info("Auth Service Response: {}", validationResponse);

                            // Əgər cavabda ":" yoxdursa, xəta verməsin deyə yoxlayırıq
                            if (validationResponse != null && validationResponse.contains(":")) {
                                String[] parts = validationResponse.split(":");
                                String role = parts[0];
                                String email = parts[1];

                                log.info("Token valid. Role: {}, User: {}", role, email);

                                ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                                        .header("X-User-Role", role)
                                        .header("X-User-Email", email)
                                        .build();

                                return chain.filter(exchange.mutate().request(mutatedRequest).build());
                            } else {
                                log.error("Invalid response format from Auth Service: {}", validationResponse);
                                return onError(exchange, "Invalid Auth Response", HttpStatus.UNAUTHORIZED);
                            }
                        });
            } else {
                log.info("Endpoint is not secured.");
                return chain.filter(exchange);
            }
        };
    }


    public static class Config {

    }

    private Mono<Void> onError(
            ServerWebExchange exchange,
            String message,
            HttpStatus status
    ) {
        log.error(message);
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);

        return response.setComplete();
    }
}
