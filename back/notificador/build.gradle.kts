plugins {
	id("org.springframework.boot")
}

dependencies {
	implementation(project(":comum"))
	implementation(project(":banco"))
	// Permite conferir o IP no momento da conexão, o que o cliente HTTP do Java não oferece.
	implementation("org.apache.httpcomponents.client5:httpclient5")

	testImplementation(project(":testes-apoio"))
}

tasks.bootJar {
	archiveFileName = "app.jar"
}
