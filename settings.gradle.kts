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
        mavenCentral()
        // Readium 3.1.2 delega PDFium en PdfiumAndroid/AndroidPdfViewer,
        // publicados en JitPack bajo com.github.marain87.
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.marain87")
            }
        }
    }
}

rootProject.name = "sofi-book"

include(":app")

// Core: capas compartidas
include(":core:model")
include(":core:common")
include(":core:domain")
include(":core:designsystem")
include(":core:network")
include(":core:database")
include(":core:datastore")
include(":core:data")
include(":core:sync")

// Motores de lectura (multi-formato)
include(":reader:api")
include(":reader:epub")
include(":reader:pdf")
include(":reader:comic")

// Features
include(":feature:library")
include(":feature:bookactions")
include(":feature:dashboard")
include(":feature:explore")
include(":feature:reader")
include(":feature:downloads")
include(":feature:settings")
include(":feature:stats")
