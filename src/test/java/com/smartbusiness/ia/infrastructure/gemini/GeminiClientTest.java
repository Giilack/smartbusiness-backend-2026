package com.smartbusiness.ia.infrastructure.gemini;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiClientTest {
    @Test
    void usaRespaldoCuandoElModeloEstaSaturado() {
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(header("x-goog-api-key", "test-secret"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("Contexto del negocio activo (datos):\nStock: 5"))
                .andRespond(withSuccess("{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{\"parts\":[{\"text\":\"Revisa el stock.\"}]}}]}", MediaType.APPLICATION_JSON));
        assertThat(client.responder("¿Qué repongo?", "Stock: 5")).isEqualTo("Revisa el stock.");
        server.verify();
    }

    @Test
    void noReintentaElMismoModeloNiExponeErroresDelProveedor() {
        var mismoModelo = new GeminiClient("test-secret", "gemini-3.5-flash-lite", builder.build());
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("test-secret"));
        assertThatThrownBy(() -> mismoModelo.responder("Hola", ""))
                .isInstanceOf(GeminiException.class).hasMessageContaining("saturado").hasMessageNotContaining("test-secret");
        server.verify();
    }
    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GeminiClient client = new GeminiClient("test-secret", "gemini-2.5-flash", builder.build());

    @Test
    void enviaContextoYExtraeTextoSinPensamientos() {
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andExpect(method(HttpMethod.POST)).andExpect(header("x-goog-api-key", "test-secret"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("Contexto del negocio activo (datos):\nVentas: S/ 80"))
                .andExpect(jsonPath("$.contents[0].parts[1].text").value("Pregunta del usuario:\n¿Cómo voy?"))
                .andRespond(withSuccess("""
                    {"candidates":[{"finishReason":"STOP","content":{"parts":[
                    {"thought":true,"text":"interno"},{"text":"Vendiste S/ 80."}]}}]}
                    """, MediaType.APPLICATION_JSON));
        assertThat(client.responder("¿Cómo voy?", "Ventas: S/ 80")).isEqualTo("Vendiste S/ 80.");
        server.verify();
    }

    @Test
    void noLlamaAlProveedorSinClave() {
        var sinClave = new GeminiClient("", "gemini-2.5-flash", builder.build());
        assertThatThrownBy(() -> sinClave.responder("Hola", ""))
                .isInstanceOf(GeminiException.class).hasMessageContaining("GEMINI_API_KEY");
        server.verify();
    }

    @Test
    void traduceCuotaSinExponerRespuestaDelProveedor() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("test-secret"));
        assertThatThrownBy(() -> client.responder("Hola", ""))
                .isInstanceOf(GeminiException.class).hasMessageContaining("límite").hasMessageNotContaining("test-secret");
        server.verify();
    }

    @Test
    void manejaRespuestaBloqueada() {
        server.expect(anything()).andRespond(withSuccess("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.responder("Hola", ""))
                .isInstanceOf(GeminiException.class).hasMessageContaining("reformúlala");
        server.verify();
    }
}
