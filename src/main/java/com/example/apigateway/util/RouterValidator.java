package com.example.apigateway.util;

// DÜZƏLİŞ: Import mütləq .reactive paketindən olmalıdır
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Predicate;

@Component
public class RouterValidator {

    public static final List<String> openApiEndpoints = List.of(
            "/hotelReservationSystem/api/auth/login",
            "/hotelReservationSystem/api/auth/register"
    );

    public Predicate<ServerHttpRequest> isSecured =
            request -> openApiEndpoints
                    .stream()
                    .noneMatch(uri -> request.getURI().getPath().contains(uri));
}