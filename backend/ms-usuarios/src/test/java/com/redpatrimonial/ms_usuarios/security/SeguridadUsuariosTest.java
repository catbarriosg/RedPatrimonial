package com.redpatrimonial.ms_usuarios.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SeguridadUsuariosTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtUtil jwtUtil;

    private static String login(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void elLoginCorrectoDevuelveUnTokenValido() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login("admin@demo.cl", "1234")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ADMIN"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void elLoginConClaveIncorrectaDa401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login("admin@demo.cl", "mala")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unaRutaProtegidaSinTokenDa401() throws Exception {
        mvc.perform(get("/api/docentes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.estado").value("TOKEN_REQUERIDO"));
    }

    @Test
    void unTokenFalsoDa401() throws Exception {
        mvc.perform(get("/api/docentes").header("Authorization", "Bearer no-es-un-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.estado").value("TOKEN_INVALIDO"));
    }

    @Test
    void conTokenSePuedeLeerLosPerfiles() throws Exception {
        mvc.perform(get("/api/docentes").header("Authorization", "Bearer " + jwtUtil.generar(1L, "DOCENTE")))
                .andExpect(status().isOk());
    }

    @Test
    void laGestionDeUsuariosEsSoloParaAdmin() throws Exception {
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + jwtUtil.generar(1L, "DOCENTE")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + jwtUtil.generar(6L, "ADMIN")))
                .andExpect(status().isOk());
    }
}
