// Maven Central often rate-limits shared cloud addresses (HTTP 429). Local and cloud agent builds
// try Google's Maven Central mirror first. GitHub Actions does not use this file.
val mirror = "https://maven-central.storage-download.googleapis.com/maven2/"

// The Gradle plugin portal redirects to Maven Central for many libraries, so it must come last.
fun RepositoryHandler.preferMirror() {
    val existing = toList()
    clear()
    maven(mirror)
    google()
    addAll(existing.filter { it !is MavenArtifactRepository || it.url.host != "repo.maven.apache.org" })
    withType<MavenArtifactRepository>().configureEach {
        if (url.host == "repo.maven.apache.org") setUrl(mirror)
    }
}

beforeSettings {
    pluginManagement.repositories.preferMirror()
    // Adding a repository replaces Gradle's default plugin repository, so restore it.
    pluginManagement.repositories.gradlePluginPortal()
    dependencyResolutionManagement.repositories.preferMirror()
}

beforeProject {
    if (rootProject.name == "buildSrc") afterEvaluate { repositories.preferMirror() }
}
