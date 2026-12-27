plugins {
	id("jadx-library")
	id("jadx-kotlin")
}

dependencies {
	api(project(":jadx-core"))

	testImplementation(project(":jadx-test-infrastructure"))
	testImplementation(libs.commons.lang3)

	testRuntimeOnly(project(":jadx-plugins:jadx-smali-input"))
}
