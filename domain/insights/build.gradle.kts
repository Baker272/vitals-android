plugins {
    alias(libs.plugins.vitals.jvm.library)
    jacoco
}

dependencies {
    // Baseline and DriftState expose :core:model types in their public API.
    api(projects.core.model)
    implementation(projects.core.common)
}

// The W5 brief requires full branch coverage on drift classification. Verification runs after every test run.
val driftClasses = listOf("dev.baker272.vitals.domain.insights.DriftClassifier*", "dev.baker272.vitals.domain.insights.DriftPolicy*")

tasks.jacocoTestCoverageVerification {
    violationRules {
        rule {
            element = "CLASS"
            includes = driftClasses
            limit {
                counter = "BRANCH"
                minimum = "1.0".toBigDecimal()
            }
        }
    }
}

tasks.jacocoTestReport {
    reports.xml.required = true
}

tasks.test {
    finalizedBy(tasks.jacocoTestReport, tasks.jacocoTestCoverageVerification)
}
