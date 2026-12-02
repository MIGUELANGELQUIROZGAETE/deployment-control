package com.deploymentcontrol.controller;

import com.deploymentcontrol.config.SecurityConfig;
import com.deploymentcontrol.dto.request.ProductRequest;
import com.deploymentcontrol.dto.response.ProductResponse;
import com.deploymentcontrol.security.JwtTokenProvider;
import com.deploymentcontrol.security.UserDetailsServiceImpl;
import com.deploymentcontrol.service.ProductService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import(SecurityConfig.class)
class ProductControllerTest {

    private static final String PRODUCT_JSON = """
            {"name": "Teclado", "description": "Mecanico", "price": 10.5, "stock": 3}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    // Dependencias del filtro JWT y de SecurityConfig
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    private static ProductResponse response(long id) {
        return ProductResponse.builder()
                .id(id).name("Teclado").description("Mecanico").price(10.5).stock(3)
                .createdAt(LocalDateTime.of(2026, 11, 19, 10, 0))
                .updatedAt(LocalDateTime.of(2026, 11, 19, 10, 0))
                .build();
    }

    @Test
    void listarEsPublicoYNoRequiereToken() throws Exception {
        when(productService.findAll()).thenReturn(List.of(response(1)));

        mockMvc.perform(get("/api/products/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Teclado"))
                .andExpect(jsonPath("$.data[0].createdAt").value("2026-11-19T10:00:00"));
    }

    @Test
    void obtenerPorIdEsPublicoYNoRequiereToken() throws Exception {
        when(productService.findById(1L)).thenReturn(response(1));

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.price").value(10.5));
    }

    @Test
    void obtenerPorIdInexistenteDevuelve404ConElFormatoApiResponse() throws Exception {
        when(productService.findById(99L)).thenThrow(new EntityNotFoundException("Product not found with id: 99"));

        mockMvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Product not found with id: 99"))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void crearSinTokenEsRechazado() throws Exception {
        int status = mockMvc.perform(post("/api/products/").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                .andReturn().getResponse().getStatus();

        assertThat(status).isIn(401, 403);
        verifyNoInteractions(productService);
    }

    @Test
    void actualizarYEliminarSinTokenSonRechazados() throws Exception {
        int putStatus = mockMvc.perform(put("/api/products/1").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                .andReturn().getResponse().getStatus();
        int deleteStatus = mockMvc.perform(delete("/api/products/1")).andReturn().getResponse().getStatus();

        assertThat(putStatus).isIn(401, 403);
        assertThat(deleteStatus).isIn(401, 403);
        verifyNoInteractions(productService);
    }

    @Test
    void crearConUsuarioAutenticadoDevuelve201() throws Exception {
        when(productService.create(any(ProductRequest.class))).thenReturn(response(1));

        mockMvc.perform(post("/api/products/").with(user("tester"))
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    void crearConDatosInvalidosDevuelve400() throws Exception {
        mockMvc.perform(post("/api/products/").with(user("tester"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\", \"price\": -1, \"stock\": 3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
