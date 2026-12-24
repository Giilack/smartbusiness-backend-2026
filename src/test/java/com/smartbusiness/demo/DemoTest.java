package com.smartbusiness.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "JWT_SECRET=secreto-solo-para-pruebas-automaticas-0123456789")
@ActiveProfiles("demo")
@AutoConfigureMockMvc
class DemoTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    private String entrar() throws Exception {
        return leer(mvc.perform(post("/api/auth/demo")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("token").asText();
    }

    private JsonNode leer(String texto) throws Exception {
        return json.readTree(texto);
    }

    private JsonNode pedir(MockHttpServletRequestBuilder ruta, String token, Long negocio) throws Exception {
        ruta.header("Authorization", "Bearer " + token);
        if (negocio != null) {
            ruta.header("X-Id-Negocio", negocio);
        }
        return leer(mvc.perform(ruta).andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    private long bodega(String token) throws Exception {
        for (JsonNode n : pedir(get("/api/negocios"), token, null)) {
            if ("BODEGA".equals(n.get("tipoNegocio").asText())) {
                return n.get("idNegocio").asLong();
            }
        }
        throw new AssertionError("sin bodega");
    }

    @Test
    void cadaVisitanteRecibeSuBodegaConDatosCoherentes() throws Exception {
        String token = entrar();
        long negocio = bodega(token);

        assertThat(pedir(get("/api/productos"), token, negocio)).hasSize(12);
        assertThat(pedir(get("/api/ventas"), token, negocio).size()).isGreaterThan(40);
        assertThat(pedir(get("/api/negocios/config/FERRETERIA"), token, null).get("camposProductoExtra")).hasSize(2);

        // El último movimiento de cada producto coincide con su stock actual.
        Integer descuadrados = jdbc.queryForObject("SELECT COUNT(*) FROM producto p WHERE p.stock_actual <> "
                + "(SELECT m.stock_resultante FROM movimiento_inventario m WHERE m.id_producto = p.id_producto "
                + "ORDER BY m.fecha_movimiento DESC, m.id_movimiento DESC LIMIT 1)", Integer.class);
        assertThat(descuadrados).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM venta WHERE fecha_venta > CURRENT_TIMESTAMP",
                Integer.class)).isZero();
    }

    @Test
    void unaVentaDescuentaStockYNoAfectaAOtroVisitante() throws Exception {
        String uno = entrar();
        String dos = entrar();
        long negocioUno = bodega(uno);
        long negocioDos = bodega(dos);
        JsonNode producto = pedir(get("/api/productos"), uno, negocioUno).get(0);
        int antes = producto.get("stockActual").asInt();

        pedir(post("/api/ventas").contentType(MediaType.APPLICATION_JSON).content(
                "{\"detalles\":[{\"idProducto\":" + producto.get("idProducto") + ",\"cantidad\":2}]}"), uno, negocioUno);

        assertThat(pedir(get("/api/productos/" + producto.get("idProducto")), uno, negocioUno)
                .get("stockActual").asInt()).isEqualTo(antes - 2);
        assertThat(pedir(get("/api/productos"), dos, negocioDos).get(0).get("stockActual").asInt()).isEqualTo(antes);
        mvc.perform(get("/api/productos").header("Authorization", "Bearer " + dos)
                .header("X-Id-Negocio", negocioUno)).andExpect(status().isForbidden());
    }

    @Test
    void seBorranLosVisitantesMasAntiguos() throws Exception {
        for (int i = 0; i < 45; i++) {
            entrar();
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM negocio", Integer.class)).isEqualTo(80);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario", Integer.class)).isEqualTo(80);
    }
}
