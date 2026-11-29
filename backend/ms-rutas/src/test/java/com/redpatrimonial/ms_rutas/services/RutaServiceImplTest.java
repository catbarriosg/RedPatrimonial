package com.redpatrimonial.ms_rutas.services;

import com.redpatrimonial.ms_rutas.clients.RecintosClient;
import com.redpatrimonial.ms_rutas.clients.RecintosClient.Coordenadas;
import com.redpatrimonial.ms_rutas.dtos.ParadaDTO;
import com.redpatrimonial.ms_rutas.dtos.RutaDTO;
import com.redpatrimonial.ms_rutas.enums.TipoRuta;
import com.redpatrimonial.ms_rutas.exceptions.ReglaNegocioException;
import com.redpatrimonial.ms_rutas.exceptions.ServicioNoDisponibleException;
import com.redpatrimonial.ms_rutas.models.Ruta;
import com.redpatrimonial.ms_rutas.repositories.RutaRepository;
import com.redpatrimonial.ms_rutas.util.Distancia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RutaServiceImplTest {

    // Tres recintos en línea sobre la misma latitud, separados por 0,01° de longitud (~0,93 km en línea recta)
    private static final Coordenadas PLAZA = new Coordenadas(-33.4378, -70.6504);
    private static final Coordenadas ESTE_1 = new Coordenadas(-33.4378, -70.6404);
    private static final Coordenadas ESTE_2 = new Coordenadas(-33.4378, -70.6304);

    @Mock
    private RutaRepository repository;

    @Mock
    private RecintosClient recintosClient;

    @InjectMocks
    private RutaServiceImpl service;

    private ParadaDTO parada(long idRecinto, int traslado, int visita) {
        ParadaDTO parada = new ParadaDTO();
        parada.setIdRecinto(idRecinto);
        parada.setTrasladoDesdeAnteriorMin(traslado);
        parada.setTiempoVisitaMin(visita);
        return parada;
    }

    private RutaDTO ruta(List<ParadaDTO> paradas) {
        RutaDTO dto = new RutaDTO();
        dto.setNombre("Ruta de prueba");
        dto.setTipo(TipoRuta.PERSONALIZADA);
        dto.setDistanciaKm(99.0);
        dto.setParadas(paradas);
        return dto;
    }

    private void recintosEnLinea() {
        when(recintosClient.coordenadas(1L)).thenReturn(PLAZA);
        when(recintosClient.coordenadas(2L)).thenReturn(ESTE_1);
        when(recintosClient.coordenadas(3L)).thenReturn(ESTE_2);
    }

    @Test
    void laFormulaDeHaversineDaLaDistanciaEsperada() {
        double km = Distancia.kilometros(PLAZA.latitud(), PLAZA.longitud(), ESTE_1.latitud(), ESTE_1.longitud());
        assertEquals(0.93, km, 0.01);
        // 0,93 km × 1,3 = 1,21 km a pie → 16 min a 4,5 km/h
        assertEquals(16, Distancia.minutosCaminando(km * Distancia.FACTOR_CALLES));
    }

    @Test
    void lasDistanciasYTrasladosSeCalculanConLasCoordenadasDeMsRecintos() {
        recintosEnLinea();
        when(repository.save(any(Ruta.class))).thenAnswer(inv -> inv.getArgument(0));

        // Los traslados y la distancia que manda el cliente se ignoran
        Ruta creada = service.crear(ruta(List.of(parada(1, 99, 20), parada(2, 99, 30), parada(3, 99, 20))));

        assertEquals(List.of(0, 16, 16), creada.getParadas().stream().map(p -> p.getTrasladoDesdeAnteriorMin()).toList());
        assertEquals(2.4, creada.getDistanciaKm());
        assertEquals(20 + (16 + 30) + (16 + 20), creada.getDuracionTotalMin());
        assertEquals(List.of(1, 2, 3), creada.getParadas().stream().map(p -> p.getOrden()).toList());
    }

    @Test
    void siMsRecintosNoRespondeNoSeGuardaLaRuta() {
        when(recintosClient.coordenadas(1L)).thenReturn(PLAZA);
        when(recintosClient.coordenadas(2L)).thenThrow(new ServicioNoDisponibleException("caído"));

        assertThrows(ServicioNoDisponibleException.class,
                () -> service.crear(ruta(List.of(parada(1, 0, 20), parada(2, 0, 20)))));
        verify(repository, never()).save(any());
    }

    @Test
    void losDatosDePruebaConservanLosTiemposDados() {
        when(repository.save(any(Ruta.class))).thenAnswer(inv -> inv.getArgument(0));

        // El traslado de la primera parada se ignora aunque venga informado
        Ruta creada = service.crearConTiemposDados(ruta(List.of(parada(1, 99, 20), parada(2, 10, 30), parada(3, 15, 20))));

        assertEquals(20 + (10 + 30) + (15 + 20), creada.getDuracionTotalMin());
        assertEquals(99.0, creada.getDistanciaKm());
        verifyNoInteractions(recintosClient);
    }

    @Test
    void unRecintoRepetidoNoSePermite() {
        assertThrows(ReglaNegocioException.class,
                () -> service.crear(ruta(List.of(parada(1, 0, 20), parada(1, 5, 20)))));
        verify(repository, never()).save(any());
        verifyNoInteractions(recintosClient);
    }
}
