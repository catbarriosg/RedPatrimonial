package com.redpatrimonial.ms_recintos.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SeguridadRecintosTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    void elCatalogoEsPublico() throws Exception {
        mvc.perform(get("/api/recintos")).andExpect(status().isOk());
        mvc.perform(get("/api/eventos")).andExpect(status().isOk());
        mvc.perform(get("/api/comunas")).andExpect(status().isOk());
    }

    @Test
    void lasLecturasInternasPidenToken() throws Exception {
        mvc.perform(get("/api/recintos/1/historial")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/recintos/1/historial").header("Authorization", "Bearer " + jwtUtil.generar(2L, "ENCARGADO")))
                .andExpect(status().isOk());
    }

    @Test
    void lasEscriturasPidenTokenYRol() throws Exception {
        mvc.perform(post("/api/comunas").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/comunas").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header("Authorization", "Bearer " + jwtUtil.generar(1L, "DOCENTE")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/comunas").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header("Authorization", "Bearer " + jwtUtil.generar(2L, "ENCARGADO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void reglasDeRoles() {
        assertTrue(ReglasAcceso.esPublica("GET", "/api/recintos/5"));
        assertTrue(ReglasAcceso.esPublica("GET", "/api/recintos/5/aperturas"));
        assertFalse(ReglasAcceso.esPublica("POST", "/api/recintos/5/aperturas"));
        assertFalse(ReglasAcceso.esPublica("GET", "/api/recintos/encargado/2"));
        assertFalse(ReglasAcceso.esPublica("PATCH", "/api/recintos/5/estado"));
        assertTrue(ReglasAcceso.rolesPermitidos("PATCH", "/api/recintos/5/estado").contains("ENCARGADO"));
        assertFalse(ReglasAcceso.rolesPermitidos("DELETE", "/api/recintos/5").contains("ENCARGADO"));
        assertFalse(ReglasAcceso.rolesPermitidos("PATCH", "/api/eventos/3/moderacion").contains("ENCARGADO"));
    }
}
