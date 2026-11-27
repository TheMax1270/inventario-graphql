package com.example.graphqltemplate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.ExecutionGraphQlService;
import org.springframework.graphql.test.tester.ExecutionGraphQlServiceTester;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Solo en pruebas: no requiere una base externa ni excluye la infraestructura GraphQL.
@SpringBootTest(properties = {
    "spring.cache.type=simple", "management.health.redis.enabled=false",
    "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
        + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
        + "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration"
})
@AutoConfigureMockMvc
class InfrastructureTest {
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.graphqltemplate.repository.ProductoRepository productos;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.graphqltemplate.repository.AlmacenRepository almacenes;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.graphqltemplate.repository.InventarioRepository inventarios;
    @Autowired private MockMvc mvc;
    @Autowired private ExecutionGraphQlService graphQlService;

    @Test
    void healthIsAvailable() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void prometheusMetricsAreAvailable() throws Exception {
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
            .andExpect(content().string(containsString("jvm_memory_used_bytes")));
    }

    @Test
    void graphqlHttpTransportExecutesIntrospection() throws Exception {
        mvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\":\"{ __typename }\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.__typename").value("Query"))
            .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void graphqlTesterExecutesSchema() {
        ExecutionGraphQlServiceTester.create(graphQlService)
            .document("{ __typename }").execute()
            .path("__typename").entity(String.class).isEqualTo("Query");
    }

    @Test
    void graphiqlIsAvailableForDevelopment() throws Exception {
        mvc.perform(get("/graphiql"))
            .andExpect(status().isTemporaryRedirect())
            .andExpect(redirectedUrl("http://localhost/graphiql?path=/graphql"));
        mvc.perform(get("/graphiql").param("path", "/graphql")).andExpect(status().isOk())
            .andExpect(content().string(containsString("GraphiQL")));
    }

    @Test
    void environmentEndpointIsNotExposed() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
    }
    @Test
    void businessValidationIsControlledOverHttp() throws Exception {
        mvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\":\"{ inventarioPorSede(idSede:1,page:-1) { pagina } }\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.errors[0].extensions.classification").value("BAD_REQUEST"));
    }
}
