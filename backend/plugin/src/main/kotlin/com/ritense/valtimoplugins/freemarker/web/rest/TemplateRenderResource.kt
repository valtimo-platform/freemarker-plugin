/*
 * Copyright 2015-2026 Ritense BV, the Netherlands.
 *
 * Licensed under EUPL, Version 1.2 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ritense.valtimoplugins.freemarker.web.rest

import com.ritense.document.domain.impl.JsonSchemaDocumentId
import com.ritense.document.service.DocumentService
import com.ritense.valtimo.contract.annotation.SkipComponentScan
import com.ritense.valtimo.contract.domain.ValtimoMediaType.APPLICATION_JSON_UTF8_VALUE
import com.ritense.valtimo.contract.endpoint.EndpointDescription
import com.ritense.valtimoplugins.freemarker.model.CircularTemplateReferenceException
import com.ritense.valtimoplugins.freemarker.model.MissingPlaceholderException
import com.ritense.valtimoplugins.freemarker.service.TemplateService
import com.ritense.valtimoplugins.freemarker.web.rest.dto.RenderTemplateRequest
import com.ritense.valtimoplugins.freemarker.web.rest.dto.RenderTemplateResponse
import freemarker.core.ParseException
import freemarker.template.TemplateException
import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.http.HttpStatus.NOT_FOUND
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import kotlin.jvm.optionals.getOrNull

@RestController
@SkipComponentScan
@RequestMapping("/api", produces = [APPLICATION_JSON_UTF8_VALUE])
class TemplateRenderResource(
    private val templateService: TemplateService,
    private val documentService: DocumentService,
) {
    @PostMapping("/v1/template/render")
    @EndpointDescription(
        en = "Render a template with the data of a case",
        nl = "Een sjabloon vullen met de gegevens van een dossier",
    )
    fun renderTemplate(
        @RequestBody request: RenderTemplateRequest,
    ): ResponseEntity<RenderTemplateResponse> {
        // Requires VIEW on the document, like GET /api/v1/document/{id}
        val document =
            documentService.findBy(JsonSchemaDocumentId.existingId(request.documentId)).getOrNull()
                ?: throw ResponseStatusException(NOT_FOUND, "Case '${request.documentId}' not found")
        val template =
            templateService.findTemplate(
                templateKey = request.templateKey,
                caseDefinitionId = document.definitionId().caseDefinitionId(),
                buildingBlockDefinitionId = document.definitionId().buildingBlockDefinitionId(),
                templateType = request.templateType,
            ) ?: throw ResponseStatusException(
                NOT_FOUND,
                "No ${request.templateType} template '${request.templateKey}' found for case '${request.documentId}'",
            )
        // Messages name the template and placeholder only; FreeMarker's own messages can contain document values
        val content =
            try {
                templateService.generate(template, document, request.variables.orEmpty())
            } catch (e: MissingPlaceholderException) {
                throw ResponseStatusException(BAD_REQUEST, e.message)
            } catch (e: CircularTemplateReferenceException) {
                throw ResponseStatusException(BAD_REQUEST, e.message)
            } catch (e: TemplateException) {
                throw ResponseStatusException(
                    BAD_REQUEST,
                    "Template '$template' failed to render at line ${e.lineNumber}, column ${e.columnNumber}",
                )
            } catch (e: ParseException) {
                throw ResponseStatusException(
                    BAD_REQUEST,
                    "Template '$template' has a syntax error at line ${e.lineNumber}, column ${e.columnNumber}",
                )
            }
        return ResponseEntity.ok(RenderTemplateResponse(content))
    }

    // Handled here, because Valtimo's error handler leaves the reason out of the response
    @ExceptionHandler
    fun handleResponseStatusException(e: ResponseStatusException): ResponseEntity<ProblemDetail> =
        ResponseEntity.status(e.statusCode).body(e.body)
}
