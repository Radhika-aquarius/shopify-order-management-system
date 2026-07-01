package com.oms.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Validates the JWT signature/expiry at the edge and forwards identity downstream as
 * trusted headers (X-Auth-User, X-Auth-Roles). Public paths are skipped. A Redis-backed
 * blacklist is checked to support logout/!revocation of still-valid tokens.
 *
 * NOTE: downstream services must NOT trust X-Auth-* headers from the public internet --
 * they are only trustworthy because the gateway is the sole ingress. In production strip
 * inbound X-Auth-* on the request before this filter sets them.
 */
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private static final List<String> PUBLIC_PREFIXES = List.of(
            "/auth/login", "/auth/register",
            "/webhooks/",            // signed by HMAC, authenticated at the service
            "/actuator/", "/swagger", "/v3/api-docs"
    );

    private final SecretKey key;
    private final ReactiveStringRedisTemplate redis;

    public JwtAuthFilter(@Value("${security.jwt.secret}") String secret,
                         ReactiveStringRedisTemplate redis) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.redis = redis;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (isPublic(path)) {
            return chain.filter(exchange);
        }

        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange, "Missing bearer token");
        }
        String token = auth.substring(7);

        return redis.hasKey("jwt:blacklist:" + token)
                .defaultIfEmpty(false)
                .flatMap(blacklisted -> {
                    if (Boolean.TRUE.equals(blacklisted)) {
                        return unauthorized(exchange, "Token revoked");
                    }
                    try {
                        Claims claims = Jwts.parser().verifyWith(key).build()
                                .parseSignedClaims(token).getPayload();
                        String roles = String.valueOf(claims.getOrDefault("roles", ""));
                        ServerHttpRequest mutated = exchange.getRequest().mutate()
                                .header("X-Auth-User", claims.getSubject())
                                .header("X-Auth-Roles", roles)
                                .build();
                        return chain.filter(exchange.mutate().request(mutated).build());
                    } catch (Exception e) {
                        return unauthorized(exchange, "Invalid token");
                    }
                });
    }

    private boolean isPublic(String path) {
        return PUBLIC_PREFIXES.stream().anyMatch(path::startsWith);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String reason) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().add("X-Auth-Error", reason);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -50; // after correlation id, before routing
    }
}
