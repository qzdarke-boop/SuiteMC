pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "wins-network"

include("wins-common")
include("wins-proxy")
include("wins-paper")
