pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}


dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    // The large Robolectric native bundle is also published on the Central mirror.
    exclusiveContent {
      forRepository { maven("https://maven-central.storage-download.googleapis.com/maven2") }
      filter { includeModule("org.robolectric", "nativeruntime-dist-compat") }
    }
    mavenCentral()
  }
}

rootProject.name = "禅修计时"

include(":app")
