package com.redpatrimonial.ms_rutas.services;

import com.redpatrimonial.ms_rutas.clients.RecintosClient;
import com.redpatrimonial.ms_rutas.clients.RecintosClient.Coordenadas;
import com.redpatrimonial.ms_rutas.dtos.ParadaDTO;
import com.redpatrimonial.ms_rutas.dtos.RutaDTO;
import com.redpatrimonial.ms_rutas.enums.TipoRuta;
import com.redpatrimonial.ms_rutas.exceptions.RecursoNoEncontradoException;
import com.redpatrimonial.ms_rutas.exceptions.ReglaNegocioException;
import com.redpatrimonial.ms_rutas.models.ParadaRuta;
import com.redpatrimonial.ms_rutas.models.Ruta;
import com.redpatrimonial.ms_rutas.repositories.RutaRepository;
import com.redpatrimonial.ms_rutas.util.Distancia;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class RutaServiceImpl implements RutaService {

    private static final Logger log = LoggerFactory.getLogger(RutaServiceImpl.class);

    @Autowired
    private RutaRepository repository;

    @Autowired
    private RecintosClient recintosClient;

    @Override
    public List<Ruta> listar(TipoRuta tipo, Long idRecinto, Long idUsuario) {
        if (idRecinto != null) {
            return repository.findDistinctByParadasIdRecinto(idRecinto);
        }
        if (idUsuario != null) {
            return repository.findByIdUsuarioOrderByFechaCreacionDesc(idUsuario);
        }
        return repository.findByTipoOrderByNombreAsc(tipo != null ? tipo : TipoRuta.OFICIAL);
    }

    @Override
    public Ruta obtenerPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ruta con ID " + id + " no encontrada."));
    }

    // Las distancias y traslados se calculan con las coordenadas de ms-recintos, no con lo que manda el cliente
    @Override
    @Transactional
    public Ruta crear(RutaDTO dto) {
        Ruta ruta = new Ruta();
        copiarDatos(dto, ruta, true);
        Ruta guardada = repository.save(ruta);
        log.info("[RutaService] Ruta {} '{}' creada con {} paradas, {} km y {} min", guardada.getTipo(), guardada.getNombre(),
                guardada.getParadas().size(), guardada.getDistanciaKm(), guardada.getDuracionTotalMin());
        return guardada;
    }

    @Override
    @Transactional
    public Ruta crearConTiemposDados(RutaDTO dto) {
        Ruta ruta = new Ruta();
        copiarDatos(dto, ruta, false);
        return repository.save(ruta);
    }

    @Override
    @Transactional
    public Ruta actualizar(Long id, RutaDTO dto) {
        Ruta ruta = obtenerPorId(id);
        copiarDatos(dto, ruta, true);
        return repository.save(ruta);
    }

    /**
     * Reemplaza las paradas y recalcula la duración total (CU-10).
     * Con calcularDistancias = true pide a ms-recintos las coordenadas de cada parada y calcula
     * la distancia total y los minutos de traslado entre paradas consecutivas.
     * Con false usa los valores que trae el DTO (datos de prueba precalculados).
     */
    private void copiarDatos(RutaDTO dto, Ruta ruta, boolean calcularDistancias) {
        Set<Long> recintos = new HashSet<>();
        for (ParadaDTO parada : dto.getParadas()) {
            if (!recintos.add(parada.getIdRecinto())) {
                throw new ReglaNegocioException("El recinto " + parada.getIdRecinto() + " está repetido en la ruta.");
            }
        }

        // Se consultan antes de modificar la ruta: si ms-recintos falla, la entidad queda intacta
        List<Integer> traslados = new ArrayList<>();
        Double distanciaKm = dto.getDistanciaKm();
        if (calcularDistancias) {
            distanciaKm = calcularTraslados(dto.getParadas(), traslados);
        } else {
            for (ParadaDTO parada : dto.getParadas()) {
                traslados.add(valor(parada.getTrasladoDesdeAnteriorMin(), 0));
            }
        }

        ruta.setIdUsuario(dto.getIdUsuario());
        ruta.setNombre(dto.getNombre().trim());
        ruta.setDescripcion(dto.getDescripcion());
        ruta.setTipo(dto.getTipo());
        ruta.setDistanciaKm(distanciaKm);

        ruta.getParadas().clear();
        int duracion = 0;
        for (int i = 0; i < dto.getParadas().size(); i++) {
            ParadaDTO datos = dto.getParadas().get(i);
            ParadaRuta parada = new ParadaRuta();
            parada.setRuta(ruta);
            parada.setIdRecinto(datos.getIdRecinto());
            parada.setOrden(i + 1);
            // La primera parada no tiene traslado previo
            parada.setTrasladoDesdeAnteriorMin(i == 0 ? 0 : traslados.get(i));
            parada.setTiempoVisitaMin(valor(datos.getTiempoVisitaMin(), 20));
            duracion += parada.getTrasladoDesdeAnteriorMin() + parada.getTiempoVisitaMin();
            ruta.getParadas().add(parada);
        }
        ruta.setDuracionTotalMin(duracion);
    }

    /**
     * Llena "traslados" con los minutos caminando desde la parada anterior (0 en la primera)
     * y devuelve la distancia total a pie en km, con un decimal.
     */
    private double calcularTraslados(List<ParadaDTO> paradas, List<Integer> traslados) {
        double total = 0;
        Coordenadas anterior = null;
        for (ParadaDTO parada : paradas) {
            Coordenadas actual = recintosClient.coordenadas(parada.getIdRecinto());
            if (anterior == null) {
                traslados.add(0);
            } else {
                double km = Distancia.kilometrosCaminando(anterior.latitud(), anterior.longitud(),
                        actual.latitud(), actual.longitud());
                traslados.add(Distancia.minutosCaminando(km));
                total += km;
            }
            anterior = actual;
        }
        return Math.round(total * 10) / 10.0;
    }

    private int valor(Integer numero, int porDefecto) {
        return numero != null ? numero : porDefecto;
    }

    @Override
    public void eliminar(Long id) {
        repository.delete(obtenerPorId(id));
        log.info("[RutaService] Ruta ID {} eliminada", id);
    }
}
