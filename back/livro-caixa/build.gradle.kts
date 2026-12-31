plugins {
	id("org.springframework.boot")
}

dependencies {
	implementation(project(":comum"))
	implementation(project(":banco"))

	testImplementation(project(":testes-apoio"))
}

tasks.bootJar {
	archiveFileName = "app.jar"
}
