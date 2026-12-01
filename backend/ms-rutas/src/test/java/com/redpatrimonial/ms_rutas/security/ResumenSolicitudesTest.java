package com.redpatrimonial.ms_rutas.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET /api/solicitudes/resumen con los datos de prueba del DataLoader:
 * - Solicitud en San Francisco (recinto 1): pendiente.
 * - Solicitud en La Merced (recinto 4): asignada al guía 4, sin respuesta todavía.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ResumenSolicitudesTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtUtil jwtUtil;

    private String token() {
        return "Bearer " + jwtUtil.generar(1L, "DOCENTE");
    }

    @Test
    void elResumenDelDocenteIncluyeElEstadoYElGuia() throws Exception {
        mvc.perform(get("/api/solicitudes/resumen").param("idDocente", "1").header("Authorization", token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.idRecinto == 1)].estado").value("PENDIENTE"))
                .andExpect(jsonPath("$[?(@.idRecinto == 4)].estado").value("ASIGNADA"))
                .andExpect(jsonPath("$[?(@.idRecinto == 4)].idGuia").value(4));
    }

    @Test
    void elResumenDelGuiaMuestraSusAsignaciones() throws Exception {
        mvc.perform(get("/api/solicitudes/resumen").param("idGuia", "4").header("Authorization", token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].idRecinto").value(4))
                .andExpect(jsonPath("$[0].horaInicio").value("09:30:00"));
    }

    @Test
    void elResumenPideToken() throws Exception {
        mvc.perform(get("/api/solicitudes/resumen").param("idDocente", "1")).andExpect(status().isUnauthorized());
    }
}
