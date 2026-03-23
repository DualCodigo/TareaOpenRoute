package com.dgp.springopenrouter.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.LocalDateTime;

/**
 * Documento MongoDB que representa una interacción completa
 * entre el usuario y un modelo de IA a través de OpenRouter.
 *
 * Cada vez que el usuario envía un prompt desde el formulario,
 * se crea y persiste una instancia de esta clase en la colección
 * "prompts" de MongoDB Atlas.
 *
 * La anotación @Document equivale a @Entity en JPA, pero para MongoDB.
 * No hay esquema fijo: MongoDB almacena cada instancia como un documento
 * BSON (Binary JSON) con los campos que tenga en ese momento.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "prompts")
public class PromptEntry {

    /**
     * Identificador único del documento en MongoDB.
     * MongoDB lo genera automáticamente como ObjectId si no se
     * proporciona uno. Se mapea al campo "_id" del documento BSON.
     */
    @Id
    private String id;

    // ── Datos de entrada (lo que envió el usuario) ────────────────────────

    /** Texto del prompt introducido por el usuario en el formulario */
    private String prompt;

    /**
     * ID del modelo seleccionado en el formulario.
     * Puede ser un modelo específico (meta-llama/llama-3.3-70b-instruct:free)
     * o el router automático (openrouter/free).
     */
    @Field("model_requested")
    private String modelRequested;

    /** Temperatura seleccionada en el formulario (0.0 - 1.0) */
    private double temperature;

    // ── Datos de respuesta (lo que devolvió OpenRouter) ───────────────────

    /**
     * Texto de la respuesta del modelo.
     * Extraído de: choices[0].message.content
     */
    private String response;

    /**
     * Modelo real que procesó la petición.
     * Puede diferir de modelRequested cuando se usa openrouter/free,
     * ya que el router elige el modelo disponible en ese momento.
     * Extraído de: model (campo raíz del JSON de respuesta)
     * Ejemplo real observado: "nvidia/nemotron-nano-12b-v2-vl:free"
     */
    @Field("model_used")
    private String modelUsed;

    /**
     * Proveedor que sirvió la petición.
     * Extraído de: provider (campo raíz del JSON de respuesta)
     * Ejemplo real observado: "Nvidia"
     */
    private String provider;

    /**
     * Razonamiento interno del modelo (chain-of-thought).
     * Solo presente en modelos de tipo reasoning como Nemotron.
     * Extraído de: choices[0].message.reasoning
     * Puede ser null para modelos que no exponen reasoning.
     */
    private String reasoning;

    // ── Métricas de uso ───────────────────────────────────────────────────

    /**
     * Tokens consumidos por el prompt de entrada.
     * Extraído de: usage.prompt_tokens
     */
    @Field("prompt_tokens")
    private int promptTokens;

    /**
     * Tokens generados en la respuesta (sin contar reasoning tokens).
     * Extraído de: usage.completion_tokens
     */
    @Field("completion_tokens")
    private int completionTokens;

    /**
     * Total de tokens de la interacción (prompt + completion).
     * Extraído de: usage.total_tokens
     */
    @Field("total_tokens")
    private int totalTokens;

    /**
     * Coste en dólares de la interacción.
     * Para modelos :free siempre es 0.0, pero lo guardamos
     * para demostrar que la aplicación es extensible a modelos de pago.
     * Extraído de: usage.cost
     */
    private double cost;

    // ── Metadatos de la aplicación ────────────────────────────────────────

    /**
     * Fecha y hora en que se procesó la interacción.
     * Lo genera la propia aplicación (no viene del JSON de OpenRouter)
     * para tener control sobre la zona horaria del servidor.
     */
    @Field("created_at")
    private LocalDateTime createdAt;
}