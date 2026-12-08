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

import com.fasterxml.jackson.databind.ObjectMapper
import com.ritense.authorization.AuthorizationContext.Companion.runWithoutAuthorization
import com.ritense.authorization.permission.ConditionContainer
import com.ritense.authorization.permission.Permission
import com.ritense.authorization.permission.PermissionRepository
import com.ritense.authorization.permission.condition.ExpressionPermissionCondition
import com.ritense.authorization.permission.condition.PermissionConditionOperator.EQUAL_TO
import com.ritense.authorization.role.Role
import com.ritense.authorization.role.RoleRepository
import com.ritense.buildingblock.service.BuildingBlockManagementService
import com.ritense.buildingblock.web.rest.dto.CreateBuildingBlockDefinitionDto
import com.ritense.document.domain.Document
import com.ritense.document.domain.impl.JsonSchemaDocument
import com.ritense.document.domain.impl.request.NewDocumentRequest
import com.ritense.document.service.DocumentService
import com.ritense.document.service.JsonSchemaDocumentActionProvider.VIEW
import com.ritense.valtimo.contract.buildingblock.BuildingBlockDefinitionId
import com.ritense.valtimo.contract.case_.CaseDefinitionId
import com.ritense.valtimoplugins.freemarker.BaseIntegrationTest
import com.ritense.valtimoplugins.freemarker.domain.ValtimoTemplate
import com.ritense.valtimoplugins.freemarker.repository.TemplateRepository
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext
import java.util.UUID

@Transactional
class TemplateRenderResourceIT : BaseIntegrationTest() {
    @Autowired
    lateinit var webApplicationContext: WebApplicationContext

    @Autowired
    lateinit var objectMapper: ObjectMapper

    @Autowired
    lateinit var documentService: DocumentService

    @Autowired
    lateinit var templateRepository: TemplateRepository

    @Autowired
    lateinit var roleRepository: RoleRepository

    @Autowired
    lateinit var permissionRepository: PermissionRepository

    @Autowired
    lateinit var buildingBlockManagementService: BuildingBlockManagementService

    lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build()
        val role = roleRepository.save(Role(key = VIEWER_ROLE))
        permissionRepository.save(
            Permission(
                resourceType = JsonSchemaDocument::class.java,
                actions = mutableListOf(VIEW),
                conditionContainer = ConditionContainer(),
                role = role,
            ),
        )
        authenticateAs(VIEWER_ROLE)
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `should render a mail template for a case and escape document values`() {
        val document = createDocument("""{ "lastname": "<i>Doe</i> & Sons", "houseNumber": 21 }""")

        render("letter-template", "mail", document.id().id)
            .andExpect(status().isOk)
            .andExpect(
                jsonPath("$.content").value("<b>Lastname: &lt;i&gt;Doe&lt;/i&gt; &amp; Sons, House number: 21!</b>"),
            )
    }

    @Test
    fun `should use the variables as process variables`() {
        saveTemplate(
            key = "greeting",
            caseDefinitionId = CaseDefinitionId("profile", "1.0.0"),
            content = "Dear \${doc.lastname}, your code is \${pv.code}",
        )
        val document = createDocument("""{ "lastname": "Doe" }""")

        render("greeting", "mail", document.id().id, mapOf("code" to "<1234>"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content").value("Dear Doe, your code is &lt;1234&gt;"))
    }

    @Test
    fun `should render the template of the building block of a building block document`() {
        val buildingBlockDefinitionId = BuildingBlockDefinitionId("render-block", "1.0.0")
        runWithoutAuthorization {
            buildingBlockManagementService.create(
                CreateBuildingBlockDefinitionDto(buildingBlockDefinitionId.key, "1.0.0", "Render block", null),
            )
        }
        saveTemplate(
            key = "greeting",
            buildingBlockDefinitionId = buildingBlockDefinitionId,
            content = "Hello \${doc.firstName}",
        )
        val document =
            createDocument(
                NewDocumentRequest(
                    buildingBlockDefinitionId.key,
                    null,
                    null,
                    buildingBlockDefinitionId.key,
                    "1.0.0",
                    objectMapper.readTree("""{ "firstName": "Jan" }"""),
                ),
            )

        render("greeting", "mail", document.id().id)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content").value("Hello Jan"))
    }

    @Test
    fun `should only list the cases the caller may view in docs`() {
        val role = roleRepository.save(Role(key = DOE_VIEWER_ROLE))
        permissionRepository.save(
            Permission(
                resourceType = JsonSchemaDocument::class.java,
                actions = mutableListOf(VIEW),
                conditionContainer =
                    ConditionContainer(
                        listOf(
                            ExpressionPermissionCondition(
                                "content.content",
                                "$.lastname",
                                EQUAL_TO,
                                "Doe",
                                String::class.java,
                            ),
                        ),
                    ),
                role = role,
            ),
        )
        authenticateAs(DOE_VIEWER_ROLE)
        saveTemplate(
            key = "all-cases",
            caseDefinitionId = CaseDefinitionId("profile", "1.0.0"),
            content = "<#list docs as d>\${d.lastname};</#list>",
        )
        val document = createDocument("""{ "lastname": "Doe" }""")
        createDocument("""{ "lastname": "Roe" }""")

        render("all-cases", "mail", document.id().id)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content", containsString("Doe;")))
            .andExpect(jsonPath("$.content", not(containsString("Roe"))))
    }

    @Test
    fun `should respond 404 when the case has no such template`() {
        val document = createDocument("""{ "lastname": "Doe", "houseNumber": 21 }""")

        render("text-letter-template", "mail", document.id().id)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.detail", containsString("'text-letter-template'")))
    }

    @Test
    fun `should respond 404 when the case doesn't exist`() {
        render("letter-template", "mail", UUID.randomUUID())
            .andExpect(status().isNotFound)
    }

    @Test
    fun `should respond 403 without permission to view the case`() {
        val document = createDocument("""{ "lastname": "Doe", "houseNumber": 21 }""")
        authenticateAs("ROLE_WITHOUT_PERMISSIONS")

        render("letter-template", "mail", document.id().id)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.content").doesNotExist())
    }

    @Test
    fun `should respond 400 without document content when a placeholder is missing`() {
        val document = createDocument("""{ "lastname": "Secret-Lastname" }""")

        render("letter-template", "mail", document.id().id)
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.detail", containsString("'doc:houseNumber'")))
            .andExpect(jsonPath("$.detail", not(containsString("Secret-Lastname"))))
    }

    @Test
    fun `should respond 400 without document content when the template fails`() {
        saveTemplate(
            key = "broken",
            caseDefinitionId = CaseDefinitionId("profile", "1.0.0"),
            content = "\${doc.lastname?number}",
        )
        val document = createDocument("""{ "lastname": "Secret-Lastname" }""")

        render("broken", "mail", document.id().id)
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.detail", containsString("line 1")))
            .andExpect(jsonPath("$.detail", not(containsString("Secret-Lastname"))))
    }

    private fun render(
        templateKey: String,
        templateType: String,
        documentId: UUID,
        variables: Map<String, Any?>? = null,
    ): ResultActions =
        mockMvc.perform(
            post("/api/v1/template/render")
                .contentType(APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        mapOf(
                            "templateKey" to templateKey,
                            "templateType" to templateType,
                            "documentId" to documentId,
                            "variables" to variables,
                        ),
                    ),
                ),
        )

    private fun authenticateAs(role: String) {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken("user", null, listOf(SimpleGrantedAuthority(role)))
    }

    private fun saveTemplate(
        key: String,
        caseDefinitionId: CaseDefinitionId? = null,
        buildingBlockDefinitionId: BuildingBlockDefinitionId? = null,
        content: String,
    ) = templateRepository.save(
        ValtimoTemplate(
            key = key,
            caseDefinitionId = caseDefinitionId,
            buildingBlockDefinitionId = buildingBlockDefinitionId,
            type = "mail",
            content = content,
        ),
    )

    private fun createDocument(content: String): Document =
        createDocument(NewDocumentRequest("profile", "profile", "1.0.0", objectMapper.readTree(content)))

    private fun createDocument(request: NewDocumentRequest): Document =
        runWithoutAuthorization {
            documentService.createDocument(request).resultingDocument().orElseThrow()
        }

    companion object {
        private const val VIEWER_ROLE = "ROLE_TEMPLATE_RENDER_TEST"
        private const val DOE_VIEWER_ROLE = "ROLE_TEMPLATE_RENDER_DOE_TEST"
    }
}
