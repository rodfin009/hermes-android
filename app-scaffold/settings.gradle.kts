pluginManagement { repositories { if (file("/home/hatch/workspace/.toolchain/local-maven").exists()) maven { url = uri("/home/hatch/workspace/.toolchain/local-maven") }; google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { if (file("/home/hatch/workspace/.toolchain/local-maven").exists()) maven { url = uri("/home/hatch/workspace/.toolchain/local-maven") }; google(); mavenCentral() } }
rootProject.name = "HermesAndroid"
include(":app")
