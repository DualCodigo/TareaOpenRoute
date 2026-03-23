package com.dgp.springopenrouter.service;

import com.dgp.springopenrouter.config.AppProperties;
import com.dgp.springopenrouter.model.PromptEntry;
import com.dgp.springopenrouter.repository.PromptRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Capa de negocio de la aplicación.
 *
 * Responsabilidades:
 *   1. Construir y enviar la petición HTTP a OpenRouter
 *   2. Parsear la respuesta JSON
 *   3. Persistir la interacción completa en MongoDB Atlas
 *   4. Proporcionar el historial paginado al Controller
 *
 * Esta clase NO conoce ni la vista Thymeleaf ni el Controller:
 * solo recibe datos, hace su trabajo y devuelve resultados.
 * Eso es separación de responsabilidades aplicada.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PromptService {

    // ── Inyección de dependencias por constructor (Lombok @RequiredArgsConstructor)

    private final RestTemplate restTemplate;
    private final PromptRepository repository;
    private final AppProperties appProperties;

    // ── Valores del YAML inyectados con @Value ────────────────────────────

    @Value("${openrouter.api.url}")
    private String apiUrl;

    @Value("${openrouter.api.key}")
    private String apiKey;

    // ── Constantes internas ───────────────────────────────────────────────

    /** Número de registros por página en el historial */
    private static final int PAGE_SIZE = 10;

    // ══════════════════════════════════════════════════════════════════════
    // MÉTODO PRINCIPAL: enviar prompt a OpenRouter y persistir resultado
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Envía un prompt al modelo indicado a través de OpenRouter,
     * persiste la interacción completa en MongoDB y devuelve
     * el documento guardado con todos sus metadatos.
     *
     * @param prompt        texto introducido por el usuario
     * @param modelId       ID del modelo elegido en el formulario
     * @param temperature   temperatura elegida en el formulario
     * @return              PromptEntry persistido con la respuesta y métricas
     * @throws RuntimeException si OpenRouter devuelve un error no recuperable
     */
    public PromptEntry sendPrompt(String prompt, String modelId, double temperature) {

        log.info("Enviando prompt al modelo: {} | temperatura: {}", modelId, temperature);

        // ── 1. Construir cabeceras HTTP ───────────────────────────────────
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);
        // Cabeceras opcionales de OpenRouter para identificar la aplicación
        // en el dashboard de uso (no afectan al funcionamiento)
        headers.set("HTTP-Referer", "http://localhost:8080");
        headers.set("X-Title", "springopenrouter");

        // ── 2. Construir cuerpo de la petición ────────────────────────────
        // Formato compatible con la especificación de OpenAI
        Map<String, Object> body = Map.of(
                "model",       modelId,
                "temperature", temperature,
                "messages",    List.of(
                        Map.of("role", "user", "content", prompt)
                )
        );

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        // ── 3. Ejecutar la llamada HTTP a OpenRouter ──────────────────────
        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(
                    apiUrl, request, Map.class
            );

            log.info("Respuesta recibida de OpenRouter. Status: {}", response.getStatusCode());

            // ── 4. Parsear la respuesta JSON ──────────────────────────────
            return parsearYPersistir(response.getBody(), prompt, modelId, temperature);

        } catch (HttpClientErrorException e) {
            // 4xx: error del cliente (401 clave inválida, 400 modelo incorrecto...)
            log.error("Error del cliente al llamar a OpenRouter: {} - {}",
                    e.getStatusCode(), e.getResponseBodyAsString());
            throw new RuntimeException(
                    "Error al llamar a OpenRouter (" + e.getStatusCode() + "): "
                            + extraerMensajeError(e.getResponseBodyAsString()), e
            );

        } catch (HttpServerErrorException e) {
            // 5xx: error del servidor de OpenRouter o del proveedor upstream
            log.error("Error del servidor de OpenRouter: {} - {}",
                    e.getStatusCode(), e.getResponseBodyAsString());
            throw new RuntimeException(
                    "OpenRouter no disponible en este momento. Inténtalo de nuevo.", e
            );
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // MÉTODO DE CONSULTA: historial paginado para el Controller
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Recupera una página del historial de interacciones ordenado
     * por fecha descendente (el más reciente primero).
     *
     * @param page número de página solicitada (0-based)
     * @return     Page con los documentos y metadatos de paginación
     */
    public Page<PromptEntry> getHistorial(int page) {
        return repository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(page, PAGE_SIZE)
        );
    }

    /**
     * Expone la lista de modelos configurados en el YAML
     * para que el Controller la pase a la vista Thymeleaf.
     *
     * @return lista de ModelConfig con id, label, provider y contextInfo
     */
    public List<AppProperties.ModelConfig> getModelos() {
        return appProperties.getModels();
    }

    /**
     * Expone la lista de temperaturas configuradas en el YAML.
     *
     * @return lista de TemperatureConfig con value y label
     */
    public List<AppProperties.TemperatureConfig> getTemperaturas() {
        return appProperties.getTemperatures();
    }

    // ══════════════════════════════════════════════════════════════════════
    // MÉTODOS PRIVADOS DE APOYO
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Extrae los campos relevantes del JSON de respuesta de OpenRouter,
     * construye un PromptEntry con el patrón Builder y lo persiste en Atlas.
     *
     * Estructura del JSON que parseamos (verificada en prueba real):
     * {
     *   "model":    "nvidia/nemotron-nano-12b-v2-vl:free",   ← modelo real usado
     *   "provider": "Nvidia",                                 ← proveedor real
     *   "choices": [{
     *     "message": {
     *       "content":   "Hola",                             ← respuesta
     *       "reasoning": "Okay, the user wrote..."           ← puede ser null
     *     }
     *   }],
     *   "usage": {
     *     "prompt_tokens":     19,
     *     "completion_tokens": 124,
     *     "total_tokens":      143,
     *     "cost":              0
     *   }
     * }
     */
    @SuppressWarnings("unchecked")
    private PromptEntry parsearYPersistir(Map<String, Object> json,
                                          String prompt,
                                          String modelRequested,
                                          double temperature) {
        // Extraer modelo y proveedor reales (pueden diferir del solicitado
        // cuando se usa openrouter/free como router automático)
        String modelUsed = (String) json.get("model");
        String provider  = (String) json.getOrDefault("provider", "Desconocido");

        // Navegar hasta choices[0].message
        List<Map<String, Object>> choices =
                (List<Map<String, Object>>) json.get("choices");
        Map<String, Object> message =
                (Map<String, Object>) choices.get(0).get("message");

        String response  = (String) message.get("content");
        // reasoning solo existe en modelos que exponen chain-of-thought
        String reasoning = (String) message.getOrDefault("reasoning", null);

        // Navegar hasta usage
        Map<String, Object> usage = (Map<String, Object>) json.get("usage");
        int promptTokens     = (int) usage.get("prompt_tokens");
        int completionTokens = (int) usage.get("completion_tokens");
        int totalTokens      = (int) usage.get("total_tokens");
        // cost viene como Double o Integer según el modelo, siempre 0 en free-tier
        double cost = ((Number) usage.get("cost")).doubleValue();

        log.info("Respuesta parseada. Modelo usado: {} | Proveedor: {} | Tokens: {}",
                modelUsed, provider, totalTokens);

        // Construir y persistir el documento en MongoDB Atlas
        PromptEntry entry = PromptEntry.builder()
                .prompt(prompt)
                .modelRequested(modelRequested)
                .temperature(temperature)
                .response(response)
                .reasoning(reasoning)
                .modelUsed(modelUsed)
                .provider(provider)
                .promptTokens(promptTokens)
                .completionTokens(completionTokens)
                .totalTokens(totalTokens)
                .cost(cost)
                .createdAt(LocalDateTime.now())
                .build();

        PromptEntry guardado = repository.save(entry);
        log.info("Interacción persistida en MongoDB con id: {}", guardado.getId());

        return guardado;
    }

    /**
     * Intenta extraer el campo "message" del JSON de error de OpenRouter
     * para mostrar un mensaje más claro al usuario.
     * Si el JSON no tiene el formato esperado, devuelve el cuerpo crudo.
     *
     * Formato típico de error de OpenRouter:
     * { "error": { "message": "...", "code": 429 } }
     */
    private String extraerMensajeError(String responseBody) {
        try {
            // Búsqueda simple sin librería extra: buscamos el valor de "message"
            if (responseBody.contains("\"message\"")) {
                int start = responseBody.indexOf("\"message\"") + 11;
                // Saltar hasta el valor (después de ": \"")
                start = responseBody.indexOf("\"", start) + 1;
                int end = responseBody.indexOf("\"", start);
                return responseBody.substring(start, end);
            }
        } catch (Exception ignored) {
            // Si el parseo falla, devolvemos el cuerpo completo
        }
        return responseBody;
    }
}