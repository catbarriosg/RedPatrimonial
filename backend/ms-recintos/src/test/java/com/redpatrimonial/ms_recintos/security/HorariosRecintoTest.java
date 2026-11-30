package com.redpatrimonial.ms_recintos.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * PUT /api/recintos/{id}/horarios reemplaza el horario semanal (lo usa la app al editar la ficha).
 */
@SpringBootTest
@AutoConfigureMockMvc
class HorariosRecintoTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtUtil jwtUtil;

    private static final String HORARIOS = """
            [{"diaSemana":1,"horaApertura":"08:30","horaCierre":"17:00"},
             {"diaSemana":6,"horaApertura":"10:00","horaCierre":"12:00"}]
            """;

    @Test
    void elEncargadoReemplazaLosHorarios() throws Exception {
        mvc.perform(put("/api/recintos/3/horarios").contentType(MediaType.APPLICATION_JSON).content(HORARIOS)
                        .header("Authorization", "Bearer " + jwtUtil.generar(2L, "ENCARGADO")))
                .andExpect(status().isOk());

        // Antes había 7 días (datos de prueba); ahora quedan solo los 2 enviados
        mvc.perform(get("/api/recintos/3/horarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].horaApertura").value("08:30:00"));
    }

    @Test
    void sinTokenNoSePuedenCambiar() throws Exception {
        mvc.perform(put("/api/recintos/3/horarios").contentType(MediaType.APPLICATION_JSON).content(HORARIOS))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unDiaRepetidoSeRechaza() throws Exception {
        String repetido = """
                [{"diaSemana":1,"horaApertura":"08:00","horaCierre":"12:00"},
                 {"diaSemana":1,"horaApertura":"14:00","horaCierre":"18:00"}]
                """;
        mvc.perform(put("/api/recintos/4/horarios").contentType(MediaType.APPLICATION_JSON).content(repetido)
                        .header("Authorization", "Bearer " + jwtUtil.generar(6L, "ADMIN")))
                .andExpect(status().isBadRequest());
    }
}
