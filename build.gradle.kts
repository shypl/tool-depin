plugins {
	kotlin("jvm") version "2.4.21"
	id("java-library")
	id("maven-publish")
	id("nebula.release") version "19.0.10"
}

group = "org.shypl.tool"

kotlin {
	jvmToolchain(25)
}

repositories {
	mavenCentral()
	mavenLocal()
	maven("https://nexus.capjack.ru/repository/maven/")
}

dependencies {
	implementation(kotlin("reflect"))
	implementation("org.shypl.tool:tool-logging:2.0.0-SNAPSHOT")
	
	testImplementation(kotlin("test"))
	testImplementation("ch.qos.logback:logback-classic:1.6.5")
}

java {
	withSourcesJar()
}

publishing {
	publications.create<MavenPublication>("Library") {
		from(components["java"])
	}
	repositories.maven {
		name = "shyplMaven"
		setUrl(providers.gradleProperty("shyplMavenUrl"))
		credentials(PasswordCredentials::class)
	}
}

tasks.release {
	dependsOn(tasks.publish)
}

tasks.withType<PublishToMavenRepository>().configureEach {
	mustRunAfter(tasks.build, tasks.named("prepare"))
}