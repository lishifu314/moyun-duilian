val coreOnly = providers.gradleProperty("coreOnly").isPresent

pluginManagement {
    repositories {
        if (!providers.gradleProperty("coreOnly").isPresent) google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (!coreOnly) google()
        mavenCentral()
    }
}

rootProject.name = "MoyunDuilian"

include(":core")
// 只编译纯 Kotlin 逻辑时（没有 Android SDK 的环境）可用 -PcoreOnly=true 跳过 app 模块
if (!coreOnly) {
    include(":app")
}
