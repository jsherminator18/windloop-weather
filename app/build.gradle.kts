@file:Suppress("ChromeOsAbiSupport")

import breezy.buildlogic.Config
import breezy.buildlogic.WidgetPickerPreviewsTask
import breezy.buildlogic.getCommitCount
import breezy.buildlogic.getGitSha
import breezy.buildlogic.pickerPreviewLayouts
import breezy.buildlogic.registerLocalesConfigTask
import com.android.build.api.dsl.ApplicationExtension
import groovy.json.JsonOutput
import java.util.Properties

plugins {
    id("breezy.android.application")
    id("breezy.android.application.compose")
    id("com.android.application")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    kotlin("plugin.serialization")
    id("com.mikepenz.aboutlibraries.plugin.android")
}

val windloopChannel = providers.environmentVariable("WINDLOOP_CHANNEL").orElse("beta").get()
require(windloopChannel in setOf("stable", "beta")) { "Unknown Windloop release channel" }
val windloopVersionCode = providers.environmentVariable("WINDLOOP_VERSION_CODE").orNull?.takeIf {
    it.isNotEmpty()
}?.let {
    requireNotNull(it.toIntOrNull()?.takeIf { code -> code in 60205..2100000000 }) { "Invalid Windloop version code" }
}
val windloopStable = windloopChannel == "stable"
val appBranding = providers.environmentVariable("APP_BRANDING").orElse("fork").get()
require(appBranding in setOf("fork", "windloop")) { "Unknown app branding" }
val windloopBrand = !Config.isBreezy && appBranding == "windloop"
val brandResourceDirectories = when {
    Config.isBreezy -> listOf("src/res_breezy")
    windloopBrand -> listOf("src/res_windloop", "src/res_windloop_$windloopChannel")
    else -> listOf("src/res_fork")
}
val windloopNwsContact = providers.environmentVariable("WINDLOOP_NWS_CONTACT").orElse("")
val appBuildRepository = providers.environmentVariable("APP_BUILD_REPOSITORY").orElse("").get()
require(appBuildRepository.isEmpty() || appBuildRepository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) {
    "APP_BUILD_REPOSITORY must be a GitHub repository in owner/name format"
}
val appBuildRef = providers.environmentVariable("APP_BUILD_REF").orElse("").get()
val appRepositoryUrl = appBuildRepository.takeIf { it.isNotEmpty() }?.let { "https://github.com/$it" }
val appSourceUrl = appRepositoryUrl?.let { if (appBuildRef.isEmpty()) it else "$it/tree/$appBuildRef" }
val appDocsUrl = appRepositoryUrl?.takeIf { appBuildRef.isNotEmpty() }?.let { "$it/blob/$appBuildRef" }
val appUpdateTagPrefix = providers.environmentVariable("APP_UPDATE_TAG_PREFIX").orElse("").get()
val appReleaseAsset = providers.environmentVariable("APP_RELEASE_ASSET").orElse("").get()
val windloopUpdateChannel = windloopChannel.takeIf {
    !Config.isBreezy && windloopVersionCode != null && appRepositoryUrl != null &&
        appUpdateTagPrefix.isNotEmpty() && appReleaseAsset.endsWith(".apk")
}.orEmpty()
val windloopVersion = "6.2.8"
val firstBetaCodeByVersion = mapOf(
    "6.2.4" to 60207,
    "6.2.5" to 60217,
    "6.2.6" to 60249,
    "6.2.7" to 60250,
    "6.2.8" to 60269
)
val windloopVersionName = if (!windloopStable && windloopVersionCode != null) {
    val firstBetaCode = requireNotNull(firstBetaCodeByVersion[windloopVersion]) {
        "Set the first beta version code for Windloop $windloopVersion."
    }
    require(windloopVersionCode >= firstBetaCode) {
        "Windloop $windloopVersion beta requires version code $firstBetaCode or higher."
    }
    "$windloopVersion-beta.${windloopVersionCode - firstBetaCode + 1}"
} else {
    windloopVersion
}

val supportedAbi = setOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")

configure<ApplicationExtension> {
    namespace = "org.breezyweather"

    defaultConfig {
        applicationId = when {
            Config.isBreezy -> "org.breezyweather"
            windloopBrand -> providers.gradleProperty("windloop.application_id.$windloopChannel").get()
            else -> providers.gradleProperty("app.application_id.$windloopChannel").get().also { id ->
                require(
                    listOf("stable", "beta").none {
                        id == providers.gradleProperty("windloop.application_id.$it").get()
                    }
                ) { "Choose a fork application ID different from the official Windloop package IDs" }
            }
        }
        versionCode = windloopVersionCode ?: 60204
        versionName = windloopVersionName

        buildConfigField("String", "COMMIT_COUNT", "\"${getCommitCount()}\"")
        buildConfigField("String", "COMMIT_SHA", "\"${getGitSha()}\"")
        buildConfigField("boolean", "IS_BREEZY", "${Config.isBreezy}")
        buildConfigField("boolean", "IS_WINDLOOP", "$windloopBrand")
        buildConfigField(
            "String",
            "WINDLOOP_SIGNING_CERTIFICATE",
            JsonOutput.toJson(providers.gradleProperty("windloop.signing_certificate_sha256").get())
        )
        buildConfigField(
            "String",
            "NWS_CONTACT",
            JsonOutput.toJson(if (windloopBrand) windloopNwsContact.get() else "")
        )
        buildConfigField("String", "WINDLOOP_UPDATE_CHANNEL", JsonOutput.toJson(windloopUpdateChannel))
        buildConfigField("String", "UPDATE_TAG_PREFIX", JsonOutput.toJson(appUpdateTagPrefix))
        buildConfigField("String", "UPDATE_APK_NAME", JsonOutput.toJson(appReleaseAsset))

        multiDexEnabled = true
        ndk {
            abiFilters += supportedAbi
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables.useSupportLibrary = true
    }

    splits {
        abi {
            isEnable = true
            reset()
            include(*supportedAbi.toTypedArray())
            isUniversalApk = true
        }
    }

    buildTypes {
        named("debug") {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-r${getCommitCount()}"
        }
        named("release") {
            isShrinkResources = true
            isMinifyEnabled = true
            isDebuggable = false
            isCrunchPngs = false // No need to do that, we already optimized them
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    val localProperties = Properties()
    if (project.rootProject.file("local.properties").canRead()) {
        localProperties.load(project.rootProject.file("local.properties").inputStream())
    }
    val globalProperties = Properties()
    if (project.rootProject.file("gradle.properties").canRead()) {
        globalProperties.load(project.rootProject.file("gradle.properties").inputStream())
    }
    fun appLink(property: String, fallback: String?): String =
        providers.gradleProperty("app.$property").orNull?.takeIf { it.startsWith("https://") } ?: fallback.orEmpty()

    buildTypes.forEach { it ->
        it.buildConfigField(
            "String",
            "REPORT_ISSUE",
            if (Config.isBreezy) {
                globalProperties.getProperty("breezy.report_issue")?.let { prop -> "\"$prop\"" }
                    ?: run {
                        logger.warn(
                            "Missing breezy.report_issue property! Some sources may not work without it. Please set this property in gradle.properties to a link or an email where issues can be reported."
                        )
                        "\"\""
                    }
            } else {
                globalProperties.getProperty("app.report_issue")?.let { prop -> "\"$prop\"" }
                    ?: run {
                        logger.warn(
                            "Missing app.report_issue property! Some sources may not work without it. Please set this property in gradle.properties to a link or an email where issues can be reported."
                        )
                        "\"\""
                    }
            }
        )
        it.buildConfigField(
            "String",
            "SOURCE_CODE_LINK",
            if (Config.isBreezy) {
                globalProperties.getProperty("breezy.source_code_link")?.takeIf { it.startsWith("https://") }
                    ?.let { prop -> "\"$prop\"" }
                    ?: run {
                        logger.error(
                            "Missing breezy.source_code_link property! Please set this property in gradle.properties to a link where the source code of your app can be viewed"
                        )
                        "\"\""
                    }
            } else {
                JsonOutput.toJson(appLink("source_code_link", appSourceUrl))
            }
        )
        it.buildConfigField(
            "String",
            "RELEASES_LINK",
            if (Config.isBreezy) {
                "\"${globalProperties.getProperty("breezy.releases_link") ?: ""}\""
            } else {
                JsonOutput.toJson(appLink("releases_link", appRepositoryUrl?.let { "$it/releases" }))
            }
        )
        it.buildConfigField(
            "String",
            "INSTALL_INSTRUCTIONS_LINK",
            if (Config.isBreezy) {
                globalProperties.getProperty("breezy.install_instructions_link")?.takeIf { it.startsWith("https://") }
                    ?.let { prop -> "\"$prop\"" }
                    ?: run {
                        logger.warn(
                            "Missing breezy.install_instructions_link property! Please set this property in gradle.properties to a link where installation instructions can be viewed"
                        )
                        "\"\""
                    }
            } else {
                JsonOutput.toJson(
                    appLink(
                        "install_instructions_link",
                        appDocsUrl?.let {
                            "$it/docs/BUILD_AND_RELEASE.md"
                        }
                    )
                )
            }
        )
        it.buildConfigField(
            "String",
            "ICON_PACKS_LINK",
            if (Config.isBreezy) {
                "\"${globalProperties.getProperty("breezy.icon_packs_link") ?: ""}\""
            } else {
                "\"${globalProperties.getProperty("app.icon_packs_link") ?: ""}\""
            }
        )
        it.buildConfigField(
            "String",
            "PRIVACY_POLICY_LINK",
            if (Config.isBreezy) {
                globalProperties.getProperty("breezy.privacy_policy_link")?.takeIf { it.startsWith("https://") }
                    ?.let { prop -> "\"$prop\"" }
                    ?: run {
                        logger.error(
                            "Missing breezy.privacy_policy_link property! Please set this property in gradle.properties to a link where the privacy policy of your app can be viewed"
                        )
                        "\"\""
                    }
            } else {
                JsonOutput.toJson(appLink("privacy_policy_link", appDocsUrl?.let { "$it/PRIVACY.md" }))
            }
        )
        it.buildConfigField(
            "String",
            "CONTACT_MATRIX",
            if (Config.isBreezy) {
                "\"${globalProperties.getProperty("breezy.matrix_link") ?: ""}\""
            } else {
                "\"${globalProperties.getProperty("app.matrix_link") ?: ""}\""
            }
        )
        it.buildConfigField(
            "String",
            "GITHUB_ORG",
            if (Config.isBreezy) {
                "\"${globalProperties.getProperty("breezy.github.org") ?: ""}\""
            } else {
                JsonOutput.toJson(appBuildRepository.substringBefore('/'))
            }
        )
        it.buildConfigField(
            "String",
            "GITHUB_REPO",
            if (Config.isBreezy) {
                "\"${globalProperties.getProperty("breezy.github.repo") ?: ""}\""
            } else {
                JsonOutput.toJson(appBuildRepository.substringAfter('/'))
            }
        )
        it.buildConfigField(
            "String",
            "GITHUB_RELEASE_PREFIX",
            if (Config.isBreezy) {
                "\"${globalProperties.getProperty("breezy.github.release_prefix") ?: ""}\""
            } else {
                JsonOutput.toJson("")
            }
        )
        it.buildConfigField(
            "String",
            "DEFAULT_LOCATION_SOURCE",
            "\"${localProperties.getProperty("breezy.source.default_location") ?: "native"}\""
        )
        it.buildConfigField(
            "String",
            "DEFAULT_LOCATION_SEARCH_SOURCE",
            "\"${localProperties.getProperty("breezy.source.default_location_search") ?: "openmeteo"}\""
        )
        it.buildConfigField(
            "String",
            "DEFAULT_GEOCODING_SOURCE",
            "\"${localProperties.getProperty("breezy.source.default_geocoding") ?: "naturalearth"}\""
        )
        it.buildConfigField(
            "String",
            "DEFAULT_FORECAST_SOURCE",
            "\"${localProperties.getProperty("breezy.source.default_weather") ?: "auto"}\""
        )
        it.buildConfigField(
            "String",
            "DEFAULT_RADAR_SOURCE",
            "\"${localProperties.getProperty("breezy.source.default_radar") ?: "librewxr"}\""
        )
        it.buildConfigField(
            "String",
            "ACCU_WEATHER_KEY",
            "\"${localProperties.getProperty("breezy.accu.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "AEMET_KEY",
            "\"${localProperties.getProperty("breezy.aemet.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "ATMO_AURA_KEY",
            "\"${localProperties.getProperty("breezy.atmoaura.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "ATMO_FRANCE_KEY",
            "\"${localProperties.getProperty("breezy.atmofrance.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "ATMO_GRAND_EST_KEY",
            "\"${localProperties.getProperty("breezy.atmograndest.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "ATMO_HDF_KEY",
            "\"${localProperties.getProperty("breezy.atmohdf.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "ATMO_SUD_KEY",
            "\"${localProperties.getProperty("breezy.atmosud.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "BAIDU_IP_LOCATION_AK",
            "\"${localProperties.getProperty("breezy.baiduip.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "BMKG_KEY",
            "\"${localProperties.getProperty("breezy.bmkg.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "CWA_KEY",
            "\"${localProperties.getProperty("breezy.cwa.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "ECCC_KEY",
            "\"${localProperties.getProperty("breezy.eccc.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "GEO_NAMES_KEY",
            "\"${localProperties.getProperty("breezy.geonames.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "MET_IE_KEY",
            "\"${localProperties.getProperty("breezy.metie.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "MET_OFFICE_KEY",
            "\"${localProperties.getProperty("breezy.metoffice.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "MF_WSFT_JWT_KEY",
            "\"${localProperties.getProperty("breezy.mf.jwtKey") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "MF_WSFT_KEY",
            "\"${localProperties.getProperty("breezy.mf.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "OPEN_WEATHER_KEY",
            "\"${localProperties.getProperty("breezy.openweather.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "PIRATE_WEATHER_KEY",
            "\"${localProperties.getProperty("breezy.pirateweather.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "POLLENINFO_KEY",
            "\"${localProperties.getProperty("breezy.polleninfo.key") ?: ""}\""
        )
        it.buildConfigField(
            "String",
            "INFOPLAZA_KEY",
            "\"${localProperties.getProperty("breezy.infoplaza.key") ?: ""}\""
        )
    }

    flavorDimensions.add("default")

    productFlavors {
        create("basic") {
            dimension = "default"
        }
        create("freenet") {
            dimension = "default"
            versionNameSuffix = "_freenet"
        }
    }

    sourceSets {
        getByName("main") {
            kotlin.directories += if (windloopBrand && !windloopStable) {
                "src/src_windloop_beta"
            } else {
                "src/src_without_beta_preview"
            }
        }
        getByName("basic") {
            kotlin.directories += "src/src_nonfreenet"
            if (windloopUpdateChannel.isNotEmpty()) {
                manifest.srcFile("src/windloop_beta_updater/AndroidManifest.xml")
            }
            res.directories += "src/res_nonfreenet"
            res.directories += brandResourceDirectories
        }
        getByName("freenet") {
            kotlin.directories += "src/src_freenet"
            // res.directories += "src/res_freenet"
            res.directories += brandResourceDirectories
        }
    }

    packaging {
        resources.excludes.addAll(
            listOf(
                "kotlin-tooling-metadata.json",
                "LICENSE.txt",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/**/*.properties",
                "META-INF/**/LICENSE.txt",
                "META-INF/*.properties",
                "META-INF/*.version",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/NOTICE",
                "META-INF/README.md"
            )
        )
    }

    dependenciesInfo {
        includeInApk = false
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        resValues = true

        // Disable some unused things
        aidl = false
        shaders = false
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
        disable.addAll(listOf("MissingTranslation", "ExtraTranslation"))
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            unitTests.isReturnDefaultValues = true
        }
    }
}

val generateWidgetPickerPreviews = tasks.register<WidgetPickerPreviewsTask>("generateWidgetPickerPreviews") {
    widgetLayouts.from(pickerPreviewLayouts.values.map { layout.projectDirectory.file("src/main/res/layout/$it.xml") })
    trendSample.set(layout.projectDirectory.file("src/main/widget-previews/trend.xml"))
    outputDirectory.set(layout.buildDirectory.dir("generated/widgetPickerPreviews"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(
            generateWidgetPickerPreviews,
            WidgetPickerPreviewsTask::outputDirectory
        )
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=com.google.accompanist.permissions.ExperimentalPermissionsApi",
            "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
            "-Xannotation-default-target=param-property"
        )
    }
}

aboutLibraries {
    offlineMode = true

    collect {
        // Define the path configuration files are located in. E.g. additional libraries, licenses to add to the target .json
        // Warning: Please do not use the parent folder of a module as path, as this can result in issues. More details: https://github.com/mikepenz/AboutLibraries/issues/936
        // The path provided is relative to the modules path (not project root)
        configPath = if (Config.isBreezy) {
            file("../config")
        } else {
            file("../config-fork") // TODO: Find a way to avoid duplicating files
        }
    }

    export {
        // Remove the "generated" timestamp to allow for reproducible builds
        excludeFields.add("generated")
    }
}

dependencies {
    implementation(projects.data)
    implementation(projects.domain)
    implementation(projects.mapsUtils)
    implementation(projects.uiWeatherView)
    implementation(projects.weatherUnit)
    implementation(libs.breezy.datasharing.lib)

    implementation(libs.kotlinx.collections.immutable)

    implementation(libs.core.ktx)
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.core.splashscreen)

    implementation(libs.cardview)
    implementation(libs.swiperefreshlayout)

    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.material.ripple)
    implementation(libs.compose.animation)
    implementation(libs.compose.ui.tooling)
    implementation(libs.compose.ui.util)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.navigation.compose)
    lintChecks(libs.compose.lint.checks)

    implementation(libs.accompanist.permissions)

    testImplementation(libs.bundles.test)
    testRuntimeOnly(libs.junit.platform)

    // preference.
    implementation(libs.preference.ktx)

    // db
    implementation(libs.bundles.sqlite)

    // work.
    implementation(libs.work.runtime)

    // lifecycle.
    implementation(libs.bundles.lifecycle)
    implementation(libs.recyclerview)

    // hilt.
    ksp(libs.kotlin.metadata.jvm)
    implementation(libs.dagger.hilt.core)
    ksp(libs.dagger.hilt.compiler)
    implementation(libs.hilt.work)
    ksp(libs.hilt.compiler)

    // HTTP
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.okhttp)
    // implementation(libs.kotlinx.serialization.csv) // Can be reenabled if needed (see also HttpModule.kt)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.serialization.xml.core)
    implementation(libs.kotlinx.serialization.xml)

    // data store
    // implementation(libs.datastore)

    // jwt - Only used by MF at the moment
    "basicImplementation"(libs.jjwt.api)
    "basicRuntimeOnly"(libs.jjwt.impl)
    "basicRuntimeOnly"(libs.jjwt.orgjson) {
        exclude("org.json", "json") // provided by Android natively
    }

    // rx java.
    implementation(libs.rxjava)
    implementation(libs.rxandroid)
    implementation(libs.kotlinx.coroutines.rx3)

    // ui.
    implementation(libs.vico.compose.m3)
    implementation(libs.vico.views)
    implementation(libs.adaptiveiconview)
    implementation(libs.activity)

    // utils.
    implementation(libs.suncalc)
    implementation(libs.aboutLibraries)

    // map
    // implementation(libs.maplibre.sdk)
    implementation(libs.maplibre.compose)
    runtimeOnly(libs.maplibre.compose.runtime.vulkan)

    // Allows reflection of the relative time class to pass Locale as parameter
    implementation(libs.restrictionBypass)

    // debugImplementation because LeakCanary should only run in debug builds.
    // debugImplementation(libs.leakcanary)
}

tasks {
    // May be too heavy to run, so let’s keep the generated file in Git
    // val naturalEarthConfigTask = registerNaturalEarthConfigTask(project)
    val localesConfigTask = registerLocalesConfigTask(project)

    // Duplicating Hebrew string assets due to some locale code issues on different devices
    val copyHebrewStrings by registering(Copy::class) {
        from("./src/main/res/values-he")
        into("./src/main/res/values-iw")
        include("**/*")
    }

    // Duplicating Indonesian string assets due to some locale code issues on different devices
    val copyIndonesianStrings by registering(Copy::class) {
        from("./src/main/res/values-id")
        into("./src/main/res/values-in")
        include("**/*")
    }

    preBuild {
        dependsOn(
            // naturalEarthConfigTask,
            copyHebrewStrings,
            copyIndonesianStrings,
            localesConfigTask
        )
    }
}

buildscript {
    dependencies {
        classpath(libs.kotlin.gradle)
    }
}
