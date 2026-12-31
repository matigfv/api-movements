package api.movements.infrastructure.keep;

import org.apache.commons.lang3.StringUtils;
import api.movements.shared.exception.BusinessException;
import api.movements.shared.exception.PermissionDeniedException;
import api.movements.shared.exception.ServiceException;
import api.movements.shared.util.HttpTimeouts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Duration;

@Configuration
public class KeepClientConfig {

    private static final String REJECTED_MESSAGE = "Keep rechazó el pedido";

    private static final int HTTP_UNAUTHORIZED = 401;
    private static final int HTTP_FORBIDDEN = 403;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_CONFLICT = 409;
    private static final int FIRST_SERVER_ERROR = 500;

    @Bean
    public KeepClient keepClient(@Value("${keep.base-url}") String baseUrl,
                                 @Value("${keep.connect-timeout:3s}") Duration connectTimeout,
                                 @Value("${keep.read-timeout:30s}") Duration readTimeout,
                                 JsonMapper jsonMapper) {
        var restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(HttpTimeouts.requestFactory(connectTimeout, readTimeout))
                .requestInterceptor((request, body, execution) -> {
                    try {
                        return execution.execute(request, body);
                    } catch (IOException e) {
                        throw new ServiceException("No se pudo conectar con Keep");
                    }
                })
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                    throw this.translate(response.getStatusCode().value(), response, jsonMapper);
                })
                .build();
        var adapter = RestClientAdapter.create(restClient);
        var factory = HttpServiceProxyFactory.builderFor(adapter).build();
        return factory.createClient(KeepClient.class);
    }

    private RuntimeException translate(int statusCode, ClientHttpResponse response, JsonMapper jsonMapper) {
        return switch (statusCode) {
            case HTTP_UNAUTHORIZED -> new BusinessException("La API key de Keep no es válida o fue revocada");
            case HTTP_FORBIDDEN -> new PermissionDeniedException("La conexión de Keep no puede escribir en esa carpeta");
            case HTTP_NOT_FOUND -> new PermissionDeniedException("El archivo o la carpeta ya no está compartido en Keep");
            case HTTP_CONFLICT -> new BusinessException("Ese archivo ya existe en Keep");
            default -> statusCode < FIRST_SERVER_ERROR
                    ? new BusinessException(this.detailOf(response, jsonMapper))
                    : new ServiceException("Keep devolvió un error");
        };
    }

    private String detailOf(ClientHttpResponse response, JsonMapper jsonMapper) {
        try {
            var detail = jsonMapper.readTree(response.getBody().readAllBytes()).path("detail").asString("");
            return StringUtils.isBlank(detail) ? REJECTED_MESSAGE : detail;
        } catch (IOException | JacksonException e) {
            return REJECTED_MESSAGE;
        }
    }
}
