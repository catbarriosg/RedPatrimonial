package com.redpatrimonial.ms_rutas.clients;

import com.redpatrimonial.ms_rutas.exceptions.ServicioNoDisponibleException;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertThrows;

class RecintosClientTest {

    @Test
    void siMsRecintosNoEstaLevantadoLanzaServicioNoDisponible() {
        // Puerto sin ningún servicio escuchando: la conexión se rechaza de inmediato
        RecintosClient client = new RecintosClient(RestClient.builder(), "http://localhost:65000");

        assertThrows(ServicioNoDisponibleException.class, () -> client.coordenadas(1L));
    }
}
