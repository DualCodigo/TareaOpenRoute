package com.dgp.springopenrouter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Configuración del cliente HTTP que usará PromptService
 * para llamar a la API de OpenRouter.
 *
 * ¿Por qué un @Bean y no "new RestTemplate()" directamente en el Service?
 *
 * Porque al declararlo como bean Spring lo gestiona como singleton:
 * una sola instancia compartida, reutilizando el pool de conexiones
 * HTTP subyacente. Hacer "new RestTemplate()" en cada petición
 * crea un cliente nuevo cada vez, lo que es ineficiente.
 *
 * Además, tenerlo como bean facilita reemplazarlo en tests
 * con un mock sin tocar el código del servicio.
 */
@Configuration
public class RestTemplateConfig {

    /**
     * Bean RestTemplate disponible para inyección con @Autowired
     * o mediante constructor en cualquier clase Spring.
     *
     * No se configura timeout aquí intencionadamente: los modelos
     * free-tier de OpenRouter pueden tardar varios segundos en responder
     * y el timeout por defecto (infinito) es aceptable para una demo.
     * En producción se añadiría un RequestConfig con connectTimeout
     * y readTimeout explícitos.
     */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}