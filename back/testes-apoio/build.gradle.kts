// PostgreSQL, Kafka e Redis embutidos: os testes rodam em qualquer máquina, sem Docker.
dependencies {
	api(project(":comum"))
	// Mesma versão principal do PostgreSQL usada no compose.yaml.
	api(platform("io.zonky.test.postgres:embedded-postgres-binaries-bom:19.0.0"))
	api("io.zonky.test:embedded-postgres:2.2.3")
	api("com.github.fppt:jedis-mock:1.1.22")
	api("org.springframework.boot:spring-boot-starter-test")
	api("org.springframework.kafka:spring-kafka-test")
}
