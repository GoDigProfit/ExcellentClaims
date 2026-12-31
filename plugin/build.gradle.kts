plugins {
    id("com.gradleup.shadow")
}

val isLiteBuild = project.hasProperty("lite")

dependencies {
    // Implementation scope ensures these modules are compiled and packed into the final JAR
    implementation(project(":api"))
    implementation(project(":core"))
    if (!isLiteBuild) {
        implementation(project(":premium"))
    }
    implementation(project(":module-admin"))
    implementation(project(":module-highlight"))
    implementation(project(":module-ranks"))
    implementation(project(":module-rules"))
    implementation(project(":module-lands"))
    if (!isLiteBuild) {
        implementation(project(":module-regions"))
        implementation(project(":module-wilderness"))
    }
}

tasks {
    processResources {
        filteringCharset = "UTF-8"
        // Without this, Gradle keeps the old plugin.yml when only the version changes.
        inputs.property("version", project.version)
        filesMatching("*.yml") {
            expand(
                "project" to project,
                "version" to project.version
            )
        }
    }

    shadowJar {
        // ExcellentClaims-<original version>-GDP-<our version>.jar
        archiveBaseName.set(rootProject.name)
        archiveClassifier.set(if (isLiteBuild) "lite" else "")

        mergeServiceFiles()

        filesMatching("META-INF/services/**") {
            duplicatesStrategy = DuplicatesStrategy.INCLUDE
        }
    }

    build {
        // Ensure the shadow task runs during a standard build
        dependsOn(shadowJar) 
    }
}