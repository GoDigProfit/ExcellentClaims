dependencies {
    implementation(project(":api"))
    compileOnly("it.unimi.dsi:fastutil:8.5.18")

    testImplementation("su.nightexpress.nightcore:main:2.17.2")
    testImplementation("io.papermc.paper:paper-api:26.1.2.build.+")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
