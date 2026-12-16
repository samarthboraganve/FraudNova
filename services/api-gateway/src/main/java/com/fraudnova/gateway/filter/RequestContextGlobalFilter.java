package com.fraudnova.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Adds a correlation id (X-Request-Id) that appears in the response, and overwrites X-Forwarded-For with the
 * real remote address so a client cannot spoof the IP that user-service writes into its audit log.
 */
@Component
public class RequestContextGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest original = exchange.getRequest();
        String requestId = original.getHeaders().getFirst("X-Request-Id");
        if (requestId == null || requestId.isBlank() || requestId.length() > 64) {
            requestId = UUID.randomUUID().toString();
        }
        String remoteIp = original.getRemoteAddress() == null || original.getRemoteAddress().getAddress() == null
                ? "unknown" : original.getRemoteAddress().getAddress().getHostAddress();

        final String id = requestId;
        ServerHttpRequest mutated = original.mutate()
                .headers(h -> {
                    h.set("X-Request-Id", id);
                    h.set("X-Forwarded-For", remoteIp);
                })
                .build();
        exchange.getResponse().getHeaders().set("X-Request-Id", id);
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        return -200;
    }
}
