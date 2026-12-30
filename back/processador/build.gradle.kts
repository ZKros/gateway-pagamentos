plugins {
	id("org.springframework.boot")
}

dependencies {
	implementation(project(":comum"))

	testImplementation(project(":testes-apoio"))
}

tasks.bootJar {
	archiveFileName = "app.jar"
}
