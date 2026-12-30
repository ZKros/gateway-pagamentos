// Migrações do banco que a API e o notificador compartilham. Quem subir primeiro aplica; o Flyway trava o outro.
dependencies {
	api("org.springframework.boot:spring-boot-starter-flyway")
	api("org.springframework.boot:spring-boot-starter-jdbc")
	implementation("org.flywaydb:flyway-database-postgresql")
	runtimeOnly("org.postgresql:postgresql")
}
