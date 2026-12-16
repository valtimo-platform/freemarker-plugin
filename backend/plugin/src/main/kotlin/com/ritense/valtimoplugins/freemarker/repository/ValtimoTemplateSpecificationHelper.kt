/*
 * Copyright 2015-2024 Ritense BV, the Netherlands.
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

import com.ritense.valtimo.contract.buildingblock.BuildingBlockDefinitionId
import com.ritense.valtimo.contract.case_.CaseDefinitionId
import com.ritense.valtimoplugins.freemarker.domain.ValtimoTemplate
import org.springframework.data.jpa.domain.PredicateSpecification

class ValtimoTemplateSpecificationHelper {
    companion object {
        const val KEY: String = "key"
        const val CASE_DEFINITION_ID: String = "caseDefinitionId"
        const val BUILDING_BLOCK_DEFINITION_ID: String = "buildingBlockDefinitionId"
        const val TYPE: String = "type"

        @JvmStatic
        fun query() =
            PredicateSpecification<ValtimoTemplate> { _, cb ->
                cb.equal(cb.literal(1), 1)
            }

        @JvmStatic
        fun byKey(key: String) =
            PredicateSpecification<ValtimoTemplate> { root, cb ->
                cb.equal(root.get<Any>(KEY), key)
            }

        @JvmStatic
        fun byCaseDefinitionId(caseDefinitionId: CaseDefinitionId?) =
            PredicateSpecification<ValtimoTemplate> { root, cb ->
                if (caseDefinitionId == null) {
                    root.get<Any>(CASE_DEFINITION_ID).isNull
                } else {
                    cb.equal(root.get<Any>(CASE_DEFINITION_ID), caseDefinitionId)
                }
            }

        /** Templates of any version of the case definition */
        @JvmStatic
        fun byCaseDefinitionKey(caseDefinitionKey: String) =
            PredicateSpecification<ValtimoTemplate> { root, cb ->
                cb.equal(root.get<Any>(CASE_DEFINITION_ID).get<String>("key"), caseDefinitionKey)
            }

        @JvmStatic
        fun byBuildingBlockDefinitionId(buildingBlockDefinitionId: BuildingBlockDefinitionId?) =
            PredicateSpecification<ValtimoTemplate> { root, cb ->
                if (buildingBlockDefinitionId == null) {
                    root.get<Any>(BUILDING_BLOCK_DEFINITION_ID).isNull
                } else {
                    cb.equal(root.get<Any>(BUILDING_BLOCK_DEFINITION_ID), buildingBlockDefinitionId)
                }
            }

        @JvmStatic
        fun byType(type: String) =
            PredicateSpecification<ValtimoTemplate> { root, cb ->
                cb.equal(root.get<Any>(TYPE), type)
            }

        @JvmStatic
        fun byTypes(types: List<String>) =
            PredicateSpecification<ValtimoTemplate> { root, cb ->
                root.get<Any>(TYPE).`in`(types)
            }
    }
}
