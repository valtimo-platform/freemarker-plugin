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

package com.ritense.valtimoplugins.freemarker.repository

import com.ritense.document.domain.impl.JsonSchemaDocument
import jakarta.persistence.EntityManager
import org.hibernate.jpa.HibernateHints.HINT_FETCH_SIZE
import org.hibernate.jpa.HibernateHints.HINT_READ_ONLY
import org.springframework.data.jpa.domain.Specification
import java.util.stream.Stream

interface JsonSchemaDocumentRepositoryStreamingCustom {
    /** Like [JsonSchemaDocumentRepositoryStreaming.streamContentByBlueprintKey], limited to the matching documents. */
    fun streamContent(
        blueprintKey: String,
        specification: Specification<JsonSchemaDocument>,
    ): Stream<String>
}

class JsonSchemaDocumentRepositoryStreamingCustomImpl(
    private val entityManager: EntityManager,
) : JsonSchemaDocumentRepositoryStreamingCustom {
    override fun streamContent(
        blueprintKey: String,
        specification: Specification<JsonSchemaDocument>,
    ): Stream<String> {
        val cb = entityManager.criteriaBuilder
        val query = cb.createQuery(String::class.java)
        val root = query.from(JsonSchemaDocument::class.java)
        query.select(root.get<Any>("content").get("content"))
        val byBlueprintKey =
            cb.equal(
                root.get<Any>("documentDefinitionId").get<Any>("blueprintId").get<String>("blueprintKey"),
                blueprintKey,
            )
        query.where(*listOfNotNull(byBlueprintKey, specification.toPredicate(root, query, cb)).toTypedArray())
        return entityManager
            .createQuery(query)
            .setHint(HINT_FETCH_SIZE, 500)
            .setHint(HINT_READ_ONLY, true)
            .resultStream
    }
}
