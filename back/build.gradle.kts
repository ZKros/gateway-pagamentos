import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
	id("org.springframework.boot") version "4.2.1" apply false
}

subprojects {
	apply(plugin = "java-library")

	group = "dev.zkros"
	version = "0.1.0"

	repositories {
		mavenCentral()
	}

	configure<JavaPluginExtension> {
		toolchain {
			languageVersion = JavaLanguageVersion.of(25)
		}
	}

	dependencies {
		// As versões de Spring, Kafka, Jackson etc. vêm todas do Spring Boot.
		"api"(platform(SpringBootPlugin.BOM_COORDINATES))
		"testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
	}

	tasks.withType<JavaCompile> {
		options.encoding = "UTF-8"
		options.compilerArgs.add("-parameters")
	}

	tasks.withType<Test> {
		useJUnitPlatform()
	}
}
