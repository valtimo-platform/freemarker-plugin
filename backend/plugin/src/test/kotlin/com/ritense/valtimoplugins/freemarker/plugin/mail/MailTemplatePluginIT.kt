/*
 * Copyright 2015-2022 Ritense BV, the Netherlands.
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

package com.ritense.valtimoplugins.freemarker.plugin.mail

import com.ritense.authorization.AuthorizationContext.Companion.runWithoutAuthorization
import com.ritense.document.domain.Document
import com.ritense.document.domain.impl.request.NewDocumentRequest
import com.ritense.document.service.DocumentService
import com.ritense.plugin.domain.PluginConfiguration
import com.ritense.plugin.domain.PluginConfigurationId
import com.ritense.plugin.service.PluginService
import com.ritense.processdocument.domain.impl.request.NewDocumentAndStartProcessRequest
import com.ritense.processdocument.service.ProcessDocumentService
import com.ritense.processdocument.service.result.NewDocumentAndStartProcessResult
import com.ritense.resource.service.TemporaryResourceStorageService
import com.ritense.valtimo.contract.case_.CaseDefinitionId
import com.ritense.valtimo.contract.json.MapperSingleton
import com.ritense.valtimo.operaton.service.OperatonRuntimeService
import com.ritense.valtimoplugins.freemarker.BaseIntegrationTest
import com.ritense.valtimoplugins.freemarker.domain.ValtimoTemplate
import com.ritense.valtimoplugins.freemarker.repository.TemplateRepository
import com.ritense.valtimoplugins.freemarker.service.TemplateService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.operaton.bpm.engine.RuntimeService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Transactional
class MailTemplatePluginIT : BaseIntegrationTest() {
    @Autowired
    lateinit var processDocumentService: ProcessDocumentService

    @Autowired
    lateinit var pluginService: PluginService

    @Autowired
    lateinit var operatonRuntimeService: OperatonRuntimeService

    @Autowired
    lateinit var storageService: TemporaryResourceStorageService

    @Autowired
    lateinit var runtimeService: RuntimeService

    @Autowired
    lateinit var documentService: DocumentService

    @Autowired
    lateinit var templateService: TemplateService

    @Autowired
    lateinit var templateRepository: TemplateRepository

    lateinit var configuration: PluginConfiguration

    @BeforeEach
    internal fun setUp() {
        configuration =
            pluginService.getPluginConfiguration(
                PluginConfigurationId(UUID.fromString("515cc605-b5e5-4875-bbf0-f609f788f80e")),
            )
    }

    @Test
    fun `save generate mail and save to temporary file`() {
        val result = createDocumentAndStartProcess("""{ "lastname": "Doe", "houseNumber": 133 }""")

        val contentId =
            runWithoutAuthorization {
                operatonRuntimeService.getVariables(
                    result.resultingProcessInstanceId().get().toString(),
                    listOf("contentId"),
                )["contentId"] as String
            }
        assertNotNull(contentId)
        val mailContent = storageService.getResourceContentAsInputStream(contentId).bufferedReader().readText()
        assertEquals("<b>Lastname: Doe, House number: 133!</b>", mailContent)
    }

    @Test
    fun `should list all cases in docs when a user without permissions starts the process`() {
        val existing =
            templateService.getTemplate("letter-template", CaseDefinitionId("profile", "1.0.0"), templateType = "mail")
        templateRepository.save(
            ValtimoTemplate(
                id = existing.id,
                key = existing.key,
                caseDefinitionId = existing.caseDefinitionId,
                type = existing.type,
                content = "<#list docs as d>\${d.lastname};</#list>",
            ),
        )
        val document = createDocument("""{ "lastname": "Doe" }""")
        createDocument("""{ "lastname": "Roe" }""")
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(
                "user",
                null,
                listOf(SimpleGrantedAuthority("ROLE_WITHOUT_PERMISSIONS")),
            )

        val processInstance =
            try {
                runtimeService.startProcessInstanceByKey(PROCESS_DEFINITION_KEY, document.id().toString())
            } finally {
                SecurityContextHolder.clearContext()
            }

        val contentId =
            runWithoutAuthorization {
                operatonRuntimeService.getVariables(processInstance.id, listOf("contentId"))["contentId"] as String
            }
        val mailContent = storageService.getResourceContentAsInputStream(contentId).bufferedReader().readText()
        assertTrue(mailContent.contains("Doe;"), mailContent)
        assertTrue(mailContent.contains("Roe;"), mailContent)
    }

    private fun createDocument(content: String): Document =
        runWithoutAuthorization {
            documentService
                .createDocument(
                    NewDocumentRequest(
                        DOCUMENT_DEFINITION_NAME,
                        CASE_DEFINITION_KEY,
                        CASE_DEFINITION_VERSION_TAG,
                        MapperSingleton.get().readTree(content),
                    ),
                ).resultingDocument()
                .orElseThrow()
        }

    private fun createDocumentAndStartProcess(
        documentContent: String = "{}",
        processVars: Map<String, Any> = emptyMap(),
    ): NewDocumentAndStartProcessResult {
        val request =
            NewDocumentAndStartProcessRequest(
                PROCESS_DEFINITION_KEY,
                NewDocumentRequest(
                    DOCUMENT_DEFINITION_NAME,
                    CASE_DEFINITION_KEY,
                    CASE_DEFINITION_VERSION_TAG,
                    MapperSingleton.get().readTree(documentContent),
                ),
            )
        request.withProcessVars(processVars)
        val result = runWithoutAuthorization { processDocumentService.newDocumentAndStartProcess(request) }
        if (result.errors().isNotEmpty()) {
            throw IllegalStateException(result.errors().first().asString())
        }
        return result
    }

    companion object {
        private const val CASE_DEFINITION_KEY = "profile"
        private const val CASE_DEFINITION_VERSION_TAG = "1.0.0"
        private const val PROCESS_DEFINITION_KEY = "MailTemplateTestProcess"
        private const val DOCUMENT_DEFINITION_NAME = "profile"
    }
}
