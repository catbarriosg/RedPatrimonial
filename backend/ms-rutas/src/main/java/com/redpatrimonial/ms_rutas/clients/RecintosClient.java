package com.redpatrimonial.ms_rutas.clients;

import com.redpatrimonial.ms_rutas.exceptions.ReglaNegocioException;
import com.redpatrimonial.ms_rutas.exceptions.ServicioNoDisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

/**
 * Cliente HTTP hacia ms-recintos: comunicación entre microservicios.
 * Usa GET /api/recintos/{id}, que es público, así que no necesita token.
 * La URL base se configura con recintos.url (variable de entorno RECINTOS_URL).
 */
@Component
public class RecintosClient {

    private static final Logger log = LoggerFactory.getLogger(RecintosClient.class);

    private final RestClient restClient;

    public RecintosClient(RestClient.Builder builder, @Value("${recintos.url}") String baseUrl) {
        // Timeouts cortos: si ms-recintos no responde, la creación de la ruta falla rápido con 503
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory).build();
    }

    /**
     * Coordenadas GPS de un recinto.
     * - Recinto inexistente (404): ReglaNegocioException (400 para el cliente).
     * - ms-recintos caído, lento o con error interno: ServicioNoDisponibleException (503).
     */
    public Coordenadas coordenadas(Long idRecinto) {
        try {
            Coordenadas coordenadas = restClient.get()
                    .uri("/api/recintos/{id}", idRecinto)
                    .retrieve()
                    .body(Coordenadas.class);
            if (coordenadas == null || coordenadas.latitud() == null || coordenadas.longitud() == null) {
                throw new ServicioNoDisponibleException("ms-recintos no entregó las coordenadas del recinto " + idRecinto + ".");
            }
            return coordenadas;
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new ReglaNegocioException("El recinto " + idRecinto + " no existe.");
            }
            log.error("[RecintosClient] ms-recintos respondió {} para el recinto {}", e.getStatusCode(), idRecinto);
            throw new ServicioNoDisponibleException("No se pudo consultar el recinto " + idRecinto + " en ms-recintos.");
        } catch (RestClientException e) {
            log.error("[RecintosClient] ms-recintos no disponible: {}", e.getMessage());
            throw new ServicioNoDisponibleException("El servicio de recintos no está disponible. Intente más tarde.");
        }
    }

    /** Solo los campos que ms-rutas necesita del recinto; el resto del JSON se ignora. */
    public record Coordenadas(Double latitud, Double longitud) {
    }
}
