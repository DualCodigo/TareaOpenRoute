package com.dgp.springopenrouter.repository;

import com.dgp.springopenrouter.model.PromptEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio Spring Data MongoDB para la entidad PromptEntry.
 *
 * Al extender MongoRepository<PromptEntry, String> obtenemos
 * gratuitamente todas las operaciones CRUD básicas:
 *   - save()       → insertar o actualizar un documento
 *   - findById()   → buscar por _id
 *   - findAll()    → recuperar todos los documentos
 *   - delete()     → eliminar un documento
 *   - count()      → contar documentos
 *
 * El segundo parámetro genérico "String" es el tipo del @Id
 * de PromptEntry, que MongoDB gestiona como ObjectId pero
 * Spring Data lo expone como String para simplificar el código.
 *
 * No es necesario escribir ninguna query: Spring Data interpreta
 * el nombre del método y genera la consulta MongoDB automáticamente.
 * Esto se llama "Query Derivation" o "Derived Queries".
 */
@Repository
public interface PromptRepository extends MongoRepository<PromptEntry, String> {

    /**
     * Recupera todos los documentos de la colección "prompts"
     * ordenados por el campo "created_at" de forma descendente
     * (el más reciente primero), con soporte de paginación.
     *
     * Spring Data interpreta el nombre del método así:
     *   findAll          → buscar todos los documentos
     *   By               → sin filtro de campo (todos)
     *   OrderBy          → aplicar ordenación
     *   CreatedAt        → por el campo createdAt / created_at
     *   Desc             → orden descendente
     *
     * El parámetro Pageable recibe el número de página y el
     * tamaño de página. Spring Data genera internamente:
     *   db.prompts.find().sort({ created_at: -1 }).skip(N).limit(M)
     *
     * Page<PromptEntry> devuelve no solo los documentos de esa página
     * sino también metadatos: total de elementos, total de páginas,
     * si hay página siguiente, si hay página anterior, etc.
     * Estos metadatos los usará el Controller para construir
     * la navegación de paginación en la vista Thymeleaf.
     *
     * @param pageable objeto con número de página (0-based) y tamaño
     * @return página de resultados con metadatos de paginación
     */
    Page<PromptEntry> findAllByOrderByCreatedAtDesc(Pageable pageable);
}