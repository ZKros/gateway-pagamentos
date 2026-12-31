plugins {
	id("org.springframework.boot")
}

dependencies {
	implementation(project(":comum"))
	implementation(project(":banco"))
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("org.springframework.boot:spring-boot-starter-data-redis")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	runtimeOnly("io.micrometer:micrometer-registry-prometheus")

	testImplementation(project(":testes-apoio"))
}

tasks.bootJar {
	archiveFileName = "app.jar"
}
