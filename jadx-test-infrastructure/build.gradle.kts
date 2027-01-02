plugins {
	id("jadx-library")
}

dependencies {
	api(project(":jadx-core"))
	api(libs.junit)
	api(libs.assertj)

	implementation(libs.commons.lang3)
	implementation(libs.eclipse.jdt.ecj)
}
