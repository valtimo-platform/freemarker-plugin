/*
 * Copyright 2015-2023 Ritense BV, the Netherlands.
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

val apacheCommonsCsvVersion: String by project
val flyingSaucerPdfVersion: String by project
val freemarkerVersion: String by project
val kotlinLoggingVersion: String by project
val mockitoKotlinVersion: String by project
val valtimoVersion: String by project

dockerCompose {
    setProjectName("freemarker")
    isRequiredBy(project.tasks.test)

    tasks.test {
        useComposeFiles.addAll("$rootDir/docker-resources/docker-compose-base-test.yml")
    }
}

dependencies {
    compileOnly("com.ritense.valtimo:core")
    compileOnly("com.ritense.valtimo:case")
    compileOnly("com.ritense.valtimo:exporter")
    compileOnly("com.ritense.valtimo:importer")
    compileOnly("com.ritense.valtimo:plugin-valtimo")
    compileOnly("com.ritense.valtimo:process-document")
    compileOnly("com.ritense.valtimo:temporary-resource-storage")
    compileOnly("com.ritense.valtimo:value-resolver")

    compileOnly("org.springframework.boot:spring-boot-starter-web")
    compileOnly("org.springframework.boot:spring-boot-starter-data-jpa")
    compileOnly("org.springframework.boot:spring-boot-starter-security")

    implementation("org.freemarker:freemarker:$freemarkerVersion")
    implementation("org.apache.commons:commons-csv:$apacheCommonsCsvVersion")
    implementation("org.xhtmlrenderer:flying-saucer-pdf:$flyingSaucerPdfVersion") {
        // openpdf 3 brings brotli4j without a native library. The plugin never uses Brotli, but the jar alone makes
        // HttpClient 5.6 ask every server for Brotli and then fail on the answer with an UnsatisfiedLinkError.
        // Excluded here, the exclusion is published in the POM and reaches every application that uses the plugin.
        exclude(group = "com.aayushatharva.brotli4j")
    }

    compileOnly("io.github.oshai:kotlin-logging-jvm:$kotlinLoggingVersion")

    // Testing
    testImplementation("com.ritense.valtimo:building-block:$valtimoVersion")
    testImplementation("com.ritense.valtimo:core")
    testImplementation("com.ritense.valtimo:case")
    testImplementation("com.ritense.valtimo:exporter")
    testImplementation("com.ritense.valtimo:importer")
    testImplementation("com.ritense.valtimo:plugin-valtimo")
    testImplementation("com.ritense.valtimo:process-document")
    testImplementation("com.ritense.valtimo:temporary-resource-storage")
    testImplementation("com.ritense.valtimo:value-resolver")
    testImplementation("com.ritense.valtimo:local-resource")
    testImplementation("com.ritense.valtimo:test-utils-common")

    testImplementation("org.springframework.boot:spring-boot-starter-web")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa")
    testImplementation("org.springframework.boot:spring-boot-starter-security")

    testImplementation("org.springframework.boot:spring-boot-starter-test")

    testImplementation("org.mockito:mockito-core")
    testImplementation("org.hamcrest:hamcrest-library")
    testImplementation("org.mockito.kotlin:mockito-kotlin:$mockitoKotlinVersion")

    testImplementation("org.postgresql:postgresql")

    testImplementation("org.jetbrains.kotlin:kotlin-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
}

apply(from = "gradle/publishing.gradle")
