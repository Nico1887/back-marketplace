package com.uade.tpo.marketplace.controllers;

import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class SecurityAndAuthIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    @Test
    void catalogoPublico_SinAutenticacion_Retorna200() throws Exception {
        mockMvc.perform(get("/api/productos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        mockMvc.perform(get("/api/categorias"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void preflightCorsDesdeVite_PermiteOrigenYHeaderUsuario() throws Exception {
        mockMvc.perform(options("/api/productos")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "X-Usuario-Id, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void loginSeededUser_Retorna200ConUsuarioResponse() throws Exception {
        String body = "{\"email\":\"jperez@uade.edu.ar\",\"password\":\"cambiar123\"}";

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.username").value("jperez"));
    }

    @Test
    void endpointProtegido_SinHeaderUsuario_Retorna401Json() throws Exception {
        mockMvc.perform(get("/carrito/usuarios/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void endpointsProtegidos_ConHeaderUsuarioValido_Retornan200() throws Exception {
        mockMvc.perform(get("/usuarios/1")
                        .header("X-Usuario-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("jperez"));

        mockMvc.perform(get("/carrito/usuarios/1")
                        .header("X-Usuario-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detalles").isArray());

        mockMvc.perform(get("/api/ordenes/usuarios/1")
                        .header("X-Usuario-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void productoInexistente_Retorna404ConErrorResponse() throws Exception {
        mockMvc.perform(get("/api/productos/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Producto no encontrado"));
    }

    @Test
    void flujoCompletoCarritoYCheckout_ConUsuarioAutenticado_FuncionaSinErrores() throws Exception {
        // 1. Agregar ítem al carrito
        mockMvc.perform(post("/carrito/usuarios/1/items")
                        .header("X-Usuario-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productoId\":1,\"cantidad\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detalles[0].productoId").value(1))
                .andExpect(jsonPath("$.detalles[0].cantidad").value(2));

        // 2. Actualizar cantidad en el carrito
        mockMvc.perform(put("/carrito/usuarios/1/items/1")
                        .header("X-Usuario-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidad\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detalles[0].cantidad").value(3));

        // 3. Ejecutar checkout
        mockMvc.perform(post("/api/carrito/usuarios/1/checkout")
                        .header("X-Usuario-Id", "1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.detalles[0].productoId").value(1))
                .andExpect(jsonPath("$.detalles[0].cantidad").value(3));

        // 4. Verificar carrito vacío tras checkout
        mockMvc.perform(get("/carrito/usuarios/1")
                        .header("X-Usuario-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detalles").isEmpty());
    }
}
