package com.dgp.springopenrouter.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Mapea el bloque "app.openrouter" del application.yaml a un bean
 * inyectable en cualquier clase Spring.
 *
 * Gracias a @ConfigurationProperties, Spring Boot enlaza automáticamente
 * cada campo del YAML con su atributo Java correspondiente, sin necesidad
 * de usar @Value campo a campo.
 *
 * Estructura que mapea:
 *
 * app:
 *   openrouter:
 *     models:
 *       - id, label, provider, contextInfo
 *     temperatures:
 *       - value, label
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.openrouter")
public class AppProperties {

    /** Lista de modelos free-tier definidos en el YAML */
    private List<ModelConfig> models;

    /** Lista de niveles de temperatura definidos en el YAML */
    private List<TemperatureConfig> temperatures;

    // ── Clase interna: un modelo ──────────────────────────────────────────

    /**
     * Representa cada entrada del bloque "models" en el YAML.
     * El campo "id" es el slug exacto que se envía a OpenRouter.
     * El campo "contextInfo" equivale al "qInfo" del proyecto Ollama,
     * pero aquí muestra la ventana de contexto en lugar de la cuantización.
     */
    @Data
    public static class ModelConfig {
        /** ID exacto del modelo en OpenRouter (p.ej. meta-llama/llama-3.3-70b-instruct:free) */
        private String id;

        /** Nombre legible para mostrar en el select del formulario */
        private String label;

        /** Empresa proveedora del modelo (Meta, Google, NVIDIA...) */
        private String provider;

        /** Ventana de contexto del modelo (p.ej. "131K tokens") */
        private String contextInfo;
    }

    // ── Clase interna: una temperatura ───────────────────────────────────

    /**
     * Representa cada entrada del bloque "temperatures" en el YAML.
     * El campo "value" es el double que se envía a OpenRouter.
     * El campo "label" es el texto descriptivo del select.
     */
    @Data
    public static class TemperatureConfig {
        /** Valor numérico de la temperatura (0.0 - 1.0) */
        private double value;

        /** Texto descriptivo para el select (p.ej. "0.6 — Equilibrada") */
        private String label;
    }
}