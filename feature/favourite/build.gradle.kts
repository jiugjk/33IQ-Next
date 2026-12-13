plugins {
    id("com.jiugjk.iq33.convention.feature")
    id("com.jiugjk.iq33.convention.room")
}

dependencies {
    implementation(projects.library.network)
}

android {
    namespace = "com.jiugjk.iq33.feature.favourite"
}
