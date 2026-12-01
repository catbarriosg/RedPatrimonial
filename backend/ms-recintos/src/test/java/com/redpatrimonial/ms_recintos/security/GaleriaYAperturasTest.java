package com.redpatrimonial.ms_recintos.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CU-03 (galería) y CU-04 (aperturas especiales): lecturas públicas que usa la ficha del recinto.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GaleriaYAperturasTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    void laGaleriaEsPublicaYTraeLasFotosConAtribucion() throws Exception {
        // Recinto 1 = Iglesia de San Francisco: dos fotos de Wikimedia Commons
        mvc.perform(get("/api/recintos/1/multimedia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].tipo").value("IMAGEN"))
                .andExpect(jsonPath("$[0].url").value(startsWith("https://upload.wikimedia.org/")))
                .andExpect(jsonPath("$[0].descripcion").value(startsWith("Fachada · Foto:")));
    }

    @Test
    void lasAperturasSonPublicasParaLosVisitantes() throws Exception {
        String apertura = """
                {"fecha":"%s","horaInicio":"10:00","horaFin":"12:00","motivo":"Visita guiada","idUsuario":2}
                """.formatted(LocalDate.now().plusDays(7));
        mvc.perform(post("/api/recintos/5/aperturas").contentType(MediaType.APPLICATION_JSON).content(apertura)
                        .header("Authorization", "Bearer " + jwtUtil.generar(2L, "ENCARGADO")))
                .andExpect(status().isCreated());

        // Sin token: el visitante ve la apertura programada por el encargado
        mvc.perform(get("/api/recintos/5/aperturas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivo").value("Visita guiada"))
                .andExpect(jsonPath("$[0].idRecinto").value(5));
    }
}
