plugins {
	id("org.springframework.boot")
}

dependencies {
	implementation(project(":comum"))
	implementation(project(":banco"))
	// Só para expor as métricas ao Prometheus.
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	// Permite conferir o IP no momento da conexão, o que o cliente HTTP do Java não oferece.
	implementation("org.apache.httpcomponents.client5:httpclient5")
	runtimeOnly("io.micrometer:micrometer-registry-prometheus")

	testImplementation(project(":testes-apoio"))
}

tasks.bootJar {
	archiveFileName = "app.jar"
}
