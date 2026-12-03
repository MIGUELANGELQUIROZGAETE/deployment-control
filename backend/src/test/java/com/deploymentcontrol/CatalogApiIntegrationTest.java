package com.deploymentcontrol;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integración completa contra un PostgreSQL real: Flyway crea el esquema, Hibernate lo valida
 * (ddl-auto=validate) y se recorre el CRUD con autenticación JWT.
 */
@SpringBootTest(properties = "app.bootstrap-admin.password=" + CatalogApiIntegrationTest.ADMIN_PASSWORD)
@AutoConfigureMockMvc
@Testcontainers
class CatalogApiIntegrationTest {

    // Contraseña descartable del admin de prueba (el contenedor desaparece al terminar).
    static final String ADMIN_PASSWORD = "clave-solo-de-pruebas";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayAplicaLaMigracionInicial() {
        Integer applied = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE version = '1' AND success", Integer.class);

        assertThat(applied).isEqualTo(1);
    }

    @Test
    void endpointsDeSaludYMetricasSonPublicos() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("jvm_memory_used_bytes")));
    }

    @Test
    void areaAdminSoloParaAdminYElRolSePersisteEnLaBase() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"beto\",\"email\":\"beto@example.com\",\"password\":\"secreto123\"}"))
                .andExpect(status().isOk());
        String userBearer = bearerFor("beto", "secreto123");
        String adminBearer = bearerFor("admin", ADMIN_PASSWORD);

        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/users").header("Authorization", userBearer))
                .andExpect(status().isForbidden());

        String users = mockMvc.perform(get("/api/admin/users").header("Authorization", adminBearer))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number betoId = JsonPath.<List<Number>>read(users, "$.data[?(@.username == 'beto')].id").get(0);
        mockMvc.perform(post("/api/admin/users/" + betoId + "/promote").header("Authorization", adminBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ROLE_ADMIN"));

        // El rol se lee de la base en cada petición: el mismo JWT de beto ya entra al área admin.
        mockMvc.perform(get("/api/admin/users").header("Authorization", userBearer))
                .andExpect(status().isOk());
    }

    private String bearerFor(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(body, "$.data.token");
    }

    @Test
    void crudCompletoConLecturaPublicaYEscrituraConJwt() throws Exception {
        // Registro y login
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"email\":\"ana@example.com\",\"password\":\"secreto123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        String loginBody = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"secreto123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String bearer = "Bearer " + JsonPath.<String>read(loginBody, "$.data.token");

        // Sin token no se puede escribir
        int unauthenticated = mockMvc.perform(post("/api/products/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Teclado\",\"price\":10.5,\"stock\":3}"))
                .andReturn().getResponse().getStatus();
        assertThat(unauthenticated).isIn(401, 403);

        // Crear
        String created = mockMvc.perform(post("/api/products/").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Teclado\",\"description\":\"Mecanico\",\"price\":10.5,\"stock\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Teclado"))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(created, "$.data.id");

        // Leer (público, sin token)
        mockMvc.perform(get("/api/products/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].name").value("Teclado"));
        mockMvc.perform(get("/api/products/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.price").value(10.5))
                .andExpect(jsonPath("$.data.stock").value(3));

        // Actualizar
        mockMvc.perform(put("/api/products/" + id).header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Teclado 2\",\"description\":\"Mecanico\",\"price\":12.0,\"stock\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Teclado 2"))
                .andExpect(jsonPath("$.data.stock").value(5));

        // Eliminar y comprobar el 404 con el formato ApiResponse
        mockMvc.perform(delete("/api/products/" + id).header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        mockMvc.perform(get("/api/products/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.data").value(nullValue()));
    }
}
