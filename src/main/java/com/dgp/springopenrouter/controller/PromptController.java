package com.dgp.springopenrouter.controller;

import com.dgp.springopenrouter.model.PromptEntry;
import com.dgp.springopenrouter.service.PromptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Controlador MVC que gestiona las peticiones HTTP de la vista Thymeleaf.
 *
 * Responsabilidades:
 *   1. Atender GET "/"     → cargar formulario con modelos, temperaturas e historial
 *   2. Atender POST "/openrouter/ask" → procesar el prompt y redirigir con resultado
 *
 * Este controlador NO contiene lógica de negocio: delega todo en PromptService.
 * Solo se encarga de recibir los parámetros HTTP, llamar al servicio
 * y preparar el modelo de datos que Thymeleaf necesita para renderizar la vista.
 *
 * Patrón POST → Redirect → GET (PRG):
 * Tras el POST usamos RedirectAttributes para pasar el resultado a través
 * de la redirección. Así evitamos que al pulsar F5 en el navegador
 * se reenvíe el formulario y se duplique la petición a OpenRouter.
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class PromptController {

    private final PromptService promptService;

    // ══════════════════════════════════════════════════════════════════════
    // GET / — carga inicial de la página
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Renderiza la página principal con:
     *   - Lista de modelos disponibles (del YAML) para el select
     *   - Lista de temperaturas (del YAML) para el select
     *   - Página del historial de interacciones (de MongoDB Atlas)
     *   - Último resultado si viene de una redirección POST (flash attribute)
     *
     * El parámetro "page" es 0-based: la URL /?page=0 es la primera página,
     * /?page=1 la segunda, etc. El valor por defecto es 0.
     *
     * @param page   número de página del historial (0-based, default 0)
     * @param model  modelo de datos de Spring MVC para Thymeleaf
     * @return       nombre de la plantilla Thymeleaf a renderizar ("index")
     */
    @GetMapping("/")
    public String index(
            @RequestParam(defaultValue = "0") int page,
            Model model) {

        log.debug("GET / — página del historial: {}", page);

        // Modelos y temperaturas del YAML → para los selects del formulario
        model.addAttribute("modelos",      promptService.getModelos());
        model.addAttribute("temperaturas", promptService.getTemperaturas());

        // Historial paginado de MongoDB Atlas
        Page<PromptEntry> historial = promptService.getHistorial(page);
        model.addAttribute("historial",    historial.getContent());
        model.addAttribute("currentPage",  historial.getNumber());
        model.addAttribute("totalPages",   historial.getTotalPages());
        model.addAttribute("hasPrevious",  historial.hasPrevious());
        model.addAttribute("hasNext",      historial.hasNext());
        model.addAttribute("totalItems",   historial.getTotalElements());

        return "index";
    }

    // ══════════════════════════════════════════════════════════════════════
    // POST /openrouter/ask — procesa el prompt del formulario
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Recibe el prompt del formulario, lo envía a OpenRouter a través del
     * servicio y redirige a GET "/" pasando el resultado como flash attribute.
     *
     * ¿Por qué RedirectAttributes y no Model directamente?
     * Si devolviéramos la vista directamente desde el POST, al pulsar F5
     * el navegador reenviaría el POST → nueva petición a OpenRouter →
     * duplicado en MongoDB. Con el patrón PRG (Post-Redirect-Get), el POST
     * redirige a GET y F5 solo recarga el GET, sin efectos secundarios.
     *
     * Los flash attributes sobreviven a una sola redirección HTTP y luego
     * desaparecen automáticamente. Spring los almacena en sesión durante
     * el tiempo que dura la redirección.
     *
     * @param prompt            texto del textarea del formulario
     * @param modelId           ID del modelo seleccionado en el select
     * @param temperature       temperatura seleccionada en el select
     * @param redirectAttributes atributos que sobreviven a la redirección
     * @return                  redirección a GET "/"
     */
    @PostMapping("/openrouter/ask")
    public String ask(
            @RequestParam String prompt,
            @RequestParam String modelId,
            @RequestParam double temperature,
            RedirectAttributes redirectAttributes) {

        log.info("POST /openrouter/ask — modelo: {} | temperatura: {}", modelId, temperature);

        try {
            PromptEntry resultado = promptService.sendPrompt(prompt, modelId, temperature);

            // Pasar el resultado a la vista a través de la redirección
            redirectAttributes.addFlashAttribute("resultado", resultado);
            log.info("Prompt procesado correctamente. Redirigiendo a GET /");

        } catch (RuntimeException e) {
            // Si OpenRouter falla (429, modelo no disponible, etc.)
            // pasamos el mensaje de error como flash attribute para
            // mostrarlo en la vista sin perder el formulario
            log.error("Error al procesar el prompt: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("errorMensaje", e.getMessage());
            redirectAttributes.addFlashAttribute("promptOriginal", prompt);
        }

        return "redirect:/";
    }
}