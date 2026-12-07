plugins {
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(17)
}

application {
    mainClass.set("com.example.hive.server.ServerMain")
}

dependencies {
    implementation(project(":protocol"))
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")
    implementation("org.mindrot:jbcrypt:0.4")
    implementation("org.jsoup:jsoup:1.18.3")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.register<JavaExec>("importStudents") {
    group = "application"
    description = "Importe les étudiants depuis un fichier CSV"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.example.hive.server.ImportStudentsMain")
}

tasks.test {
    useJUnitPlatform()
}
