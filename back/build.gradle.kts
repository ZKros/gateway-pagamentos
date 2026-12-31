import org.springframework.boot.gradle.plugin.SpringBootPlugin

buildscript {
	dependencies {
		constraints {
			classpath("org.apache.commons:commons-lang3:3.21.0") {
				because("o plugin do Spring Boot traz a 3.16.0, com a falha GHSA-j288-q9x7-2f5v")
			}
		}
	}
}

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
		// O Kafka traz versões com falhas conhecidas. Remova quando o Spring Boot trouxer estas ou mais novas.
		constraints {
			"api"("org.xerial.snappy:snappy-java:1.1.10.13") {
				because("GHSA-gwq9-9ffj-mvrv, GHSA-pm27-vjq7-f5fv, GHSA-q233-g92q-qxp6 e GHSA-xqrx-qh46-34m7")
			}
			"api"("at.yawk.lz4:lz4-java:1.11.4") {
				because("GHSA-mcr4-qmvw-px4g, GHSA-gm45-99xc-r7wv e GHSA-343h-94h5-c4wr")
			}
		}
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
