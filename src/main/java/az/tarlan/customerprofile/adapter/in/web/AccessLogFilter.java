package az.tarlan.customerprofile.adapter.in.web;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Slf4j
@Component
public class AccessLogFilter implements WebFilter, Ordered {

  private static final int ORDER = Ordered.HIGHEST_PRECEDENCE + 10;

  @Override
  public int getOrder() {
    return ORDER;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    long start = System.nanoTime();
    return chain
        .filter(exchange)
        .doFinally(signal -> logAccess(exchange, (System.nanoTime() - start) / 1_000_000));
  }

  private void logAccess(ServerWebExchange exchange, long durationMs) {
    String method = exchange.getRequest().getMethod().name();
    String path = exchange.getRequest().getPath().value();
    var statusCode = exchange.getResponse().getStatusCode();
    int status = statusCode == null ? 200 : statusCode.value();

    if (path.startsWith("/actuator")) {
      log.debug("{} {} -> {} ({} ms)", method, path, status, durationMs);
    } else {
      log.info("{} {} -> {} ({} ms)", method, path, status, durationMs);
    }
  }
}
